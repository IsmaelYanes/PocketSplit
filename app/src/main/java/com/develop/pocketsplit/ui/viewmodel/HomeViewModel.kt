package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.develop.pocketsplit.R
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.CreateGroupResult
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.GroupSharingRepository
import com.develop.pocketsplit.data.repository.GroupSyncRepository
import com.develop.pocketsplit.data.repository.SyncRepository
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.SyncScheduler
import com.develop.pocketsplit.model.GroupInvitation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PocketSplitDatabase.getInstance(application)
    private val owner = FirebaseOwnerProvider()
    private val syncTrigger = SyncScheduler.trigger(application)
    private val repository = FinanceRepository(
        database = database,
        owner = owner,
        syncTrigger = syncTrigger
    )
    private val groupRepository = GroupRepository(database, owner, syncTrigger)
    private val syncRepository = SyncRepository(database)
    private val groupSyncRepository = GroupSyncRepository(database)
    private val sharingRepository = GroupSharingRepository(database, syncTrigger = syncTrigger)

    private val financeCreationState = MutableStateFlow(FinanceCreationState())
    private val groupCreationState = MutableStateFlow(GroupCreationState())
    private val refreshState = MutableStateFlow(RefreshState())
    private val invitationAction = MutableStateFlow(InvitationActionState())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val pendingChanges: Flow<Int> = owner.observe().flatMapLatest { ownerId ->
        if (ownerId.isEmpty()) {
            flowOf(0)
        } else {
            combine(
                syncRepository.observePendingCount(ownerId),
                groupSyncRepository.observePendingChildrenCount(ownerId)
            ) { personalAndGroups, groupContent -> personalAndGroups + groupContent }
        }
    }

    /** Invitaciones a grupos compartidos dirigidas al correo del usuario actual. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val invitations: Flow<List<GroupInvitation>> = owner.observe().flatMapLatest { ownerId ->
        if (ownerId.isEmpty()) {
            flowOf(emptyList())
        } else {
            sharingRepository.observeMyInvitations().catch { emit(emptyList()) }
        }
    }

    private val isLoggedIn: Flow<Boolean> = owner.observe().map { it.isNotEmpty() }

    private val baseState: Flow<HomeUiState> = combine(
        repository.observeFinances(),
        financeCreationState,
        groupCreationState,
        refreshState,
        pendingChanges
    ) { finances, financeCreation, groupCreation, refresh, pending ->
        HomeUiState(
            finances = finances,
            isLoading = false,
            isCreatingFinance = financeCreation.isCreating,
            financeCreationError = financeCreation.errorMessage,
            financeCreationSucceeded = financeCreation.succeeded,
            isCreatingGroup = groupCreation.isCreating,
            groupCreationError = groupCreation.errorMessage,
            groupCreationSucceeded = groupCreation.succeeded,
            isRefreshing = refresh.isRefreshing,
            refreshFailed = refresh.failed,
            pendingChanges = pending
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseState,
        invitations,
        invitationAction,
        isLoggedIn
    ) { state, pendingInvitations, action, loggedIn ->
        state.copy(
            invitations = pendingInvitations,
            invitationBusyId = action.busyId,
            invitationError = action.errorMessage,
            isLoggedIn = loggedIn
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Pull-to-refresh: fuerza la subida de pendientes y avisa si no hay conexión. */
    fun refresh() {
        val ownerId = owner.current()
        if (ownerId.isEmpty() || refreshState.value.isRefreshing) return // invitado: nada que sincronizar

        refreshState.value = RefreshState(isRefreshing = true)
        viewModelScope.launch {
            val synced = try {
                withTimeoutOrNull(REFRESH_TIMEOUT_MS) {
                    syncRepository.pushPending(ownerId)
                    groupSyncRepository.pushPending(ownerId)
                    true
                } ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            refreshState.value = RefreshState(failed = !synced)
        }
    }

    fun createPersonalFinance(name: String, openingBalanceCents: Long) {
        if (financeCreationState.value.isCreating) return
        financeCreationState.value = FinanceCreationState(isCreating = true)

        viewModelScope.launch {
            try {
                repository.createPersonalFinance(name, openingBalanceCents)
                financeCreationState.value = FinanceCreationState(succeeded = true)
            } catch (error: IllegalArgumentException) {
                financeCreationState.value = FinanceCreationState(
                    errorMessage = error.message
                        ?: getApplication<Application>().getString(R.string.finance_invalid_data)
                )
            } catch (_: SQLiteException) {
                financeCreationState.value = FinanceCreationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.finance_create_error
                    )
                )
            }
        }
    }

    fun clearFinanceCreationError() {
        financeCreationState.value = financeCreationState.value.copy(errorMessage = null)
    }

    fun resetFinanceCreationState() {
        if (!financeCreationState.value.isCreating) {
            financeCreationState.value = FinanceCreationState()
        }
    }

    fun createGroup(
        name: String,
        participantNames: List<String>,
        creatorParticipantIndex: Int = 0
    ) {
        if (groupCreationState.value.isCreating) return
        groupCreationState.value = GroupCreationState(isCreating = true)

        viewModelScope.launch {
            groupCreationState.value = when (
                val result = groupRepository.createGroup(
                    name,
                    participantNames,
                    creatorParticipantIndex
                )
            ) {
                is CreateGroupResult.Created ->
                    GroupCreationState(succeeded = true)

                CreateGroupResult.InvalidName ->
                    GroupCreationState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_name_required
                        )
                    )

                CreateGroupResult.DuplicateParticipant ->
                    GroupCreationState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_duplicate_participant
                        )
                    )

                CreateGroupResult.TooFewParticipants ->
                    GroupCreationState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_participants_too_few
                        )
                    )

                CreateGroupResult.NotLoggedIn ->
                    GroupCreationState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_create_guest_error
                        )
                    )

                is CreateGroupResult.StorageError ->
                    GroupCreationState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_create_error
                        )
                    )
            }
        }
    }

    fun clearGroupCreationError() {
        groupCreationState.value = groupCreationState.value.copy(errorMessage = null)
    }

    fun resetGroupCreationState() {
        if (!groupCreationState.value.isCreating) {
            groupCreationState.value = GroupCreationState()
        }
    }

    fun acceptInvitation(invitation: GroupInvitation) =
        respondToInvitation(invitation) { sharingRepository.accept(it) }

    fun declineInvitation(invitation: GroupInvitation) =
        respondToInvitation(invitation) { sharingRepository.decline(it) }

    fun clearInvitationError() {
        invitationAction.update { it.copy(errorMessage = null) }
    }

    private fun respondToInvitation(
        invitation: GroupInvitation,
        action: suspend (GroupInvitation) -> Result<Unit>
    ) {
        if (invitationAction.value.busyId != null) return
        invitationAction.value = InvitationActionState(busyId = invitation.id)

        viewModelScope.launch {
            val result = action(invitation)
            // Si va bien, la invitación deja de estar PENDING y desaparece de la lista sola.
            invitationAction.value = InvitationActionState(
                errorMessage = if (result.isFailure) {
                    getApplication<Application>().getString(R.string.group_invitation_error)
                } else {
                    null
                }
            )
        }
    }

    private companion object {
        const val REFRESH_TIMEOUT_MS = 10_000L
    }
}

private data class FinanceCreationState(
    val isCreating: Boolean = false,
    val errorMessage: String? = null,
    val succeeded: Boolean = false
)

private data class GroupCreationState(
    val isCreating: Boolean = false,
    val errorMessage: String? = null,
    val succeeded: Boolean = false
)

private data class RefreshState(
    val isRefreshing: Boolean = false,
    val failed: Boolean = false
)

private data class InvitationActionState(
    val busyId: String? = null,
    val errorMessage: String? = null
)
