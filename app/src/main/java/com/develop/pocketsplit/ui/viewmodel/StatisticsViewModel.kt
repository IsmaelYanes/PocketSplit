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
import com.develop.pocketsplit.util.EuroAmountParser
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

enum class AmountCompareType {
    NONE, GREATER_THAN, LESS_THAN
}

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

    // Advanced filters
    private val _selectedMonth = MutableStateFlow<String?>(null)
    val selectedMonth: StateFlow<String?> = _selectedMonth.asStateFlow()

    private val _selectedYear = MutableStateFlow<String?>(null)
    val selectedYear: StateFlow<String?> = _selectedYear.asStateFlow()

    private val _exactDate = MutableStateFlow<String?>(null)
    val exactDate: StateFlow<String?> = _exactDate.asStateFlow()

    private val _startDate = MutableStateFlow<String?>(null)
    val startDate: StateFlow<String?> = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<String?>(null)
    val endDate: StateFlow<String?> = _endDate.asStateFlow()

    private val _amountCompareType = MutableStateFlow<AmountCompareType>(AmountCompareType.NONE)
    val amountCompareType: StateFlow<AmountCompareType> = _amountCompareType.asStateFlow()

    private val _amountThresholdText = MutableStateFlow<String>("")
    val amountThresholdText: StateFlow<String> = _amountThresholdText.asStateFlow()

    // Unified comparison filters
    private val _comparePeriod = MutableStateFlow<String?>(null)
    val comparePeriod: StateFlow<String?> = _comparePeriod.asStateFlow()

    private val _compareCategory = MutableStateFlow<String?>(null)
    val compareCategory: StateFlow<String?> = _compareCategory.asStateFlow()

    private val _compareFinanceId = MutableStateFlow<String?>(null)
    val compareFinanceId: StateFlow<String?> = _compareFinanceId.asStateFlow()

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
        _selectedCategory,
        _selectedMonth,
        _selectedYear,
        _exactDate,
        _startDate,
        _endDate,
        _amountCompareType,
        _amountThresholdText,
        _comparePeriod,
        _compareCategory,
        _compareFinanceId
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val allTransactions = args[0] as List<FinanceTransaction>
        val allFinances = args[1] as List<Finance>
        val financeId = args[2] as String?
        val typeFilter = args[3] as CategoryType?
        val categoryFilter = args[4] as String?
        val monthFilter = args[5] as String?
        val yearFilter = args[6] as String?
        val exactDateFilter = args[7] as String?
        val startFilter = args[8] as String?
        val endFilter = args[9] as String?
        val compareType = args[10] as AmountCompareType
        val amountTextFilter = args[11] as String
        val compPeriod = args[12] as String?
        val compCategory = args[13] as String?
        val compFinanceId = args[14] as String?

        val filteredFinances = if (financeId != null) {
            allFinances.filter { it.id == financeId }
        } else {
            allFinances
        }

        val openingBalanceCents = filteredFinances.sumOf { it.openingBalanceCents }

        val relevantTransactions = allTransactions.filter { tx ->
            financeId == null || tx.financeId == financeId
        }

        val thresholdCents = EuroAmountParser.parseToCents(amountTextFilter) ?: 0L

        val filteredTransactions = relevantTransactions.filter { tx ->
            val matchesType = (typeFilter == null || tx.type == typeFilter)
            val matchesCategory = (categoryFilter == null || tx.category == categoryFilter)
            val matchesMonth = monthFilter.isNullOrBlank() || tx.date.startsWith(monthFilter)
            val matchesYear = yearFilter.isNullOrBlank() || tx.date.startsWith(yearFilter)
            val matchesExactDate = exactDateFilter.isNullOrBlank() || tx.date == exactDateFilter

            val matchesDateRange = try {
                val txDate = LocalDate.parse(tx.date)
                val afterStart = startFilter.isNullOrBlank() || !txDate.isBefore(LocalDate.parse(startFilter))
                val beforeEnd = endFilter.isNullOrBlank() || !txDate.isAfter(LocalDate.parse(endFilter))
                afterStart && beforeEnd
            } catch (_: Exception) {
                true
            }

            val matchesAmount = when (compareType) {
                AmountCompareType.NONE -> true
                AmountCompareType.GREATER_THAN -> tx.amountCents > thresholdCents
                AmountCompareType.LESS_THAN -> tx.amountCents < thresholdCents
            }

            matchesType && matchesCategory && matchesMonth && matchesYear && matchesExactDate && matchesDateRange && matchesAmount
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

        val defaultIncomeCats = listOf("Salario / Ingresos", "Inversiones", "Regalos", "Otros")
        val defaultExpenseCats = listOf("Alimentación", "Transporte", "Entretenimiento", "Vivienda", "Servicios", "Salud", "Educación", "Otros")
        val allExpenseCats = (defaultExpenseCats + allTransactions.filter { it.type == CategoryType.EXPENSE }.map { it.category }).distinct()
        val allIncomeCats = (defaultIncomeCats + allTransactions.filter { it.type == CategoryType.INCOME }.map { it.category }).distinct()

        val unifiedComparisonTransactions = allTransactions.filter { tx ->
            val matchesFinance = (compFinanceId == null || tx.financeId == compFinanceId)
            val matchesCategory = (compCategory == null || tx.category == compCategory)
            val matchesPeriod = compPeriod == null || tx.date.startsWith(compPeriod)
            matchesFinance && matchesCategory && matchesPeriod
        }
        val compIncome = unifiedComparisonTransactions.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
        val compExpense = unifiedComparisonTransactions.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }

        StatisticsUiState(
            filteredTransactions = filteredTransactions,
            allTransactions = allTransactions,
            openingBalanceCents = openingBalanceCents,
            totalIncomeCents = totalIncomeCents,
            totalExpenseCents = totalExpenseCents,
            netBalanceCents = netBalanceCents,
            expenseByCategory = expenseByCategory,
            incomeByCategory = incomeByCategory,
            monthlyEvolution = monthlyEvolution,
            yearlyEvolution = yearlyEvolution,
            expenseCategories = allExpenseCats,
            incomeCategories = allIncomeCats,
            finances = allFinances,
            selectedFinanceId = financeId,
            selectedType = typeFilter,
            selectedCategory = categoryFilter,
            selectedMonth = monthFilter,
            selectedYear = yearFilter,
            exactDate = exactDateFilter,
            startDate = startFilter,
            endDate = endFilter,
            amountCompareType = compareType,
            amountThresholdText = amountTextFilter,
            unifiedComparisonTransactions = unifiedComparisonTransactions,
            unifiedIncomeCents = compIncome,
            unifiedExpenseCents = compExpense,
            unifiedNetCents = compIncome - compExpense,
            comparePeriod = compPeriod,
            compareCategory = compCategory,
            compareFinanceId = compFinanceId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

    fun selectFinance(financeId: String?) { _selectedFinanceId.value = financeId }
    fun selectType(type: CategoryType?) { _selectedType.value = type; _selectedCategory.value = null }
    fun selectCategory(category: String?) { _selectedCategory.value = category }

    fun selectMonth(month: String?) { _selectedMonth.value = month }
    fun selectYear(year: String?) { _selectedYear.value = year }
    fun setExactDate(date: String?) { _exactDate.value = date }
    fun setDateRange(start: String?, end: String?) { _startDate.value = start; _endDate.value = end }
    fun setAmountFilter(type: AmountCompareType, text: String) {
        _amountCompareType.value = type
        _amountThresholdText.value = text
    }

    fun setUnifiedComparison(period: String?, category: String?, financeId: String?) {
        _comparePeriod.value = period
        _compareCategory.value = category
        _compareFinanceId.value = financeId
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
    val allTransactions: List<FinanceTransaction> = emptyList(),
    val openingBalanceCents: Long = 0L,
    val totalIncomeCents: Long = 0L,
    val totalExpenseCents: Long = 0L,
    val netBalanceCents: Long = 0L,
    val expenseByCategory: List<CategoryBreakdown> = emptyList(),
    val incomeByCategory: List<CategoryBreakdown> = emptyList(),
    val monthlyEvolution: List<PeriodBreakdown> = emptyList(),
    val yearlyEvolution: List<PeriodBreakdown> = emptyList(),
    val expenseCategories: List<String> = emptyList(),
    val incomeCategories: List<String> = emptyList(),
    val finances: List<Finance> = emptyList(),
    val selectedFinanceId: String? = null,
    val selectedType: CategoryType? = null,
    val selectedCategory: String? = null,
    val selectedMonth: String? = null,
    val selectedYear: String? = null,
    val exactDate: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val amountCompareType: AmountCompareType = AmountCompareType.NONE,
    val amountThresholdText: String = "",
    val unifiedComparisonTransactions: List<FinanceTransaction> = emptyList(),
    val unifiedIncomeCents: Long = 0L,
    val unifiedExpenseCents: Long = 0L,
    val unifiedNetCents: Long = 0L,
    val comparePeriod: String? = null,
    val compareCategory: String? = null,
    val compareFinanceId: String? = null
)
