package com.develop.pocketsplit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction

@Database(entities = [Finance::class, FinanceTransaction::class], version = 3, exportSchema = false)
@TypeConverters(FinanceTransactionConverters::class)
abstract class PocketSplitDatabase : RoomDatabase() {

    abstract fun financeDao(): FinanceDao
    abstract fun financeTransactionDao(): FinanceTransactionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE finances ADD COLUMN openingBalanceCents INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS finance_transactions (" +
                        "id TEXT NOT NULL, " +
                        "financeId TEXT NOT NULL, " +
                        "amountCents INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "description TEXT NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(id), " +
                        "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_finance_transactions_financeId " +
                        "ON finance_transactions(financeId)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE finances ADD COLUMN ownerId TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE finances ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE finances ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'")
                database.execSQL("ALTER TABLE finances ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                database.execSQL("UPDATE finances SET updatedAt = createdAt")
                database.execSQL("ALTER TABLE finance_transactions ADD COLUMN ownerId TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE finance_transactions ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'")
            }
        }

        @Volatile private var INSTANCE: PocketSplitDatabase? = null

        fun getInstance(context: Context): PocketSplitDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PocketSplitDatabase::class.java,
                    "pocketsplit.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
