package com.develop.pocketsplit.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupExpenseAllocatorTest {

    @Test
    fun equalSplitAssignsRemainingCentToPayerAmongBeneficiaries() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.EQUAL,
            beneficiaries = listOf(
                SplitShareInput("a"),
                SplitShareInput("b"),
                SplitShareInput("c")
            )
        )

        assertEquals(mapOf("a" to 334L, "b" to 333L, "c" to 333L), result.allocations())
    }

    @Test
    fun equalSplitAssignsRemainingCentToPayerOutsideBeneficiaries() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "payer",
            method = SplitMethod.EQUAL,
            beneficiaries = listOf(
                SplitShareInput("a"),
                SplitShareInput("b"),
                SplitShareInput("c")
            )
        )

        assertEquals(
            mapOf("a" to 333L, "b" to 333L, "c" to 333L, "payer" to 1L),
            result.allocations()
        )
    }

    @Test
    fun exactSplitRequiresAmountsToMatchTotal() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.EXACT,
            beneficiaries = listOf(
                SplitShareInput("a", 500),
                SplitShareInput("b", 500)
            )
        )

        assertEquals(mapOf("a" to 500L, "b" to 500L), result.allocations())
    }

    @Test
    fun exactSplitRejectsMismatchedAmounts() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.EXACT,
            beneficiaries = listOf(
                SplitShareInput("a", 500),
                SplitShareInput("b", 499)
            )
        )

        assertFailure(AllocationError.INVALID_SPLIT, result)
    }

    @Test
    fun percentageSplitAcceptsTwoDecimalPlacesAndAssignsRemainderToPayer() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.PERCENTAGE,
            beneficiaries = listOf(
                SplitShareInput("a", 3_333),
                SplitShareInput("b", 3_333),
                SplitShareInput("c", 3_334)
            )
        )

        assertEquals(mapOf("a" to 334L, "b" to 333L, "c" to 333L), result.allocations())
    }

    @Test
    fun percentageSplitRejectsTotalOtherThanOneHundredPercent() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.PERCENTAGE,
            beneficiaries = listOf(
                SplitShareInput("a", 5_000),
                SplitShareInput("b", 4_999)
            )
        )

        assertFailure(AllocationError.INVALID_SPLIT, result)
    }

    @Test
    fun quotaSplitUsesIntegerWeightsAndAssignsRemainderToPayer() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 1_000,
            payerId = "a",
            method = SplitMethod.QUOTAS,
            beneficiaries = listOf(
                SplitShareInput("a", 1),
                SplitShareInput("b", 2)
            )
        )

        assertEquals(mapOf("a" to 334L, "b" to 666L), result.allocations())
    }

    @Test
    fun allocatorRejectsInvalidParticipantsValuesAndTotals() {
        assertFailure(
            AllocationError.DUPLICATE_PARTICIPANT,
            GroupExpenseAllocator.allocate(
                100,
                "a",
                SplitMethod.EQUAL,
                listOf(SplitShareInput("a"), SplitShareInput("a"))
            )
        )
        assertFailure(
            AllocationError.NO_BENEFICIARIES,
            GroupExpenseAllocator.allocate(100, "a", SplitMethod.EQUAL, emptyList())
        )
        assertFailure(
            AllocationError.INVALID_INPUT,
            GroupExpenseAllocator.allocate(
                100,
                "a",
                SplitMethod.QUOTAS,
                listOf(SplitShareInput("a", 0))
            )
        )
        assertFailure(
            AllocationError.INVALID_TOTAL,
            GroupExpenseAllocator.allocate(
                0,
                "a",
                SplitMethod.EQUAL,
                listOf(SplitShareInput("a"))
            )
        )
        assertFailure(
            AllocationError.INVALID_PAYER,
            GroupExpenseAllocator.allocate(
                100,
                " ",
                SplitMethod.EQUAL,
                listOf(SplitShareInput("a"))
            )
        )
        assertFailure(
            AllocationError.INVALID_PARTICIPANT,
            GroupExpenseAllocator.allocate(
                100,
                "a",
                SplitMethod.EQUAL,
                listOf(SplitShareInput(" "))
            )
        )
        assertFailure(
            AllocationError.INVALID_INPUT,
            GroupExpenseAllocator.allocate(
                100,
                "a",
                SplitMethod.EXACT,
                listOf(SplitShareInput("a", -1))
            )
        )
    }

    @Test
    fun maximumLongAmountDoesNotWrapAround() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = Long.MAX_VALUE,
            payerId = "payer",
            method = SplitMethod.QUOTAS,
            beneficiaries = listOf(
                SplitShareInput("a", 1),
                SplitShareInput("b", 1)
            )
        )

        assertEquals(
            mapOf(
                "a" to 4_611_686_018_427_387_903L,
                "b" to 4_611_686_018_427_387_903L,
                "payer" to 1L
            ),
            result.allocations()
        )
    }

    @Test
    fun largeQuotaWeightsDoNotOverflowIntermediateSumsOrProducts() {
        val result = GroupExpenseAllocator.allocate(
            totalCents = 100,
            payerId = "payer",
            method = SplitMethod.QUOTAS,
            beneficiaries = listOf(
                SplitShareInput("a", Long.MAX_VALUE),
                SplitShareInput("b", Long.MAX_VALUE)
            )
        )

        assertEquals(mapOf("a" to 50L, "b" to 50L), result.allocations())
    }

    private fun AllocationResult.allocations(): Map<String, Long> {
        val success = this as? AllocationResult.Success
        assertNotNull("Expected allocation success, got $this", success)
        return success!!.amountsCents
    }

    private fun assertFailure(expected: AllocationError, result: AllocationResult) {
        val failure = result as? AllocationResult.Failure
        assertNotNull("Expected $expected, got $result", failure)
        assertEquals(expected, failure!!.error)
    }
}
