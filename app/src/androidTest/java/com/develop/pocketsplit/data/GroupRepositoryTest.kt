package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.AddParticipantResult
import com.develop.pocketsplit.data.repository.CreateGroupResult
import com.develop.pocketsplit.data.repository.DeleteGroupResult
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.RemoveParticipantResult
import com.develop.pocketsplit.data.repository.RenameParticipantResult
import com.develop.pocketsplit.model.Finance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GroupRepositoryTest {

    private lateinit var db: PocketSplitDatabase
    private lateinit var repository: GroupRepository
    private lateinit var financeRepository: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        repository = GroupRepository(db, FixedOwnerProvider("test-user"))
        financeRepository = FinanceRepository(db, FixedOwnerProvider("test-user"))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun createGroup_trimsNamesAndCreatesGroupParticipantsAtomically() = runBlocking {
        val finance = createdGroup("  Viaje  ", listOf(" Ana ", "Luis "))

        assertEquals("Viaje", finance.name)
        assertTrue(finance.isGroup)
        assertEquals(
            listOf("Ana", "Luis"),
            repository.observeParticipants(finance.id).first().map { it.name }
        )
        assertEquals(
            listOf("ana", "luis"),
            repository.observeParticipants(finance.id).first().map { it.nameKey }
        )
    }

    @Test
    fun createGroup_rejectsBlankNamesWithoutWriting() = runBlocking {
        assertTrue(repository.createGroup("  ", listOf("Ana", "Luis")) is CreateGroupResult.InvalidName)
        assertTrue(repository.createGroup("Viaje", listOf("Ana", "  ")) is CreateGroupResult.InvalidName)
        assertTrue(financeRepository.observeFinances().first().isEmpty())
    }

    @Test
    fun createGroup_rejectsDuplicateNamesIgnoringCaseAndWhitespace() = runBlocking {
        val result = repository.createGroup("Viaje", listOf(" Ana ", "ana"))

        assertTrue(result is CreateGroupResult.DuplicateParticipant)
        assertTrue(financeRepository.observeFinances().first().isEmpty())
    }

    @Test
    fun createGroup_requiresAtLeastTwoParticipants() = runBlocking {
        val result = repository.createGroup("Viaje", listOf("Ana"))

        assertTrue(result is CreateGroupResult.TooFewParticipants)
        assertTrue(financeRepository.observeFinances().first().isEmpty())
    }

    @Test
    fun createGroup_rollsBackFinanceWhenParticipantInsertFails() = runBlocking {
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_group_participant BEFORE INSERT ON group_participants " +
                "BEGIN SELECT RAISE(ABORT, 'forced failure'); END"
        )

        val result = repository.createGroup("Viaje", listOf("Ana", "Luis"))

        assertTrue(result is CreateGroupResult.StorageError)
        assertTrue(financeRepository.observeFinances().first().isEmpty())
    }

    @Test
    fun addParticipant_trimsNameAndRejectsDuplicate() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))

        val added = repository.addParticipant(finance.id, "  Marta ")
        val duplicate = repository.addParticipant(finance.id, "MARTA")

        assertTrue(added is AddParticipantResult.Added)
        assertTrue(duplicate is AddParticipantResult.DuplicateParticipant)
        assertEquals(
            listOf("Ana", "Luis", "Marta"),
            repository.observeParticipants(finance.id).first().map { it.name }
        )
    }

    @Test
    fun addParticipant_rejectsBlankNameWithoutWriting() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))

        assertTrue(
            repository.addParticipant(finance.id, "  ") is AddParticipantResult.InvalidName
        )
        assertEquals(2, repository.observeParticipants(finance.id).first().size)
    }

    @Test
    fun addParticipant_rejectsMissingOrPersonalFinance() = runBlocking {
        val personal = Finance(name = "Personal")
        db.financeDao().insert(personal)

        assertTrue(
            repository.addParticipant("missing", "Ana") is AddParticipantResult.InvalidGroup
        )
        assertTrue(
            repository.addParticipant(personal.id, "Ana") is AddParticipantResult.InvalidGroup
        )
        assertTrue(repository.observeParticipants(personal.id).first().isEmpty())
    }

    @Test
    fun removeParticipant_withoutHistoryDeletesIt() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val participant = repository.observeParticipants(finance.id).first().first()

        val result = repository.removeOrDeactivateParticipant(finance.id, participant.id)

        assertTrue(result is RemoveParticipantResult.Removed)
        assertNull(db.groupParticipantDao().getById(finance.id, participant.id))
    }

    @Test
    fun removeParticipant_withExpenseShareOrSettlementHistoryDeactivatesIt() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis", "Marta"))
        val participants = repository.observeParticipants(finance.id).first()
        val expenseId = UUID.randomUUID().toString()
        val now = 1_000L
        val sql = db.openHelper.writableDatabase
        sql.execSQL(
            "INSERT INTO shared_expenses " +
                "(id, financeId, payerId, amountCents, description, date, splitMethod, " +
                "createdAt, updatedAt) VALUES (?, ?, ?, 100, 'Prueba', '2026-12-01', " +
                "'EQUAL', ?, ?)",
            arrayOf(expenseId, finance.id, participants[0].id, now, now)
        )
        sql.execSQL(
            "INSERT INTO expense_shares (expenseId, participantId, amountCents, inputValue) " +
                "VALUES (?, ?, 100, NULL)",
            arrayOf(expenseId, participants[1].id)
        )
        sql.execSQL(
            "INSERT INTO settlements " +
                "(id, financeId, fromParticipantId, toParticipantId, amountCents, createdAt, " +
                "voidedAt) VALUES (?, ?, ?, ?, 50, ?, NULL)",
            arrayOf(UUID.randomUUID().toString(), finance.id, participants[2].id, participants[0].id, now)
        )

        val results = participants.map {
            repository.removeOrDeactivateParticipant(finance.id, it.id)
        }

        assertTrue(results.all { it is RemoveParticipantResult.Deactivated })
        assertEquals(3, repository.observeParticipants(finance.id).first().size)
        assertTrue(repository.observeParticipants(finance.id).first().all { !it.isActive })
    }

    @Test
    fun deleteGroup_marksGroupDeletedAndPreservesDataForSync() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val personal = Finance(name = "Personal")
        db.financeDao().insert(personal)
        val participants = repository.observeParticipants(finance.id).first()
        val now = 1_000L
        val expenseId = UUID.randomUUID().toString()
        val sql = db.openHelper.writableDatabase
        sql.execSQL(
            "INSERT INTO shared_expenses " +
                "(id, financeId, payerId, amountCents, description, date, splitMethod, " +
                "createdAt, updatedAt) VALUES (?, ?, ?, 100, 'Prueba', '2026-12-01', " +
                "'EQUAL', ?, ?)",
            arrayOf(expenseId, finance.id, participants[0].id, now, now)
        )
        sql.execSQL(
            "INSERT INTO expense_shares (expenseId, participantId, amountCents, inputValue) " +
                "VALUES (?, ?, 100, NULL)",
            arrayOf(expenseId, participants[1].id)
        )
        sql.execSQL(
            "INSERT INTO settlements " +
                "(id, financeId, fromParticipantId, toParticipantId, amountCents, createdAt, " +
                "voidedAt) VALUES (?, ?, ?, ?, 50, ?, NULL)",
            arrayOf(UUID.randomUUID().toString(), finance.id, participants[1].id, participants[0].id, now)
        )

        assertTrue(repository.deleteGroup(finance.id) is DeleteGroupResult.Deleted)

        assertTrue(
            db.financeDao().getAllByOwner("test-user")
                .single { it.id == finance.id }
                .deleted
        )
        mapOf(
            "group_participants" to 2,
            "shared_expenses" to 1,
            "expense_shares" to 1,
            "settlements" to 1
        ).forEach { (table, expectedCount) ->
            db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(expectedCount, cursor.getInt(0))
            }
        }
        assertNotNull(db.financeDao().getById(personal.id))
    }

    @Test
    fun deleteGroup_doesNotDeletePersonalFinance() = runBlocking {
        val personal = Finance(name = "Personal")
        db.financeDao().insert(personal)

        assertTrue(repository.deleteGroup(personal.id) is DeleteGroupResult.NotFound)
        assertNotNull(db.financeDao().getById(personal.id))
    }

    @Test
    fun createGroup_persistsAfterDatabaseIsReopened() = runBlocking {
        db.close()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "group-repository-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)

        try {
            val first = Room.databaseBuilder(context, PocketSplitDatabase::class.java, databaseName)
                .build()
            val firstRepository = GroupRepository(first, FixedOwnerProvider("test-user"))
            val finance = (firstRepository.createGroup("Viaje", listOf("Ana", "Luis"))
                as CreateGroupResult.Created).finance
            first.close()

            val reopened = Room.databaseBuilder(context, PocketSplitDatabase::class.java, databaseName)
                .build()
            try {
                val ownerProvider = FixedOwnerProvider("test-user")
                val reopenedRepository = GroupRepository(reopened, ownerProvider)
                assertEquals(
                    "Viaje",
                    FinanceRepository(reopened, ownerProvider).observeFinances().first().single().name
                )
                assertEquals(
                    listOf("Ana", "Luis"),
                    reopenedRepository.observeParticipants(finance.id).first().map { it.name }
                )
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun renameParticipant_updatesNameAndTrimsSpaces() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val ana = repository.observeParticipants(finance.id).first().first { it.name == "Ana" }

        val result = repository.renameParticipant(finance.id, ana.id, "  Marta ")

        assertTrue(result is RenameParticipantResult.Renamed)
        assertEquals(
            listOf("Luis", "Marta"),
            repository.observeParticipants(finance.id).first().map { it.name }.sorted()
        )
    }

    @Test
    fun renameParticipant_rejectsNameUsedByAnotherParticipant() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val ana = repository.observeParticipants(finance.id).first().first { it.name == "Ana" }

        val result = repository.renameParticipant(finance.id, ana.id, "luis")

        assertTrue(result is RenameParticipantResult.DuplicateParticipant)
        assertEquals(
            listOf("Ana", "Luis"),
            repository.observeParticipants(finance.id).first().map { it.name }.sorted()
        )
    }

    @Test
    fun renameParticipant_allowsChangingOnlyCase() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val ana = repository.observeParticipants(finance.id).first().first { it.name == "Ana" }

        val result = repository.renameParticipant(finance.id, ana.id, "ANA")

        assertTrue(result is RenameParticipantResult.Renamed)
        assertEquals("ANA", (result as RenameParticipantResult.Renamed).participant.name)
    }

    @Test
    fun renameParticipant_rejectsBlankName() = runBlocking {
        val finance = createdGroup("Viaje", listOf("Ana", "Luis"))
        val ana = repository.observeParticipants(finance.id).first().first { it.name == "Ana" }

        val result = repository.renameParticipant(finance.id, ana.id, "   ")

        assertTrue(result is RenameParticipantResult.InvalidName)
    }

    private suspend fun createdGroup(name: String, participants: List<String>): Finance {
        val result = repository.createGroup(name, participants)
        assertTrue("Expected Created but got $result", result is CreateGroupResult.Created)
        return (result as CreateGroupResult.Created).finance
    }
}
