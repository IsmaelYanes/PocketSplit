package com.develop.pocketsplit.domain

import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import java.math.BigInteger

enum class BalanceCalculationError {
    INVALID_DATA,
    OVERFLOW
}

data class SettlementSuggestion(
    val fromParticipantId: String,
    val toParticipantId: String,
    val amountCents: Long
)

data class GroupBalance(
    val balancesCents: Map<String, Long>,
    val suggestions: List<SettlementSuggestion>
)

data class GroupOverview(
    val finance: Finance,
    val participants: List<GroupParticipant>,
    val expenses: List<SharedExpense>,
    val settlements: List<Settlement>,
    val balancesCents: Map<String, Long>,
    val suggestions: List<SettlementSuggestion>
)

sealed interface GroupBalanceResult {
    data class Success(val balance: GroupBalance) : GroupBalanceResult
    data class Failure(val error: BalanceCalculationError) : GroupBalanceResult
}

object GroupBalanceCalculator {
    private val zero = BigInteger.ZERO

    fun calculate(
        groupId: String,
        participants: List<GroupParticipant>,
        expenses: List<SharedExpense>,
        shares: List<ExpenseShare>,
        settlements: List<Settlement>
    ): GroupBalanceResult {
        val participantIds = participants.map { it.id }
        if (groupId.isBlank() ||
            participants.isEmpty() ||
            participantIds.distinct().size != participantIds.size ||
            participants.any { it.id.isBlank() || it.financeId != groupId }
        ) {
            return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
        }

        val participantIdSet = participantIds.toSet()
        val expensesById = expenses.associateBy { it.id }
        if (expensesById.size != expenses.size) {
            return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
        }

        val sharesByExpense = shares.groupBy { it.expenseId }
        if (shares.any { it.expenseId !in expensesById || it.participantId !in participantIdSet || it.amountCents < 0 } ||
            shares.map { it.expenseId to it.participantId }.distinct().size != shares.size
        ) {
            return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
        }

        val balances = participantIds.associateWithTo(linkedMapOf()) { zero }
        expenses.forEach { expense ->
            if (expense.financeId != groupId ||
                expense.id.isBlank() ||
                expense.amountCents <= 0 ||
                expense.payerId !in participantIdSet
            ) {
                return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
            }

            val expenseShares = sharesByExpense[expense.id].orEmpty()
            val assignedTotal = expenseShares.fold(zero) { total, share ->
                total + BigInteger.valueOf(share.amountCents)
            }
            if (expenseShares.isEmpty() ||
                assignedTotal != BigInteger.valueOf(expense.amountCents)
            ) {
                return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
            }

            balances[expense.payerId] =
                balances.getValue(expense.payerId) + BigInteger.valueOf(expense.amountCents)
            expenseShares.forEach { share ->
                balances[share.participantId] =
                    balances.getValue(share.participantId) - BigInteger.valueOf(share.amountCents)
            }
        }

        settlements.forEach { settlement ->
            if (settlement.financeId != groupId ||
                settlement.amountCents <= 0 ||
                settlement.fromParticipantId == settlement.toParticipantId ||
                settlement.fromParticipantId !in participantIdSet ||
                settlement.toParticipantId !in participantIdSet
            ) {
                return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
            }
            if (settlement.voidedAt == null) {
                val amount = BigInteger.valueOf(settlement.amountCents)
                balances[settlement.fromParticipantId] =
                    balances.getValue(settlement.fromParticipantId) + amount
                balances[settlement.toParticipantId] =
                    balances.getValue(settlement.toParticipantId) - amount
            }
        }

        if (balances.values.fold(zero, BigInteger::add) != zero) {
            return GroupBalanceResult.Failure(BalanceCalculationError.INVALID_DATA)
        }

        return try {
            val balancesCents = balances.mapValues { (_, balance) -> balance.longValueExact() }
            val suggestions = suggestionsFor(balances)
            GroupBalanceResult.Success(
                GroupBalance(
                    balancesCents = balancesCents,
                    suggestions = suggestions
                )
            )
        } catch (_: ArithmeticException) {
            GroupBalanceResult.Failure(BalanceCalculationError.OVERFLOW)
        }
    }

    private fun suggestionsFor(
        balances: Map<String, BigInteger>
    ): List<SettlementSuggestion> {
        val debtors = balances.filterValues { it.signum() < 0 }
            .map { (id, balance) -> MutableBalance(id, balance.negate()) }
        val creditors = balances.filterValues { it.signum() > 0 }
            .map { (id, balance) -> MutableBalance(id, balance) }
        val suggestions = mutableListOf<SettlementSuggestion>()
        var debtorIndex = 0
        var creditorIndex = 0

        while (debtorIndex < debtors.size && creditorIndex < creditors.size) {
            val debtor = debtors[debtorIndex]
            val creditor = creditors[creditorIndex]
            val amount = debtor.remaining.min(creditor.remaining)
            suggestions += SettlementSuggestion(
                fromParticipantId = debtor.participantId,
                toParticipantId = creditor.participantId,
                amountCents = amount.longValueExact()
            )
            debtor.remaining -= amount
            creditor.remaining -= amount
            if (debtor.remaining == zero) debtorIndex++
            if (creditor.remaining == zero) creditorIndex++
        }

        if (debtorIndex != debtors.size || creditorIndex != creditors.size) {
            throw ArithmeticException("Balances do not settle to zero")
        }
        return suggestions
    }

    private data class MutableBalance(
        val participantId: String,
        var remaining: BigInteger
    )
}
