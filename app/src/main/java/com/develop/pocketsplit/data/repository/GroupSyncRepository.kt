package com.develop.pocketsplit.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.remote.GroupRemoteDataSource
import com.develop.pocketsplit.data.remote.RemoteGroupContent
import com.develop.pocketsplit.data.remote.RemoteSnapshot
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

/**
 * Sincroniza los grupos compartidos entre Room (fuente de verdad) y `groups/{id}`.
 * Mismas reglas que [SyncRepository]: una fila PENDING local nunca se pisa, gana la
 * última modificación y la ausencia en un snapshot del servidor implica borrado remoto.
 */
class GroupSyncRepository(
    private val database: PocketSplitDatabase,
    private val remote: GroupRemoteDataSource = GroupRemoteDataSource()
) {

    private val financeDao = database.financeDao()
    private val participantDao = database.groupParticipantDao()
    private val expenseDao = database.groupExpenseDao()
    private val settlementDao = database.settlementDao()

    // --------------------------------------------------------------- SUBIDA

    /** Lanza excepción si falla (el Worker reintenta). Es idempotente. */
    suspend fun pushPending(uid: String) {
        repeat(MAX_PASSES) {
            val groups = financeDao.getPendingGroups(uid)
            val participants = participantDao.getPending(uid)
            val expenses = expenseDao.getPending(uid)
            val settlements = settlementDao.getPending(uid)
            if (groups.isEmpty() && participants.isEmpty() &&
                expenses.isEmpty() && settlements.isEmpty()
            ) return

            // Orden: grupo -> participantes -> gastos -> liquidaciones (las reglas exigen el grupo).
            groups.forEach { pushGroup(uid, it) }

            participants.filter { isLive(it.financeId) }.forEach { participant ->
                if (participant.deleted) {
                    remote.deleteParticipant(participant.financeId, participant.id)
                    participantDao.delete(participant.financeId, participant.id)
                } else {
                    remote.upsertParticipant(participant)
                    participantDao.markSynced(participant.id, participant.updatedAt)
                }
            }
            expenses.filter { isLive(it.financeId) }.forEach { expense ->
                if (expense.deleted) {
                    remote.deleteExpense(expense.financeId, expense.id)
                    expenseDao.deleteByIds(listOf(expense.id))
                } else {
                    remote.upsertExpense(expense, expenseDao.getSharesByExpenseId(expense.id))
                    expenseDao.markSynced(expense.id, expense.updatedAt)
                }
            }
            settlements.filter { isLive(it.financeId) }.forEach { settlement ->
                remote.upsertSettlement(settlement)
                settlementDao.markSynced(settlement.id, settlement.updatedAt)
            }
        }
    }

    /** El grupo existe y no está pendiente de borrado (si no, su contenido ya no se sube). */
    private suspend fun isLive(groupId: String) = financeDao.getById(groupId) != null

    private suspend fun pushGroup(uid: String, group: Finance) {
        if (group.deleted) {
            val isOwner = group.groupOwnerId.ifEmpty { uid } == uid
            if (isOwner) remote.deleteGroup(group.id) else remote.leaveGroup(group.id, uid)
            financeDao.deleteById(group.id) // la cascada limpia el contenido local
        } else {
            remote.upsertGroup(group, uid)
            financeDao.markSynced(group.id, group.updatedAt)
        }
    }

    // --------------------------------------------------------------- BAJADA

    /**
     * Suspende mientras haya sesión y se esté colectando. Escucha la lista de grupos del
     * usuario y, por cada uno, su contenido; reintenta con espera creciente si algo falla.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun pullChanges(uid: String) {
        remote.observeGroups(uid)
            .onEach { applyGroups(uid, it) }
            .flatMapLatest { snapshot ->
                val ids = snapshot.items.map { it.id }
                if (ids.isEmpty()) {
                    emptyFlow<List<Pair<String, RemoteGroupContent>>>()
                } else {
                    combine(ids.map { id -> remote.observeContent(id).map { id to it } }) {
                        it.toList()
                    }
                }
            }
            .retryWhen { _, attempt ->
                delay((2_000L shl attempt.coerceAtMost(5L).toInt()).coerceAtMost(60_000L))
                true
            }
            .collect { contents ->
                contents.forEach { (groupId, content) -> applyContent(groupId, content) }
            }
    }

    private suspend fun applyGroups(uid: String, snapshot: RemoteSnapshot<Finance>) {
        database.withTransaction {
            val local = financeDao.getAllByOwner(uid).filter { it.isGroup }.associateBy { it.id }

            snapshot.items.forEach { incoming ->
                val current = local[incoming.id]
                if (current == null ||
                    (current.syncState == SyncState.SYNCED && incoming.updatedAt > current.updatedAt)
                ) {
                    financeDao.upsert(incoming)
                }
            }

            // Salió del grupo, o el propietario lo borró: desaparece también de este dispositivo.
            if (snapshot.isAuthoritative) {
                val remoteIds = snapshot.items.mapTo(HashSet()) { it.id }
                local.values
                    .filter { it.syncState == SyncState.SYNCED && it.id !in remoteIds }
                    .map { it.id }
                    .chunked(500)
                    .forEach { financeDao.deleteByIds(it) }
            }
        }
    }

    /** El orden respeta las claves foráneas: participantes -> gastos -> liquidaciones. */
    private suspend fun applyContent(groupId: String, content: RemoteGroupContent) {
        database.withTransaction {
            if (financeDao.getById(groupId) == null) return@withTransaction

            val localParticipants =
                participantDao.getAllIncludingDeleted(groupId).associateBy { it.id }
            content.participants.items.forEach { incoming ->
                val current = localParticipants[incoming.id]
                if (current == null ||
                    (current.syncState == SyncState.SYNCED && incoming.updatedAt > current.updatedAt)
                ) {
                    // Un fallo aislado (p. ej. mismo nombre con otro id) no aborta el resto.
                    try {
                        participantDao.upsert(incoming)
                    } catch (_: SQLiteConstraintException) {
                    }
                }
            }

            val localExpenses = expenseDao.getAllIncludingDeleted(groupId).associateBy { it.id }
            content.expenses.items.forEach { (incoming, shares) ->
                val current = localExpenses[incoming.id]
                if (current == null ||
                    (current.syncState == SyncState.SYNCED && incoming.updatedAt > current.updatedAt)
                ) {
                    try {
                        expenseDao.upsert(incoming)
                        expenseDao.deleteSharesByExpenseId(incoming.id)
                        expenseDao.insertShares(shares)
                    } catch (_: SQLiteConstraintException) {
                    }
                }
            }

            val localSettlements = settlementDao.getByFinanceId(groupId).associateBy { it.id }
            content.settlements.items.forEach { incoming ->
                val current = localSettlements[incoming.id]
                if (current == null ||
                    (current.syncState == SyncState.SYNCED && incoming.updatedAt > current.updatedAt)
                ) {
                    try {
                        settlementDao.upsert(incoming)
                    } catch (_: SQLiteConstraintException) {
                    }
                }
            }

            // Borrados hechos por otros miembros (solo con datos del servidor).
            if (content.expenses.isAuthoritative) {
                val remoteIds = content.expenses.items.mapTo(HashSet()) { it.expense.id }
                localExpenses.values
                    .filter { it.syncState == SyncState.SYNCED && it.id !in remoteIds }
                    .map { it.id }
                    .chunked(500)
                    .forEach { expenseDao.deleteByIds(it) }
            }
            if (content.participants.isAuthoritative) {
                val remoteIds = content.participants.items.mapTo(HashSet()) { it.id }
                localParticipants.values
                    .filter { it.syncState == SyncState.SYNCED && it.id !in remoteIds }
                    .map { it.id }
                    .chunked(500)
                    .forEach {
                        try {
                            participantDao.deleteByIds(it)
                        } catch (_: SQLiteConstraintException) {
                        }
                    }
            }
        }
    }

    /** Cambios pendientes de participantes, gastos y liquidaciones (las finanzas ya las cuenta SyncRepository). */
    fun observePendingChildrenCount(uid: String): Flow<Int> =
        combine(
            participantDao.observePendingCount(uid),
            expenseDao.observePendingCount(uid),
            settlementDao.observePendingCount(uid)
        ) { participants, expenses, settlements -> participants + expenses + settlements }

    private companion object {
        const val MAX_PASSES = 3
    }
}