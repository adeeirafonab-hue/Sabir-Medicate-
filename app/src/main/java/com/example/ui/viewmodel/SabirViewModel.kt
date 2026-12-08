package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiPharmacyService
import com.example.data.ai.PrescriptionDecodeResult
import com.example.data.ai.SaltSubstituteResult
import com.example.data.db.BillEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ExpirySeverity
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
import com.example.data.export.ExportImportManager
import com.example.data.prefs.OwnerPreferences
import com.example.data.prefs.OwnerSettings
import com.example.data.repository.PharmacyRepository
import com.example.data.sync.AppsScriptSyncService
import com.example.util.Formatters
import com.example.util.SafeMath
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import kotlin.random.Random

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class SabirViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SabirMedicateDatabase.getInstance(application)
    private val prefs = OwnerPreferences(application)
    private val repo = PharmacyRepository(db, prefs)
    private val syncService = AppsScriptSyncService()
    private val geminiService = GeminiPharmacyService()

    private val crashGuard = CoroutineExceptionHandler { _, throwable ->
        Log.e("SabirViewModel", "Recovered from unexpected error", throwable)
        emitToast("Safe Guard prevented an error: ${throwable.localizedMessage ?: "Please retry"}")
    }

    val stores: StateFlow<List<StoreEntity>> = repo.stores
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val medicines: StateFlow<List<MedicineEntity>> = repo.medicines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transfers: StateFlow<List<StockTransferEntity>> = repo.transfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bills: StateFlow<List<BillEntity>> = repo.bills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val udhaarCustomers: StateFlow<List<UdhaarCustomerEntity>> = repo.udhaarCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val udhaarTransactions: StateFlow<List<UdhaarTransactionEntity>> = repo.udhaarTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenses: StateFlow<List<ExpenseEntity>> = repo.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wholesalerDues: StateFlow<List<WholesalerDueEntity>> = repo.wholesalerDues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings: StateFlow<OwnerSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OwnerSettings())

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _posDraft = MutableStateFlow(PosDraftState())
    val posDraft: StateFlow<PosDraftState> = _posDraft.asStateFlow()

    private val _lastCompletedBill = MutableStateFlow<BillEntity?>(null)
    val lastCompletedBill: StateFlow<BillEntity?> = _lastCompletedBill.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _pendingOtpCode = MutableStateFlow<String?>(null)
    val pendingOtpSent: StateFlow<Boolean> = MutableStateFlow(false)
    private val _otpSentState = MutableStateFlow(false)
    val otpSentState: StateFlow<Boolean> = _otpSentState.asStateFlow()

    private val _prescriptionState = MutableStateFlow<AiTaskState<PrescriptionDecodeResult>>(AiTaskState.Idle)
    val prescriptionState: StateFlow<AiTaskState<PrescriptionDecodeResult>> = _prescriptionState.asStateFlow()

    private val _substituteState = MutableStateFlow<AiTaskState<SaltSubstituteResult>>(AiTaskState.Idle)
    val substituteState: StateFlow<AiTaskState<SaltSubstituteResult>> = _substituteState.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    init {
        viewModelScope.launch(crashGuard) {
            repo.ensureMainBranchExists()
            val initialSettings = repo.settings.first()
            if (!initialSettings.isPinLockEnabled) {
                _isAppUnlocked.value = true
            }
            if (initialSettings.posDraftJson.isNotBlank()) {
                _posDraft.value = repo.parsePosDraft(initialSettings.posDraftJson)
            }
        }
    }

    private fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    // --- Owner PIN & Gmail OTP Authentication ---
    fun verifyPin(enteredPin: String): Boolean {
        val currentHash = settings.value.ownerPinHash
        val valid = Formatters.sha256(enteredPin) == currentHash
        if (valid) {
            _isAppUnlocked.value = true
        }
        return valid
    }

    fun verifyAdminPin(enteredPin: String): Boolean {
        val valid = Formatters.sha256(enteredPin) == settings.value.ownerPinHash
        if (valid) {
            _isAdminUnlocked.value = true
        }
        return valid
    }

    fun lockApp() {
        _isAppUnlocked.value = false
        _isAdminUnlocked.value = false
    }

    fun lockAdminPanel() {
        _isAdminUnlocked.value = false
    }

    fun requestGmailOtpForRecovery() {
        viewModelScope.launch(crashGuard) {
            val s = settings.value
            val otp = Random.nextInt(100000, 999999).toString()
            _isSyncing.value = true
            val result = syncService.sendGmailOtp(s.appsScriptUrl, s.ownerEmail, otp)
            _isSyncing.value = false
            result.onSuccess { msg ->
                _pendingOtpCode.value = otp
                _otpSentState.value = true
                emitToast(msg)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to send OTP via Google Apps Script.")
            }
        }
    }

    fun verifyGmailOtpAndResetPin(enteredOtp: String, newPin: String): Boolean {
        val expected = _pendingOtpCode.value ?: return false
        if (enteredOtp.trim() != expected) {
            emitToast("Incorrect OTP. Please check your Gmail inbox.")
            return false
        }
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            emitToast("New PIN must be 4 digits.")
            return false
        }
        viewModelScope.launch(crashGuard) {
            repo.updatePin(newPin)
            _pendingOtpCode.value = null
            _otpSentState.value = false
            _isAppUnlocked.value = true
            emitToast("Owner PIN verified & updated via Gmail OTP!")
        }
        return true
    }

    fun changeOwnerPin(currentPin: String, newPin: String): Boolean {
        if (Formatters.sha256(currentPin) != settings.value.ownerPinHash) {
            emitToast("Current PIN is incorrect.")
            return false
        }
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            emitToast("New PIN must be exactly 4 digits.")
            return false
        }
        viewModelScope.launch(crashGuard) {
            repo.updatePin(newPin)
            emitToast("Owner PIN updated securely.")
        }
        return true
    }

    fun setPinLockEnabled(enabled: Boolean) {
        viewModelScope.launch(crashGuard) {
            repo.setPinLockEnabled(enabled)
            if (!enabled) _isAppUnlocked.value = true
            emitToast(if (enabled) "Owner PIN Lock enabled." else "Owner PIN Lock disabled.")
        }
    }

    // --- Store Switching & Multi-Store Management ---
    fun selectStore(storeId: Long) {
        viewModelScope.launch(crashGuard) {
            repo.setSelectedStoreId(storeId)
        }
    }

    fun activeStoreOrMain(): StoreEntity? {
        val all = stores.value
        val selected = settings.value.selectedStoreId
        return all.firstOrNull { it.id == selected } ?: all.firstOrNull()
    }

    fun saveStore(
        id: Long = 0L,
        name: String,
        address: String,
        managerName: String,
        phone: String,
        drugLicenseNo: String,
        gstin: String,
        isMainBranch: Boolean = false
    ) {
        if (name.isBlank()) {
            emitToast("Branch name is required.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.saveStore(
                StoreEntity(
                    id = id,
                    name = name.trim(),
                    address = address.trim(),
                    managerName = managerName.trim(),
                    phone = phone.trim(),
                    drugLicenseNo = drugLicenseNo.trim().uppercase(),
                    gstin = gstin.trim().uppercase(),
                    isMainBranch = isMainBranch
                )
            )
            emitToast(if (id == 0L) "Branch added!" else "Branch details updated.")
        }
    }

    fun deleteStore(store: StoreEntity) {
        viewModelScope.launch(crashGuard) {
            if (store.isMainBranch) {
                emitToast("Main Branch (Challyan) cannot be deleted.")
                return@launch
            }
            repo.deleteStore(store)
            if (settings.value.selectedStoreId == store.id) {
                repo.setSelectedStoreId(-1L)
            }
            emitToast("Branch removed.")
        }
    }

    // --- Stock & Expiry Management ---
    fun saveMedicine(
        id: Long = 0L,
        storeId: Long,
        name: String,
        saltComposition: String,
        manufacturer: String,
        batchNo: String,
        expiryDateMillis: Long,
        quantityStrips: Int,
        lowStockThreshold: Int,
        purchaseRate: Double,
        mrp: Double,
        gstPercent: Double,
        rackLocation: String
    ) {
        if (name.isBlank()) {
            emitToast("Medicine name is required.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.saveMedicine(
                MedicineEntity(
                    id = id,
                    storeId = storeId,
                    name = name.trim(),
                    saltComposition = saltComposition.trim(),
                    manufacturer = manufacturer.trim(),
                    batchNo = batchNo.trim().uppercase(),
                    expiryDateMillis = expiryDateMillis,
                    quantityStrips = quantityStrips.coerceAtLeast(0),
                    lowStockThreshold = lowStockThreshold.coerceAtLeast(1),
                    purchaseRate = SafeMath.round2(purchaseRate.coerceAtLeast(0.0)),
                    mrp = SafeMath.round2(mrp.coerceAtLeast(0.0)),
                    gstPercent = SafeMath.round2(gstPercent.coerceIn(0.0, 28.0)),
                    rackLocation = rackLocation.trim()
                )
            )
            emitToast(if (id == 0L) "Medicine added to stock." else "Medicine updated.")
        }
    }

    fun adjustMedicineStock(medicineId: Long, delta: Int) {
        viewModelScope.launch(crashGuard) {
            repo.adjustStock(medicineId, delta)
        }
    }

    fun deleteMedicine(medicine: MedicineEntity) {
        viewModelScope.launch(crashGuard) {
            repo.deleteMedicine(medicine)
            emitToast("Medicine removed from stock.")
        }
    }

    fun transferStock(sourceMedicineId: Long, targetStoreId: Long, qty: Int, notes: String) {
        viewModelScope.launch(crashGuard) {
            repo.transferStock(sourceMedicineId, targetStoreId, qty, notes)
                .onSuccess {
                    emitToast("Transferred $qty strip(s) to ${it.toStoreName}.")
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "Transfer failed.")
                }
        }
    }

    // --- Fast Counter POS (Auto-Save Draft on Every Keystroke) ---
    private fun updatePosDraft(transform: (PosDraftState) -> PosDraftState) {
        val updated = transform(_posDraft.value)
        _posDraft.value = updated
        viewModelScope.launch(crashGuard) {
            repo.savePosDraft(updated)
        }
    }

    fun updatePosCustomerName(name: String) = updatePosDraft { it.copy(customerName = name) }
    fun updatePosCustomerPhone(phone: String) = updatePosDraft { it.copy(customerPhone = phone) }
    fun updatePosDiscount(text: String) = updatePosDraft { it.copy(discountPercentText = text) }
    fun updatePosGstIncluded(included: Boolean) = updatePosDraft { it.copy(gstIncluded = included) }
    fun updatePosGstPercent(text: String) = updatePosDraft { it.copy(customGstPercentText = text) }
    fun updatePosPaymentMode(mode: PaymentMode) = updatePosDraft { it.copy(paymentMode = mode) }
    fun selectPosUdhaarCustomer(customer: UdhaarCustomerEntity?) = updatePosDraft {
        it.copy(
            selectedUdhaarCustomerId = customer?.id,
            customerName = customer?.name ?: it.customerName,
            customerPhone = customer?.phone ?: it.customerPhone
        )
    }

    fun addMedicineToCart(medicine: MedicineEntity) {
        if (medicine.quantityStrips <= 0) {
            emitToast("${medicine.name} is out of stock!")
            return
        }
        updatePosDraft { draft ->
            val existing = draft.cartItems.firstOrNull { it.medicineId == medicine.id }
            val newItems = if (existing != null) {
                draft.cartItems.map { item ->
                    if (item.medicineId == medicine.id) {
                        val nextQty = (item.quantity + 1).coerceAtMost(medicine.quantityStrips)
                        item.copy(quantity = nextQty, maxAvailable = medicine.quantityStrips)
                    } else item
                }
            } else {
                draft.cartItems + PosCartItem(
                    medicineId = medicine.id,
                    storeId = medicine.storeId,
                    name = medicine.name,
                    salt = medicine.saltComposition,
                    batchNo = medicine.batchNo,
                    unitMrp = medicine.mrp,
                    unitPurchaseRate = medicine.purchaseRate,
                    gstPercent = medicine.gstPercent,
                    quantity = 1,
                    maxAvailable = medicine.quantityStrips
                )
            }
            draft.copy(cartItems = newItems)
        }
    }

    fun updateCartItemQty(medicineId: Long, delta: Int) {
        updatePosDraft { draft ->
            val updated = draft.cartItems.mapNotNull { item ->
                if (item.medicineId == medicineId) {
                    val q = item.quantity + delta
                    if (q <= 0) null else item.copy(quantity = q.coerceAtMost(item.maxAvailable))
                } else item
            }
            draft.copy(cartItems = updated)
        }
    }

    fun clearPosCart() {
        updatePosDraft { PosDraftState() }
    }

    fun checkoutCurrentBill() {
        viewModelScope.launch(crashGuard) {
            val draft = _posDraft.value
            val store = activeStoreOrMain()
            if (store == null) {
                emitToast("Please create a store first.")
                return@launch
            }
            if (draft.cartItems.isEmpty()) {
                emitToast("Add medicines to the bill first.")
                return@launch
            }
            val discPct = SafeMath.parseDouble(draft.discountPercentText, 0.0, 0.0, 100.0)
            val gstPct = SafeMath.parseDouble(draft.customGstPercentText, 12.0, 0.0, 28.0)

            repo.completeBill(
                store = store,
                cartItems = draft.cartItems,
                customerName = draft.customerName,
                customerPhone = draft.customerPhone,
                discountPercent = discPct,
                gstIncluded = draft.gstIncluded,
                gstPercent = gstPct,
                paymentMode = draft.paymentMode,
                udhaarCustomerId = draft.selectedUdhaarCustomerId
            ).onSuccess { savedBill ->
                _posDraft.value = PosDraftState()
                _lastCompletedBill.value = savedBill
                emitToast("Bill ${savedBill.billNumber} saved (${Formatters.rupee(savedBill.grandTotal)})!")
                if (settings.value.autoSyncAfterBill && settings.value.appsScriptUrl.isNotBlank()) {
                    syncToGoogleSheets(sendEmail = false, silent = true)
                }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Checkout failed.")
            }
        }
    }

    fun dismissCompletedBillBanner() {
        _lastCompletedBill.value = null
    }

    fun buildWhatsAppReceiptText(bill: BillEntity): String {
        val store = stores.value.firstOrNull { it.id == bill.storeId }
        val items = mutableListOf<Triple<String, Int, Double>>()
        runCatching {
            val arr = JSONArray(bill.itemsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    Triple(
                        obj.optString("name", "Medicine"),
                        obj.optInt("qty", 1),
                        obj.optDouble("lineTotal", 0.0)
                    )
                )
            }
        }
        return Formatters.buildWhatsAppReceipt(
            storeName = store?.name ?: bill.storeName,
            storeAddress = store?.address ?: "Challyan",
            drugLicense = store?.drugLicenseNo.orEmpty(),
            gstin = store?.gstin.orEmpty(),
            billNumber = bill.billNumber,
            customerName = bill.customerName,
            paymentMode = PaymentMode.entries.firstOrNull { it.name == bill.paymentMode }?.label ?: bill.paymentMode,
            itemsSummary = items,
            subtotal = bill.subtotal,
            discountAmount = bill.discountAmount,
            gstAmount = bill.gstAmount,
            grandTotal = bill.grandTotal,
            createdAt = bill.createdAt
        )
    }

    // --- Udhaar Khata ---
    fun addUdhaarCustomer(storeId: Long, name: String, phone: String, address: String, openingBalance: Double) {
        if (name.isBlank()) {
            emitToast("Customer name is required.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.addUdhaarCustomer(storeId, name, phone, address, openingBalance)
            emitToast("Customer added to Udhaar Khata.")
        }
    }

    fun recordUdhaarTransaction(customerId: Long, amount: Double, isPaymentReceived: Boolean, note: String) {
        if (amount <= 0.0) {
            emitToast("Enter an amount greater than ₹0.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.recordUdhaarTransaction(customerId, amount, isPaymentReceived, note)
            emitToast(if (isPaymentReceived) "Payment recorded!" else "Credit added to ledger.")
        }
    }

    fun deleteUdhaarCustomer(customer: UdhaarCustomerEntity) {
        viewModelScope.launch(crashGuard) {
            repo.deleteUdhaarCustomer(customer)
            emitToast("Customer removed from Udhaar ledger.")
        }
    }

    // --- Expenses & Wholesaler Dues ---
    fun addExpense(storeId: Long, title: String, category: String, amount: Double, notes: String) {
        if (title.isBlank() || amount <= 0.0) {
            emitToast("Enter valid expense title and amount.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.addExpense(
                ExpenseEntity(
                    storeId = storeId,
                    title = title.trim(),
                    category = category,
                    amount = SafeMath.round2(amount),
                    notes = notes.trim()
                )
            )
            emitToast("Expense logged.")
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch(crashGuard) {
            repo.deleteExpense(expense)
        }
    }

    fun addWholesalerDue(
        storeId: Long,
        wholesalerName: String,
        phone: String,
        invoiceNo: String,
        totalAmount: Double,
        paidAmount: Double,
        dueDateMillis: Long,
        notes: String
    ) {
        if (wholesalerName.isBlank() || totalAmount <= 0.0) {
            emitToast("Enter distributor name and invoice total.")
            return
        }
        viewModelScope.launch(crashGuard) {
            repo.addWholesalerDue(
                WholesalerDueEntity(
                    storeId = storeId,
                    wholesalerName = wholesalerName.trim(),
                    phone = phone.trim(),
                    invoiceNo = invoiceNo.trim().uppercase(),
                    totalAmount = SafeMath.round2(totalAmount),
                    paidAmount = SafeMath.round2(paidAmount.coerceIn(0.0, totalAmount)),
                    dueDateMillis = dueDateMillis,
                    notes = notes.trim()
                )
            )
            emitToast("Wholesaler bill recorded.")
        }
    }

    fun recordWholesalerPayment(due: WholesalerDueEntity, paidNow: Double) {
        viewModelScope.launch(crashGuard) {
            repo.recordWholesalerPayment(due, paidNow)
            emitToast("Wholesaler payment updated.")
        }
    }

    fun deleteWholesalerDue(due: WholesalerDueEntity) {
        viewModelScope.launch(crashGuard) {
            repo.deleteWholesalerDue(due)
        }
    }

    // --- Profile Photos (Separate Owner & Developer) ---
    fun updateOwnerPhoto(uri: Uri) {
        viewModelScope.launch(crashGuard) {
            val savedPath = ExportImportManager.copyPickedPhotoToInternal(
                getApplication(),
                uri,
                "owner_profile_${System.currentTimeMillis()}.jpg"
            )
            if (savedPath != null) {
                repo.setOwnerPhotoPath(savedPath)
                emitToast("Owner profile photo updated!")
            } else {
                emitToast("Could not save selected photo.")
            }
        }
    }

    fun updateDeveloperPhoto(uri: Uri) {
        viewModelScope.launch(crashGuard) {
            val savedPath = ExportImportManager.copyPickedPhotoToInternal(
                getApplication(),
                uri,
                "developer_profile_${System.currentTimeMillis()}.jpg"
            )
            if (savedPath != null) {
                repo.setDeveloperPhotoPath(savedPath)
                emitToast("Developer profile photo updated!")
            } else {
                emitToast("Could not save selected photo.")
            }
        }
    }

    // --- Google Apps Script Cloud Sync (Free Gmail + Google Sheets) ---
    fun saveCloudSyncConfig(email: String, scriptUrl: String, autoSync: Boolean) {
        viewModelScope.launch(crashGuard) {
            repo.updateCloudSyncConfig(email, scriptUrl, autoSync)
            emitToast("Gmail Cloud Sync configuration saved.")
        }
    }

    fun syncToGoogleSheets(sendEmail: Boolean = true, silent: Boolean = false) {
        viewModelScope.launch(crashGuard) {
            val s = settings.value
            if (s.appsScriptUrl.isBlank()) {
                if (!silent) emitToast("Paste your Google Apps Script Web App URL first.")
                return@launch
            }
            _isSyncing.value = true
            val snapshot = repo.buildFullBackupJson()
            val selectedStore = stores.value.firstOrNull { it.id == s.selectedStoreId }
            val storeLabel = selectedStore?.name ?: "All Stores (${stores.value.size})"
            val summary = "${stores.value.size} stores, ${medicines.value.size} medicines, ${bills.value.size} bills, ${udhaarCustomers.value.size} udhaar accounts"

            val res = syncService.syncFullBackup(
                scriptUrl = s.appsScriptUrl,
                ownerEmail = s.ownerEmail,
                storeName = storeLabel,
                summary = summary,
                dataJson = snapshot,
                sendEmail = sendEmail
            )
            _isSyncing.value = false
            res.onSuccess { msg ->
                repo.updateSyncResult(System.currentTimeMillis(), msg)
                if (!silent) emitToast(msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud sync failed."
                repo.updateSyncResult(s.lastSyncTimeMillis, "Error: $msg")
                if (!silent) emitToast(msg)
            }
        }
    }

    fun restoreFromGoogleSheets() {
        viewModelScope.launch(crashGuard) {
            val s = settings.value
            _isSyncing.value = true
            val fetchResult = syncService.fetchLatestCloudBackup(s.appsScriptUrl)
            fetchResult.onSuccess { rawJson ->
                repo.restoreFromBackupJson(rawJson)
                    .onSuccess { msg ->
                        repo.updateSyncResult(System.currentTimeMillis(), "Restored from Sheet")
                        emitToast(msg)
                    }
                    .onFailure { err ->
                        emitToast("Restore parse error: ${err.localizedMessage}")
                    }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Cloud restore failed.")
            }
            _isSyncing.value = false
        }
    }

    // --- One-Click Local JSON / Excel(CSV) / PDF Export & Restore ---
    fun exportJsonBackupAndShare() {
        viewModelScope.launch(crashGuard) {
            val json = repo.buildFullBackupJson().toString(2)
            ExportImportManager.exportJsonBackup(getApplication(), json)
                .onSuccess { uri ->
                    ExportImportManager.shareFile(getApplication(), uri, "application/json", "Export Sabir Medicate JSON Backup")
                }
                .onFailure { emitToast("JSON Export failed: ${it.localizedMessage}") }
        }
    }

    fun exportExcelCsvAndShare() {
        viewModelScope.launch(crashGuard) {
            ExportImportManager.exportExcelCsv(
                context = getApplication(),
                stores = stores.value,
                medicines = medicines.value,
                bills = bills.value,
                customers = udhaarCustomers.value,
                expenses = expenses.value,
                wholesalerDues = wholesalerDues.value
            ).onSuccess { uri ->
                ExportImportManager.shareFile(getApplication(), uri, "text/csv", "Export Sabir Medicate Excel (CSV) Report")
            }.onFailure { emitToast("Excel CSV Export failed: ${it.localizedMessage}") }
        }
    }

    fun exportPdfReportAndShare() {
        viewModelScope.launch(crashGuard) {
            val selId = settings.value.selectedStoreId
            val storeTitle = stores.value.firstOrNull { it.id == selId }?.name ?: "All Stores Combined"
            val startToday = Formatters.startOfTodayMillis()

            val scopedBills = bills.value.filter { (selId == -1L || it.storeId == selId) && it.createdAt >= startToday }
            val scopedExpenses = expenses.value.filter { (selId == -1L || it.storeId == selId) && it.createdAt >= startToday }
            val scopedMeds = medicines.value.filter { selId == -1L || it.storeId == selId }
            val scopedCustomers = udhaarCustomers.value.filter { (selId == -1L || it.storeId == selId) && it.pendingBalance > 0.0 }
            val scopedDues = wholesalerDues.value.filter { selId == -1L || it.storeId == selId }

            val todaySales = scopedBills.sumOf { it.grandTotal }
            val cashSales = scopedBills.filter { it.paymentMode == PaymentMode.CASH.name }.sumOf { it.grandTotal }
            val upiSales = scopedBills.filter { it.paymentMode == PaymentMode.UPI.name }.sumOf { it.grandTotal }
            val udhaarSales = scopedBills.filter { it.paymentMode == PaymentMode.UDHAAR.name }.sumOf { it.grandTotal }
            val todayExp = scopedExpenses.sumOf { it.amount }
            val netProfit = scopedBills.sumOf { it.totalProfit } - todayExp
            val alertMeds = scopedMeds.filter { it.expirySeverity() != ExpirySeverity.SAFE || it.isLowStock }

            ExportImportManager.exportPdfReport(
                context = getApplication(),
                storeTitle = storeTitle,
                todaySales = todaySales,
                cashSales = cashSales,
                upiSales = upiSales,
                udhaarSales = udhaarSales,
                todayExpenses = todayExp,
                netProfit = netProfit,
                totalPendingUdhaar = scopedCustomers.sumOf { it.pendingBalance },
                totalWholesalerPending = scopedDues.sumOf { it.pendingAmount },
                alertMedicines = alertMeds,
                topCustomers = scopedCustomers
            ).onSuccess { uri ->
                ExportImportManager.shareFile(getApplication(), uri, "application/pdf", "Export Sabir Medicate PDF Report")
            }.onFailure { emitToast("PDF Export failed: ${it.localizedMessage}") }
        }
    }

    fun restoreJsonFromUri(uri: Uri) {
        viewModelScope.launch(crashGuard) {
            ExportImportManager.readTextFromUri(getApplication(), uri)
                .onSuccess { raw ->
                    repo.restoreFromBackupJson(raw)
                        .onSuccess { emitToast(it) }
                        .onFailure { emitToast("Invalid backup JSON: ${it.localizedMessage}") }
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to read backup file.") }
        }
    }

    // --- Safe Recovery Mode ---
    fun runSafeCacheRepair() {
        viewModelScope.launch(crashGuard) {
            repo.clearDraftsAndResetPreferencesOnly()
            _posDraft.value = PosDraftState()
            emitToast("Safe Recovery complete: drafts cleared & store scope reset.")
        }
    }

    fun runFactoryResetStorage() {
        viewModelScope.launch(crashGuard) {
            repo.factoryResetAllLocalData()
            _posDraft.value = PosDraftState()
            emitToast("Local storage cleanly reset with Main Branch (Challyan).")
        }
    }

    // --- Gemini AI Pharmacy Assistant ---
    fun decodePrescriptionBitmap(bitmap: Bitmap) {
        viewModelScope.launch(crashGuard) {
            _prescriptionState.value = AiTaskState.Loading
            geminiService.decodePrescription(bitmap, medicines.value)
                .onSuccess { res -> _prescriptionState.value = AiTaskState.Success(res) }
                .onFailure { err -> _prescriptionState.value = AiTaskState.Error(err.localizedMessage ?: "Could not decode prescription.") }
        }
    }

    fun clearPrescriptionResult() {
        _prescriptionState.value = AiTaskState.Idle
    }

    fun searchSaltSubstitutes(query: String) {
        viewModelScope.launch(crashGuard) {
            _substituteState.value = AiTaskState.Loading
            geminiService.lookupSaltSubstitutes(query, medicines.value)
                .onSuccess { res -> _substituteState.value = AiTaskState.Success(res) }
                .onFailure { err -> _substituteState.value = AiTaskState.Error(err.localizedMessage ?: "Salt lookup failed.") }
        }
    }
}
