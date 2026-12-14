package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.CreateGroupResult
import com.develop.pocketsplit.data.repository.CreateExpenseResult
import com.develop.pocketsplit.data.repository.DeleteExpenseResult
import com.develop.pocketsplit.data.repository.EditExpenseResult
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.LoadExpenseForEditResult
import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.domain.SplitShareInput
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GroupExpenseRepositoryTest {

    private lateinit var db: PocketSplitDatabase
    private lateinit var repository: GroupRepository
    private val ownerProvider = FixedOwnerProvider("test-user")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        repository = GroupRepository(db, ownerProvider)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun createExpense_savesExactSharesAndInputValues() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        val result = repository.createExpense(
            finance.id,
            expense(finance.id, participants[0].id, 1_000, SplitMethod.EXACT),
            listOf(
                SplitShareInput(participants[0].id, 700),
                SplitShareInput(participants[1].id, 300)
            )
        )

        assertTrue(result is CreateExpenseResult.Created)
        val saved = (result as CreateExpenseResult.Created).expense
        val shares = db.groupExpenseDao().getSharesByExpenseId(saved.id)
        assertEquals(finance.id, saved.financeId)
        assertEquals(
            mapOf(participants[0].id to 700L, participants[1].id to 300L),
            shares.associate { it.participantId to it.amountCents }
        )
        assertEquals(
            mapOf(participants[0].id to 700L, participants[1].id to 300L),
            shares.associate { it.participantId to it.inputValue }
        )
        assertEquals(
            mapOf(participants[0].id to true, participants[1].id to true),
            shares.associate { it.participantId to it.isBeneficiary }
        )
    }

    @Test
    fun createExpense_assignsRemainderToPayerOutsideBeneficiaries() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis", "Marta", "Pablo")
        val result = repository.createExpense(
            finance.id,
            expense(finance.id, participants[3].id, 1_001, SplitMethod.EQUAL),
            participants.take(3).map { SplitShareInput(it.id) }
        )

        assertTrue(result is CreateExpenseResult.Created)
        val saved = (result as CreateExpenseResult.Created).expense
        val shares = db.groupExpenseDao().getSharesByExpenseId(saved.id)
        assertEquals(
            mapOf(
                participants[0].id to 333L,
                participants[1].id to 333L,
                participants[2].id to 333L,
                participants[3].id to 2L
            ),
            shares.associate { it.participantId to it.amountCents }
        )
        assertNull(shares.first { it.participantId == participants[3].id }.inputValue)
        assertEquals(
            mapOf(
                participants[0].id to true,
                participants[1].id to true,
                participants[2].id to true,
                participants[3].id to false
            ),
            shares.associate { it.participantId to it.isBeneficiary }
        )
    }

    @Test
    fun loadExpenseForEditingReturnsInputsAndPayerRemainderMetadata() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis", "Marta")
        val created = createdExpense(
            finance.id,
            expense(finance.id, participants[2].id, 1_001, SplitMethod.EQUAL),
            participants.take(2).map { SplitShareInput(it.id) }
        )

        val result = repository.loadExpenseForEditing(finance.id, created.id)

        assertTrue(result is LoadExpenseForEditResult.Available)
        val loaded = result as LoadExpenseForEditResult.Available
        assertEquals(created, loaded.expense)
        assertEquals(
            mapOf(
                participants[0].id to true,
                participants[1].id to true,
                participants[2].id to false
            ),
            loaded.shares.associate { it.participantId to it.isBeneficiary }
        )
    }

    @Test
    fun createExpense_rejectsPersonalGroupAndInactivePayers() = runBlocking {
        val personal = Finance(name = "Personal")
        db.financeDao().insert(personal)
        assertTrue(
            repository.createExpense(
                personal.id,
                expense(personal.id, "payer", 100, SplitMethod.EQUAL),
                listOf(SplitShareInput("beneficiary"))
            ) is CreateExpenseResult.InvalidGroup
        )

        val (finance, participants) = createGroup("Ana", "Luis")
        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, "missing", 100, SplitMethod.EQUAL),
                listOf(SplitShareInput(participants[0].id))
            ) is CreateExpenseResult.InvalidPayer
        )
        db.groupParticipantDao().update(participants[0].copy(isActive = false))
        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, participants[0].id, 100, SplitMethod.EQUAL),
                listOf(SplitShareInput(participants[1].id))
            ) is CreateExpenseResult.InvalidPayer
        )
        assertTrue(db.groupExpenseDao().getByFinanceId(finance.id).isEmpty())
    }

    @Test
    fun createExpense_rejectsInactiveBeneficiaryWithoutWriting() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        db.groupParticipantDao().update(participants[1].copy(isActive = false))

        val result = repository.createExpense(
            finance.id,
            expense(finance.id, participants[0].id, 100, SplitMethod.EQUAL),
            listOf(SplitShareInput(participants[1].id))
        )

        assertTrue(result is CreateExpenseResult.InvalidSplit)
        assertTrue(db.groupExpenseDao().getByFinanceId(finance.id).isEmpty())
    }

    @Test
    fun createExpense_rejectsInvalidAmountDescriptionDateAndSplit() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        val payer = participants[0].id
        val beneficiary = SplitShareInput(participants[1].id)

        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, payer, 0, SplitMethod.EQUAL),
                listOf(beneficiary)
            ) is CreateExpenseResult.InvalidAmount
        )
        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, payer, 100, SplitMethod.EQUAL).copy(description = "  "),
                listOf(beneficiary)
            ) is CreateExpenseResult.InvalidDescription
        )
        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, payer, 100, SplitMethod.EQUAL).copy(date = "not-a-date"),
                listOf(beneficiary)
            ) is CreateExpenseResult.InvalidDate
        )
        assertTrue(
            repository.createExpense(
                finance.id,
                expense(finance.id, payer, 100, SplitMethod.EXACT),
                listOf(SplitShareInput(participants[1].id, 99))
            ) is CreateExpenseResult.InvalidSplit
        )
        assertTrue(db.groupExpenseDao().getByFinanceId(finance.id).isEmpty())
    }

    @Test
    fun createExpense_rollsBackWhenShareInsertFails() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_expense_share BEFORE INSERT ON expense_shares " +
                "BEGIN SELECT RAISE(ABORT, 'forced failure'); END"
        )

        val result = repository.createExpense(
            finance.id,
            expense(finance.id, participants[0].id, 100, SplitMethod.EQUAL),
            listOf(SplitShareInput(participants[1].id))
        )

        assertTrue(result is CreateExpenseResult.StorageError)
        assertTrue(db.groupExpenseDao().getByFinanceId(finance.id).isEmpty())
    }

    @Test
    fun editExpense_recalculatesAndPreservesExpenseIdentityAndSettlements() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        val created = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 1_000, SplitMethod.EQUAL),
            participants.map { SplitShareInput(it.id) }
        )
        val settlementId = UUID.randomUUID().toString()
        val originalSettlement = Settlement(
            id = settlementId,
            financeId = finance.id,
            fromParticipantId = participants[1].id,
            toParticipantId = participants[0].id,
            amountCents = 100,
            createdAt = 1_000
        )
        db.settlementDao().insert(originalSettlement)

        val updated = created.copy(
            financeId = "not-the-original-group",
            payerId = participants[1].id,
            amountCents = 1_201,
            description = "  Cena actualizada  ",
            splitMethod = SplitMethod.EQUAL,
            createdAt = 999_999
        )
        val result = repository.editExpense(
            created.id,
            updated,
            participants.map { SplitShareInput(it.id) }
        )

        assertTrue(result is EditExpenseResult.Updated)
        val saved = (result as EditExpenseResult.Updated).expense
        assertEquals(created.id, saved.id)
        assertEquals(finance.id, saved.financeId)
        assertEquals(created.createdAt, saved.createdAt)
        assertEquals(participants[1].id, saved.payerId)
        assertEquals("Cena actualizada", saved.description)
        assertEquals(SplitMethod.EQUAL, saved.splitMethod)
        assertEquals(
            mapOf(participants[0].id to 600L, participants[1].id to 601L),
            db.groupExpenseDao().getSharesByExpenseId(created.id)
                .associate { it.participantId to it.amountCents }
        )
        assertEquals(originalSettlement, db.settlementDao().getById(settlementId))
    }

    @Test
    fun editExpense_preservesExactBeneficiariesAndInputValues() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis", "Marta")
        val created = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 1_000, SplitMethod.EXACT),
            listOf(
                SplitShareInput(participants[0].id, 600),
                SplitShareInput(participants[1].id, 400)
            )
        )

        val result = repository.editExpense(
            created.id,
            created.copy(payerId = participants[1].id),
            listOf(
                SplitShareInput(participants[0].id, 700),
                SplitShareInput(participants[2].id, 300)
            )
        )

        assertTrue(result is EditExpenseResult.Updated)
        val shares = db.groupExpenseDao().getSharesByExpenseId(created.id)
        assertEquals(
            mapOf(participants[0].id to 700L, participants[2].id to 300L),
            shares.associate { it.participantId to it.amountCents }
        )
        assertEquals(
            mapOf(participants[0].id to 700L, participants[2].id to 300L),
            shares.associate { it.participantId to it.inputValue }
        )
        assertEquals(
            mapOf(participants[0].id to true, participants[2].id to true),
            shares.associate { it.participantId to it.isBeneficiary }
        )
    }

    @Test
    fun editExpense_allowsPreviouslyAssignedInactiveParticipantButRejectsNewOne() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis", "Marta")
        val created = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 1_000, SplitMethod.EQUAL),
            listOf(SplitShareInput(participants[0].id), SplitShareInput(participants[1].id))
        )
        db.groupParticipantDao().update(participants[1].copy(isActive = false))
        db.groupParticipantDao().update(participants[2].copy(isActive = false))
        val sameInputs = listOf(
            SplitShareInput(participants[0].id),
            SplitShareInput(participants[1].id)
        )

        val retained = repository.editExpense(
            created.id,
            created.copy(amountCents = 1_200),
            sameInputs
        )
        assertTrue(retained is EditExpenseResult.Updated)
        assertEquals(
            EditExpenseResult.InvalidSplit,
            repository.editExpense(
                created.id,
                created.copy(amountCents = 1_500),
                listOf(
                    SplitShareInput(participants[0].id),
                    SplitShareInput(participants[2].id)
                )
            )
        )
        assertEquals(
            1_200L,
            db.groupExpenseDao().getById(created.id)?.amountCents
        )
    }

    @Test
    fun editExpense_rollsBackParentAndSharesWhenReplacementFails() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        val created = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 1_000, SplitMethod.EQUAL),
            participants.map { SplitShareInput(it.id) }
        )
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_replacement_share BEFORE INSERT ON expense_shares " +
                "BEGIN SELECT RAISE(ABORT, 'forced failure'); END"
        )

        val result = repository.editExpense(
            created.id,
            created.copy(amountCents = 2_000),
            participants.map { SplitShareInput(it.id) }
        )

        assertTrue(result is EditExpenseResult.StorageError)
        assertEquals(1_000L, db.groupExpenseDao().getById(created.id)?.amountCents)
        assertEquals(
            mapOf(participants[0].id to 500L, participants[1].id to 500L),
            db.groupExpenseDao().getSharesByExpenseId(created.id)
                .associate { it.participantId to it.amountCents }
        )
    }

    @Test
    fun editExpense_returnsNotFoundForUnknownExpense() = runBlocking {
        val result = repository.editExpense(
            "missing",
            expense("group", "payer", 100, SplitMethod.EQUAL),
            listOf(SplitShareInput("beneficiary"))
        )

        assertTrue(result is EditExpenseResult.NotFound)
    }

    @Test
    fun deleteExpense_removesSharesAndPreservesSettlementAndOtherExpense() = runBlocking {
        val (finance, participants) = createGroup("Ana", "Luis")
        val first = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 100, SplitMethod.EQUAL),
            participants.map { SplitShareInput(it.id) }
        )
        val second = createdExpense(
            finance.id,
            expense(finance.id, participants[0].id, 200, SplitMethod.EQUAL),
            participants.map { SplitShareInput(it.id) }
        )
        val settlementId = UUID.randomUUID().toString()
        val originalSettlement = Settlement(
            id = settlementId,
            financeId = finance.id,
            fromParticipantId = participants[1].id,
            toParticipantId = participants[0].id,
            amountCents = 50,
            createdAt = 1_000
        )
        db.settlementDao().insert(originalSettlement)

        assertTrue(repository.deleteExpense(first.id) is DeleteExpenseResult.Deleted)

        assertNull(db.groupExpenseDao().getById(first.id))
        assertTrue(db.groupExpenseDao().getSharesByExpenseId(first.id).isEmpty())
        assertEquals(second.id, db.groupExpenseDao().getById(second.id)?.id)
        assertEquals(originalSettlement, db.settlementDao().getById(settlementId))
    }

    @Test
    fun deleteExpense_returnsNotFoundForUnknownExpense() = runBlocking {
        assertTrue(repository.deleteExpense("missing") is DeleteExpenseResult.NotFound)
    }

    private suspend fun createGroup(vararg names: String): Pair<Finance, List<GroupParticipant>> {
        val result = repository.createGroup("Grupo", names.toList())
        assertTrue(result is CreateGroupResult.Created)
        val finance = (result as CreateGroupResult.Created).finance
        return finance to repository.observeParticipants(finance.id).first()
    }

    private suspend fun createdExpense(
        groupId: String,
        draft: SharedExpense,
        inputs: List<SplitShareInput>
    ): SharedExpense {
        val result = repository.createExpense(groupId, draft, inputs)
        assertTrue("Expected Created but got $result", result is CreateExpenseResult.Created)
        return (result as CreateExpenseResult.Created).expense
    }

    private fun expense(
        groupId: String,
        payerId: String,
        amountCents: Long,
        splitMethod: SplitMethod
    ) = SharedExpense(
        financeId = groupId,
        payerId = payerId,
        amountCents = amountCents,
        description = "Comida",
        date = "2026-12-01",
        splitMethod = splitMethod,
        createdAt = 1_000,
        updatedAt = 1_000
    )
}
