package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.ui.components.ConfirmDeleteDialog
import com.develop.pocketsplit.ui.components.IndividualTransactionDialog
import com.develop.pocketsplit.ui.components.RenameFinanceDialog
import com.develop.pocketsplit.ui.viewmodel.FinanceViewModel
import com.develop.pocketsplit.util.EuroCurrencyFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

@Composable
fun FinanceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FinanceViewModel = viewModel()
) {
    val finance by viewModel.finance.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val balanceState by viewModel.balanceState.collectAsStateWithLifecycle()
    val transactionEntryState by viewModel.transactionEntryState.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var showTransactionDialog by rememberSaveable { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var transactionToDelete by remember { mutableStateOf<FinanceTransaction?>(null) }

    if (finance?.isGroup == true) {
        GroupFinanceScreen(modifier = modifier, onBack = onBack)
        return
    }

    LaunchedEffect(transactionEntryState.succeeded) {
        if (transactionEntryState.succeeded) {
            showTransactionDialog = false
            editingTransaction = null
            viewModel.resetTransactionEntryState()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.finance_back)
                )
            }
            Text(
                text = finance?.name ?: stringResource(R.string.finance_name_placeholder),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.finance_more_options)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.finance_rename)) },
                        onClick = {
                            menuExpanded = false
                            showRename = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.finance_delete)) },
                        onClick = {
                            menuExpanded = false
                            showDelete = true
                        }
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.finance_total_balance),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                val balanceCents = balanceState.balanceCents
                if (balanceCents != null) {
                    Text(
                        text = EuroCurrencyFormatter.formatCents(balanceCents),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    Text(
                        text = balanceState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.finance_recent_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            FloatingActionButton(
                onClick = {
                    editingTransaction = null
                    viewModel.resetTransactionEntryState()
                    showTransactionDialog = true
                },
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.finance_add_movement)
                )
            }
        }

        if (transactions.isEmpty()) {
            EmptyTransactionsState(modifier = Modifier.weight(1f))
        } else {
            val groupedTransactions = remember(transactions) {
                transactions
                    .groupBy { it.date }
                    .entries
                    .sortedByDescending { it.key }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedTransactions.forEach { (date, itemsForDate) ->
                    item(key = "date-header:$date") {
                        DateSectionHeader(date = date)
                    }
                    items(
                        itemsForDate.sortedByDescending { it.createdAt },
                        key = { it.id }
                    ) { transaction ->
                        TransactionRow(
                            transaction = transaction,
                            onEdit = {
                                editingTransaction = transaction
                                viewModel.resetTransactionEntryState()
                                showTransactionDialog = true
                            },
                            onDelete = {
                                transactionToDelete = transaction
                            }
                        )
                    }
                }
            }
        }
    }

    if (showTransactionDialog) {
        IndividualTransactionDialog(
            transactionToEdit = editingTransaction,
            isSaving = transactionEntryState.isSaving,
            errorMessage = transactionEntryState.errorMessage,
            onDismiss = {
                showTransactionDialog = false
                editingTransaction = null
                viewModel.resetTransactionEntryState()
            },
            onInputChanged = viewModel::clearTransactionEntryError,
            onSubmit = { amountText, type, description, category, date ->
                val editing = editingTransaction
                if (editing != null) {
                    viewModel.updateTransaction(editing.id, amountText, type, description, category, date)
                } else {
                    viewModel.addTransaction(amountText, type, description, category, date)
                }
            }
        )
    }

    val delTx = transactionToDelete
    if (delTx != null) {
        ConfirmDeleteDialog(
            title = "Eliminar movimiento",
            message = "¿Quieres eliminar «${delTx.description}»? Esta acción no se puede deshacer.",
            onDismiss = { transactionToDelete = null },
            onConfirm = {
                viewModel.deleteTransaction(delTx.id)
                transactionToDelete = null
            }
        )
    }

    if (showRename) {
        RenameFinanceDialog(
            currentName = finance?.name.orEmpty(),
            onDismiss = { showRename = false },
            onConfirm = {
                viewModel.renameFinance(it)
                showRename = false
            }
        )
    }

    if (showDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.finance_delete_title),
            message = stringResource(
                R.string.finance_delete_message,
                finance?.name ?: stringResource(R.string.finance_name_placeholder)
            ),
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                viewModel.deleteFinance(onDeleted = onBack)
            }
        )
    }
}

@Composable
private fun EmptyTransactionsState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.finance_empty_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.finance_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: FinanceTransaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = transaction.type == CategoryType.INCOME
    val isDark = isSystemInDarkTheme()
    val incomeTint = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    val incomeContainer = if (isDark) Color(0xFF1B5E20) else Color(0xFFE8F5E9)
    val incomeOnContainer = if (isDark) Color(0xFFE8F5E9) else Color(0xFF1B5E20)

    val expenseTint = if (isDark) Color(0xFFEF5350) else Color(0xFFD32F2F)
    val expenseContainer = if (isDark) Color(0xFF5C1D1D) else Color(0xFFFFEBEE)
    val expenseOnContainer = if (isDark) Color(0xFFFFEBEE) else Color(0xFFB71C1C)

    val tint = if (isIncome) incomeTint else expenseTint
    val amountPrefix = if (isIncome) "+" else "−"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = if (isIncome) incomeContainer else expenseContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isIncome) {
                            Icons.Default.ArrowDownward
                        } else {
                            Icons.Default.ArrowUpward
                        },
                        contentDescription = null,
                        tint = if (isIncome) incomeOnContainer else expenseOnContainer,
                        modifier = Modifier.size(20.dp)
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
                if (transaction.category.isNotBlank()) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = amountPrefix + EuroCurrencyFormatter.formatCents(transaction.amountCents),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Editar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DateSectionHeader(date: String, modifier: Modifier = Modifier) {
    Text(
        text = formatDateHeader(date),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
    )
}

private fun formatDateHeader(dateStr: String): String =
    try {
        val parsedDate = LocalDate.parse(dateStr)
        val today = LocalDate.now()
        when {
            parsedDate == today -> "Hoy"
            parsedDate == today.minusDays(1) -> "Ayer"
            else -> {
                val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())
                parsedDate.format(formatter)
            }
        }
    } catch (_: DateTimeParseException) {
        dateStr
    }
