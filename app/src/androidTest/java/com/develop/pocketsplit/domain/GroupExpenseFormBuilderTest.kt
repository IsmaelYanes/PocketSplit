package com.develop.pocketsplit.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.model.SharedExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupExpenseFormBuilderTest {

    @Test
    fun equalSplitKeepsPayerOutsideTheBeneficiaries() {
        val result = GroupExpenseFormBuilder.build(form(SplitMethod.EQUAL))

        assertTrue(result is GroupExpenseFormResult.Valid)
        val valid = result as GroupExpenseFormResult.Valid
        assertEquals(listOf("ana", "luis"), valid.inputs.map { it.participantId })
        assertTrue(valid.inputs.all { it.value == null })
    }

    @Test
    fun exactSplitParsesCurrencyAmountsToCents() {
        val result = GroupExpenseFormBuilder.build(
            form(
                SplitMethod.EXACT,
                splitValues = mapOf("ana" to "5", "luis" to "5,01")
            )
        )

        assertTrue(result is GroupExpenseFormResult.Valid)
        assertEquals(
            listOf(500L, 501L),
            (result as GroupExpenseFormResult.Valid).inputs.map { it.value }
        )
    }

    @Test
    fun percentageSplitParsesTwoDecimalPercentagesToBasisPoints() {
        val result = GroupExpenseFormBuilder.build(
            form(
                SplitMethod.PERCENTAGE,
                splitValues = mapOf("ana" to "25,50", "luis" to "74,50")
            )
        )

        assertTrue(result is GroupExpenseFormResult.Valid)
        assertEquals(
            listOf(2_550L, 7_450L),
            (result as GroupExpenseFormResult.Valid).inputs.map { it.value }
        )
    }

    @Test
    fun quotasRequirePositiveWholeNumbers() {
        val result = GroupExpenseFormBuilder.build(
            form(
                SplitMethod.QUOTAS,
                splitValues = mapOf("ana" to "2", "luis" to "1")
            )
        )

        assertTrue(result is GroupExpenseFormResult.Valid)
        assertEquals(
            listOf(2L, 1L),
            (result as GroupExpenseFormResult.Valid).inputs.map { it.value }
        )
        assertEquals(
            GroupExpenseFormError.INVALID_SPLIT_VALUE,
            (GroupExpenseFormBuilder.build(
                form(
                    SplitMethod.QUOTAS,
                    splitValues = mapOf("ana" to "1.5", "luis" to "1")
                )
            ) as GroupExpenseFormResult.Invalid).error
        )
    }

    @Test
    fun exactSplitRejectsAmountsThatDoNotSumToTheExpense() {
        val result = GroupExpenseFormBuilder.build(
            form(
                SplitMethod.EXACT,
                splitValues = mapOf("ana" to "5", "luis" to "5")
            )
        )

        assertEquals(
            GroupExpenseFormError.INVALID_SPLIT_TOTAL,
            (result as GroupExpenseFormResult.Invalid).error
        )
    }

    @Test
    fun ambiguousLegacyEqualSplitRequiresPayerConfirmation() {
        val result = GroupExpenseFormBuilder.build(
            form(SplitMethod.EQUAL).copy(
                legacyAmbiguousPayerId = "payer"
            )
        )

        assertEquals(
            GroupExpenseFormError.LEGACY_BENEFICIARY_CONFIRMATION_REQUIRED,
            (result as GroupExpenseFormResult.Invalid).error
        )
    }

    @Test
    fun confirmedLegacyPayerExclusionAllowsChangingTheCurrentPayer() {
        val result = GroupExpenseFormBuilder.build(
            form(SplitMethod.EQUAL).copy(
                payerId = "new-payer",
                legacyAmbiguousPayerId = "old-payer",
                legacyPayerBeneficiaryIncluded = false
            )
        )

        assertTrue(result is GroupExpenseFormResult.Valid)
    }

    @Test
    fun editingPreservesExpenseIdentityAndSplitValues() {
        val original = SharedExpense(
            id = "expense-id",
            financeId = "group-id",
            payerId = "payer",
            amountCents = 1_001,
            description = "Cena",
            date = "2026-12-01",
            splitMethod = SplitMethod.EXACT,
            createdAt = 123L,
            updatedAt = 456L
        )
        val result = GroupExpenseFormBuilder.build(
            form(
                SplitMethod.EXACT,
                splitValues = mapOf("ana" to "2", "luis" to "8,01")
            ).copy(existingExpense = original)
        )

        assertTrue(result is GroupExpenseFormResult.Valid)
        val valid = result as GroupExpenseFormResult.Valid
        assertEquals("expense-id", valid.expense.id)
        assertEquals(123L, valid.expense.createdAt)
        assertEquals(SplitMethod.EXACT, valid.expense.splitMethod)
        assertEquals(listOf(200L, 801L), valid.inputs.map { it.value })
    }

    private fun form(
        method: SplitMethod,
        splitValues: Map<String, String> = emptyMap()
    ) = GroupExpenseFormData(
        groupId = "group-id",
        amountText = "10,01",
        description = "  Cena  ",
        date = "2026-12-01",
        payerId = "payer",
        splitMethod = method,
        beneficiaryIds = listOf("ana", "luis"),
        splitValues = splitValues
    )
}
