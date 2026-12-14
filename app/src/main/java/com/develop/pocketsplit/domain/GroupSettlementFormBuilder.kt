package com.develop.pocketsplit.domain

import com.develop.pocketsplit.util.EuroAmountParser

data class GroupSettlementFormData(
    val groupId: String,
    val fromParticipantId: String,
    val toParticipantId: String,
    val amountText: String
)

data class GroupSettlementDraft(
    val fromParticipantId: String,
    val toParticipantId: String,
    val amountCents: Long
)

enum class GroupSettlementFormError {
    INVALID_GROUP,
    INVALID_PARTICIPANTS,
    INVALID_AMOUNT
}

sealed interface GroupSettlementFormResult {
    data class Valid(val draft: GroupSettlementDraft) : GroupSettlementFormResult
    data class Invalid(val error: GroupSettlementFormError) : GroupSettlementFormResult
}

object GroupSettlementFormBuilder {
    fun build(form: GroupSettlementFormData): GroupSettlementFormResult {
        if (form.groupId.isBlank()) {
            return GroupSettlementFormResult.Invalid(GroupSettlementFormError.INVALID_GROUP)
        }
        if (form.fromParticipantId.isBlank() ||
            form.toParticipantId.isBlank() ||
            form.fromParticipantId == form.toParticipantId
        ) {
            return GroupSettlementFormResult.Invalid(
                GroupSettlementFormError.INVALID_PARTICIPANTS
            )
        }

        val amountCents = EuroAmountParser.parseToCents(form.amountText)
            ?.takeIf { it > 0 }
            ?: return GroupSettlementFormResult.Invalid(GroupSettlementFormError.INVALID_AMOUNT)

        return GroupSettlementFormResult.Valid(
            GroupSettlementDraft(
                fromParticipantId = form.fromParticipantId,
                toParticipantId = form.toParticipantId,
                amountCents = amountCents
            )
        )
    }
}
