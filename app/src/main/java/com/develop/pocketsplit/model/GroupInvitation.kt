package com.develop.pocketsplit.model

/** Invitación pendiente a un grupo compartido, dirigida al email del usuario actual. */
data class GroupInvitation(
    /** Id del documento: "{groupId}_{emailEnMinúsculas}". */
    val id: String,
    val groupId: String,
    val groupName: String,
    val invitedEmail: String,
    val invitedBy: String,
    val inviterName: String
)