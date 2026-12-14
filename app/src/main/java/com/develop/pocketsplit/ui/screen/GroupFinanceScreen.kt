package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Date
import java.util.Locale
import com.develop.pocketsplit.R
import com.develop.pocketsplit.domain.SettlementSuggestion
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.model.displayName
import com.develop.pocketsplit.ui.components.AddGroupParticipantDialog
import com.develop.pocketsplit.ui.components.ConfirmDeleteDialog
import com.develop.pocketsplit.ui.components.GroupExpenseDialog
import com.develop.pocketsplit.ui.components.GroupSettlementDialog
import com.develop.pocketsplit.ui.components.InviteMemberDialog
import com.develop.pocketsplit.ui.viewmodel.GroupFinanceViewModel
import com.develop.pocketsplit.util.EuroCurrencyFormatter

private enum class GroupFinanceTab {
    EXPENSES,
    BALANCES
}

@Composable
fun GroupFinanceScreen(
    modifier: Modifier = Modifier,
    viewModel: GroupFinanceViewModel = viewModel(),
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showParticipantManagement by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(GroupFinanceTab.EXPENSES) }
    var participantToRename by remember { mutableStateOf<GroupParticipant?>(null) }
    var participantToRemove by remember { mutableStateOf<GroupParticipant?>(null) }
    var expenseToDelete by remember { mutableStateOf<SharedExpense?>(null) }
    var settlementToVoid by remember { mutableStateOf<Settlement?>(null) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var showDeleteGroupConfirmation by rememberSaveable { mutableStateOf(false) }
    var showInviteDialog by rememberSaveable { mutableStateOf(false) }
    var identityDismissed by rememberSaveable { mutableStateOf(false) }
    var showJoinNameDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.shouldDismissAddDialog) {
        if (state.shouldDismissAddDialog) {
            showAddDialog = false
            if (participantToRename != null) {
                participantToRename = null
                showParticipantManagement = true
            }
            viewModel.consumeAddParticipantSuccess()
        }
    }
    LaunchedEffect(state.needsIdentity) {
        // Al quedar vinculado ya no hace falta el diálogo de nombre.
        if (!state.needsIdentity) showJoinNameDialog = false
    }
    LaunchedEffect(state.sharing.shouldDismissInvite) {
        if (state.sharing.shouldDismissInvite) {
            // Se vuelve a la lista de participantes, donde se muestra "Invitación enviada".
            showInviteDialog = false
            showParticipantManagement = true
            viewModel.consumeInviteDismiss()
        }
    }
    LaunchedEffect(state.expenseEditor.shouldDismiss) {
        if (state.expenseEditor.shouldDismiss) {
            viewModel.consumeExpenseEditorDismiss()
        }
    }
    LaunchedEffect(state.settlementEditor.shouldDismiss) {
        if (state.settlementEditor.shouldDismiss) {
            viewModel.consumeSettlementEditorDismiss()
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
                text = state.finance?.name ?: stringResource(R.string.finance_name_placeholder),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall
            )
            IconButton(
                onClick = {
                    viewModel.resetParticipantOperation()
                    showParticipantManagement = true
                },
                enabled = !state.isLoading &&
                    state.finance?.isGroup == true &&
                    !state.isSavingParticipant
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = stringResource(R.string.group_participants_manage)
                )
            }
            Box {
                IconButton(
                    onClick = { groupMenuExpanded = true },
                    enabled = !state.isLoading &&
                        state.finance?.isGroup == true &&
                        !state.groupDeletion.isDeleting
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.finance_more_options)
                    )
                }
                DropdownMenu(
                    expanded = groupMenuExpanded,
                    onDismissRequest = { groupMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (state.isOwner) R.string.finance_delete
                                    else R.string.group_leave
                                )
                            )
                        },
                        onClick = {
                            groupMenuExpanded = false
                            showDeleteGroupConfirmation = true
                            viewModel.clearGroupDeletionError()
                        }
                    )
                }
            }
        }

        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            state.loadErrorMessage != null -> Text(
                text = state.loadErrorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 16.dp)
            )

            state.finance?.isGroup != true -> Text(
                text = stringResource(R.string.group_participant_invalid_group),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 16.dp)
            )

            else -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .size(64.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.group_shared_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (state.isShared) {
                        Text(
                            text = stringResource(
                                R.string.group_members_count,
                                state.finance?.memberCount ?: 1
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                TabRow(selectedTabIndex = selectedTab.ordinal) {
                    GroupFinanceTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = {
                                Text(
                                    stringResource(
                                        when (tab) {
                                            GroupFinanceTab.EXPENSES -> R.string.group_tab_expenses
                                            GroupFinanceTab.BALANCES -> R.string.group_tab_balances
                                        }
                                    )
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                val groupedExpenses = remember(state.expenses) {
                    state.expenses
                        .groupBy { it.date }
                        .entries
                        .sortedByDescending { it.key }
                }

                val groupedSettlements = remember(state.overview?.settlements) {
                    (state.overview?.settlements ?: emptyList())
                        .groupBy {
                            Instant.ofEpochMilli(it.createdAt)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .toString()
                        }
                        .entries
                        .sortedByDescending { it.key }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedTab) {
                        GroupFinanceTab.BALANCES -> {
                            item(key = "balances-heading") {
                                Text(
                                    text = stringResource(R.string.group_balances_heading),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                            if (state.overviewErrorMessage != null) {
                                item(key = "overview-error") {
                                    Text(
                                        text = state.overviewErrorMessage.orEmpty(),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            } else {
                                val overview = state.overview
                                if (overview == null) {
                                    item(key = "balances-unavailable") {
                                        Text(
                                            text = stringResource(
                                                R.string.group_overview_load_error
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    items(
                                        overview.participants,
                                        key = { "balance:${it.id}" }
                                    ) { participant ->
                                        val balance = overview.balancesCents[participant.id]
                                        if (balance == null) {
                                            Text(
                                                text = stringResource(
                                                    R.string.group_overview_invalid_data
                                                ),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        } else {
                                            BalanceRow(
                                                participant = participant,
                                                balanceCents = balance,
                                                currentUid = state.currentUid
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "suggestions-heading") {
                                Text(
                                    text = stringResource(R.string.group_suggestions_heading),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                            if (state.overviewErrorMessage == null) {
                                val overview = state.overview
                                if (overview == null) {
                                    item(key = "suggestions-unavailable") {
                                        Text(
                                            text = stringResource(
                                                R.string.group_overview_load_error
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else if (overview.suggestions.isEmpty()) {
                                    item(key = "suggestions-empty") {
                                        Text(
                                            text = stringResource(
                                                R.string.group_suggestions_empty
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    items(
                                        overview.suggestions,
                                        key = {
                                            "suggestion:${it.fromParticipantId}:" +
                                                it.toParticipantId
                                        }
                                    ) { suggestion ->
                                        SettlementSuggestionRow(
                                            suggestion = suggestion,
                                            participants = overview.participants,
                                            currentUid = state.currentUid,
                                            enabled = !state.settlementEditor.isOpen &&
                                                !state.settlementFeedback.isVoiding &&
                                                state.participants.size >= 2,
                                            onClick = {
                                                viewModel.clearSettlementFeedback()
                                                viewModel.startNewSettlement(suggestion)
                                            }
                                        )
                                    }
                                }
                            }

                            item(key = "settlements-heading") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.group_settlements_heading
                                        ),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.clearSettlementFeedback()
                                            viewModel.startNewSettlement()
                                        },
                                        enabled = !state.settlementEditor.isOpen &&
                                            !state.settlementFeedback.isVoiding &&
                                            state.participants.size >= 2
                                    ) {
                                        Text(stringResource(R.string.group_settlement_add))
                                    }
                                }
                            }
                            val settlementFeedback =
                                state.settlementFeedback.errorMessage
                                    ?: state.settlementFeedback.message
                            if (settlementFeedback != null) {
                                item(key = "settlement-feedback") {
                                    Text(
                                        text = settlementFeedback,
                                        color = if (
                                            state.settlementFeedback.errorMessage != null
                                        ) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                            if (state.overviewErrorMessage == null) {
                                val overview = state.overview
                                if (overview == null) {
                                    item(key = "settlements-unavailable") {
                                        Text(
                                            text = stringResource(
                                                R.string.group_overview_load_error
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else if (overview.settlements.isEmpty()) {
                                    item(key = "settlements-empty") {
                                        Text(
                                            text = stringResource(
                                                R.string.group_settlements_empty
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    groupedSettlements.forEach { (date, settlementsForDate) ->
                                        item(key = "settlement-date-header:$date") {
                                            DateSectionHeader(date = date)
                                        }
                                        items(
                                            settlementsForDate.sortedByDescending { it.createdAt },
                                            key = { "settlement:${it.id}" }
                                        ) { settlement ->
                                            SettlementHistoryRow(
                                                settlement = settlement,
                                                participants = overview.participants,
                                                enabled = !state.settlementFeedback.isVoiding,
                                                onVoid = { settlementToVoid = settlement }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        GroupFinanceTab.EXPENSES -> {
                            item(key = "expenses-heading") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.group_expenses_heading),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.startNewExpense()
                                            viewModel.clearExpenseFeedback()
                                        },
                                        enabled = !state.expenseFeedback.isDeleting
                                    ) {
                                        Text(stringResource(R.string.group_expense_add))
                                    }
                                }
                            }

                            val expenseFeedback =
                                state.expenseFeedback.errorMessage
                                    ?: state.expenseFeedback.message
                            if (expenseFeedback != null) {
                                item(key = "expense-feedback") {
                                    Text(
                                        text = expenseFeedback,
                                        color = if (
                                            state.expenseFeedback.errorMessage != null
                                        ) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }

                            if (state.expenses.isEmpty()) {
                                item(key = "expenses-empty") {
                                    Text(
                                        text = stringResource(R.string.group_expenses_empty),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                groupedExpenses.forEach { (date, expensesForDate) ->
                                    item(key = "group-date-header:$date") {
                                        DateSectionHeader(date = date)
                                    }
                                    items(
                                        expensesForDate.sortedByDescending { it.createdAt },
                                        key = { "expense:${it.id}" }
                                    ) { expense ->
                                        ExpenseRow(
                                            expense = expense,
                                            payerName = state.participants
                                                .firstOrNull { it.id == expense.payerId }
                                                ?.name.orEmpty(),
                                            enabled = !state.expenseFeedback.isDeleting,
                                            onEdit = {
                                                viewModel.loadExpenseForEditing(expense.id)
                                            },
                                            onDelete = { expenseToDelete = expense }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showParticipantManagement) {
        Dialog(
            onDismissRequest = {
                if (!state.isSavingParticipant) showParticipantManagement = false
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showParticipantManagement = false },
                            enabled = !state.isSavingParticipant
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_cancel)
                            )
                        }
                        Text(
                            text = stringResource(R.string.group_participants_heading),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val participantFeedback = state.participantErrorMessage
                            ?: state.participantMessage
                            ?: state.sharing.inviteMessage

                        if (participantFeedback != null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (state.participantErrorMessage != null) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                )
                            ) {
                                Text(
                                    text = participantFeedback,
                                    color = if (state.participantErrorMessage != null) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Card(
                            onClick = {
                                showParticipantManagement = false
                                viewModel.clearInviteFeedback()
                                showInviteDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            enabled = !state.isSavingParticipant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Email,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.group_invite_action),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = stringResource(R.string.group_invite_message),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(
                                R.string.group_participants_count,
                                state.participants.size
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        if (state.participants.isEmpty()) {
                            Text(
                                text = stringResource(R.string.group_participants_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.participants.forEach { participant ->
                                ParticipantRow(
                                    participant = participant,
                                    currentUid = state.currentUid,
                                    enabled = !state.isSavingParticipant,
                                    onEdit = {
                                        viewModel.resetParticipantOperation()
                                        showParticipantManagement = false
                                        participantToRename = participant
                                    },
                                    onRemove = { participantToRemove = participant }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            showParticipantManagement = false
                            viewModel.resetParticipantOperation()
                            showAddDialog = true
                        },
                        enabled = !state.isSavingParticipant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.group_participant_add),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddGroupParticipantDialog(
            isSaving = state.isSavingParticipant,
            submissionError = state.participantErrorMessage,
            onDismiss = {
                showAddDialog = false
                viewModel.resetParticipantOperation()
                showParticipantManagement = true
            },
            onInputChanged = viewModel::clearParticipantFeedback,
            onConfirm = viewModel::addParticipant
        )
    }

    participantToRename?.let { participant ->
        AddGroupParticipantDialog(
            title = stringResource(R.string.group_participant_rename_title),
            confirmLabel = stringResource(R.string.common_save),
            initialName = participant.name,
            isSaving = state.isSavingParticipant,
            submissionError = state.participantErrorMessage,
            onDismiss = {
                participantToRename = null
                viewModel.resetParticipantOperation()
                showParticipantManagement = true
            },
            onInputChanged = viewModel::clearParticipantFeedback,
            onConfirm = { viewModel.renameParticipant(participant.id, it) }
        )
    }

    if (showInviteDialog) {
        InviteMemberDialog(
            isSending = state.sharing.isInviting,
            submissionError = state.sharing.inviteError,
            onDismiss = {
                showInviteDialog = false
                viewModel.resetInvite()
                showParticipantManagement = true
            },
            onInputChanged = viewModel::clearInviteFeedback,
            onConfirm = viewModel::inviteByEmail
        )
    }

    // Tras unirse a un grupo compartido: "¿quién eres?" para asociar los gastos a la cuenta.
    if (state.needsIdentity && !identityDismissed && !showJoinNameDialog) {
        AlertDialog(
            onDismissRequest = { identityDismissed = true },
            title = { Text(stringResource(R.string.group_identity_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(stringResource(R.string.group_identity_message))
                    state.sharing.identityError?.let { message ->
                        Text(text = message, color = MaterialTheme.colorScheme.error)
                    }
                    state.participants
                        .filter { it.isActive && it.linkedUid == null }
                        .forEach { participant ->
                            TextButton(
                                onClick = { viewModel.linkMeToParticipant(participant.id) },
                                enabled = !state.sharing.isLinkingIdentity,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(participant.name)
                            }
                        }
                    TextButton(
                        onClick = {
                            viewModel.clearIdentityError()
                            showJoinNameDialog = true
                        },
                        enabled = !state.sharing.isLinkingIdentity,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.group_identity_new))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { identityDismissed = true }) {
                    Text(stringResource(R.string.group_identity_later))
                }
            }
        )
    }

    if (state.needsIdentity && showJoinNameDialog) {
        AddGroupParticipantDialog(
            title = stringResource(R.string.group_identity_name_title),
            confirmLabel = stringResource(R.string.group_identity_join),
            initialName = remember { viewModel.suggestedJoinName() },
            isSaving = state.sharing.isLinkingIdentity,
            submissionError = state.sharing.identityError,
            onDismiss = { showJoinNameDialog = false },
            onInputChanged = viewModel::clearIdentityError,
            onConfirm = viewModel::joinAsNewParticipant
        )
    }

    participantToRemove?.let { participant ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.group_participant_remove_title),
            message = stringResource(
                R.string.group_participant_remove_message,
                participant.name
            ),
            onDismiss = { participantToRemove = null },
            onConfirm = {
                participantToRemove = null
                viewModel.removeParticipant(participant.id)
            }
        )
    }

    if (state.expenseEditor.isOpen) {
        GroupExpenseDialog(
            currentUid = state.currentUid,
            groupId = state.finance?.id.orEmpty(),
            participants = state.participants,
            expense = state.expenseEditor.expense,
            shares = state.expenseEditor.shares,
            ambiguousPayerId = state.expenseEditor.legacyAmbiguousPayerId,
            isLoading = state.expenseEditor.isLoading,
            loadFailed = state.expenseEditor.loadFailed,
            isSaving = state.expenseEditor.isSaving,
            submissionError = state.expenseEditor.errorMessage,
            onDismiss = viewModel::dismissExpenseEditor,
            onInputChanged = viewModel::clearExpenseEditorError,
            onSubmit = viewModel::saveExpense
        )
    }

    if (state.settlementEditor.isOpen) {
        GroupSettlementDialog(
            currentUid = state.currentUid,
            groupId = state.finance?.id.orEmpty(),
            participants = state.participants,
            initialFromParticipantId = state.settlementEditor.fromParticipantId,
            initialToParticipantId = state.settlementEditor.toParticipantId,
            initialAmountText = state.settlementEditor.amountText,
            isSaving = state.settlementEditor.isSaving,
            pendingConfirmation = state.settlementEditor.pendingConfirmation,
            submissionError = state.settlementEditor.errorMessage,
            onDismiss = viewModel::dismissSettlementEditor,
            onInputChanged = viewModel::clearSettlementEditorError,
            onPrepare = viewModel::prepareSettlement,
            onCancelConfirmation = viewModel::cancelSettlementConfirmation,
            onConfirm = viewModel::confirmSettlement
        )
    }

    settlementToVoid?.let { settlement ->
        SettlementVoidConfirmationDialog(
            settlement = settlement,
            participants = state.participants,
            currentUid = state.currentUid,
            onDismiss = { settlementToVoid = null },
            onConfirm = {
                settlementToVoid = null
                viewModel.voidSettlement(settlement.id)
            }
        )
    }

    if (showDeleteGroupConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!state.groupDeletion.isDeleting) {
                    showDeleteGroupConfirmation = false
                }
            },
            title = {
                Text(
                    stringResource(
                        if (state.isOwner) R.string.group_delete_title
                        else R.string.group_leave
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(
                            if (state.isOwner) R.string.group_delete_message
                            else R.string.group_leave_message,
                            state.finance?.name.orEmpty()
                        )
                    )
                    if (state.groupDeletion.errorMessage != null) {
                        Text(
                            text = state.groupDeletion.errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (state.groupDeletion.isDeleting) {
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGroup {
                            showDeleteGroupConfirmation = false
                            onBack()
                        }
                    },
                    enabled = !state.groupDeletion.isDeleting
                ) {
                    Text(
                        stringResource(
                            if (state.groupDeletion.isDeleting) R.string.common_saving
                            else if (state.isOwner) R.string.finance_delete
                            else R.string.group_leave_confirm
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteGroupConfirmation = false },
                    enabled = !state.groupDeletion.isDeleting
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    expenseToDelete?.let { expense ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.group_expense_remove_title),
            message = stringResource(
                R.string.group_expense_remove_message,
                expense.description
            ),
            onDismiss = { expenseToDelete = null },
            onConfirm = {
                expenseToDelete = null
                viewModel.deleteExpense(expense.id)
            }
        )
    }
}

@Composable
private fun BalanceRow(
    participant: GroupParticipant,
    balanceCents: Long,
    currentUid: String = ""
) {
    val statusText = stringResource(
        when {
            balanceCents > 0 -> R.string.group_balance_creditor
            balanceCents < 0 -> R.string.group_balance_debtor
            else -> R.string.group_balance_settled
        }
    )
    val formattedBalance = EuroCurrencyFormatter.formatCents(balanceCents)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = participant.displayName(currentUid),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (balanceCents > 0) "+$formattedBalance" else formattedBalance,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun SettlementSuggestionRow(
    suggestion: SettlementSuggestion,
    participants: List<GroupParticipant>,
    currentUid: String = "",
    enabled: Boolean,
    onClick: () -> Unit
) {
    val from = participants.firstOrNull { it.id == suggestion.fromParticipantId }
    val to = participants.firstOrNull { it.id == suggestion.toParticipantId }
    if (from == null || to == null) {
        Text(
            text = stringResource(R.string.group_overview_invalid_data),
            color = MaterialTheme.colorScheme.error
        )
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.group_suggestion_summary,
                    from.displayName(currentUid),
                    to.displayName(currentUid),
                    EuroCurrencyFormatter.formatCents(suggestion.amountCents)
                ),
                style = MaterialTheme.typography.bodyLarge
            )
            Button(onClick = onClick, enabled = enabled) {
                Text(stringResource(R.string.group_suggestion_action))
            }
        }
    }
}

@Composable
private fun SettlementHistoryRow(
    settlement: Settlement,
    participants: List<GroupParticipant>,
    currentUid: String = "",
    enabled: Boolean,
    onVoid: () -> Unit
) {
    val from = participants.firstOrNull { it.id == settlement.fromParticipantId }
    val to = participants.firstOrNull { it.id == settlement.toParticipantId }
    if (from == null || to == null) {
        Text(
            text = stringResource(R.string.group_overview_invalid_data),
            color = MaterialTheme.colorScheme.error
        )
        return
    }

    val createdAtTime = remember(settlement.createdAt) {
        DateFormat.getTimeInstance(
            DateFormat.SHORT,
            Locale.forLanguageTag("es-ES")
        ).format(Date(settlement.createdAt))
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = createdAtTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.group_settlement_summary,
                        from.displayName(currentUid),
                        to.displayName(currentUid),
                        EuroCurrencyFormatter.formatCents(settlement.amountCents)
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                if (settlement.voidedAt != null) {
                    Text(
                        text = stringResource(R.string.group_settlement_void_status),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (settlement.voidedAt == null) {
                TextButton(onClick = onVoid, enabled = enabled) {
                    Text(stringResource(R.string.group_settlement_void_action))
                }
            }
        }
    }
}

@Composable
private fun SettlementVoidConfirmationDialog(
    settlement: Settlement,
    participants: List<GroupParticipant>,
    currentUid: String = "",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val from = participants.firstOrNull { it.id == settlement.fromParticipantId }
    val to = participants.firstOrNull { it.id == settlement.toParticipantId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_settlement_void_title)) },
        text = {
            if (from == null || to == null) {
                Text(
                    text = stringResource(R.string.group_overview_invalid_data),
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    stringResource(
                        R.string.group_settlement_void_message,
                        from.displayName(currentUid),
                        to.displayName(currentUid),
                        EuroCurrencyFormatter.formatCents(settlement.amountCents)
                    )
                )
            }
        },
        confirmButton = {
            if (from != null && to != null) {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(R.string.group_settlement_void_action))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
private fun ParticipantRow(
    participant: GroupParticipant,
    currentUid: String = "",
    enabled: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val isMe = participant.linkedUid != null && currentUid.isNotEmpty() && participant.linkedUid == currentUid
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = participant.name.firstOrNull()?.uppercase(Locale.ROOT) ?: "?",
                        color = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = participant.displayName(currentUid),
                    style = MaterialTheme.typography.bodyLarge
                )
                val statusText = stringResource(
                    if (participant.isActive) {
                        R.string.group_participant_active
                    } else {
                        R.string.group_participant_inactive
                    }
                )
                val linkedLabel = if (isMe) {
                    stringResource(R.string.group_participant_me_linked)
                } else if (participant.linkedUid != null) {
                    stringResource(R.string.group_participant_linked)
                } else null

                Text(
                    text = if (linkedLabel != null) "$statusText · $linkedLabel" else statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (participant.isActive) {
                IconButton(
                    onClick = onEdit,
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(
                            R.string.group_participant_rename_action,
                            participant.name
                        )
                    )
                }
                IconButton(
                    onClick = onRemove,
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(
                            R.string.group_participant_remove_action,
                            participant.name
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSectionHeader(date: String, modifier: Modifier = Modifier) {
    Text(
        text = formatDateHeader(date),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp, start = 4.dp)
    )
}

@Composable
private fun ExpenseRow(
    expense: SharedExpense,
    payerName: String,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.description,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.group_expense_payer_summary, payerName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = EuroCurrencyFormatter.formatCents(expense.amountCents),
                style = MaterialTheme.typography.bodyLarge
            )
            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(
                        R.string.group_expense_edit_action,
                        expense.description
                    )
                )
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(
                        R.string.group_expense_remove_action,
                        expense.description
                    )
                )
            }
        }
    }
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
