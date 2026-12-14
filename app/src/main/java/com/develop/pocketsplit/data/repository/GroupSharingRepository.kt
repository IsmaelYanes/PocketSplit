package com.develop.pocketsplit.data.repository

import android.util.Patterns
import androidx.room.withTransaction
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.remote.GroupRemoteDataSource
import com.develop.pocketsplit.data.remote.UserDirectoryDataSource
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.GroupInvitation
import com.develop.pocketsplit.model.SyncState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

sealed interface InviteResult {
    object Sent : InviteResult
    object InvalidEmail : InviteResult
    object SelfInvite : InviteResult
    object NotLoggedIn : InviteResult
    object GroupNotFound : InviteResult

    /** El correo no pertenece a ningún usuario registrado en PocketSplit. */
    object UserNotRegistered : InviteResult

    /** El grupo aún no está en la nube: hay que esperar a que se sincronice. */
    object GroupNotSynced : InviteResult
    data class Failure(val cause: Exception) : InviteResult
}

/**
 * Compartir grupos con otros usuarios registrados: invitar por email, aceptar o rechazar
 * invitaciones y vincular la cuenta del usuario con su participante del grupo.
 * Tras aceptar, el grupo llega a Room por la escucha de [GroupSyncRepository.pullChanges].
 */
class GroupSharingRepository(
    private val database: PocketSplitDatabase,
    private val remote: GroupRemoteDataSource = GroupRemoteDataSource(),
    private val userDirectory: UserDirectoryDataSource = UserDirectoryDataSource(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val syncTrigger: SyncTrigger = SyncTrigger.None
) {

    private val financeDao = database.financeDao()
    private val participantDao = database.groupParticipantDao()

    /** Invitaciones pendientes dirigidas al correo del usuario actual. */
    fun observeMyInvitations(): Flow<List<GroupInvitation>> {
        val email = auth.currentUser?.email ?: return flowOf(emptyList())
        return remote.observeInvitations(email)
    }

    suspend fun inviteByEmail(groupId: String, email: String): InviteResult {
        val me = auth.currentUser ?: return InviteResult.NotLoggedIn
        val normalized = email.trim().lowercase()
        if (!Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) return InviteResult.InvalidEmail
        if (normalized == me.email?.lowercase()) return InviteResult.SelfInvite

        val group = financeDao.getById(groupId)?.takeIf { it.isGroup }
            ?: return InviteResult.GroupNotFound
        // Las reglas exigen que el grupo exista en la nube antes de poder invitar.
        if (group.syncState != SyncState.SYNCED) return InviteResult.GroupNotSynced

        return try {
            // Solo se puede invitar a quien ya tiene cuenta en PocketSplit.
            if (userDirectory.isRegistered(normalized)) {
                remote.invite(group, me.uid, myDisplayName(), normalized)
                InviteResult.Sent
            } else {
                InviteResult.UserNotRegistered
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            InviteResult.Failure(e)
        }
    }

    suspend fun accept(invitation: GroupInvitation): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sin sesión"))
        return runCatchingNonCancel { remote.acceptInvitation(invitation, uid) }
    }

    suspend fun decline(invitation: GroupInvitation): Result<Unit> =
        runCatchingNonCancel { remote.declineInvitation(invitation) }

    /**
     * "Yo soy este participante": vincula mi cuenta a él para que mis gastos se asocien a mí.
     * Solo puede haber un participante vinculado por cuenta en cada grupo.
     */
    suspend fun linkMeToParticipant(groupId: String, participantId: String) {
        val uid = auth.currentUser?.uid ?: return
        database.withTransaction {
            val now = System.currentTimeMillis()
            val participants = participantDao.getByFinanceId(groupId)
            participants
                .filter { it.linkedUid == uid && it.id != participantId }
                .forEach {
                    participantDao.update(
                        it.copy(linkedUid = null, updatedAt = now, syncState = SyncState.PENDING)
                    )
                }
            val target = participants.firstOrNull { it.id == participantId }
            if (target != null && target.linkedUid != uid) {
                participantDao.update(
                    target.copy(linkedUid = uid, updatedAt = now, syncState = SyncState.PENDING)
                )
            }
        }
        syncTrigger.requestSync()
    }

    /** Nombre con el que añadir al usuario como participante nuevo. */
    fun myDisplayName(): String {
        val user = auth.currentUser ?: return ""
        return user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@').orEmpty()
    }

    private suspend inline fun runCatchingNonCancel(block: () -> Unit): Result<Unit> =
        try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
}