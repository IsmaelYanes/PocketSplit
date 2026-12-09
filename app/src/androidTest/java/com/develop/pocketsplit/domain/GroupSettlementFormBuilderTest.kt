package com.develop.pocketsplit.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupSettlementFormBuilderTest {

    @Test
    fun parsesCommaDecimalAmountIntoExactCents() {
        val result = GroupSettlementFormBuilder.build(
            GroupSettlementFormData(
                groupId = "group",
                fromParticipantId = "debtor",
                toParticipantId = "creditor",
                amountText = "12,34"
            )
        )

        assertEquals(
            GroupSettlementDraft("debtor", "creditor", 1_234),
            (result as GroupSettlementFormResult.Valid).draft
        )
    }

    @Test
    fun acceptsAmountsUpToTheLargestRepresentableCentsValue() {
        val result = GroupSettlementFormBuilder.build(
            GroupSettlementFormData(
                groupId = "group",
                fromParticipantId = "debtor",
                toParticipantId = "creditor",
                amountText = "92233720368547758.07"
            )
        )

        assertEquals(
            Long.MAX_VALUE,
            (result as GroupSettlementFormResult.Valid).draft.amountCents
        )
    }

    @Test
    fun rejectsMissingGroupOrParticipantsAndSelfPayments() {
        val form = GroupSettlementFormData("group", "debtor", "creditor", "1.00")

        assertInvalid(form.copy(groupId = ""), GroupSettlementFormError.INVALID_GROUP)
        assertInvalid(
            form.copy(fromParticipantId = ""),
            GroupSettlementFormError.INVALID_PARTICIPANTS
        )
        assertInvalid(
            form.copy(toParticipantId = "debtor"),
            GroupSettlementFormError.INVALID_PARTICIPANTS
        )
    }

    @Test
    fun rejectsNonPositiveMalformedAndOverflowingAmounts() {
        val form = GroupSettlementFormData("group", "debtor", "creditor", "1.00")

        listOf("", "0", "-1", "1.001", "92233720368547758.08").forEach { amount ->
            assertInvalid(
                form.copy(amountText = amount),
                GroupSettlementFormError.INVALID_AMOUNT
            )
        }
    }

    private fun assertInvalid(
        form: GroupSettlementFormData,
        expected: GroupSettlementFormError
    ) {
        val result = GroupSettlementFormBuilder.build(form)
        assertTrue(result is GroupSettlementFormResult.Invalid)
        assertEquals(expected, (result as GroupSettlementFormResult.Invalid).error)
    }
}
