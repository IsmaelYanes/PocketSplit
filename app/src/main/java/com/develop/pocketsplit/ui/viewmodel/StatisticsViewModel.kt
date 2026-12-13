package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.FinanceTransactionRepository
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.SyncScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class StatisticsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = PocketSplitDatabase.getInstance(application)
    private val owner = FirebaseOwnerProvider()
    private val syncTrigger = SyncScheduler.trigger(application)
    private val financeRepository = FinanceRepository(database, owner, syncTrigger)
    private val transactionRepository = FinanceTransactionRepository(database, owner, syncTrigger)

    private val _selectedFinanceId = MutableStateFlow<String?>(null)
    val selectedFinanceId: StateFlow<String?> = _selectedFinanceId.asStateFlow()

    private val _selectedType = MutableStateFlow<CategoryType?>(null)
    val selectedType: StateFlow<CategoryType?> = _selectedType.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    val finances: StateFlow<List<Finance>> = financeRepository.observeFinances()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<FinanceTransaction>> = owner.observe()
        .flatMapLatest { ownerId ->
            database.financeTransactionDao().observeAllByOwner(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val statisticsState: StateFlow<StatisticsUiState> = combine(
        transactions,
        finances,
        _selectedFinanceId,
        _selectedType,
        _selectedCategory
    ) { allTransactions, allFinances, financeId, typeFilter, categoryFilter ->
        val filteredFinances = if (financeId != null) {
            allFinances.filter { it.id == financeId }
        } else {
            allFinances
        }

        val openingBalanceCents = filteredFinances.sumOf { it.openingBalanceCents }

        val relevantTransactions = allTransactions.filter { tx ->
            financeId == null || tx.financeId == financeId
        }

        val filteredTransactions = relevantTransactions.filter { tx ->
            val matchesType = (typeFilter == null || tx.type == typeFilter)
            val matchesCategory = (categoryFilter == null || tx.category == categoryFilter)
            matchesType && matchesCategory
        }

        val totalIncomeCents = relevantTransactions
            .filter { it.type == CategoryType.INCOME }
            .sumOf { it.amountCents }

        val totalExpenseCents = relevantTransactions
            .filter { it.type == CategoryType.EXPENSE }
            .sumOf { it.amountCents }

        val netBalanceCents = openingBalanceCents + totalIncomeCents - totalExpenseCents

        val expenseByCategory = relevantTransactions
            .filter { it.type == CategoryType.EXPENSE }
            .groupBy { it.category }
            .map { (cat, txs) ->
                CategoryBreakdown(
                    category = cat,
                    amountCents = txs.sumOf { it.amountCents },
                    percentage = if (totalExpenseCents > 0) (txs.sumOf { it.amountCents }.toFloat() / totalExpenseCents) * 100f else 0f,
                    count = txs.size
                )
            }
            .sortedByDescending { it.amountCents }

        val incomeByCategory = relevantTransactions
            .filter { it.type == CategoryType.INCOME }
            .groupBy { it.category }
            .map { (cat, txs) ->
                CategoryBreakdown(
                    category = cat,
                    amountCents = txs.sumOf { it.amountCents },
                    percentage = if (totalIncomeCents > 0) (txs.sumOf { it.amountCents }.toFloat() / totalIncomeCents) * 100f else 0f,
                    count = txs.size
                )
            }
            .sortedByDescending { it.amountCents }

        val monthlyEvolution = relevantTransactions
            .groupBy { tx ->
                try {
                    val date = LocalDate.parse(tx.date)
                    "${date.year}-${String.format(Locale.getDefault(), "%02d", date.monthValue)}"
                } catch (_: Exception) {
                    "Desconocido"
                }
            }
            .map { (monthKey, txs) ->
                val inc = txs.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                val exp = txs.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                PeriodBreakdown(
                    periodKey = monthKey,
                    incomeCents = inc,
                    expenseCents = exp,
                    netCents = inc - exp
                )
            }
            .sortedBy { it.periodKey }

        val yearlyEvolution = relevantTransactions
            .groupBy { tx ->
                try {
                    LocalDate.parse(tx.date).year.toString()
                } catch (_: Exception) {
                    "Desconocido"
                }
            }
            .map { (yearKey, txs) ->
                val inc = txs.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                val exp = txs.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                PeriodBreakdown(
                    periodKey = yearKey,
                    incomeCents = inc,
                    expenseCents = exp,
                    netCents = inc - exp
                )
            }
            .sortedBy { it.periodKey }

        StatisticsUiState(
            filteredTransactions = filteredTransactions,
            openingBalanceCents = openingBalanceCents,
            totalIncomeCents = totalIncomeCents,
            totalExpenseCents = totalExpenseCents,
            netBalanceCents = netBalanceCents,
            expenseByCategory = expenseByCategory,
            incomeByCategory = incomeByCategory,
            monthlyEvolution = monthlyEvolution,
            yearlyEvolution = yearlyEvolution,
            finances = allFinances,
            selectedFinanceId = financeId,
            selectedType = typeFilter,
            selectedCategory = categoryFilter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

    fun selectFinance(financeId: String?) {
        _selectedFinanceId.value = financeId
    }

    fun selectType(type: CategoryType?) {
        _selectedType.value = type
        _selectedCategory.value = null
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun generateSimulationData() {
        viewModelScope.launch {
            val targetFinanceId = _selectedFinanceId.value ?: finances.value.firstOrNull()?.id
            if (targetFinanceId != null) {
                transactionRepository.generateSimulationData(targetFinanceId)
            } else {
                financeRepository.createPersonalFinance("Cuenta de Simulación", 50000)
            }
        }
    }
}

data class CategoryBreakdown(
    val category: String,
    val amountCents: Long,
    val percentage: Float,
    val count: Int
)

data class PeriodBreakdown(
    val periodKey: String,
    val incomeCents: Long,
    val expenseCents: Long,
    val netCents: Long
)

data class StatisticsUiState(
    val filteredTransactions: List<FinanceTransaction> = emptyList(),
    val openingBalanceCents: Long = 0L,
    val totalIncomeCents: Long = 0L,
    val totalExpenseCents: Long = 0L,
    val netBalanceCents: Long = 0L,
    val expenseByCategory: List<CategoryBreakdown> = emptyList(),
    val incomeByCategory: List<CategoryBreakdown> = emptyList(),
    val monthlyEvolution: List<PeriodBreakdown> = emptyList(),
    val yearlyEvolution: List<PeriodBreakdown> = emptyList(),
    val finances: List<Finance> = emptyList(),
    val selectedFinanceId: String? = null,
    val selectedType: CategoryType? = null,
    val selectedCategory: String? = null
)
