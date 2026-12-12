package com.develop.pocketsplit.data.remote

import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupInvitation
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.model.SyncState
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale

/** Un gasto compartido junto con su reparto (viajan en un único documento). */
data class RemoteExpense(val expense: SharedExpense, val shares: List<ExpenseShare>)

class RemoteGroupContent(
    val participants: RemoteSnapshot<GroupParticipant>,
    val expenses: RemoteSnapshot<RemoteExpense>,
    val settlements: RemoteSnapshot<Settlement>
)

/**
 * Acceso a Firestore para grupos compartidos:
 *   groups/{id}                       grupo y lista de miembros (memberIds)
 *   groups/{id}/participants|expenses|settlements
 *   invitations/{groupId}_{email}     invitaciones por correo
 * No conoce Room ni la UI.
 */
class GroupRemoteDataSource(
    firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() }
) {
    private val firestore by lazy(firestoreProvider)
    private val groups get() = firestore.collection("groups")
    private val invitations get() = firestore.collection("invitations")

    private fun content(groupId: String, name: String) =
        groups.document(groupId).collection(name)

    // ------------------------------------------------------------ escritura

    suspend fun upsertGroup(group: Finance, uid: String) = withDeadline {
        groups.document(group.id).set(
            mapOf(
                "id" to group.id,
                "name" to group.name,
                "ownerId" to group.groupOwnerId.ifEmpty { uid },
                "createdAt" to group.createdAt,
                "updatedAt" to group.updatedAt,
                // arrayUnion: al crear deja [uid]; al editar no pisa al resto de miembros.
                "memberIds" to FieldValue.arrayUnion(uid)
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun upsertParticipant(participant: GroupParticipant) = withDeadline {
        content(participant.financeId, PARTICIPANTS).document(participant.id).set(
            mapOf(
                "id" to participant.id,
                "name" to participant.name,
                "nameKey" to participant.nameKey,
                "isActive" to participant.isActive,
                "linkedUid" to participant.linkedUid,
                "createdAt" to participant.createdAt,
                "updatedAt" to participant.updatedAt
            )
        ).await()
    }

    suspend fun deleteParticipant(groupId: String, participantId: String) = withDeadline {
        content(groupId, PARTICIPANTS).document(participantId).delete().await()
    }

    /** El gasto y su reparto se escriben juntos: o se guarda todo o nada. */
    suspend fun upsertExpense(expense: SharedExpense, shares: List<ExpenseShare>) = withDeadline {
        content(expense.financeId, EXPENSES).document(expense.id).set(
            mapOf(
                "id" to expense.id,
                "payerId" to expense.payerId,
                "amountCents" to expense.amountCents,
                "description" to expense.description,
                "date" to expense.date,
                "splitMethod" to expense.splitMethod.name,
                "createdAt" to expense.createdAt,
                "updatedAt" to expense.updatedAt,
                "shares" to shares.map {
                    mapOf(
                        "participantId" to it.participantId,
                        "amountCents" to it.amountCents,
                        "inputValue" to it.inputValue,
                        "isBeneficiary" to it.isBeneficiary
                    )
                }
            )
        ).await()
    }

    suspend fun deleteExpense(groupId: String, expenseId: String) = withDeadline {
        content(groupId, EXPENSES).document(expenseId).delete().await()
    }

    suspend fun upsertSettlement(settlement: Settlement) = withDeadline {
        content(settlement.financeId, SETTLEMENTS).document(settlement.id).set(
            mapOf(
                "id" to settlement.id,
                "fromParticipantId" to settlement.fromParticipantId,
                "toParticipantId" to settlement.toParticipantId,
                "amountCents" to settlement.amountCents,
                "createdAt" to settlement.createdAt,
                "voidedAt" to settlement.voidedAt,
                "updatedAt" to settlement.updatedAt
            )
        ).await()
    }

    /** Solo el propietario. Borra primero el contenido (las reglas exigen que el grupo exista). */
    suspend fun deleteGroup(groupId: String) = withDeadline(DELETE_TIMEOUT_MS) {
        deleteGroupNow(groupId)
    }

    /** Un miembro que no es el propietario abandona el grupo. */
    suspend fun leaveGroup(groupId: String, uid: String) = withDeadline {
        // Primero se desvincula (aún somos miembros), después se abandona.
        unlinkParticipants(groupId, uid)
        groups.document(groupId).update("memberIds", FieldValue.arrayRemove(uid)).await()
    }

    /** Al borrar la cuenta: borra los grupos propios y abandona los ajenos. */
    suspend fun removeUserFromAllGroups(uid: String) = withDeadline(DELETE_TIMEOUT_MS) {
        val snapshot = groups.whereArrayContains("memberIds", uid).get(Source.SERVER).await()
        snapshot.documents.forEach { document ->
            if (document.getString("ownerId") == uid) {
                deleteGroupNow(document.id)
            } else {
                // Primero se desvincula (aún somos miembros), después se abandona.
                unlinkParticipants(document.id, uid)
                groups.document(document.id)
                    .update("memberIds", FieldValue.arrayRemove(uid)).await()
            }
        }
    }

    /**
     * Pone linkedUid = null en los participantes vinculados a [uid]. Sube updatedAt para que
     * el resto de dispositivos acepte el cambio al fusionar con Firestore.
     */
    private suspend fun unlinkParticipants(groupId: String, uid: String) {
        val linked = content(groupId, PARTICIPANTS)
            .whereEqualTo("linkedUid", uid)
            .get(Source.SERVER)
            .await()
        if (linked.isEmpty) return

        val now = System.currentTimeMillis()
        firestore.batch().apply {
            linked.documents.forEach { document ->
                update(document.reference, mapOf("linkedUid" to null, "updatedAt" to now))
            }
        }.commit().await()
    }

    private suspend fun deleteGroupNow(groupId: String) {
        val refs = listOf(PARTICIPANTS, EXPENSES, SETTLEMENTS).flatMap { name ->
            content(groupId, name).get(Source.SERVER).await().documents.map { it.reference }
        }
        refs.chunked(BATCH_LIMIT).forEach { chunk ->
            firestore.batch().apply { chunk.forEach { delete(it) } }.commit().await()
        }
        groups.document(groupId).delete().await()
    }

    // ------------------------------------------------------------- lectura

    fun observeGroups(uid: String): Flow<RemoteSnapshot<Finance>> =
        groups.whereArrayContains("memberIds", uid).asSnapshotFlow { it.toGroup(uid) }

    fun observeContent(groupId: String): Flow<RemoteGroupContent> =
        combine(
            content(groupId, PARTICIPANTS).asSnapshotFlow { it.toParticipant(groupId) },
            content(groupId, EXPENSES).asSnapshotFlow { it.toExpense(groupId) },
            content(groupId, SETTLEMENTS).asSnapshotFlow { it.toSettlement(groupId) }
        ) { participants, expenses, settlements ->
            RemoteGroupContent(participants, expenses, settlements)
        }

    // --------------------------------------------------------- invitaciones

    suspend fun invite(
        group: Finance,
        inviterUid: String,
        inviterName: String,
        email: String
    ) = withDeadline {
        val normalized = email.trim().lowercase(Locale.ROOT)
        invitations.document("${group.id}_$normalized").set(
            mapOf(
                "groupId" to group.id,
                "groupName" to group.name,
                "invitedEmail" to normalized,
                "invitedBy" to inviterUid,
                "inviterName" to inviterName,
                "status" to STATUS_PENDING,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
    }

    /** Invitaciones PENDING dirigidas al correo indicado. */
    fun observeInvitations(email: String): Flow<List<GroupInvitation>> =
        invitations
            .whereEqualTo("invitedEmail", email.trim().lowercase(Locale.ROOT))
            .whereEqualTo("status", STATUS_PENDING)
            .asSnapshotFlow { it.toInvitation() }
            .map { it.items }

    /** Un único lote: marca la invitación y añade el uid a memberIds (las reglas validan ambas). */
    suspend fun acceptInvitation(invitation: GroupInvitation, uid: String) = withDeadline {
        firestore.batch().apply {
            update(invitations.document(invitation.id), "status", "ACCEPTED")
            update(
                groups.document(invitation.groupId),
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "updatedAt" to System.currentTimeMillis()
                )
            )
        }.commit().await()
    }

    suspend fun declineInvitation(invitation: GroupInvitation) = withDeadline {
        invitations.document(invitation.id).update("status", "DECLINED").await()
    }

    // --------------------------------------------------------------- mapeo

    private fun DocumentSnapshot.toGroup(localUid: String): Finance? {
        val name = getString("name") ?: return null
        @Suppress("UNCHECKED_CAST")
        val members = get("memberIds") as? List<String> ?: emptyList()
        return Finance(
            id = id,
            name = name,
            isGroup = true,
            createdAt = getLong("createdAt") ?: 0L,
            ownerId = localUid, // "cuenta local que tiene esta fila en el dispositivo"
            updatedAt = getLong("updatedAt") ?: 0L,
            syncState = SyncState.SYNCED,
            groupOwnerId = getString("ownerId").orEmpty(),
            memberCount = members.size.coerceAtLeast(1)
        )
    }

    private fun DocumentSnapshot.toParticipant(groupId: String): GroupParticipant? {
        val name = getString("name") ?: return null
        return GroupParticipant(
            id = id,
            financeId = groupId,
            name = name,
            nameKey = getString("nameKey") ?: name.lowercase(Locale.ROOT),
            isActive = getBoolean("isActive") ?: true,
            createdAt = getLong("createdAt") ?: 0L,
            linkedUid = getString("linkedUid"),
            updatedAt = getLong("updatedAt") ?: 0L,
            syncState = SyncState.SYNCED
        )
    }

    private fun DocumentSnapshot.toExpense(groupId: String): RemoteExpense? {
        val payerId = getString("payerId") ?: return null
        val amount = getLong("amountCents") ?: return null
        val method = getString("splitMethod")
            ?.let { runCatching { SplitMethod.valueOf(it) }.getOrNull() }
            ?: return null
        val shares = (get("shares") as? List<*>).orEmpty().mapNotNull { raw ->
            val map = raw as? Map<*, *> ?: return@mapNotNull null
            ExpenseShare(
                expenseId = id,
                participantId = map["participantId"] as? String ?: return@mapNotNull null,
                amountCents = map["amountCents"] as? Long ?: return@mapNotNull null,
                inputValue = map["inputValue"] as? Long,
                isBeneficiary = map["isBeneficiary"] as? Boolean
            )
        }
        return RemoteExpense(
            expense = SharedExpense(
                id = id,
                financeId = groupId,
                payerId = payerId,
                amountCents = amount,
                description = getString("description").orEmpty(),
                date = getString("date").orEmpty(),
                splitMethod = method,
                createdAt = getLong("createdAt") ?: 0L,
                updatedAt = getLong("updatedAt") ?: 0L,
                syncState = SyncState.SYNCED
            ),
            shares = shares
        )
    }

    private fun DocumentSnapshot.toSettlement(groupId: String): Settlement? {
        val fromParticipantId = getString("fromParticipantId") ?: return null
        val toParticipantId = getString("toParticipantId") ?: return null
        val amountCents = getLong("amountCents") ?: return null
        return Settlement(
            id = id,
            financeId = groupId,
            fromParticipantId = fromParticipantId,
            toParticipantId = toParticipantId,
            amountCents = amountCents,
            createdAt = getLong("createdAt") ?: 0L,
            voidedAt = getLong("voidedAt"),
            updatedAt = getLong("updatedAt") ?: 0L,
            syncState = SyncState.SYNCED
        )
    }

    private fun DocumentSnapshot.toInvitation(): GroupInvitation? {
        val groupId = getString("groupId") ?: return null
        return GroupInvitation(
            id = id,
            groupId = groupId,
            groupName = getString("groupName").orEmpty(),
            invitedEmail = getString("invitedEmail").orEmpty(),
            invitedBy = getString("invitedBy").orEmpty(),
            inviterName = getString("inviterName").orEmpty()
        )
    }

    private companion object {
        const val PARTICIPANTS = "participants"
        const val EXPENSES = "expenses"
        const val SETTLEMENTS = "settlements"
        const val STATUS_PENDING = "PENDING"
        const val BATCH_LIMIT = 400
    }
}

private const val WRITE_TIMEOUT_MS = 20_000L
private const val DELETE_TIMEOUT_MS = 60_000L

/**
 * Escucha una consulta. `isAuthoritative` es false si el snapshot viene de la caché local:
 * solo un snapshot del servidor permite interpretar la ausencia de un documento como borrado.
 */
private fun <T> Query.asSnapshotFlow(map: (DocumentSnapshot) -> T?): Flow<RemoteSnapshot<T>> =
    callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(
                    RemoteSnapshot(
                        items = snapshot.documents.mapNotNull(map),
                        isAuthoritative = !snapshot.metadata.isFromCache
                    )
                )
            }
        }
        awaitClose { registration.remove() }
    }

/** Offline, un `await()` de escritura no termina nunca: se acota para que el Worker reintente. */
private suspend fun withDeadline(
    timeoutMs: Long = WRITE_TIMEOUT_MS,
    block: suspend () -> Unit
) {
    withTimeoutOrNull(timeoutMs) { block() }
        ?: throw IOException("Firestore no respondió en $timeoutMs ms")
}