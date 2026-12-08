package com.develop.pocketsplit.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.User
import com.develop.pocketsplit.ui.components.ConfirmActionDialog
import com.develop.pocketsplit.ui.components.DeleteAccountDialog
import com.develop.pocketsplit.ui.components.EditNameDialog
import com.develop.pocketsplit.ui.components.SettingsRow
import com.develop.pocketsplit.ui.components.SettingsSectionTitle
import com.develop.pocketsplit.ui.theme.PocketSplitTheme
import com.develop.pocketsplit.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = viewModel(),
    onOpenAccount: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenAccessibility: () -> Unit = {},
    onResetPreferences: () -> Unit = {},
    onSignedOut: () -> Unit = {},
    onSignIn: () -> Unit = {}
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditName by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }

    // Popup temporal tras restablecer. Los Snackbar se anuncian solos con TalkBack.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetDoneMessage = stringResource(R.string.settings_reset_done)

    Box(modifier = modifier.fillMaxSize()) {
        SettingsContent(
            user = user,
            modifier = Modifier.fillMaxSize(),
            onOpenAccountClick = onOpenAccount,
            onOpenAppearanceClick = onOpenAppearance,
            onOpenAccessibilityClick = onOpenAccessibility,
            onResetClick = { showResetConfirm = true },
            onEditNameClick = { viewModel.clearMessages(); showEditName = true },
            onLogoutClick = { showLogoutConfirm = true },
            onDeleteAccountClick = { viewModel.clearMessages(); showDelete = true },
            onSignInClick = onSignIn
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    if (showLogoutConfirm) {
        ConfirmActionDialog(
            title = stringResource(R.string.settings_logout_confirm_title),
            message = stringResource(R.string.settings_logout_confirm_message),
            confirmText = stringResource(R.string.settings_logout),
            onConfirm = {
                showLogoutConfirm = false
                viewModel.logout()
                onSignedOut()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }

    if (showResetConfirm) {
        ConfirmActionDialog(
            title = stringResource(R.string.settings_reset_confirm_title),
            message = stringResource(R.string.settings_reset_confirm_message),
            confirmText = stringResource(R.string.settings_reset_confirm_action),
            onConfirm = {
                showResetConfirm = false
                onResetPreferences()
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(resetDoneMessage)
                }
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    if (showEditName) {
        EditNameDialog(
            currentName = user?.name.orEmpty(),
            isLoading = state.isLoading,
            error = state.error,
            onConfirm = { newName -> viewModel.updateName(newName) { showEditName = false } },
            onDismiss = { viewModel.clearMessages(); showEditName = false }
        )
    }

    if (showDelete) {
        DeleteAccountDialog(
            isLoading = state.isLoading,
            error = state.error,
            onConfirm = { password ->
                viewModel.deleteAccount(password) {
                    showDelete = false
                    onSignedOut()
                }
            },
            onDismiss = { viewModel.clearMessages(); showDelete = false }
        )
    }
}

@Composable
fun SettingsContent(
    user: User?,
    modifier: Modifier = Modifier,
    onOpenAccountClick: () -> Unit = {},
    onOpenAppearanceClick: () -> Unit = {},
    onOpenAccessibilityClick: () -> Unit = {},
    onResetClick: () -> Unit = {},
    onEditNameClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onSignInClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )

        SettingsSectionTitle(text = stringResource(R.string.settings_account))

        if (user == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = stringResource(R.string.settings_guest_message),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Button(onClick = onSignInClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_sign_in))
            }
        } else {
            SettingsRow(
                title = user.name.ifBlank { stringResource(R.string.settings_user_fallback_name) },
                supportingText = user.email,
                onClick = onOpenAccountClick
            )
            OutlinedButton(onClick = onLogoutClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_logout))
            }
        }

        SettingsSectionTitle(
            text = stringResource(R.string.settings_preferences),
            modifier = Modifier.padding(top = 8.dp)
        )

        SettingsRow(
            title = stringResource(R.string.settings_appearance),
            supportingText = stringResource(R.string.settings_appearance_summary),
            leadingIcon = Icons.Default.Palette,
            onClick = onOpenAppearanceClick
        )

        SettingsRow(
            title = stringResource(R.string.settings_accessibility),
            supportingText = stringResource(R.string.settings_accessibility_summary),
            leadingIcon = Icons.Default.Accessibility,
            onClick = onOpenAccessibilityClick
        )

        OutlinedButton(onClick = onResetClick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_reset))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    PocketSplitTheme {
        SettingsContent(user = User("1", "Ana", "ana@correo.com"))
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenGuestPreview() {
    PocketSplitTheme { SettingsContent(user = null) }
}