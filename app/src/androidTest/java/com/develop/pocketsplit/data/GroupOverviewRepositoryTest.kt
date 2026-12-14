package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.CreateGroupResult
import com.develop.pocketsplit.data.repository.CreateExpenseResult
import com.develop.pocketsplit.data.repository.GroupOverviewResult
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.RecordSettlementResult
import com.develop.pocketsplit.data.repository.VoidSettlementResult
import com.develop.pocketsplit.domain.BalanceCalculationError
import com.develop.pocketsplit.domain.SettlementSuggestion
import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.domain.SplitShareInput
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.SharedExpense
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupOverviewRepositoryTest {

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
    fun observeOverview_emitsNotFoundForMissingOrPersonalFinance() = runBlocking {
        assertTrue(repository.observeOverview("missing").first() is GroupOverviewResult.NotFound)

        val personal = Finance(name = "Personal")
        db.financeDao().insert(personal)
        assertTrue(
            repository.observeOverview(personal.id).first() is GroupOverviewResult.NotFound
        )
    }

    @Test
    fun observeOverview_combinesBalancesSuggestionsAndSettlementHistory() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        val expense = SharedExpense(
            financeId = groupId,
            payerId = participants[0].id,
            amountCents = 1_000,
            description = "Comida",
            date = "2026-12-01",
            splitMethod = SplitMethod.EQUAL
        )
        val created = repository.createExpense(
            groupId,
            expense,
            participants.map { SplitShareInput(it.id) }
        )
        assertTrue(created is CreateExpenseResult.Created)

        val results = Channel<GroupOverviewResult>(Channel.UNLIMITED)
        val observation = launch {
            repository.observeOverview(groupId).collect { results.send(it) }
        }
        try {
            val initial = withTimeout(5_000) {
                results.receive() as GroupOverviewResult.Available
            }.overview
            assertEquals(
                mapOf(participants[0].id to 500L, participants[1].id to -500L),
                initial.balancesCents
            )

            assertTrue(
                repository.recordSettlement(
                    groupId,
                    participants[1].id,
                    participants[0].id,
                    200
                ) is RecordSettlementResult.Recorded
            )

            val overview = withTimeout(5_000) {
                results.receive() as GroupOverviewResult.Available
            }.overview

            assertEquals(
                mapOf(participants[0].id to 300L, participants[1].id to -300L),
                overview.balancesCents
            )
            assertEquals(
                listOf(SettlementSuggestion(participants[1].id, participants[0].id, 300)),
                overview.suggestions
            )
            assertEquals(1, overview.expenses.size)
            assertEquals(1, overview.settlements.size)

            val settlementId = overview.settlements.single().id
            assertTrue(repository.voidSettlement(settlementId) is VoidSettlementResult.Voided)
            val afterVoid = withTimeout(5_000) {
                results.receive() as GroupOverviewResult.Available
            }.overview
            assertEquals(
                mapOf(participants[0].id to 500L, participants[1].id to -500L),
                afterVoid.balancesCents
            )
            assertEquals(1, afterVoid.settlements.size)
            assertTrue(afterVoid.settlements.single().voidedAt != null)
        } finally {
            observation.cancelAndJoin()
            results.close()
        }
    }

    @Test
    fun observeOverview_reportsInvalidStoredAllocationInsteadOfBalances() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        val expense = SharedExpense(
            financeId = groupId,
            payerId = participants[0].id,
            amountCents = 1_000,
            description = "Comida",
            splitMethod = SplitMethod.EQUAL
        )
        db.groupExpenseDao().insert(expense)
        db.groupExpenseDao().insertShares(
            listOf(ExpenseShare(expense.id, participants[1].id, 999, null))
        )

        val result = repository.observeOverview(groupId).first()

        assertEquals(
            GroupOverviewResult.CalculationError(BalanceCalculationError.INVALID_DATA),
            result
        )
    }

    private suspend fun createGroup(vararg names: String): Pair<String, List<GroupParticipant>> {
        val result = repository.createGroup("Grupo", names.toList())
        assertTrue(result is CreateGroupResult.Created)
        val groupId = (result as CreateGroupResult.Created).finance.id
        return groupId to repository.observeParticipants(groupId).first()
    }
}
