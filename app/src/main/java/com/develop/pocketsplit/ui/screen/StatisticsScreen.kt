package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.ui.viewmodel.AmountCompareType
import com.develop.pocketsplit.ui.viewmodel.CategoryBreakdown
import com.develop.pocketsplit.ui.viewmodel.PeriodBreakdown
import com.develop.pocketsplit.ui.viewmodel.StatisticsViewModel
import com.develop.pocketsplit.util.EuroCurrencyFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = viewModel()
) {
    val finances by viewModel.finances.collectAsStateWithLifecycle()
    val state by viewModel.statisticsState.collectAsStateWithLifecycle()
    val selectedFinanceId by viewModel.selectedFinanceId.collectAsStateWithLifecycle()
    val selectedType by viewModel.selectedType.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val exactDate by viewModel.exactDate.collectAsStateWithLifecycle()
    val startDate by viewModel.startDate.collectAsStateWithLifecycle()
    val endDate by viewModel.endDate.collectAsStateWithLifecycle()
    val amountCompareType by viewModel.amountCompareType.collectAsStateWithLifecycle()
    val amountThresholdText by viewModel.amountThresholdText.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) } // 0: Resumen, 1: Evolución, 2: Comparativa

    var accountExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }

    val selectedFinanceName = finances.find { it.id == selectedFinanceId }?.name ?: "Todas las cuentas"

    val availableCategories = when (selectedType) {
        CategoryType.INCOME -> state.incomeCategories
        CategoryType.EXPENSE -> state.expenseCategories
        null -> (state.expenseCategories + state.incomeCategories).distinct()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.statistics_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { viewModel.generateSimulationData() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simular Datos")
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Resumen") },
                icon = { Icon(Icons.Default.Category, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Evolución") },
                icon = { Icon(Icons.Default.Timeline, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Comparativa") },
                icon = { Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null) }
            )
        }

        when (selectedTab) {
            0 -> SummaryTab(
                finances = finances,
                state = state,
                selectedType = selectedType,
                selectedCategory = selectedCategory,
                selectedMonth = selectedMonth,
                exactDate = exactDate,
                startDate = startDate,
                endDate = endDate,
                amountCompareType = amountCompareType,
                amountThresholdText = amountThresholdText,
                accountExpanded = accountExpanded,
                onAccountExpandedChange = { accountExpanded = it },
                categoryExpanded = categoryExpanded,
                onCategoryExpandedChange = { categoryExpanded = it },
                monthExpanded = monthExpanded,
                onMonthExpandedChange = { monthExpanded = it },
                selectedFinanceName = selectedFinanceName,
                availableCategories = availableCategories,
                viewModel = viewModel
            )
            1 -> EvolutionTab(state = state)
            2 -> ComparisonTab(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryTab(
    finances: List<com.develop.pocketsplit.model.Finance>,
    state: com.develop.pocketsplit.ui.viewmodel.StatisticsUiState,
    selectedType: CategoryType?,
    selectedCategory: String?,
    selectedMonth: String?,
    exactDate: String?,
    startDate: String?,
    endDate: String?,
    amountCompareType: AmountCompareType,
    amountThresholdText: String,
    accountExpanded: Boolean,
    onAccountExpandedChange: (Boolean) -> Unit,
    categoryExpanded: Boolean,
    onCategoryExpandedChange: (Boolean) -> Unit,
    monthExpanded: Boolean,
    onMonthExpandedChange: (Boolean) -> Unit,
    selectedFinanceName: String,
    availableCategories: List<String>,
    viewModel: StatisticsViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Account Filter
                ExposedDropdownMenuBox(
                    expanded = accountExpanded,
                    onExpandedChange = onAccountExpandedChange,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedFinanceName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filtrar por cuenta") },
                        leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = accountExpanded,
                        onDismissRequest = { onAccountExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todas las cuentas") },
                            onClick = {
                                viewModel.selectFinance(null)
                                onAccountExpandedChange(false)
                            }
                        )
                        finances.forEach { finance ->
                            DropdownMenuItem(
                                text = { Text(finance.name) },
                                onClick = {
                                    viewModel.selectFinance(finance.id)
                                    onAccountExpandedChange(false)
                                }
                            )
                        }
                    }
                }

                // Type Filter Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { viewModel.selectType(null) },
                        label = { Text("Todos") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedType == CategoryType.INCOME,
                        onClick = { viewModel.selectType(CategoryType.INCOME) },
                        label = { Text(stringResource(R.string.finance_income)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedType == CategoryType.EXPENSE,
                        onClick = { viewModel.selectType(CategoryType.EXPENSE) },
                        label = { Text(stringResource(R.string.finance_expense)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Category Filter
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = onCategoryExpandedChange,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedCategory ?: "Todas las categorías",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filtrar por categoría") },
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { onCategoryExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todas las categorías") },
                            onClick = {
                                viewModel.selectCategory(null)
                                onCategoryExpandedChange(false)
                            }
                        )
                        availableCategories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category) },
                                onClick = {
                                    viewModel.selectCategory(category)
                                    onCategoryExpandedChange(false)
                                }
                            )
                        }
                    }
                }

                // Month / Period Filter Dropdown
                ExposedDropdownMenuBox(
                    expanded = monthExpanded,
                    onExpandedChange = onMonthExpandedChange,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedMonth ?: "Todos los meses / periodos",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filtrar por Mes / Periodo") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = monthExpanded,
                        onDismissRequest = { onMonthExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todos los periodos") },
                            onClick = {
                                viewModel.selectMonth(null)
                                onMonthExpandedChange(false)
                            }
                        )
                        state.monthlyEvolution.forEach { period ->
                            DropdownMenuItem(
                                text = { Text(period.periodKey) },
                                onClick = {
                                    viewModel.selectMonth(period.periodKey)
                                    onMonthExpandedChange(false)
                                }
                            )
                        }
                    }
                }

                // Exact Date & Date Range filters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = exactDate.orEmpty(),
                        onValueChange = { viewModel.setExactDate(it.ifBlank { null }) },
                        label = { Text("Día exacto (AAAA-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startDate.orEmpty(),
                        onValueChange = { viewModel.setDateRange(it.ifBlank { null }, endDate) },
                        label = { Text("Desde (AAAA-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate.orEmpty(),
                        onValueChange = { viewModel.setDateRange(startDate, it.ifBlank { null }) },
                        label = { Text("Hasta (AAAA-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Amount condition filter (Greater / Less than)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = amountCompareType == AmountCompareType.NONE,
                        onClick = { viewModel.setAmountFilter(AmountCompareType.NONE, "") },
                        label = { Text("Sin filtro importe") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = amountCompareType == AmountCompareType.GREATER_THAN,
                        onClick = { viewModel.setAmountFilter(AmountCompareType.GREATER_THAN, amountThresholdText) },
                        label = { Text("Mayor que (>€)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = amountCompareType == AmountCompareType.LESS_THAN,
                        onClick = { viewModel.setAmountFilter(AmountCompareType.LESS_THAN, amountThresholdText) },
                        label = { Text("Menor que (<€)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (amountCompareType != AmountCompareType.NONE) {
                    OutlinedTextField(
                        value = amountThresholdText,
                        onValueChange = { viewModel.setAmountFilter(amountCompareType, it) },
                        label = { Text("Importe umbral (€)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val isDark = isSystemInDarkTheme()
                val incomeContainer = if (isDark) Color(0xFF1B5E20) else Color(0xFFE8F5E9)
                val incomeOnContainer = if (isDark) Color(0xFFE8F5E9) else Color(0xFF1B5E20)
                val expenseContainer = if (isDark) Color(0xFF5C1D1D) else Color(0xFFFFEBEE)
                val expenseOnContainer = if (isDark) Color(0xFFFFEBEE) else Color(0xFFB71C1C)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Saldo Inicial",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = EuroCurrencyFormatter.formatCents(state.openingBalanceCents),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = incomeContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.finance_income),
                                style = MaterialTheme.typography.bodySmall,
                                color = incomeOnContainer
                            )
                            Text(
                                text = "+" + EuroCurrencyFormatter.formatCents(state.totalIncomeCents),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = incomeOnContainer
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = expenseContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.finance_expense),
                                style = MaterialTheme.typography.bodySmall,
                                color = expenseOnContainer
                            )
                            Text(
                                text = "−" + EuroCurrencyFormatter.formatCents(state.totalExpenseCents),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expenseOnContainer
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Balance Total (Saldo Inicial + Ingresos - Gastos)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = EuroCurrencyFormatter.formatCents(state.netBalanceCents),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (state.totalIncomeCents > 0 || state.totalExpenseCents > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Comparativa Ingresos vs Gastos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val isDark = isSystemInDarkTheme()
                        val incomeColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                        val total = state.totalIncomeCents + state.totalExpenseCents
                        val incomeFraction = if (total > 0) state.totalIncomeCents.toFloat() / total else 0f

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ingresos: ${(incomeFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = incomeColor
                            )
                            Text(
                                text = "Gastos: ${((1f - incomeFraction) * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        LinearProgressIndicator(
                            progress = { incomeFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = incomeColor,
                            trackColor = MaterialTheme.colorScheme.errorContainer
                        )
                    }
                }
            }
        }

        val activeBreakdown = when (selectedType) {
            CategoryType.INCOME -> state.incomeByCategory
            CategoryType.EXPENSE -> state.expenseByCategory
            null -> state.expenseByCategory
        }

        if (activeBreakdown.isNotEmpty()) {
            item {
                Text(
                    text = if (selectedType == CategoryType.INCOME) "Ingresos por Categoría" else "Gastos por Categoría",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(activeBreakdown, key = { it.category }) { breakdown ->
                CategoryBreakdownRow(breakdown = breakdown, isIncome = selectedType == CategoryType.INCOME)
            }
        }

        item {
            Text(
                text = "Movimientos Filtrados (${state.filteredTransactions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (state.filteredTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Receipt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No hay movimientos con estos filtros",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.filteredTransactions, key = { it.id }) { transaction ->
                StatisticsTransactionRow(transaction)
            }
        }
    }
}

@Composable
private fun EvolutionTab(state: com.develop.pocketsplit.ui.viewmodel.StatisticsUiState) {
    var evolutionMode by remember { mutableStateOf(0) } // 0: Mensual, 1: Anual

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = evolutionMode == 0,
                    onClick = { evolutionMode = 0 },
                    label = { Text("Evolución Mensual") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = evolutionMode == 1,
                    onClick = { evolutionMode = 1 },
                    label = { Text("Evolución Anual") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val periods = if (evolutionMode == 0) state.monthlyEvolution else state.yearlyEvolution

        if (periods.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay datos de evolución suficientes. ¡Usa el botón 'Simular Datos' arriba para probar!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                StockLineChart(periods = periods)
            }

            items(periods, key = { it.periodKey }) { period ->
                PeriodBreakdownCard(period = period)
            }
        }
    }
}

@Composable
private fun StockLineChart(
    periods: List<PeriodBreakdown>,
    modifier: Modifier = Modifier
) {
    if (periods.isEmpty()) return

    val isDark = isSystemInDarkTheme()
    val incomeColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    val expenseColor = MaterialTheme.colorScheme.error
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Índice Financiero (Ingresos vs Gastos)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(incomeColor, CircleShape))
                        Text("Ingresos", style = MaterialTheme.typography.bodySmall, color = incomeColor)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(8.dp).background(expenseColor, CircleShape))
                        Text("Gastos", style = MaterialTheme.typography.bodySmall, color = expenseColor)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(top = 8.dp)
            ) {
                val maxAmount = maxOf(
                    periods.maxOfOrNull { maxOf(it.incomeCents, it.expenseCents) } ?: 1L,
                    1L
                ).toFloat()

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val stepX = if (periods.size > 1) width / (periods.size - 1) else width

                    val gridLines = 4
                    for (i in 0..gridLines) {
                        val y = height * (i.toFloat() / gridLines)
                        drawLine(
                            color = surfaceVariant.copy(alpha = 0.5f),
                            start = androidx.compose.ui.geometry.Offset(0f, y),
                            end = androidx.compose.ui.geometry.Offset(width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (periods.size >= 1) {
                        val incomePath = androidx.compose.ui.graphics.Path()
                        val expensePath = androidx.compose.ui.graphics.Path()

                        periods.forEachIndexed { index, period ->
                            val x = index * stepX
                            val incomeY = height - (period.incomeCents.toFloat() / maxAmount) * height
                            val expenseY = height - (period.expenseCents.toFloat() / maxAmount) * height

                            if (index == 0) {
                                incomePath.moveTo(x, incomeY)
                                expensePath.moveTo(x, expenseY)
                            } else {
                                incomePath.lineTo(x, incomeY)
                                expensePath.lineTo(x, expenseY)
                            }
                        }

                        drawPath(
                            path = incomePath,
                            color = incomeColor,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 3.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            )
                        )

                        drawPath(
                            path = expensePath,
                            color = expenseColor,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 3.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            )
                        )

                        periods.forEachIndexed { index, period ->
                            val x = index * stepX
                            val incomeY = height - (period.incomeCents.toFloat() / maxAmount) * height
                            val expenseY = height - (period.expenseCents.toFloat() / maxAmount) * height

                            drawCircle(
                                color = incomeColor,
                                radius = 4.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(x, incomeY)
                            )
                            drawCircle(
                                color = expenseColor,
                                radius = 4.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(x, expenseY)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                periods.firstOrNull()?.let {
                    Text(text = it.periodKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (periods.size > 2) {
                    Text(text = "...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                periods.lastOrNull()?.let {
                    if (periods.size > 1) {
                        Text(text = it.periodKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodBreakdownCard(period: PeriodBreakdown) {
    val isDark = isSystemInDarkTheme()
    val incomeColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Periodo: ${period.periodKey}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                val netColor = if (period.netCents >= 0) incomeColor else MaterialTheme.colorScheme.error
                Text(
                    text = "Neto: " + EuroCurrencyFormatter.formatCents(period.netCents),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = netColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(period.incomeCents),
                    style = MaterialTheme.typography.bodyMedium,
                    color = incomeColor
                )
                Text(
                    text = "Gastos: −" + EuroCurrencyFormatter.formatCents(period.expenseCents),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComparisonTab(state: com.develop.pocketsplit.ui.viewmodel.StatisticsUiState) {
    var comparisonType by remember { mutableStateOf(0) } // 0: Periodos, 1: Categorías, 2: Cuentas

    var selectedPeriodKey1 by remember { mutableStateOf<String?>(null) }
    var selectedPeriodKey2 by remember { mutableStateOf<String?>(null) }
    var period1Expanded by remember { mutableStateOf(false) }
    var period2Expanded by remember { mutableStateOf(false) }

    var selectedCategory1 by remember { mutableStateOf<String?>(null) }
    var selectedCategory2 by remember { mutableStateOf<String?>(null) }
    var cat1Expanded by remember { mutableStateOf(false) }
    var cat2Expanded by remember { mutableStateOf(false) }

    var selectedFinance1 by remember { mutableStateOf<com.develop.pocketsplit.model.Finance?>(null) }
    var selectedFinance2 by remember { mutableStateOf<com.develop.pocketsplit.model.Finance?>(null) }
    var fin1Expanded by remember { mutableStateOf(false) }
    var fin2Expanded by remember { mutableStateOf(false) }

    val allCategories = (state.expenseCategories + state.incomeCategories).distinct()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = comparisonType == 0,
                    onClick = { comparisonType = 0; selectedPeriodKey1 = null; selectedPeriodKey2 = null },
                    label = { Text("Periodos") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = comparisonType == 1,
                    onClick = { comparisonType = 1; selectedCategory1 = null; selectedCategory2 = null },
                    label = { Text("Categorías") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = comparisonType == 2,
                    onClick = { comparisonType = 2; selectedFinance1 = null; selectedFinance2 = null },
                    label = { Text("Cuentas") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (comparisonType) {
            0 -> {
                item {
                    Text(
                        text = "Selecciona dos periodos (meses) a comparar:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = period1Expanded,
                            onExpandedChange = { period1Expanded = !period1Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedPeriodKey1 ?: "Elegir Periodo A",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Periodo A") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = period1Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = period1Expanded, onDismissRequest = { period1Expanded = false }) {
                                state.monthlyEvolution.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.periodKey) },
                                        onClick = { selectedPeriodKey1 = p.periodKey; period1Expanded = false }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = period2Expanded,
                            onExpandedChange = { period2Expanded = !period2Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedPeriodKey2 ?: "Elegir Periodo B",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Periodo B") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = period2Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = period2Expanded, onDismissRequest = { period2Expanded = false }) {
                                state.monthlyEvolution.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(p.periodKey) },
                                        onClick = { selectedPeriodKey2 = p.periodKey; period2Expanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedPeriodKey1 != null && selectedPeriodKey2 != null) {
                    val p1 = state.monthlyEvolution.find { it.periodKey == selectedPeriodKey1 }
                    val p2 = state.monthlyEvolution.find { it.periodKey == selectedPeriodKey2 }
                    if (p1 != null && p2 != null) {
                        item {
                            SideBySideComparisonCard(
                                title1 = p1.periodKey,
                                title2 = p2.periodKey,
                                income1 = p1.incomeCents,
                                income2 = p2.incomeCents,
                                expense1 = p1.expenseCents,
                                expense2 = p2.expenseCents,
                                net1 = p1.netCents,
                                net2 = p2.netCents
                            )
                        }
                    }
                } else {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(text = "Selecciona ambos periodos arriba para ver la comparativa.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            1 -> {
                item {
                    Text(
                        text = "Selecciona dos categorías a comparar:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = cat1Expanded,
                            onExpandedChange = { cat1Expanded = !cat1Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedCategory1 ?: "Elegir Categoría A",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Categoría A") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cat1Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = cat1Expanded, onDismissRequest = { cat1Expanded = false }) {
                                allCategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = { selectedCategory1 = cat; cat1Expanded = false }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = cat2Expanded,
                            onExpandedChange = { cat2Expanded = !cat2Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedCategory2 ?: "Elegir Categoría B",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Categoría B") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cat2Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = cat2Expanded, onDismissRequest = { cat2Expanded = false }) {
                                allCategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = { selectedCategory2 = cat; cat2Expanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedCategory1 != null && selectedCategory2 != null) {
                    val txs1 = state.allTransactions.filter { it.category == selectedCategory1 }
                    val txs2 = state.allTransactions.filter { it.category == selectedCategory2 }

                    val inc1 = txs1.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                    val exp1 = txs1.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                    val net1 = inc1 - exp1

                    val inc2 = txs2.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                    val exp2 = txs2.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                    val net2 = inc2 - exp2

                    item {
                        SideBySideCategoryComparisonCard(
                            title1 = selectedCategory1.orEmpty(),
                            title2 = selectedCategory2.orEmpty(),
                            income1 = inc1,
                            income2 = inc2,
                            expense1 = exp1,
                            expense2 = exp2,
                            net1 = net1,
                            net2 = net2
                        )
                    }
                } else {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(text = "Selecciona ambas categorías arriba para ver la comparativa.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            2 -> {
                item {
                    Text(
                        text = "Selecciona dos cuentas a comparar:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = fin1Expanded,
                            onExpandedChange = { fin1Expanded = !fin1Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedFinance1?.name ?: "Elegir Cuenta A",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Cuenta A") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fin1Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = fin1Expanded, onDismissRequest = { fin1Expanded = false }) {
                                state.finances.forEach { f ->
                                    DropdownMenuItem(
                                        text = { Text(f.name) },
                                        onClick = { selectedFinance1 = f; fin1Expanded = false }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = fin2Expanded,
                            onExpandedChange = { fin2Expanded = !fin2Expanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedFinance2?.name ?: "Elegir Cuenta B",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Cuenta B") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fin2Expanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = fin2Expanded, onDismissRequest = { fin2Expanded = false }) {
                                state.finances.forEach { f ->
                                    DropdownMenuItem(
                                        text = { Text(f.name) },
                                        onClick = { selectedFinance2 = f; fin2Expanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedFinance1 != null && selectedFinance2 != null) {
                    val txs1 = state.allTransactions.filter { it.financeId == selectedFinance1!!.id }
                    val txs2 = state.allTransactions.filter { it.financeId == selectedFinance2!!.id }

                    val inc1 = txs1.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                    val exp1 = txs1.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                    val net1 = selectedFinance1!!.openingBalanceCents + inc1 - exp1

                    val inc2 = txs2.filter { it.type == CategoryType.INCOME }.sumOf { it.amountCents }
                    val exp2 = txs2.filter { it.type == CategoryType.EXPENSE }.sumOf { it.amountCents }
                    val net2 = selectedFinance2!!.openingBalanceCents + inc2 - exp2

                    item {
                        SideBySideFinanceComparisonCard(
                            title1 = selectedFinance1!!.name,
                            title2 = selectedFinance2!!.name,
                            opening1 = selectedFinance1!!.openingBalanceCents,
                            opening2 = selectedFinance2!!.openingBalanceCents,
                            income1 = inc1,
                            income2 = inc2,
                            expense1 = exp1,
                            expense2 = exp2,
                            net1 = net1,
                            net2 = net2,
                            count1 = txs1.size,
                            count2 = txs2.size
                        )
                    }
                } else {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(text = "Selecciona ambas cuentas arriba para ver la comparativa.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideBySideComparisonCard(
    title1: String,
    title2: String,
    income1: Long,
    income2: Long,
    expense1: Long,
    expense2: Long,
    net1: Long,
    net2: Long
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = title1, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = title2, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Neto: " + EuroCurrencyFormatter.formatCents(net1), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text(text = "Neto: " + EuroCurrencyFormatter.formatCents(net2), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SideBySideCategoryComparisonCard(
    title1: String,
    title2: String,
    income1: Long,
    income2: Long,
    expense1: Long,
    expense2: Long,
    net1: Long,
    net2: Long
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = title1, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = title2, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Balance: " + EuroCurrencyFormatter.formatCents(net1), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text(text = "Balance: " + EuroCurrencyFormatter.formatCents(net2), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SideBySideFinanceComparisonCard(
    title1: String,
    title2: String,
    opening1: Long,
    opening2: Long,
    income1: Long,
    income2: Long,
    expense1: Long,
    expense2: Long,
    net1: Long,
    net2: Long,
    count1: Int,
    count2: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = title1, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(text = title2, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Saldo Inicial: " + EuroCurrencyFormatter.formatCents(opening1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Saldo Inicial: " + EuroCurrencyFormatter.formatCents(opening2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Gastos: −" + EuroCurrencyFormatter.formatCents(expense2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income1), style = MaterialTheme.typography.bodySmall)
                Text(text = "Ingresos: +" + EuroCurrencyFormatter.formatCents(income2), style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Balance: " + EuroCurrencyFormatter.formatCents(net1), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text(text = "Balance: " + EuroCurrencyFormatter.formatCents(net2), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "Nº movimientos: $count1", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "Nº movimientos: $count2", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(breakdown: CategoryBreakdown, isIncome: Boolean) {
    val isDark = isSystemInDarkTheme()
    val incomeColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    val tint = if (isIncome) incomeColor else MaterialTheme.colorScheme.error

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = breakdown.category,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = EuroCurrencyFormatter.formatCents(breakdown.amountCents),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${breakdown.count} movimientos (${String.format(Locale.getDefault(), "%.1f", breakdown.percentage)}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { breakdown.percentage / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = tint,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun StatisticsTransactionRow(transaction: FinanceTransaction) {
    val isIncome = transaction.type == CategoryType.INCOME
    val isDark = isSystemInDarkTheme()
    val incomeTint = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    val incomeContainer = if (isDark) Color(0xFF1B5E20) else Color(0xFFE8F5E9)
    val incomeOnContainer = if (isDark) Color(0xFFE8F5E9) else Color(0xFF1B5E20)

    val tint = if (isIncome) incomeTint else MaterialTheme.colorScheme.error
    val amountPrefix = if (isIncome) "+" else "−"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = if (isIncome) incomeContainer else MaterialTheme.colorScheme.errorContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isIncome) {
                            Icons.Default.ArrowDownward
                        } else {
                            Icons.Default.ArrowUpward
                        },
                        contentDescription = null,
                        tint = if (isIncome) incomeOnContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${transaction.category} • ${formatTransactionDate(transaction.date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amountPrefix + EuroCurrencyFormatter.formatCents(transaction.amountCents),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
        }
    }
}

private fun formatTransactionDate(date: String): String =
    try {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .format(LocalDate.parse(date))
    } catch (_: DateTimeParseException) {
        date
    }
