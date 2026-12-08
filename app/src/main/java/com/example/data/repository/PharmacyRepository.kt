package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.BillEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.MedicineEntity
import com.example.data.db.PaymentMode
import com.example.data.db.PosCartItem
import com.example.data.db.PosDraftState
import com.example.data.db.SabirMedicateDatabase
import com.example.data.db.StockTransferEntity
import com.example.data.db.StoreEntity
import com.example.data.db.UdhaarCustomerEntity
import com.example.data.db.UdhaarTransactionEntity
import com.example.data.db.WholesalerDueEntity
import com.example.data.prefs.OwnerPreferences
import com.example.data.prefs.OwnerSettings
import com.example.util.SafeMath
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PharmacyRepository(
    private val db: SabirMedicateDatabase,
    private val prefs: OwnerPreferences
) {
    val stores: Flow<List<StoreEntity>> = db.storeDao().observeAllStores()
    val medicines: Flow<List<MedicineEntity>> = db.medicineDao().observeAllMedicines()
    val transfers: Flow<List<StockTransferEntity>> = db.stockTransferDao().observeAllTransfers()
    val bills: Flow<List<BillEntity>> = db.billDao().observeAllBills()
    val udhaarCustomers: Flow<List<UdhaarCustomerEntity>> = db.udhaarDao().observeAllCustomers()
    val udhaarTransactions: Flow<List<UdhaarTransactionEntity>> = db.udhaarDao().observeAllTransactions()
    val expenses: Flow<List<ExpenseEntity>> = db.financeDao().observeAllExpenses()
    val wholesalerDues: Flow<List<WholesalerDueEntity>> = db.financeDao().observeAllWholesalerDues()
    val settings: Flow<OwnerSettings> = prefs.settingsFlow

    suspend fun ensureMainBranchExists() {
        val existing = db.storeDao().getAllStoresOnce()
        if (existing.isEmpty()) {
            db.storeDao().insertStore(
                StoreEntity(
                    name = "Sabir Medicate — Main Branch (Challyan)",
                    address = "Main Market, Challyan",
                    managerName = "Fayaz Ahmad Mir",
                    phone = "",
                    drugLicenseNo = "",
                    gstin = "",
                    isMainBranch = true
                )
            )
        }
    }

    // --- Stores ---
    suspend fun saveStore(store: StoreEntity): Long {
        return if (store.id == 0L) {
            db.storeDao().insertStore(store)
        } else {
            db.storeDao().updateStore(store)
            store.id
        }
    }

    suspend fun deleteStore(store: StoreEntity) {
        if (!store.isMainBranch) {
            db.storeDao().deleteStore(store)
        }
    }

    // --- Medicines ---
    suspend fun saveMedicine(medicine: MedicineEntity): Long {
        return if (medicine.id == 0L) {
            db.medicineDao().insertMedicine(medicine)
        } else {
            db.medicineDao().updateMedicine(medicine.copy(updatedAt = System.currentTimeMillis()))
            medicine.id
        }
    }

    suspend fun adjustStock(medicineId: Long, deltaStrips: Int) {
        val current = db.medicineDao().getById(medicineId) ?: return
        val updatedQty = (current.quantityStrips + deltaStrips).coerceAtLeast(0)
        db.medicineDao().updateMedicine(
            current.copy(quantityStrips = updatedQty, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun deleteMedicine(medicine: MedicineEntity) {
        db.medicineDao().deleteMedicine(medicine)
    }

    // --- Inter-Store Stock Transfer (Atomic) ---
    suspend fun transferStock(
        sourceMedicineId: Long,
        targetStoreId: Long,
        quantityStrips: Int,
        notes: String
    ): Result<StockTransferEntity> = runCatching {
        require(quantityStrips > 0) { "Transfer quantity must be greater than zero." }
        db.withTransaction {
            val sourceMed = db.medicineDao().getById(sourceMedicineId)
                ?: throw IllegalArgumentException("Source medicine not found.")
            require(sourceMed.storeId != targetStoreId) { "Select a different destination branch." }
            require(sourceMed.quantityStrips >= quantityStrips) {
                "Only ${sourceMed.quantityStrips} strips available in source branch."
            }
            val fromStore = db.storeDao().getStoreById(sourceMed.storeId)
                ?: throw IllegalArgumentException("Source store not found.")
            val toStore = db.storeDao().getStoreById(targetStoreId)
                ?: throw IllegalArgumentException("Destination store not found.")

            // Deduct from source
            db.medicineDao().updateMedicine(
                sourceMed.copy(
                    quantityStrips = sourceMed.quantityStrips - quantityStrips,
                    updatedAt = System.currentTimeMillis()
                )
            )

            // Credit destination (merge if same name + batch exists, else insert)
            val destExisting = db.medicineDao().findMatchingBatch(targetStoreId, sourceMed.name, sourceMed.batchNo)
            if (destExisting != null) {
                db.medicineDao().updateMedicine(
                    destExisting.copy(
                        quantityStrips = destExisting.quantityStrips + quantityStrips,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                db.medicineDao().insertMedicine(
                    sourceMed.copy(
                        id = 0L,
                        storeId = targetStoreId,
                        quantityStrips = quantityStrips,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            val transfer = StockTransferEntity(
                fromStoreId = fromStore.id,
                fromStoreName = fromStore.name,
                toStoreId = toStore.id,
                toStoreName = toStore.name,
                medicineName = sourceMed.name,
                batchNo = sourceMed.batchNo,
                quantityStrips = quantityStrips,
                notes = notes.trim()
            )
            val newId = db.stockTransferDao().insertTransfer(transfer)
            transfer.copy(id = newId)
        }
    }

    // --- Fast Counter POS Checkout (Atomic) ---
    suspend fun completeBill(
        store: StoreEntity,
        cartItems: List<PosCartItem>,
        customerName: String,
        customerPhone: String,
        discountPercent: Double,
        gstIncluded: Boolean,
        gstPercent: Double,
        paymentMode: PaymentMode,
        udhaarCustomerId: Long?
    ): Result<BillEntity> = runCatching {
        require(cartItems.isNotEmpty()) { "Add at least one medicine to the bill." }

        val subtotal = SafeMath.round2(cartItems.sumOf { it.lineSubtotal })
        val safeDiscPct = SafeMath.safeDouble(discountPercent).coerceIn(0.0, 100.0)
        val discountAmount = SafeMath.round2(subtotal * (safeDiscPct / 100.0))
        val taxableAmount = (subtotal - discountAmount).coerceAtLeast(0.0)
        val safeGstPct = if (gstIncluded) SafeMath.safeDouble(gstPercent).coerceIn(0.0, 28.0) else 0.0
        val gstAmount = SafeMath.round2(taxableAmount * (safeGstPct / 100.0))
        val grandTotal = SafeMath.round2(taxableAmount + gstAmount)
        val rawProfit = SafeMath.round2(cartItems.sumOf { it.lineProfit } - discountAmount)

        val itemsArray = JSONArray()
        cartItems.forEach { item ->
            itemsArray.put(
                JSONObject().apply {
                    put("medicineId", item.medicineId)
                    put("name", item.name)
                    put("batchNo", item.batchNo)
                    put("qty", item.quantity)
                    put("mrp", item.unitMrp)
                    put("lineTotal", SafeMath.round2(item.lineSubtotal))
                }
            )
        }

        val billNo = "SM-${SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date())}"

        db.withTransaction {
            // 1. Deduct stock safely
            for (item in cartItems) {
                val med = db.medicineDao().getById(item.medicineId)
                if (med != null) {
                    val newQty = (med.quantityStrips - item.quantity).coerceAtLeast(0)
                    db.medicineDao().updateMedicine(
                        med.copy(quantityStrips = newQty, updatedAt = System.currentTimeMillis())
                    )
                }
            }

            // 2. If Udhaar, link or create customer & record credit
            var resolvedUdhaarId = udhaarCustomerId
            if (paymentMode == PaymentMode.UDHAAR) {
                val existingCustomer = udhaarCustomerId?.let { db.udhaarDao().getCustomerById(it) }
                if (existingCustomer != null) {
                    db.udhaarDao().updateCustomer(
                        existingCustomer.copy(
                            pendingBalance = SafeMath.round2(existingCustomer.pendingBalance + grandTotal),
                            lastActivityAt = System.currentTimeMillis()
                        )
                    )
                    db.udhaarDao().insertTransaction(
                        UdhaarTransactionEntity(
                            customerId = existingCustomer.id,
                            storeId = store.id,
                            amount = grandTotal,
                            type = "CREDIT_ADDED",
                            note = "POS Bill $billNo"
                        )
                    )
                } else {
                    val nameToUse = customerName.trim().ifBlank { "Walk-in Credit Customer" }
                    val newCustId = db.udhaarDao().insertCustomer(
                        UdhaarCustomerEntity(
                            storeId = store.id,
                            name = nameToUse,
                            phone = customerPhone.trim(),
                            pendingBalance = grandTotal,
                            lastActivityAt = System.currentTimeMillis()
                        )
                    )
                    resolvedUdhaarId = newCustId
                    db.udhaarDao().insertTransaction(
                        UdhaarTransactionEntity(
                            customerId = newCustId,
                            storeId = store.id,
                            amount = grandTotal,
                            type = "CREDIT_ADDED",
                            note = "POS Bill $billNo"
                        )
                    )
                }
            }

            val bill = BillEntity(
                billNumber = billNo,
                storeId = store.id,
                storeName = store.name,
                customerName = customerName.trim().ifBlank { "Walk-in Customer" },
                customerPhone = customerPhone.trim(),
                udhaarCustomerId = resolvedUdhaarId,
                itemsJson = itemsArray.toString(),
                subtotal = subtotal,
                discountPercent = safeDiscPct,
                discountAmount = discountAmount,
                gstAmount = gstAmount,
                grandTotal = grandTotal,
                totalProfit = rawProfit,
                paymentMode = paymentMode.name
            )
            val id = db.billDao().insertBill(bill)
            prefs.clearPosDraft()
            bill.copy(id = id)
        }
    }

    // --- Udhaar Khata ---
    suspend fun addUdhaarCustomer(
        storeId: Long,
        name: String,
        phone: String,
        address: String,
        openingBalance: Double
    ): Long {
        return db.withTransaction {
            val safeOpening = SafeMath.round2(openingBalance.coerceAtLeast(0.0))
            val id = db.udhaarDao().insertCustomer(
                UdhaarCustomerEntity(
                    storeId = storeId,
                    name = name.trim(),
                    phone = phone.trim(),
                    address = address.trim(),
                    pendingBalance = safeOpening
                )
            )
            if (safeOpening > 0.0) {
                db.udhaarDao().insertTransaction(
                    UdhaarTransactionEntity(
                        customerId = id,
                        storeId = storeId,
                        amount = safeOpening,
                        type = "CREDIT_ADDED",
                        note = "Opening Udhaar balance"
                    )
                )
            }
            id
        }
    }

    suspend fun recordUdhaarTransaction(
        customerId: Long,
        amount: Double,
        isPaymentReceived: Boolean,
        note: String
    ) {
        val safeAmt = SafeMath.round2(amount.coerceAtLeast(0.0))
        if (safeAmt <= 0.0) return
        db.withTransaction {
            val cust = db.udhaarDao().getCustomerById(customerId) ?: return@withTransaction
            val newBalance = if (isPaymentReceived) {
                SafeMath.round2((cust.pendingBalance - safeAmt).coerceAtLeast(0.0))
            } else {
                SafeMath.round2(cust.pendingBalance + safeAmt)
            }
            db.udhaarDao().updateCustomer(
                cust.copy(
                    pendingBalance = newBalance,
                    lastActivityAt = System.currentTimeMillis()
                )
            )
            db.udhaarDao().insertTransaction(
                UdhaarTransactionEntity(
                    customerId = cust.id,
                    storeId = cust.storeId,
                    amount = safeAmt,
                    type = if (isPaymentReceived) "PAYMENT_RECEIVED" else "CREDIT_ADDED",
                    note = note.trim().ifBlank { if (isPaymentReceived) "Payment received" else "Credit added" }
                )
            )
        }
    }

    suspend fun deleteUdhaarCustomer(customer: UdhaarCustomerEntity) {
        db.withTransaction {
            db.udhaarDao().deleteTransactionsForCustomer(customer.id)
            db.udhaarDao().deleteCustomer(customer)
        }
    }

    // --- Expenses & Wholesaler Dues ---
    suspend fun addExpense(expense: ExpenseEntity) = db.financeDao().insertExpense(expense)
    suspend fun deleteExpense(expense: ExpenseEntity) = db.financeDao().deleteExpense(expense)

    suspend fun addWholesalerDue(due: WholesalerDueEntity) = db.financeDao().insertWholesalerDue(due)
    suspend fun recordWholesalerPayment(due: WholesalerDueEntity, paidNow: Double) {
        val safePaid = SafeMath.round2(paidNow.coerceAtLeast(0.0))
        if (safePaid <= 0.0) return
        val newPaid = SafeMath.round2((due.paidAmount + safePaid).coerceAtMost(due.totalAmount))
        db.financeDao().updateWholesalerDue(due.copy(paidAmount = newPaid))
    }

    suspend fun deleteWholesalerDue(due: WholesalerDueEntity) = db.financeDao().deleteWholesalerDue(due)

    // --- Preferences & Auto-save Drafts ---
    suspend fun setSelectedStoreId(storeId: Long) = prefs.setSelectedStoreId(storeId)
    suspend fun updatePin(newPin: String) = prefs.updatePin(newPin)
    suspend fun setPinLockEnabled(enabled: Boolean) = prefs.setPinLockEnabled(enabled)
    suspend fun updateCloudSyncConfig(email: String, scriptUrl: String, autoSync: Boolean) =
        prefs.updateCloudSyncConfig(email, scriptUrl, autoSync)
    suspend fun updateSyncResult(timeMillis: Long, status: String) =
        prefs.updateSyncResult(timeMillis, status)
    suspend fun setOwnerPhotoPath(path: String) = prefs.setOwnerPhotoPath(path)
    suspend fun setDeveloperPhotoPath(path: String) = prefs.setDeveloperPhotoPath(path)
    suspend fun updateDeveloperContact(email: String, phone: String) =
        prefs.updateDeveloperContact(email, phone)

    suspend fun savePosDraft(draft: PosDraftState) {
        val obj = JSONObject().apply {
            put("customerName", draft.customerName)
            put("customerPhone", draft.customerPhone)
            put("discountPercentText", draft.discountPercentText)
            put("gstIncluded", draft.gstIncluded)
            put("customGstPercentText", draft.customGstPercentText)
            put("paymentMode", draft.paymentMode.name)
            put("selectedUdhaarCustomerId", draft.selectedUdhaarCustomerId ?: -1L)
            val arr = JSONArray()
            draft.cartItems.forEach { item ->
                arr.put(JSONObject().apply {
                    put("medicineId", item.medicineId)
                    put("storeId", item.storeId)
                    put("name", item.name)
                    put("salt", item.salt)
                    put("batchNo", item.batchNo)
                    put("unitMrp", item.unitMrp)
                    put("unitPurchaseRate", item.unitPurchaseRate)
                    put("gstPercent", item.gstPercent)
                    put("quantity", item.quantity)
                    put("maxAvailable", item.maxAvailable)
                })
            }
            put("cartItems", arr)
        }
        prefs.savePosDraft(obj.toString())
    }

    fun parsePosDraft(rawJson: String): PosDraftState {
        if (rawJson.isBlank()) return PosDraftState()
        return try {
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("cartItems") ?: JSONArray()
            val items = mutableListOf<PosCartItem>()
            for (i in 0 until arr.length()) {
                val it = arr.getJSONObject(i)
                items.add(
                    PosCartItem(
                        medicineId = it.optLong("medicineId"),
                        storeId = it.optLong("storeId"),
                        name = it.optString("name"),
                        salt = it.optString("salt"),
                        batchNo = it.optString("batchNo"),
                        unitMrp = SafeMath.safeDouble(it.optDouble("unitMrp", 0.0)),
                        unitPurchaseRate = SafeMath.safeDouble(it.optDouble("unitPurchaseRate", 0.0)),
                        gstPercent = SafeMath.safeDouble(it.optDouble("gstPercent", 12.0)),
                        quantity = it.optInt("quantity", 1).coerceAtLeast(1),
                        maxAvailable = it.optInt("maxAvailable", 100).coerceAtLeast(1)
                    )
                )
            }
            val uid = obj.optLong("selectedUdhaarCustomerId", -1L)
            val modeName = obj.optString("paymentMode", PaymentMode.CASH.name)
            val mode = PaymentMode.entries.firstOrNull { it.name == modeName } ?: PaymentMode.CASH
            PosDraftState(
                customerName = obj.optString("customerName", ""),
                customerPhone = obj.optString("customerPhone", ""),
                discountPercentText = obj.optString("discountPercentText", "0"),
                gstIncluded = obj.optBoolean("gstIncluded", true),
                customGstPercentText = obj.optString("customGstPercentText", "12"),
                paymentMode = mode,
                selectedUdhaarCustomerId = if (uid > 0L) uid else null,
                cartItems = items
            )
        } catch (_: Exception) {
            PosDraftState()
        }
    }

    // --- Full JSON Snapshot Export & Restore (for Google Apps Script Sync + Local Backup) ---
    suspend fun buildFullBackupJson(): JSONObject {
        val storesList = db.storeDao().getAllStoresOnce()
        val medsList = db.medicineDao().getAllMedicinesOnce()
        val transfersList = db.stockTransferDao().getAllTransfersOnce()
        val billsList = db.billDao().getAllBillsOnce()
        val customersList = db.udhaarDao().getAllCustomersOnce()
        val txList = db.udhaarDao().getAllTransactionsOnce()
        val expensesList = db.financeDao().getAllExpensesOnce()
        val duesList = db.financeDao().getAllWholesalerDuesOnce()

        return JSONObject().apply {
            put("app", "Sabir Medicate")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("stores", JSONArray().apply {
                storesList.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("address", s.address)
                        put("managerName", s.managerName)
                        put("phone", s.phone)
                        put("drugLicenseNo", s.drugLicenseNo)
                        put("gstin", s.gstin)
                        put("isMainBranch", s.isMainBranch)
                        put("createdAt", s.createdAt)
                    })
                }
            })
            put("medicines", JSONArray().apply {
                medsList.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("storeId", m.storeId)
                        put("name", m.name)
                        put("saltComposition", m.saltComposition)
                        put("manufacturer", m.manufacturer)
                        put("batchNo", m.batchNo)
                        put("expiryDateMillis", m.expiryDateMillis)
                        put("quantityStrips", m.quantityStrips)
                        put("lowStockThreshold", m.lowStockThreshold)
                        put("purchaseRate", m.purchaseRate)
                        put("mrp", m.mrp)
                        put("gstPercent", m.gstPercent)
                        put("rackLocation", m.rackLocation)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("stockTransfers", JSONArray().apply {
                transfersList.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("fromStoreId", t.fromStoreId)
                        put("fromStoreName", t.fromStoreName)
                        put("toStoreId", t.toStoreId)
                        put("toStoreName", t.toStoreName)
                        put("medicineName", t.medicineName)
                        put("batchNo", t.batchNo)
                        put("quantityStrips", t.quantityStrips)
                        put("notes", t.notes)
                        put("transferredAt", t.transferredAt)
                    })
                }
            })
            put("bills", JSONArray().apply {
                billsList.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("billNumber", b.billNumber)
                        put("storeId", b.storeId)
                        put("storeName", b.storeName)
                        put("customerName", b.customerName)
                        put("customerPhone", b.customerPhone)
                        put("udhaarCustomerId", b.udhaarCustomerId ?: -1L)
                        put("itemsJson", b.itemsJson)
                        put("subtotal", b.subtotal)
                        put("discountPercent", b.discountPercent)
                        put("discountAmount", b.discountAmount)
                        put("gstAmount", b.gstAmount)
                        put("grandTotal", b.grandTotal)
                        put("totalProfit", b.totalProfit)
                        put("paymentMode", b.paymentMode)
                        put("createdAt", b.createdAt)
                    })
                }
            })
            put("udhaarCustomers", JSONArray().apply {
                customersList.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("storeId", c.storeId)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("pendingBalance", c.pendingBalance)
                        put("lastActivityAt", c.lastActivityAt)
                    })
                }
            })
            put("udhaarTransactions", JSONArray().apply {
                txList.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id)
                        put("customerId", tx.customerId)
                        put("storeId", tx.storeId)
                        put("amount", tx.amount)
                        put("type", tx.type)
                        put("note", tx.note)
                        put("createdAt", tx.createdAt)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expensesList.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("storeId", e.storeId)
                        put("title", e.title)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("notes", e.notes)
                        put("createdAt", e.createdAt)
                    })
                }
            })
            put("wholesalerDues", JSONArray().apply {
                duesList.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("storeId", w.storeId)
                        put("wholesalerName", w.wholesalerName)
                        put("phone", w.phone)
                        put("invoiceNo", w.invoiceNo)
                        put("totalAmount", w.totalAmount)
                        put("paidAmount", w.paidAmount)
                        put("dueDateMillis", w.dueDateMillis)
                        put("notes", w.notes)
                        put("createdAt", w.createdAt)
                    })
                }
            })
        }
    }

    suspend fun restoreFromBackupJson(rawJson: String): Result<String> = runCatching {
        val root = JSONObject(rawJson)
        val storesArr = root.optJSONArray("stores")
            ?: throw IllegalArgumentException("Invalid backup file: missing stores table.")

        db.withTransaction {
            db.storeDao().clearAll()
            db.medicineDao().clearAll()
            db.stockTransferDao().clearAll()
            db.billDao().clearAll()
            db.udhaarDao().clearAllTransactions()
            db.udhaarDao().clearAllCustomers()
            db.financeDao().clearAllExpenses()
            db.financeDao().clearAllWholesalerDues()

            for (i in 0 until storesArr.length()) {
                val o = storesArr.getJSONObject(i)
                db.storeDao().insertStore(
                    StoreEntity(
                        id = o.optLong("id", 0L),
                        name = o.optString("name", "Sabir Medicate"),
                        address = o.optString("address", ""),
                        managerName = o.optString("managerName", ""),
                        phone = o.optString("phone", ""),
                        drugLicenseNo = o.optString("drugLicenseNo", ""),
                        gstin = o.optString("gstin", ""),
                        isMainBranch = o.optBoolean("isMainBranch", i == 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val medsArr = root.optJSONArray("medicines") ?: JSONArray()
            for (i in 0 until medsArr.length()) {
                val o = medsArr.getJSONObject(i)
                db.medicineDao().insertMedicine(
                    MedicineEntity(
                        id = o.optLong("id", 0L),
                        storeId = o.optLong("storeId", 1L),
                        name = o.optString("name", ""),
                        saltComposition = o.optString("saltComposition", ""),
                        manufacturer = o.optString("manufacturer", ""),
                        batchNo = o.optString("batchNo", ""),
                        expiryDateMillis = o.optLong("expiryDateMillis", System.currentTimeMillis()),
                        quantityStrips = o.optInt("quantityStrips", 0).coerceAtLeast(0),
                        lowStockThreshold = o.optInt("lowStockThreshold", 10).coerceAtLeast(0),
                        purchaseRate = SafeMath.safeDouble(o.optDouble("purchaseRate", 0.0)),
                        mrp = SafeMath.safeDouble(o.optDouble("mrp", 0.0)),
                        gstPercent = SafeMath.safeDouble(o.optDouble("gstPercent", 12.0)),
                        rackLocation = o.optString("rackLocation", ""),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val transfersArr = root.optJSONArray("stockTransfers") ?: JSONArray()
            for (i in 0 until transfersArr.length()) {
                val o = transfersArr.getJSONObject(i)
                db.stockTransferDao().insertTransfer(
                    StockTransferEntity(
                        id = o.optLong("id", 0L),
                        fromStoreId = o.optLong("fromStoreId"),
                        fromStoreName = o.optString("fromStoreName"),
                        toStoreId = o.optLong("toStoreId"),
                        toStoreName = o.optString("toStoreName"),
                        medicineName = o.optString("medicineName"),
                        batchNo = o.optString("batchNo"),
                        quantityStrips = o.optInt("quantityStrips", 0),
                        notes = o.optString("notes", ""),
                        transferredAt = o.optLong("transferredAt", System.currentTimeMillis())
                    )
                )
            }

            val billsArr = root.optJSONArray("bills") ?: JSONArray()
            for (i in 0 until billsArr.length()) {
                val o = billsArr.getJSONObject(i)
                val uid = o.optLong("udhaarCustomerId", -1L)
                db.billDao().insertBill(
                    BillEntity(
                        id = o.optLong("id", 0L),
                        billNumber = o.optString("billNumber"),
                        storeId = o.optLong("storeId"),
                        storeName = o.optString("storeName"),
                        customerName = o.optString("customerName"),
                        customerPhone = o.optString("customerPhone"),
                        udhaarCustomerId = if (uid > 0L) uid else null,
                        itemsJson = o.optString("itemsJson", "[]"),
                        subtotal = SafeMath.safeDouble(o.optDouble("subtotal", 0.0)),
                        discountPercent = SafeMath.safeDouble(o.optDouble("discountPercent", 0.0)),
                        discountAmount = SafeMath.safeDouble(o.optDouble("discountAmount", 0.0)),
                        gstAmount = SafeMath.safeDouble(o.optDouble("gstAmount", 0.0)),
                        grandTotal = SafeMath.safeDouble(o.optDouble("grandTotal", 0.0)),
                        totalProfit = SafeMath.safeDouble(o.optDouble("totalProfit", 0.0)),
                        paymentMode = o.optString("paymentMode", PaymentMode.CASH.name),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val custArr = root.optJSONArray("udhaarCustomers") ?: JSONArray()
            for (i in 0 until custArr.length()) {
                val o = custArr.getJSONObject(i)
                db.udhaarDao().insertCustomer(
                    UdhaarCustomerEntity(
                        id = o.optLong("id", 0L),
                        storeId = o.optLong("storeId"),
                        name = o.optString("name"),
                        phone = o.optString("phone"),
                        address = o.optString("address", ""),
                        pendingBalance = SafeMath.safeDouble(o.optDouble("pendingBalance", 0.0)),
                        lastActivityAt = o.optLong("lastActivityAt", System.currentTimeMillis())
                    )
                )
            }

            val txArr = root.optJSONArray("udhaarTransactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                db.udhaarDao().insertTransaction(
                    UdhaarTransactionEntity(
                        id = o.optLong("id", 0L),
                        customerId = o.optLong("customerId"),
                        storeId = o.optLong("storeId"),
                        amount = SafeMath.safeDouble(o.optDouble("amount", 0.0)),
                        type = o.optString("type", "CREDIT_ADDED"),
                        note = o.optString("note", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val expArr = root.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until expArr.length()) {
                val o = expArr.getJSONObject(i)
                db.financeDao().insertExpense(
                    ExpenseEntity(
                        id = o.optLong("id", 0L),
                        storeId = o.optLong("storeId"),
                        title = o.optString("title"),
                        category = o.optString("category"),
                        amount = SafeMath.safeDouble(o.optDouble("amount", 0.0)),
                        notes = o.optString("notes", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val duesArr = root.optJSONArray("wholesalerDues") ?: JSONArray()
            for (i in 0 until duesArr.length()) {
                val o = duesArr.getJSONObject(i)
                db.financeDao().insertWholesalerDue(
                    WholesalerDueEntity(
                        id = o.optLong("id", 0L),
                        storeId = o.optLong("storeId"),
                        wholesalerName = o.optString("wholesalerName"),
                        phone = o.optString("phone"),
                        invoiceNo = o.optString("invoiceNo"),
                        totalAmount = SafeMath.safeDouble(o.optDouble("totalAmount", 0.0)),
                        paidAmount = SafeMath.safeDouble(o.optDouble("paidAmount", 0.0)),
                        dueDateMillis = o.optLong("dueDateMillis", System.currentTimeMillis()),
                        notes = o.optString("notes", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
        ensureMainBranchExists()
        "Restored ${storesArr.length()} store(s), ${root.optJSONArray("medicines")?.length() ?: 0} medicine(s), and ${root.optJSONArray("bills")?.length() ?: 0} bill(s)."
    }

    // --- Safe Recovery Mode ---
    suspend fun clearDraftsAndResetPreferencesOnly() {
        prefs.resetSafeRecovery()
    }

    suspend fun factoryResetAllLocalData() {
        db.withTransaction {
            db.storeDao().clearAll()
            db.medicineDao().clearAll()
            db.stockTransferDao().clearAll()
            db.billDao().clearAll()
            db.udhaarDao().clearAllTransactions()
            db.udhaarDao().clearAllCustomers()
            db.financeDao().clearAllExpenses()
            db.financeDao().clearAllWholesalerDues()
        }
        prefs.resetSafeRecovery()
        ensureMainBranchExists()
    }
}
