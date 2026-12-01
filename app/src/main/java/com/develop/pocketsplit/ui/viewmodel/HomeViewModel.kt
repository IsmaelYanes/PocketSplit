package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.develop.pocketsplit.R
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository =
        FinanceRepository(PocketSplitDatabase.getInstance(application))

    private val financeCreationState = MutableStateFlow(FinanceCreationState())

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeFinances(),
        financeCreationState
    ) { finances, creation ->
        HomeUiState(
            finances = finances,
            isLoading = false,
            isCreatingFinance = creation.isCreating,
            financeCreationError = creation.errorMessage,
            financeCreationSucceeded = creation.succeeded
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
}

private data class FinanceCreationState(
    val isCreating: Boolean = false,
    val errorMessage: String? = null,
    val succeeded: Boolean = false
)