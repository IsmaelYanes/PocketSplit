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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PocketSplitDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val groupRepository = GroupRepository(database)

    private val financeCreationState = MutableStateFlow(FinanceCreationState())
    private val groupCreationState = MutableStateFlow(GroupCreationState())

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeFinances(),
        financeCreationState,
        groupCreationState
    ) { finances, financeCreation, groupCreation ->
        HomeUiState(
            finances = finances,
            isLoading = false,
            isCreatingFinance = financeCreation.isCreating,
            financeCreationError = financeCreation.errorMessage,
            financeCreationSucceeded = financeCreation.succeeded,
            isCreatingGroup = groupCreation.isCreating,
            groupCreationError = groupCreation.errorMessage,
            groupCreationSucceeded = groupCreation.succeeded
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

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

    fun createGroup(name: String, participantNames: List<String>) {
        if (groupCreationState.value.isCreating) return
        groupCreationState.value = GroupCreationState(isCreating = true)

        viewModelScope.launch {
            groupCreationState.value = when (
                val result = groupRepository.createGroup(name, participantNames)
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