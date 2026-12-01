package com.develop.pocketsplit.domain

import java.math.BigInteger

enum class SplitMethod {
    EQUAL,
    EXACT,
    PERCENTAGE,
    QUOTAS
}

data class SplitShareInput(
    val participantId: String,
    val value: Long? = null
)

enum class AllocationError {
    INVALID_TOTAL,
    INVALID_PAYER,
    NO_BENEFICIARIES,
    INVALID_PARTICIPANT,
    DUPLICATE_PARTICIPANT,
    INVALID_INPUT,
    INVALID_SPLIT,
    OVERFLOW
}

sealed class AllocationResult {
    data class Success(val amountsCents: Map<String, Long>) : AllocationResult()
    data class Failure(val error: AllocationError) : AllocationResult()
}

object GroupExpenseAllocator {
    private val percentageTotal = BigInteger.valueOf(10_000)

    fun allocate(
        totalCents: Long,
        payerId: String,
        method: SplitMethod,
        beneficiaries: List<SplitShareInput>
    ): AllocationResult {
        if (totalCents <= 0) return AllocationResult.Failure(AllocationError.INVALID_TOTAL)
        if (payerId.isBlank()) return AllocationResult.Failure(AllocationError.INVALID_PAYER)
        if (beneficiaries.isEmpty()) {
            return AllocationResult.Failure(AllocationError.NO_BENEFICIARIES)
        }
        if (beneficiaries.any { it.participantId.isBlank() }) {
            return AllocationResult.Failure(AllocationError.INVALID_PARTICIPANT)
        }
        if (beneficiaries.map { it.participantId }.distinct().size != beneficiaries.size) {
            return AllocationResult.Failure(AllocationError.DUPLICATE_PARTICIPANT)
        }

        val values = beneficiaries.map { it.value }
        when (method) {
            SplitMethod.EQUAL -> {
                if (values.any { it != null }) {
                    return AllocationResult.Failure(AllocationError.INVALID_INPUT)
                }
            }

            SplitMethod.EXACT -> {
                if (values.any { it == null || it < 0 }) {
                    return AllocationResult.Failure(AllocationError.INVALID_INPUT)
                }
                val sum = values.fold(BigInteger.ZERO) { total, value ->
                    total + BigInteger.valueOf(value!!)
                }
                if (sum != BigInteger.valueOf(totalCents)) {
                    return AllocationResult.Failure(AllocationError.INVALID_SPLIT)
                }
            }

            SplitMethod.PERCENTAGE -> {
                if (values.any { it == null || it < 0 }) {
                    return AllocationResult.Failure(AllocationError.INVALID_INPUT)
                }
                val sum = values.fold(BigInteger.ZERO) { total, value ->
                    total + BigInteger.valueOf(value!!)
                }
                if (sum != percentageTotal) {
                    return AllocationResult.Failure(AllocationError.INVALID_SPLIT)
                }
            }

            SplitMethod.QUOTAS -> {
                if (values.any { it == null || it <= 0 }) {
                    return AllocationResult.Failure(AllocationError.INVALID_INPUT)
                }
            }
        }

        return try {
            val total = BigInteger.valueOf(totalCents)
            val allocations = when (method) {
                SplitMethod.EQUAL -> {
                    val amountPerBeneficiary =
                        total.divide(BigInteger.valueOf(beneficiaries.size.toLong()))
                    beneficiaries.associateTo(linkedMapOf()) {
                        it.participantId to amountPerBeneficiary
                    }
                }

                SplitMethod.EXACT -> beneficiaries.associateTo(linkedMapOf()) {
                    it.participantId to BigInteger.valueOf(checkNotNull(it.value))
                }

                SplitMethod.PERCENTAGE -> beneficiaries.associateTo(linkedMapOf()) {
                    val basisPoints = BigInteger.valueOf(checkNotNull(it.value))
                    it.participantId to total.multiply(basisPoints).divide(percentageTotal)
                }

                SplitMethod.QUOTAS -> {
                    val totalQuotas = beneficiaries.fold(BigInteger.ZERO) { sum, input ->
                        sum + BigInteger.valueOf(checkNotNull(input.value))
                    }
                    beneficiaries.associateTo(linkedMapOf()) {
                        val quota = BigInteger.valueOf(checkNotNull(it.value))
                        it.participantId to total.multiply(quota).divide(totalQuotas)
                    }
                }
            }

            val assignedBeforeRemainder = allocations.values.fold(BigInteger.ZERO, BigInteger::add)
            val remainder = total - assignedBeforeRemainder
            if (remainder.signum() < 0) {
                return AllocationResult.Failure(AllocationError.INVALID_SPLIT)
            }
            if (remainder.signum() > 0) {
                allocations[payerId] = (allocations[payerId] ?: BigInteger.ZERO) + remainder
            }

            val amountsCents = allocations.mapValues { (_, amount) -> amount.longValueExact() }
            val finalTotal = amountsCents.values.fold(BigInteger.ZERO) { sum, amount ->
                sum + BigInteger.valueOf(amount)
            }
            if (finalTotal != total) {
                return AllocationResult.Failure(AllocationError.INVALID_SPLIT)
            }

            AllocationResult.Success(amountsCents)
        } catch (_: ArithmeticException) {
            AllocationResult.Failure(AllocationError.OVERFLOW)
        }
    }
}
