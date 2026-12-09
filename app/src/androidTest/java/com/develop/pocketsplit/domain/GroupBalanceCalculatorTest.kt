package com.develop.pocketsplit.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupBalanceCalculatorTest {

    @Test
    fun calculatesNetBalancesAndSuggestionForSharedExpense() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(expense("expense", "a", 1_000)),
            shares = listOf(share("expense", "a", 500), share("expense", "b", 500))
        ).success()

        assertEquals(mapOf("a" to 500L, "b" to -500L), result.balance.balancesCents)
        assertEquals(
            listOf(SettlementSuggestion("b", "a", 500)),
            result.balance.suggestions
        )
    }

    @Test
    fun partialSettlementReducesDebt() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(expense("expense", "a", 1_000)),
            shares = listOf(share("expense", "a", 500), share("expense", "b", 500)),
            settlements = listOf(settlement("b", "a", 200))
        ).success()

        assertEquals(mapOf("a" to 300L, "b" to -300L), result.balance.balancesCents)
        assertEquals(listOf(SettlementSuggestion("b", "a", 300)), result.balance.suggestions)
    }

    @Test
    fun overpaymentReversesWhoHasCredit() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(expense("expense", "a", 1_000)),
            shares = listOf(share("expense", "a", 500), share("expense", "b", 500)),
            settlements = listOf(settlement("b", "a", 600))
        ).success()

        assertEquals(mapOf("a" to -100L, "b" to 100L), result.balance.balancesCents)
        assertEquals(listOf(SettlementSuggestion("a", "b", 100)), result.balance.suggestions)
    }

    @Test
    fun voidedSettlementDoesNotAffectBalance() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(expense("expense", "a", 1_000)),
            shares = listOf(share("expense", "a", 500), share("expense", "b", 500)),
            settlements = listOf(settlement("b", "a", 200, voidedAt = 2_000))
        ).success()

        assertEquals(mapOf("a" to 500L, "b" to -500L), result.balance.balancesCents)
    }

    @Test
    fun suggestionsSettleSeveralDebtorsAndCredits() {
        val result = calculate(
            participants = listOf("a", "b", "c"),
            expenses = listOf(expense("expense", "a", 900)),
            shares = listOf(
                share("expense", "a", 300),
                share("expense", "b", 300),
                share("expense", "c", 300)
            )
        ).success()

        assertEquals(
            mapOf("a" to 600L, "b" to -300L, "c" to -300L),
            result.balance.balancesCents
        )
        assertEquals(
            listOf(
                SettlementSuggestion("b", "a", 300),
                SettlementSuggestion("c", "a", 300)
            ),
            result.balance.suggestions
        )
        val settledBalances = result.balance.balancesCents.toMutableMap()
        result.balance.suggestions.forEach { suggestion ->
            settledBalances[suggestion.fromParticipantId] =
                settledBalances.getValue(suggestion.fromParticipantId) + suggestion.amountCents
            settledBalances[suggestion.toParticipantId] =
                settledBalances.getValue(suggestion.toParticipantId) - suggestion.amountCents
        }
        assertTrue(settledBalances.values.all { it == 0L })
    }

    @Test
    fun zeroBalancesHaveNoSuggestions() {
        val result = calculate(participants = listOf("a", "b")).success()

        assertEquals(mapOf("a" to 0L, "b" to 0L), result.balance.balancesCents)
        assertTrue(result.balance.suggestions.isEmpty())
    }

    @Test
    fun reportsOverflowInsteadOfWrappingBalances() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(
                expense("first", "a", Long.MAX_VALUE),
                expense("second", "a", Long.MAX_VALUE)
            ),
            shares = listOf(
                share("first", "b", Long.MAX_VALUE),
                share("second", "b", Long.MAX_VALUE)
            )
        )

        assertEquals(
            BalanceCalculationError.OVERFLOW,
            (result as GroupBalanceResult.Failure).error
        )
    }

    @Test
    fun rejectsExpenseWhoseSharesDoNotMatchTotal() {
        val result = calculate(
            participants = listOf("a", "b"),
            expenses = listOf(expense("expense", "a", 1_000)),
            shares = listOf(share("expense", "a", 500), share("expense", "b", 499))
        )

        assertEquals(
            BalanceCalculationError.INVALID_DATA,
            (result as GroupBalanceResult.Failure).error
        )
    }

    @Test
    fun rejectsSettlementForUnknownParticipant() {
        val result = calculate(
            participants = listOf("a", "b"),
            settlements = listOf(settlement("unknown", "a", 100))
        )

        assertEquals(
            BalanceCalculationError.INVALID_DATA,
            (result as GroupBalanceResult.Failure).error
        )
    }

    private fun calculate(
        participants: List<String>,
        expenses: List<SharedExpense> = emptyList(),
        shares: List<ExpenseShare> = emptyList(),
        settlements: List<Settlement> = emptyList()
    ) = GroupBalanceCalculator.calculate(
        groupId = groupId,
        participants = participants.map(::participant),
        expenses = expenses,
        shares = shares,
        settlements = settlements
    )

    private fun participant(id: String) = GroupParticipant(
        id = id,
        financeId = groupId,
        name = id,
        nameKey = id
    )

    private fun expense(id: String, payerId: String, amountCents: Long) = SharedExpense(
        id = id,
        financeId = groupId,
        payerId = payerId,
        amountCents = amountCents,
        description = "Comida",
        splitMethod = SplitMethod.EQUAL
    )

    private fun share(expenseId: String, participantId: String, amountCents: Long) =
        ExpenseShare(expenseId, participantId, amountCents, null)

    private fun settlement(
        fromId: String,
        toId: String,
        amountCents: Long,
        voidedAt: Long? = null
    ) = Settlement(
        financeId = groupId,
        fromParticipantId = fromId,
        toParticipantId = toId,
        amountCents = amountCents,
        voidedAt = voidedAt
    )

    private fun GroupBalanceResult.success(): GroupBalanceResult.Success {
        assertTrue("Expected success but got $this", this is GroupBalanceResult.Success)
        return this as GroupBalanceResult.Success
    }

    private companion object {
        const val groupId = "group"
    }
}
