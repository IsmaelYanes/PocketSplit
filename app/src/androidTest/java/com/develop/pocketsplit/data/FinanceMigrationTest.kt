package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinanceMigrationTest {

    @Test
    fun migrationFromVersionOnePreservesFinancesAndCreatesTransactionTable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "finance-migration-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)

        val fixture = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        fixture.execSQL(
            "CREATE TABLE finances (id TEXT NOT NULL, name TEXT NOT NULL, " +
                    "isGroup INTEGER NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        fixture.execSQL(
            "INSERT INTO finances (id, name, isGroup, createdAt) " +
                    "VALUES ('existing-finance', 'Cuenta existente', 0, 1000)"
        )
        fixture.version = 1
        fixture.close()

        val database = Room.databaseBuilder(
            context,
            PocketSplitDatabase::class.java,
            databaseName
        ).addMigrations(
            PocketSplitDatabase.MIGRATION_1_2,
            PocketSplitDatabase.MIGRATION_2_3
        ).build()

        try {
            val migrated = database.openHelper.writableDatabase
            val financeColumns = migrated.query("PRAGMA table_info(finances)").use { cursor ->
                buildSet {
                    val nameColumn = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                }
            }
            assertTrue(financeColumns.contains("openingBalanceCents"))

            migrated.query(
                "SELECT id, name, openingBalanceCents FROM finances WHERE id = 'existing-finance'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("existing-finance", cursor.getString(0))
                assertEquals("Cuenta existente", cursor.getString(1))
                assertEquals(0L, cursor.getLong(2))
            }

            val transactionTableExists = migrated.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' " +
                        "AND name = 'finance_transactions'"
            ).use { it.moveToFirst() }
            assertTrue(transactionTableExists)

            val transactionIndexExists = migrated.query(
                "PRAGMA index_list(finance_transactions)"
            ).use { cursor ->
                val nameColumn = cursor.getColumnIndexOrThrow("name")
                var hasFinanceIdIndex = false
                while (cursor.moveToNext()) {
                    hasFinanceIdIndex = hasFinanceIdIndex ||
                            cursor.getString(nameColumn) == "index_finance_transactions_financeId"
                }
                hasFinanceIdIndex
            }
            assertTrue(transactionIndexExists)

            val foreignKey = migrated.query("PRAGMA foreign_key_list(finance_transactions)").use { cursor ->
                var hasFinanceCascade = false
                val tableColumn = cursor.getColumnIndexOrThrow("table")
                val fromColumn = cursor.getColumnIndexOrThrow("from")
                val toColumn = cursor.getColumnIndexOrThrow("to")
                val onDeleteColumn = cursor.getColumnIndexOrThrow("on_delete")
                while (cursor.moveToNext()) {
                    hasFinanceCascade = hasFinanceCascade ||
                            (cursor.getString(tableColumn) == "finances" &&
                                    cursor.getString(fromColumn) == "financeId" &&
                                    cursor.getString(toColumn) == "id" &&
                                    cursor.getString(onDeleteColumn).equals("CASCADE", ignoreCase = true))
                }
                hasFinanceCascade
            }
            assertTrue(foreignKey)

            val syncFinanceColumns = migrated.query("PRAGMA table_info(finances)").use { cursor ->
                buildSet {
                    val nameColumn = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                }
            }
            assertTrue(syncFinanceColumns.containsAll(listOf("ownerId", "updatedAt", "syncState", "deleted")))

            val syncTransactionColumns =
                migrated.query("PRAGMA table_info(finance_transactions)").use { cursor ->
                    buildSet {
                        val nameColumn = cursor.getColumnIndexOrThrow("name")
                        while (cursor.moveToNext()) add(cursor.getString(nameColumn))
                    }
                }
            assertTrue(syncTransactionColumns.containsAll(listOf("ownerId", "syncState")))

            migrated.query(
                "SELECT ownerId, syncState, deleted, updatedAt FROM finances " +
                        "WHERE id = 'existing-finance'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
                assertEquals("PENDING", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(1000L, cursor.getLong(3)) // updatedAt = createdAt
            }

            migrated.execSQL(
                "INSERT INTO finance_transactions " +
                        "(id, financeId, amountCents, type, description, date, createdAt) " +
                        "VALUES ('tx-existing', 'existing-finance', 1250, 'INCOME', " +
                        "'Movimiento de prueba', '2026-11-25', 2000)"
            )

            migrated.query(
                "SELECT ownerId, syncState FROM finance_transactions WHERE id = 'tx-existing'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
                assertEquals("PENDING", cursor.getString(1))
            }

            migrated.execSQL("DELETE FROM finances WHERE id = 'existing-finance'")
            migrated.query(
                "SELECT COUNT(*) FROM finance_transactions WHERE id = 'tx-existing'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }
}