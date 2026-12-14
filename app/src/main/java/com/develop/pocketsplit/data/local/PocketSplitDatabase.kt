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
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense

@Database(
    entities = [
        Finance::class,
        FinanceTransaction::class,
        GroupParticipant::class,
        SharedExpense::class,
        ExpenseShare::class,
        Settlement::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(FinanceTransactionConverters::class)
abstract class PocketSplitDatabase : RoomDatabase() {

    abstract fun financeDao(): FinanceDao
    abstract fun financeTransactionDao(): FinanceTransactionDao
    abstract fun groupParticipantDao(): GroupParticipantDao
    abstract fun groupExpenseDao(): GroupExpenseDao
    abstract fun settlementDao(): SettlementDao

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
                createGroupTables(database)
                ensureSyncColumns(database)
            }

            private fun createGroupTables(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS group_participants (" +
                        "id TEXT NOT NULL, " +
                        "financeId TEXT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "nameKey TEXT NOT NULL, " +
                        "isActive INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(id), " +
                        "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_group_participants_financeId " +
                        "ON group_participants(financeId)"
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_group_participants_financeId_nameKey " +
                        "ON group_participants(financeId, nameKey)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS shared_expenses (" +
                        "id TEXT NOT NULL, " +
                        "financeId TEXT NOT NULL, " +
                        "payerId TEXT NOT NULL, " +
                        "amountCents INTEGER NOT NULL, " +
                        "description TEXT NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "splitMethod TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "updatedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(id), " +
                        "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(payerId) REFERENCES group_participants(id) " +
                        "ON UPDATE NO ACTION ON DELETE NO ACTION)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_shared_expenses_financeId " +
                        "ON shared_expenses(financeId)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_shared_expenses_payerId " +
                        "ON shared_expenses(payerId)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS expense_shares (" +
                        "expenseId TEXT NOT NULL, " +
                        "participantId TEXT NOT NULL, " +
                        "amountCents INTEGER NOT NULL, " +
                        "inputValue INTEGER, " +
                        "PRIMARY KEY(expenseId, participantId), " +
                        "FOREIGN KEY(expenseId) REFERENCES shared_expenses(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(participantId) REFERENCES group_participants(id) " +
                        "ON UPDATE NO ACTION ON DELETE NO ACTION)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_expense_shares_participantId " +
                        "ON expense_shares(participantId)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS settlements (" +
                        "id TEXT NOT NULL, " +
                        "financeId TEXT NOT NULL, " +
                        "fromParticipantId TEXT NOT NULL, " +
                        "toParticipantId TEXT NOT NULL, " +
                        "amountCents INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "voidedAt INTEGER, " +
                        "PRIMARY KEY(id), " +
                        "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(fromParticipantId) REFERENCES group_participants(id) " +
                        "ON UPDATE NO ACTION ON DELETE NO ACTION, " +
                        "FOREIGN KEY(toParticipantId) REFERENCES group_participants(id) " +
                        "ON UPDATE NO ACTION ON DELETE NO ACTION)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_settlements_financeId " +
                        "ON settlements(financeId)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_settlements_fromParticipantId " +
                        "ON settlements(fromParticipantId)"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_settlements_toParticipantId " +
                        "ON settlements(toParticipantId)"
                )
            }

            private fun ensureSyncColumns(database: SupportSQLiteDatabase) {
                ensureColumn(database, "finances", "ownerId", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(database, "finances", "updatedAt", "INTEGER NOT NULL DEFAULT 0")
                ensureColumn(database, "finances", "syncState", "TEXT NOT NULL DEFAULT 'PENDING'")
                ensureColumn(database, "finances", "deleted", "INTEGER NOT NULL DEFAULT 0")
                database.execSQL("UPDATE finances SET updatedAt = createdAt WHERE updatedAt = 0")
                ensureColumn(database, "finance_transactions", "ownerId", "TEXT NOT NULL DEFAULT ''")
                ensureColumn(
                    database,
                    "finance_transactions",
                    "syncState",
                    "TEXT NOT NULL DEFAULT 'PENDING'"
                )
            }

            private fun ensureColumn(
                database: SupportSQLiteDatabase,
                table: String,
                column: String,
                definition: String
            ) {
                val exists = database.query("PRAGMA table_info($table)").use { cursor ->
                    val nameColumn = cursor.getColumnIndexOrThrow("name")
                    buildSet {
                        while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                    }.contains(column)
                }
                if (!exists) database.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Version 3 databases can come from either branch, so ensure both schemas exist.
                MIGRATION_2_3.migrate(database)
                val hasBeneficiaryColumn =
                    database.query("PRAGMA table_info(expense_shares)").use { cursor ->
                        val nameColumn = cursor.getColumnIndexOrThrow("name")
                        buildSet {
                            while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                        }.contains("isBeneficiary")
                    }
                if (!hasBeneficiaryColumn) {
                    database.execSQL("ALTER TABLE expense_shares ADD COLUMN isBeneficiary INTEGER")
                }
                database.execSQL(
                    "UPDATE expense_shares SET isBeneficiary = (" +
                        "SELECT CASE " +
                        "WHEN shared_expenses.splitMethod = 'EQUAL' " +
                        "AND shared_expenses.payerId = expense_shares.participantId " +
                        "THEN NULL " +
                        "WHEN shared_expenses.splitMethod = 'EQUAL' THEN 1 " +
                        "WHEN expense_shares.inputValue IS NULL THEN 0 " +
                        "ELSE 1 END " +
                        "FROM shared_expenses " +
                        "WHERE shared_expenses.id = expense_shares.expenseId)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE finances ADD COLUMN groupOwnerId TEXT NOT NULL DEFAULT ''"
                )
                database.execSQL(
                    "ALTER TABLE finances ADD COLUMN memberCount INTEGER NOT NULL DEFAULT 1"
                )

                database.execSQL("ALTER TABLE group_participants ADD COLUMN linkedUid TEXT")
                database.execSQL(
                    "ALTER TABLE group_participants ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE group_participants ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'"
                )
                database.execSQL(
                    "ALTER TABLE group_participants ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL("UPDATE group_participants SET updatedAt = createdAt")

                database.execSQL(
                    "ALTER TABLE shared_expenses ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'"
                )
                database.execSQL(
                    "ALTER TABLE shared_expenses ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0"
                )

                database.execSQL(
                    "ALTER TABLE settlements ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE settlements ADD COLUMN syncState TEXT NOT NULL DEFAULT 'PENDING'"
                )
                database.execSQL("UPDATE settlements SET updatedAt = createdAt")

                // Los grupos que ya existían se suben de nuevo a la colección compartida `groups`.
                database.execSQL(
                    "UPDATE finances SET groupOwnerId = ownerId, syncState = 'PENDING' WHERE isGroup = 1"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE finance_transactions ADD COLUMN category TEXT NOT NULL DEFAULT 'General'"
                )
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
