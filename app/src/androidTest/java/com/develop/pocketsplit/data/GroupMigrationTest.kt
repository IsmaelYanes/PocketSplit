package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GroupMigrationTest {

    @Test
    fun migrationFromVersionTwoPreservesPersonalDataAndCreatesGroupTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "group-migration-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)

        val fixture = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        fixture.execSQL(
            "CREATE TABLE finances (" +
                "id TEXT NOT NULL, name TEXT NOT NULL, isGroup INTEGER NOT NULL, " +
                "createdAt INTEGER NOT NULL, openingBalanceCents INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY(id))"
        )
        fixture.execSQL(
            "CREATE TABLE finance_transactions (" +
                "id TEXT NOT NULL, financeId TEXT NOT NULL, amountCents INTEGER NOT NULL, " +
                "type TEXT NOT NULL, description TEXT NOT NULL, date TEXT NOT NULL, " +
                "createdAt INTEGER NOT NULL, PRIMARY KEY(id), " +
                "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        fixture.execSQL(
            "CREATE INDEX index_finance_transactions_financeId " +
                "ON finance_transactions(financeId)"
        )
        fixture.execSQL(
            "INSERT INTO finances " +
                "(id, name, isGroup, createdAt, openingBalanceCents) " +
                "VALUES ('personal-existing', 'Cuenta personal', 0, 1000, 5000)"
        )
        fixture.execSQL(
            "INSERT INTO finance_transactions " +
                "(id, financeId, amountCents, type, description, date, createdAt) " +
                "VALUES ('transaction-existing', 'personal-existing', 250, 'EXPENSE', " +
                "'Comida de prueba', '2026-12-01', 2000)"
        )
        fixture.version = 2
        fixture.close()

        val database = Room.databaseBuilder(
            context,
            PocketSplitDatabase::class.java,
            databaseName
        ).addMigrations(
            PocketSplitDatabase.MIGRATION_2_3,
            PocketSplitDatabase.MIGRATION_3_4,
            PocketSplitDatabase.MIGRATION_4_5
        ).build()

        try {
            val migrated = database.openHelper.writableDatabase
            val userVersion = migrated.query("PRAGMA user_version").use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getInt(0)
            }
            assertEquals(5, userVersion)

            val tableNames = migrated.query(
                "SELECT name FROM sqlite_master WHERE type = 'table'"
            ).use { cursor ->
                buildSet {
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(tableNames.containsAll(
                setOf("group_participants", "shared_expenses", "expense_shares", "settlements")
            ))

            migrated.query(
                "SELECT name, openingBalanceCents FROM finances " +
                    "WHERE id = 'personal-existing'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Cuenta personal", cursor.getString(0))
                assertEquals(5_000L, cursor.getLong(1))
            }
            migrated.query(
                "SELECT amountCents, description, type, date, createdAt " +
                    "FROM finance_transactions " +
                    "WHERE id = 'transaction-existing'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(250L, cursor.getLong(0))
                assertEquals("Comida de prueba", cursor.getString(1))
                assertEquals("EXPENSE", cursor.getString(2))
                assertEquals("2026-12-01", cursor.getString(3))
                assertEquals(2_000L, cursor.getLong(4))
            }

            migrated.execSQL(
                "INSERT INTO finances " +
                    "(id, name, isGroup, createdAt, openingBalanceCents) " +
                    "VALUES ('group-existing', 'Grupo de prueba', 1, 3000, 0)"
            )
            migrated.execSQL(
                "INSERT INTO group_participants " +
                    "(id, financeId, name, nameKey, isActive, createdAt) VALUES " +
                    "('participant-a', 'group-existing', 'A', 'a', 1, 3100), " +
                    "('participant-b', 'group-existing', 'B', 'b', 1, 3200)"
            )
            migrated.execSQL(
                "INSERT INTO shared_expenses " +
                    "(id, financeId, payerId, amountCents, description, date, splitMethod, " +
                    "createdAt, updatedAt) VALUES " +
                    "('expense-existing', 'group-existing', 'participant-a', 1000, " +
                    "'Prueba', '2026-12-01', 'EQUAL', 3300, 3300)"
            )
            migrated.execSQL(
                "INSERT INTO expense_shares " +
                    "(expenseId, participantId, amountCents, inputValue) VALUES " +
                    "('expense-existing', 'participant-a', 500, NULL), " +
                    "('expense-existing', 'participant-b', 500, NULL)"
            )
            migrated.execSQL(
                "INSERT INTO settlements " +
                    "(id, financeId, fromParticipantId, toParticipantId, amountCents, " +
                    "createdAt, voidedAt) VALUES " +
                    "('settlement-existing', 'group-existing', 'participant-b', " +
                    "'participant-a', 200, 3400, NULL)"
            )

            migrated.execSQL("DELETE FROM finances WHERE id = 'group-existing'")

            listOf(
                "group_participants",
                "shared_expenses",
                "expense_shares",
                "settlements"
            ).forEach { table ->
                migrated.query("SELECT COUNT(*) FROM $table").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                }
            }
            migrated.query(
                "SELECT COUNT(*) FROM finances WHERE id = 'personal-existing'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migrationFromVersionThreeMarksLegacyBeneficiaryState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "expense-beneficiary-migration-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)

        val fixture = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        fixture.execSQL(
            "CREATE TABLE finances (" +
                "id TEXT NOT NULL, name TEXT NOT NULL, isGroup INTEGER NOT NULL, " +
                "createdAt INTEGER NOT NULL, openingBalanceCents INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY(id))"
        )
        fixture.execSQL(
            "CREATE TABLE finance_transactions (" +
                "id TEXT NOT NULL, financeId TEXT NOT NULL, amountCents INTEGER NOT NULL, " +
                "type TEXT NOT NULL, description TEXT NOT NULL, date TEXT NOT NULL, " +
                "createdAt INTEGER NOT NULL, PRIMARY KEY(id), " +
                "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        fixture.execSQL(
            "CREATE INDEX index_finance_transactions_financeId " +
                "ON finance_transactions(financeId)"
        )
        fixture.version = 2
        fixture.close()

        val seedLegacyExpenses = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                PocketSplitDatabase.MIGRATION_2_3.migrate(database)
                database.execSQL(
                    "INSERT INTO finances " +
                        "(id, name, isGroup, createdAt, openingBalanceCents) " +
                        "VALUES ('group-existing', 'Grupo existente', 1, 1000, 0)"
                )
                database.execSQL(
                    "INSERT INTO group_participants " +
                        "(id, financeId, name, nameKey, isActive, createdAt) VALUES " +
                        "('beneficiary-a', 'group-existing', 'A', 'a', 1, 1100), " +
                        "('beneficiary-b', 'group-existing', 'B', 'b', 1, 1200), " +
                        "('payer', 'group-existing', 'Pagador', 'pagador', 1, 1300)"
                )
                database.execSQL(
                    "INSERT INTO shared_expenses " +
                        "(id, financeId, payerId, amountCents, description, date, splitMethod, " +
                        "createdAt, updatedAt) VALUES " +
                        "('equal-expense', 'group-existing', 'payer', 1001, 'Igual', " +
                        "'2026-12-01', 'EQUAL', 1400, 1400), " +
                        "('exact-expense', 'group-existing', 'payer', 1001, 'Exacto', " +
                        "'2026-12-01', 'EXACT', 1500, 1500)"
                )
                database.execSQL(
                    "INSERT INTO expense_shares " +
                        "(expenseId, participantId, amountCents, inputValue) VALUES " +
                        "('equal-expense', 'beneficiary-a', 500, NULL), " +
                        "('equal-expense', 'beneficiary-b', 500, NULL), " +
                        "('equal-expense', 'payer', 1, NULL), " +
                        "('exact-expense', 'beneficiary-a', 500, 500), " +
                        "('exact-expense', 'beneficiary-b', 500, 500), " +
                        "('exact-expense', 'payer', 1, NULL)"
                )
            }
        }
        val database = Room.databaseBuilder(
            context,
            PocketSplitDatabase::class.java,
            databaseName
        ).addMigrations(
            seedLegacyExpenses,
            PocketSplitDatabase.MIGRATION_3_4,
            PocketSplitDatabase.MIGRATION_4_5
        ).build()

        try {
            val migrated = database.openHelper.writableDatabase
            assertEquals(
                mapOf("beneficiary-a" to 1, "beneficiary-b" to 1, "payer" to -1),
                migrated.query(
                    "SELECT participantId, isBeneficiary FROM expense_shares " +
                        "WHERE expenseId = 'equal-expense'"
                ).use { cursor ->
                    buildMap {
                        val participantColumn = cursor.getColumnIndexOrThrow("participantId")
                        val beneficiaryColumn = cursor.getColumnIndexOrThrow("isBeneficiary")
                        while (cursor.moveToNext()) {
                            put(
                                cursor.getString(participantColumn),
                                if (cursor.isNull(beneficiaryColumn)) {
                                    -1
                                } else {
                                    cursor.getInt(beneficiaryColumn)
                                }
                            )
                        }
                    }
                }
            )
            assertEquals(
                mapOf("beneficiary-a" to 1, "beneficiary-b" to 1, "payer" to 0),
                migrated.query(
                    "SELECT participantId, isBeneficiary FROM expense_shares " +
                        "WHERE expenseId = 'exact-expense'"
                ).use { cursor ->
                    buildMap {
                        val participantColumn = cursor.getColumnIndexOrThrow("participantId")
                        val beneficiaryColumn = cursor.getColumnIndexOrThrow("isBeneficiary")
                        while (cursor.moveToNext()) {
                            put(
                                cursor.getString(participantColumn),
                                cursor.getInt(beneficiaryColumn)
                            )
                        }
                    }
                }
            )
            assertEquals(
                mapOf(
                    "beneficiary-a" to (500L to null),
                    "beneficiary-b" to (500L to null),
                    "payer" to (1L to null)
                ),
                migrated.query(
                    "SELECT participantId, amountCents, inputValue FROM expense_shares " +
                        "WHERE expenseId = 'equal-expense'"
                ).use { cursor ->
                    buildMap {
                        val participantColumn = cursor.getColumnIndexOrThrow("participantId")
                        val amountColumn = cursor.getColumnIndexOrThrow("amountCents")
                        val inputColumn = cursor.getColumnIndexOrThrow("inputValue")
                        while (cursor.moveToNext()) {
                            put(
                                cursor.getString(participantColumn),
                                cursor.getLong(amountColumn) to
                                    cursor.getLongOrNull(inputColumn)
                            )
                        }
                    }
                }
            )
            assertEquals(
                mapOf(
                    "beneficiary-a" to (500L to 500L),
                    "beneficiary-b" to (500L to 500L),
                    "payer" to (1L to null)
                ),
                migrated.query(
                    "SELECT participantId, amountCents, inputValue FROM expense_shares " +
                        "WHERE expenseId = 'exact-expense'"
                ).use { cursor ->
                    buildMap {
                        val participantColumn = cursor.getColumnIndexOrThrow("participantId")
                        val amountColumn = cursor.getColumnIndexOrThrow("amountCents")
                        val inputColumn = cursor.getColumnIndexOrThrow("inputValue")
                        while (cursor.moveToNext()) {
                            put(
                                cursor.getString(participantColumn),
                                cursor.getLong(amountColumn) to
                                    cursor.getLongOrNull(inputColumn)
                            )
                        }
                    }
                }
            )
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migrationFromVersionFourAddsGroupSyncColumnsAndRepublishesGroups() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "group-sync-migration-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)

        val fixture = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        fixture.execSQL(
            "CREATE TABLE finances (" +
                    "id TEXT NOT NULL, name TEXT NOT NULL, isGroup INTEGER NOT NULL, " +
                    "createdAt INTEGER NOT NULL, openingBalanceCents INTEGER NOT NULL DEFAULT 0, " +
                    "PRIMARY KEY(id))"
        )
        fixture.execSQL(
            "CREATE TABLE finance_transactions (" +
                    "id TEXT NOT NULL, financeId TEXT NOT NULL, amountCents INTEGER NOT NULL, " +
                    "type TEXT NOT NULL, description TEXT NOT NULL, date TEXT NOT NULL, " +
                    "createdAt INTEGER NOT NULL, PRIMARY KEY(id), " +
                    "FOREIGN KEY(financeId) REFERENCES finances(id) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        fixture.execSQL(
            "CREATE INDEX index_finance_transactions_financeId " +
                    "ON finance_transactions(financeId)"
        )
        fixture.version = 2
        fixture.close()

        // Deja la base como una v4 real: un grupo ya sincronizado y una cuenta personal.
        val seedVersionFour = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                PocketSplitDatabase.MIGRATION_2_3.migrate(database)
                database.execSQL(
                    "INSERT INTO finances " +
                            "(id, name, isGroup, createdAt, openingBalanceCents, ownerId, " +
                            "updatedAt, syncState, deleted) VALUES " +
                            "('group-legacy', 'Viaje', 1, 1000, 0, 'uid-1', 1000, 'SYNCED', 0), " +
                            "('personal-legacy', 'Cuenta', 0, 1000, 0, 'uid-1', 1000, 'SYNCED', 0)"
                )
                database.execSQL(
                    "INSERT INTO group_participants " +
                            "(id, financeId, name, nameKey, isActive, createdAt) VALUES " +
                            "('p-a', 'group-legacy', 'A', 'a', 1, 1100), " +
                            "('p-b', 'group-legacy', 'B', 'b', 1, 1200)"
                )
                database.execSQL(
                    "INSERT INTO shared_expenses " +
                            "(id, financeId, payerId, amountCents, description, date, splitMethod, " +
                            "createdAt, updatedAt) VALUES " +
                            "('e-1', 'group-legacy', 'p-a', 1000, 'Cena', '2026-12-01', 'EQUAL', 1300, 1300)"
                )
                database.execSQL(
                    "INSERT INTO settlements " +
                            "(id, financeId, fromParticipantId, toParticipantId, amountCents, " +
                            "createdAt, voidedAt) VALUES " +
                            "('s-1', 'group-legacy', 'p-b', 'p-a', 200, 1400, NULL)"
                )
            }
        }

        val database = Room.databaseBuilder(
            context,
            PocketSplitDatabase::class.java,
            databaseName
        ).addMigrations(
            seedVersionFour,
            PocketSplitDatabase.MIGRATION_3_4,
            PocketSplitDatabase.MIGRATION_4_5
        ).build()

        try {
            val migrated = database.openHelper.writableDatabase

            // El grupo vuelve a PENDING (se publicará en `groups`); la cuenta personal no cambia.
            val finances = migrated.query(
                "SELECT id, syncState, groupOwnerId, memberCount FROM finances"
            ).use { cursor ->
                buildMap {
                    while (cursor.moveToNext()) {
                        put(
                            cursor.getString(0),
                            Triple(cursor.getString(1), cursor.getString(2), cursor.getInt(3))
                        )
                    }
                }
            }
            assertEquals(Triple("PENDING", "uid-1", 1), finances["group-legacy"])
            assertEquals(Triple("SYNCED", "", 1), finances["personal-legacy"])

            migrated.query(
                "SELECT syncState, updatedAt, deleted, linkedUid " +
                        "FROM group_participants WHERE id = 'p-a'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("PENDING", cursor.getString(0))
                assertEquals(1_100L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
            }
            migrated.query(
                "SELECT syncState, deleted FROM shared_expenses WHERE id = 'e-1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("PENDING", cursor.getString(0))
                assertEquals(0, cursor.getInt(1))
            }
            migrated.query(
                "SELECT syncState, updatedAt FROM settlements WHERE id = 's-1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("PENDING", cursor.getString(0))
                assertEquals(1_400L, cursor.getLong(1))
            }
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun android.database.Cursor.getLongOrNull(columnIndex: Int): Long? =
        if (isNull(columnIndex)) null else getLong(columnIndex)
}
