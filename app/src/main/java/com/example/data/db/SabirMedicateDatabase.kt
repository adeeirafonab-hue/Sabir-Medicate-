package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StoreEntity::class,
        MedicineEntity::class,
        StockTransferEntity::class,
        BillEntity::class,
        UdhaarCustomerEntity::class,
        UdhaarTransactionEntity::class,
        ExpenseEntity::class,
        WholesalerDueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SabirMedicateDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao
    abstract fun medicineDao(): MedicineDao
    abstract fun stockTransferDao(): StockTransferDao
    abstract fun billDao(): BillDao
    abstract fun udhaarDao(): UdhaarDao
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: SabirMedicateDatabase? = null

        fun getInstance(context: Context): SabirMedicateDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SabirMedicateDatabase::class.java,
                    "sabir_medicate_offline.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
