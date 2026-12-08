package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {
    @Query("SELECT * FROM stores ORDER BY isMainBranch DESC, createdAt ASC")
    fun observeAllStores(): Flow<List<StoreEntity>>

    @Query("SELECT * FROM stores ORDER BY isMainBranch DESC, createdAt ASC")
    suspend fun getAllStoresOnce(): List<StoreEntity>

    @Query("SELECT * FROM stores WHERE id = :id LIMIT 1")
    suspend fun getStoreById(id: Long): StoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStore(store: StoreEntity): Long

    @Update
    suspend fun updateStore(store: StoreEntity)

    @Delete
    suspend fun deleteStore(store: StoreEntity)

    @Query("DELETE FROM stores")
    suspend fun clearAll()
}

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicines ORDER BY expiryDateMillis ASC, name ASC")
    fun observeAllMedicines(): Flow<List<MedicineEntity>>

    @Query("SELECT * FROM medicines ORDER BY name ASC")
    suspend fun getAllMedicinesOnce(): List<MedicineEntity>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MedicineEntity?

    @Query("SELECT * FROM medicines WHERE storeId = :storeId AND LOWER(name) = LOWER(:name) AND LOWER(batchNo) = LOWER(:batchNo) LIMIT 1")
    suspend fun findMatchingBatch(storeId: Long, name: String, batchNo: String): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: MedicineEntity): Long

    @Update
    suspend fun updateMedicine(medicine: MedicineEntity)

    @Delete
    suspend fun deleteMedicine(medicine: MedicineEntity)

    @Query("DELETE FROM medicines")
    suspend fun clearAll()
}

@Dao
interface StockTransferDao {
    @Query("SELECT * FROM stock_transfers ORDER BY transferredAt DESC")
    fun observeAllTransfers(): Flow<List<StockTransferEntity>>

    @Query("SELECT * FROM stock_transfers ORDER BY transferredAt DESC")
    suspend fun getAllTransfersOnce(): List<StockTransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(transfer: StockTransferEntity): Long

    @Query("DELETE FROM stock_transfers")
    suspend fun clearAll()
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY createdAt DESC")
    fun observeAllBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills ORDER BY createdAt DESC")
    suspend fun getAllBillsOnce(): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Query("DELETE FROM bills")
    suspend fun clearAll()
}

@Dao
interface UdhaarDao {
    @Query("SELECT * FROM udhaar_customers ORDER BY pendingBalance DESC, lastActivityAt DESC")
    fun observeAllCustomers(): Flow<List<UdhaarCustomerEntity>>

    @Query("SELECT * FROM udhaar_customers ORDER BY name ASC")
    suspend fun getAllCustomersOnce(): List<UdhaarCustomerEntity>

    @Query("SELECT * FROM udhaar_customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): UdhaarCustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: UdhaarCustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: UdhaarCustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: UdhaarCustomerEntity)

    @Query("SELECT * FROM udhaar_transactions ORDER BY createdAt DESC")
    fun observeAllTransactions(): Flow<List<UdhaarTransactionEntity>>

    @Query("SELECT * FROM udhaar_transactions ORDER BY createdAt DESC")
    suspend fun getAllTransactionsOnce(): List<UdhaarTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: UdhaarTransactionEntity): Long

    @Query("DELETE FROM udhaar_transactions WHERE customerId = :customerId")
    suspend fun deleteTransactionsForCustomer(customerId: Long)

    @Query("DELETE FROM udhaar_transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM udhaar_customers")
    suspend fun clearAllCustomers()
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()

    @Query("SELECT * FROM wholesaler_dues ORDER BY dueDateMillis ASC")
    fun observeAllWholesalerDues(): Flow<List<WholesalerDueEntity>>

    @Query("SELECT * FROM wholesaler_dues ORDER BY dueDateMillis ASC")
    suspend fun getAllWholesalerDuesOnce(): List<WholesalerDueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWholesalerDue(due: WholesalerDueEntity): Long

    @Update
    suspend fun updateWholesalerDue(due: WholesalerDueEntity)

    @Delete
    suspend fun deleteWholesalerDue(due: WholesalerDueEntity)

    @Query("DELETE FROM wholesaler_dues")
    suspend fun clearAllWholesalerDues()
}
