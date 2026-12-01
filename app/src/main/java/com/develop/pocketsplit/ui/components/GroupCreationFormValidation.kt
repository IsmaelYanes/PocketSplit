package com.develop.pocketsplit.ui.components

data class GroupCreationFormValidation(
    val groupNameMissing: Boolean,
    val participantNameMissing: List<Boolean>,
    val tooFewParticipants: Boolean
) {
    val isValid: Boolean
        get() = !groupNameMissing &&
            !tooFewParticipants &&
            participantNameMissing.none { it }
}

object GroupCreationFormValidator {
    fun validate(groupName: String, participantNames: List<String>) =
        GroupCreationFormValidation(
            groupNameMissing = groupName.isBlank(),
            participantNameMissing = participantNames.map { it.isBlank() },
            tooFewParticipants = participantNames.size < 2
        )
}
