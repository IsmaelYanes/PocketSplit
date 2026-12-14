package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.develop.pocketsplit.R
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.FinanceTransactionRepository
import com.develop.pocketsplit.data.sync.SyncScheduler
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.ui.navigation.Routes
import com.develop.pocketsplit.util.EuroAmountParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class FinanceViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val financeId: String = checkNotNull(savedStateHandle[Routes.FINANCE_ID_ARG])
    private val database = PocketSplitDatabase.getInstance(application)
    private val syncTrigger = SyncScheduler.trigger(application)
    private val financeRepository = FinanceRepository(database, syncTrigger = syncTrigger)
    private val transactionRepository =
        FinanceTransactionRepository(database, syncTrigger = syncTrigger)

    val finance: StateFlow<Finance?> = financeRepository.observeFinance(financeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val transactions: StateFlow<List<FinanceTransaction>> =
        transactionRepository.observeTransactions(financeId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val balanceState: StateFlow<FinanceBalanceState> =
        financeRepository.observeBalanceCents(financeId)
            .map { FinanceBalanceState(balanceCents = it) }
            .catch { error ->
                when (error) {
                    is ArithmeticException -> emit(
                        FinanceBalanceState(
                            balanceCents = null,
                            errorMessage = getApplication<Application>().getString(
                                R.string.finance_balance_overflow
                            )
                        )
                    )
                    is SQLiteException -> emit(
                        FinanceBalanceState(
                            balanceCents = null,
                            errorMessage = getApplication<Application>().getString(
                                R.string.finance_balance_error
                            )
                        )
                    )
                    else -> throw error
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                FinanceBalanceState()
            )

    private val _transactionEntryState = MutableStateFlow(TransactionEntryState())
    val transactionEntryState: StateFlow<TransactionEntryState> =
        _transactionEntryState.asStateFlow()

    fun addTransaction(amountText: String, type: CategoryType, description: String, category: String = "General", date: String = LocalDate.now().toString()) {
        if (_transactionEntryState.value.isSaving) return

        val amountCents = EuroAmountParser.parseToCents(amountText)
        if (amountCents == null || amountCents <= 0) {
            _transactionEntryState.value = TransactionEntryState(
                errorMessage = getApplication<Application>().getString(
                    R.string.finance_amount_invalid
                )
            )
            return
        }

        val trimmedDescription = description.trim()
        if (trimmedDescription.isEmpty()) {
            _transactionEntryState.value = TransactionEntryState(
                errorMessage = getApplication<Application>().getString(
                    R.string.finance_description_required
                )
            )
            return
        }

        _transactionEntryState.value = TransactionEntryState(isSaving = true)
        viewModelScope.launch {
            try {
                transactionRepository.add(
                    financeId = financeId,
                    amountCents = amountCents,
                    type = type,
                    description = trimmedDescription,
                    category = category,
                    date = date
                )
                _transactionEntryState.value = TransactionEntryState(succeeded = true)
            } catch (error: IllegalArgumentException) {
                _transactionEntryState.value = TransactionEntryState(
                    errorMessage = error.message
                        ?: getApplication<Application>().getString(R.string.finance_invalid_data)
                )
            } catch (_: SQLiteException) {
                _transactionEntryState.value = TransactionEntryState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.finance_transaction_save_error
                    )
                )
            }
        }
    }

    fun updateTransaction(transactionId: String, amountText: String, type: CategoryType, description: String, category: String, date: String) {
        if (_transactionEntryState.value.isSaving) return

        val amountCents = EuroAmountParser.parseToCents(amountText)
        if (amountCents == null || amountCents <= 0) {
            _transactionEntryState.value = TransactionEntryState(
                errorMessage = getApplication<Application>().getString(
                    R.string.finance_amount_invalid
                )
            )
            return
        }

        val trimmedDescription = description.trim()
        if (trimmedDescription.isEmpty()) {
            _transactionEntryState.value = TransactionEntryState(
                errorMessage = getApplication<Application>().getString(
                    R.string.finance_description_required
                )
            )
            return
        }

        _transactionEntryState.value = TransactionEntryState(isSaving = true)
        viewModelScope.launch {
            try {
                transactionRepository.update(
                    transactionId = transactionId,
                    amountCents = amountCents,
                    type = type,
                    description = trimmedDescription,
                    category = category,
                    date = date
                )
                _transactionEntryState.value = TransactionEntryState(succeeded = true)
            } catch (error: IllegalArgumentException) {
                _transactionEntryState.value = TransactionEntryState(
                    errorMessage = error.message
                        ?: getApplication<Application>().getString(R.string.finance_invalid_data)
                )
            } catch (_: SQLiteException) {
                _transactionEntryState.value = TransactionEntryState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.finance_transaction_save_error
                    )
                )
            }
        }
    }

    fun generateSimulationData() {
        viewModelScope.launch {
            transactionRepository.generateSimulationData(financeId)
        }
    }

    fun clearTransactionEntryError() {
        if (!_transactionEntryState.value.isSaving) {
            _transactionEntryState.value = _transactionEntryState.value.copy(errorMessage = null)
        }
    }

    fun resetTransactionEntryState() {
        if (!_transactionEntryState.value.isSaving) {
            _transactionEntryState.value = TransactionEntryState()
        }
    }

    fun renameFinance(newName: String) {
        val current = finance.value ?: return
        if (newName.isBlank()) return
        viewModelScope.launch { financeRepository.renameFinance(current, newName) }
    }

    fun deleteFinance(onDeleted: () -> Unit) {
        viewModelScope.launch {
            financeRepository.deleteFinance(financeId)
            onDeleted()
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            try {
                transactionRepository.delete(transactionId)
            } catch (_: SQLiteException) {}
        }
    }
}

data class TransactionEntryState(
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val succeeded: Boolean = false
)

data class FinanceBalanceState(
    val balanceCents: Long? = 0L,
    val errorMessage: String? = null
)
