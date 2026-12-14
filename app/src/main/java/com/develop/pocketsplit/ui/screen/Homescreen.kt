package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupInvitation
import com.develop.pocketsplit.ui.components.AddGroupDialog
import com.develop.pocketsplit.ui.components.AddFinanceDialog
import com.develop.pocketsplit.ui.components.InvitationCard
import com.develop.pocketsplit.ui.components.RoundedListItem
import com.develop.pocketsplit.ui.theme.PocketSplitTheme
import com.develop.pocketsplit.ui.viewmodel.HomeUiState
import com.develop.pocketsplit.ui.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
    onNavigateToFinance: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddOptions by rememberSaveable { mutableStateOf(false) }
    var showPersonalDialog by rememberSaveable { mutableStateOf(false) }
    var showGroupDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.financeCreationSucceeded) {
        if (state.financeCreationSucceeded) {
            showPersonalDialog = false
            viewModel.resetFinanceCreationState()
        }
    }

    LaunchedEffect(state.groupCreationSucceeded) {
        if (state.groupCreationSucceeded) {
            showGroupDialog = false
            viewModel.resetGroupCreationState()
        }
    }

    HomeContent(
        modifier = modifier,
        state = state,
        onFinanceClick = { onNavigateToFinance(it.id) },
        onAddClick = {
            viewModel.resetFinanceCreationState()
            viewModel.resetGroupCreationState()
            showAddOptions = true
        },
        onRefresh = viewModel::refresh,
        onAcceptInvitation = viewModel::acceptInvitation,
        onDeclineInvitation = viewModel::declineInvitation
    )

    if (showAddOptions) {
        AddFinanceChoiceDialog(
            isLoggedIn = state.isLoggedIn,
            onDismiss = { showAddOptions = false },
            onCreatePersonal = {
                showAddOptions = false
                showPersonalDialog = true
            },
            onCreateGroup = {
                showAddOptions = false
                showGroupDialog = true
            }
        )
    }

    if (showPersonalDialog) {
        AddFinanceDialog(
            onDismiss = {
                showPersonalDialog = false
                viewModel.resetFinanceCreationState()
            },
            isSaving = state.isCreatingFinance,
            submissionError = state.financeCreationError,
            onInputChanged = viewModel::clearFinanceCreationError,
            onConfirm = viewModel::createPersonalFinance
        )
    }

    if (showGroupDialog) {
        AddGroupDialog(
            onDismiss = {
                showGroupDialog = false
                viewModel.resetGroupCreationState()
            },
            isSaving = state.isCreatingGroup,
            submissionError = state.groupCreationError,
            onInputChanged = viewModel::clearGroupCreationError,
            onConfirm = { name, participantNames, creatorIndex ->
                viewModel.createGroup(name, participantNames, creatorIndex)
            }
        )
    }
}

@Composable
private fun AddFinanceChoiceDialog(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onCreatePersonal: () -> Unit,
    onCreateGroup: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_add_choice_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onCreatePersonal,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.home_add_personal),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    onClick = onCreateGroup,
                    enabled = isLoggedIn,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = if (isLoggedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                        Text(
                            text = stringResource(R.string.home_add_group),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (isLoggedIn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }
                }

                if (!isLoggedIn) {
                    Text(
                        text = stringResource(R.string.group_create_guest_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onFinanceClick: (Finance) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    onAcceptInvitation: (GroupInvitation) -> Unit = {},
    onDeclineInvitation: (GroupInvitation) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // En la cabecera se pone el nombre y logo de la app (cambiar a futuro el logo)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_pocketsplit_logo),
                        contentDescription = "Logo de PocketSplit",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge
            )
        }

        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.titleMedium
        )

        if (state.pendingChanges > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.sync_pending_changes,
                    state.pendingChanges,
                    state.pendingChanges
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.refreshFailed) {
                Text(
                    text = stringResource(R.string.sync_refresh_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Invitaciones a grupos compartidos: se responden desde aquí.
                    if (state.invitationError != null) {
                        item(key = "invitation-error") {
                            Text(
                                text = state.invitationError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    items(state.invitations, key = { "invitation:${it.id}" }) { invitation ->
                        InvitationCard(
                            invitation = invitation,
                            isBusy = state.invitationBusyId == invitation.id,
                            onAccept = { onAcceptInvitation(invitation) },
                            onDecline = { onDeclineInvitation(invitation) }
                        )
                    }
                    if (state.finances.isEmpty()) {
                        item { Text(stringResource(R.string.home_empty)) }
                    }
                    items(state.finances, key = { it.id }) { finance ->
                        RoundedListItem(
                            text = finance.name,
                            icon = if (finance.isGroup) Icons.Default.Group else Icons.Default.Person,
                            onClick = { onFinanceClick(finance) }
                        )
                    }
                    // Botón "+" debajo de la lista, como en el mockup
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FilledTonalIconButton(
                                onClick = onAddClick,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.home_add)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    PocketSplitTheme {
        HomeContent(
            state = HomeUiState(
                finances = listOf(
                    Finance(name = "Gastos personales"),
                    Finance(name = "Viaje a Tenerife", isGroup = true)
                ),
                isLoading = false
            ),
            onFinanceClick = {},
            onAddClick = {}
        )
    }
}