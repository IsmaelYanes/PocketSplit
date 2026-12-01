package com.develop.pocketsplit.domain

import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.util.EuroAmountParser
import java.math.BigInteger
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

data class GroupExpenseFormData(
    val groupId: String,
    val amountText: String,
    val description: String,
    val date: String,
    val payerId: String,
    val splitMethod: SplitMethod,
    val beneficiaryIds: List<String>,
    val splitValues: Map<String, String> = emptyMap(),
    val legacyAmbiguousPayerId: String? = null,
    val legacyPayerBeneficiaryIncluded: Boolean? = null,
    val existingExpense: SharedExpense? = null
)

enum class GroupExpenseFormError {
    INVALID_GROUP,
    INVALID_AMOUNT,
    DESCRIPTION_REQUIRED,
    INVALID_DATE,
    PAYER_REQUIRED,
    NO_BENEFICIARIES,
    INVALID_BENEFICIARIES,
    INVALID_SPLIT_VALUE,
    INVALID_SPLIT_TOTAL,
    LEGACY_BENEFICIARY_CONFIRMATION_REQUIRED
}

sealed interface GroupExpenseFormResult {
    data class Valid(
        val expense: SharedExpense,
        val inputs: List<SplitShareInput>
    ) : GroupExpenseFormResult

    data class Invalid(val error: GroupExpenseFormError) : GroupExpenseFormResult
}

object GroupExpenseFormBuilder {
    private val percentageTotal = BigInteger.valueOf(10_000)
    private val wholeNumberPattern = Regex("[0-9]+")

    fun build(form: GroupExpenseFormData): GroupExpenseFormResult {
        if (form.groupId.isBlank()) return invalid(GroupExpenseFormError.INVALID_GROUP)

        val amountCents = EuroAmountParser.parseToCents(form.amountText)
            ?.takeIf { it > 0 }
            ?: return invalid(GroupExpenseFormError.INVALID_AMOUNT)

        val description = form.description.trim()
        if (description.isEmpty()) {
            return invalid(GroupExpenseFormError.DESCRIPTION_REQUIRED)
        }

        val date = try {
            LocalDate.parse(form.date.trim()).toString()
        } catch (_: DateTimeParseException) {
            return invalid(GroupExpenseFormError.INVALID_DATE)
        }

        if (form.payerId.isBlank()) return invalid(GroupExpenseFormError.PAYER_REQUIRED)
        if (form.beneficiaryIds.isEmpty()) {
            return invalid(GroupExpenseFormError.NO_BENEFICIARIES)
        }
        if (form.beneficiaryIds.any(String::isBlank) ||
            form.beneficiaryIds.distinct().size != form.beneficiaryIds.size
        ) {
            return invalid(GroupExpenseFormError.INVALID_BENEFICIARIES)
        }
        if (form.legacyAmbiguousPayerId != null &&
            (form.legacyPayerBeneficiaryIncluded == null ||
                form.legacyPayerBeneficiaryIncluded !=
                (form.legacyAmbiguousPayerId in form.beneficiaryIds))
        ) {
            return invalid(
                GroupExpenseFormError.LEGACY_BENEFICIARY_CONFIRMATION_REQUIRED
            )
        }

        val inputs = when (form.splitMethod) {
            SplitMethod.EQUAL -> form.beneficiaryIds.map { SplitShareInput(it) }
            SplitMethod.EXACT,
            SplitMethod.PERCENTAGE -> form.beneficiaryIds.map { participantId ->
                val valueText = form.splitValues[participantId]
                    ?.takeIf { it.isNotBlank() }
                    ?: return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                val value = EuroAmountParser.parseToCents(valueText)
                    ?: return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                if (form.splitMethod == SplitMethod.PERCENTAGE && value > 10_000) {
                    return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                }
                SplitShareInput(participantId, value)
            }

            SplitMethod.QUOTAS -> form.beneficiaryIds.map { participantId ->
                val valueText = form.splitValues[participantId]?.trim()
                    ?: return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                if (!wholeNumberPattern.matches(valueText)) {
                    return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                }
                val value = valueText.toLongOrNull()
                    ?.takeIf { it > 0 }
                    ?: return invalid(GroupExpenseFormError.INVALID_SPLIT_VALUE)
                SplitShareInput(participantId, value)
            }
        }

        if (form.splitMethod == SplitMethod.EXACT) {
            val splitTotal = inputs.fold(BigInteger.ZERO) { total, input ->
                total + BigInteger.valueOf(checkNotNull(input.value))
            }
            if (splitTotal != BigInteger.valueOf(amountCents)) {
                return invalid(GroupExpenseFormError.INVALID_SPLIT_TOTAL)
            }
        }
        if (form.splitMethod == SplitMethod.PERCENTAGE) {
            val splitTotal = inputs.fold(BigInteger.ZERO) { total, input ->
                total + BigInteger.valueOf(checkNotNull(input.value))
            }
            if (splitTotal != percentageTotal) {
                return invalid(GroupExpenseFormError.INVALID_SPLIT_TOTAL)
            }
        }

        val now = System.currentTimeMillis()
        val original = form.existingExpense
        return GroupExpenseFormResult.Valid(
            expense = SharedExpense(
                id = original?.id ?: UUID.randomUUID().toString(),
                financeId = form.groupId,
                payerId = form.payerId,
                amountCents = amountCents,
                description = description,
                date = date,
                splitMethod = form.splitMethod,
                createdAt = original?.createdAt ?: now,
                updatedAt = now
            ),
            inputs = inputs
        )
    }

    private fun invalid(error: GroupExpenseFormError) =
        GroupExpenseFormResult.Invalid(error)
}
