package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.util.Formatters

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI / Online"),
    UDHAAR("Udhaar / Credit")
}

enum class ExpirySeverity {
    EXPIRED,
    CRITICAL_30_DAYS,
    WARNING_60_DAYS,
    SAFE
}

@Entity(tableName = "stores")
data class StoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val address: String,
    val managerName: String,
    val phone: String,
    val drugLicenseNo: String,
    val gstin: String,
    val isMainBranch: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "medicines")
data class MedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storeId: Long,
    val name: String,
    val saltComposition: String,
    val manufacturer: String,
    val batchNo: String,
    val expiryDateMillis: Long,
    val quantityStrips: Int,
    val lowStockThreshold: Int = 10,
    val purchaseRate: Double,
    val mrp: Double,
    val gstPercent: Double = 12.0,
    val rackLocation: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun expirySeverity(nowMillis: Long = System.currentTimeMillis()): ExpirySeverity {
        val days = Formatters.daysUntil(expiryDateMillis, nowMillis)
        return when {
            days < 0 -> ExpirySeverity.EXPIRED
            days <= 30 -> ExpirySeverity.CRITICAL_30_DAYS
            days <= 60 -> ExpirySeverity.WARNING_60_DAYS
            else -> ExpirySeverity.SAFE
        }
    }

    val isLowStock: Boolean
        get() = quantityStrips <= lowStockThreshold
}

@Entity(tableName = "stock_transfers")
data class StockTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fromStoreId: Long,
    val fromStoreName: String,
    val toStoreId: Long,
    val toStoreName: String,
    val medicineName: String,
    val batchNo: String,
    val quantityStrips: Int,
    val notes: String = "",
    val transferredAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val billNumber: String,
    val storeId: Long,
    val storeName: String,
    val customerName: String,
    val customerPhone: String,
    val udhaarCustomerId: Long? = null,
    val itemsJson: String,
    val subtotal: Double,
    val discountPercent: Double,
    val discountAmount: Double,
    val gstAmount: Double,
    val grandTotal: Double,
    val totalProfit: Double,
    val paymentMode: String, // CASH, UPI, UDHAAR
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "udhaar_customers")
data class UdhaarCustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storeId: Long,
    val name: String,
    val phone: String,
    val address: String = "",
    val pendingBalance: Double = 0.0,
    val lastActivityAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "udhaar_transactions")
data class UdhaarTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val storeId: Long,
    val amount: Double,
    val type: String, // CREDIT_ADDED or PAYMENT_RECEIVED
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storeId: Long,
    val title: String,
    val category: String,
    val amount: Double,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wholesaler_dues")
data class WholesalerDueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storeId: Long,
    val wholesalerName: String,
    val phone: String,
    val invoiceNo: String,
    val totalAmount: Double,
    val paidAmount: Double = 0.0,
    val dueDateMillis: Long,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val pendingAmount: Double
        get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

data class PosCartItem(
    val medicineId: Long,
    val storeId: Long,
    val name: String,
    val salt: String,
    val batchNo: String,
    val unitMrp: Double,
    val unitPurchaseRate: Double,
    val gstPercent: Double,
    val quantity: Int,
    val maxAvailable: Int
) {
    val lineSubtotal: Double get() = unitMrp * quantity
    val lineProfit: Double get() = (unitMrp - unitPurchaseRate) * quantity
}

data class PosDraftState(
    val customerName: String = "",
    val customerPhone: String = "",
    val discountPercentText: String = "0",
    val gstIncluded: Boolean = true,
    val customGstPercentText: String = "12",
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val selectedUdhaarCustomerId: Long? = null,
    val cartItems: List<PosCartItem> = emptyList()
)
