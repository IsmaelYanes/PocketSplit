package com.develop.pocketsplit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.develop.pocketsplit.R
import com.develop.pocketsplit.domain.GroupSettlementDraft
import com.develop.pocketsplit.domain.GroupSettlementFormData
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.displayName
import com.develop.pocketsplit.util.EuroCurrencyFormatter

@Composable
fun GroupSettlementDialog(
    groupId: String,
    participants: List<GroupParticipant>,
    initialFromParticipantId: String,
    initialToParticipantId: String,
    initialAmountText: String,
    isSaving: Boolean,
    pendingConfirmation: GroupSettlementDraft?,
    submissionError: String?,
    onDismiss: () -> Unit,
    onInputChanged: () -> Unit,
    onPrepare: (GroupSettlementFormData) -> Unit,
    onCancelConfirmation: () -> Unit,
    onConfirm: () -> Unit,
    currentUid: String = ""
) {
    var fromParticipantId by remember(groupId, initialFromParticipantId) {
        mutableStateOf(initialFromParticipantId)
    }
    var toParticipantId by remember(groupId, initialToParticipantId) {
        mutableStateOf(initialToParticipantId)
    }
    var amountText by remember(groupId, initialAmountText) {
        mutableStateOf(initialAmountText)
    }

    AlertDialog(
        onDismissRequest = {
            if (!isSaving) {
                if (pendingConfirmation == null) onDismiss()
                else onCancelConfirmation()
            }
        },
        title = {
            Text(
                stringResource(
                    if (pendingConfirmation == null) {
                        R.string.group_settlement_create_title
                    } else {
                        R.string.group_settlement_confirm_title
                    }
                )
            )
        },
        text = {
            if (pendingConfirmation == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ParticipantPicker(
                        label = stringResource(R.string.group_settlement_from_label),
                        participants = participants,
                        selectedId = fromParticipantId,
                        currentUid = currentUid,
                        onSelect = {
                            fromParticipantId = it
                            onInputChanged()
                        }
                    )
                    ParticipantPicker(
                        label = stringResource(R.string.group_settlement_to_label),
                        participants = participants,
                        selectedId = toParticipantId,
                        currentUid = currentUid,
                        onSelect = {
                            toParticipantId = it
                            onInputChanged()
                        }
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            onInputChanged()
                        },
                        label = { Text(stringResource(R.string.group_settlement_amount_label)) },
                        singleLine = true,
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (submissionError != null) {
                        Text(
                            text = submissionError,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                val fromName = participants
                    .firstOrNull { it.id == pendingConfirmation.fromParticipantId }
                    ?.displayName(currentUid).orEmpty()
                val toName = participants
                    .firstOrNull { it.id == pendingConfirmation.toParticipantId }
                    ?.displayName(currentUid).orEmpty()
                Text(
                    stringResource(
                        R.string.group_settlement_confirm_message,
                        fromName,
                        toName,
                        EuroCurrencyFormatter.formatCents(pendingConfirmation.amountCents)
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (pendingConfirmation == null) {
                        onPrepare(
                            GroupSettlementFormData(
                                groupId = groupId,
                                fromParticipantId = fromParticipantId,
                                toParticipantId = toParticipantId,
                                amountText = amountText
                            )
                        )
                    } else {
                        onConfirm()
                    }
                },
                enabled = !isSaving && participants.size >= 2
            ) {
                Text(
                    stringResource(
                        if (pendingConfirmation == null) {
                            R.string.group_settlement_prepare
                        } else {
                            R.string.group_settlement_confirm
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (pendingConfirmation == null) onDismiss()
                    else onCancelConfirmation()
                },
                enabled = !isSaving
            ) {
                Text(
                    stringResource(
                        if (pendingConfirmation == null) {
                            R.string.common_cancel
                        } else {
                            R.string.group_settlement_back_to_form
                        }
                    )
                )
            }
        }
    )
}

@Composable
private fun ParticipantPicker(
    label: String,
    participants: List<GroupParticipant>,
    selectedId: String,
    currentUid: String = "",
    onSelect: (String) -> Unit
) {
    var expanded by remember(label) { mutableStateOf(false) }
    val selectedParticipant = participants.firstOrNull { it.id == selectedId }

    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = participants.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    selectedParticipant?.let {
                        if (it.isActive) it.displayName(currentUid)
                        else stringResource(
                            R.string.group_participant_inactive_name,
                            it.displayName(currentUid)
                        )
                    } ?: stringResource(R.string.group_settlement_participants_invalid)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                participants.forEach { participant ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (participant.isActive) participant.displayName(currentUid)
                                else stringResource(
                                    R.string.group_participant_inactive_name,
                                    participant.displayName(currentUid)
                                )
                            )
                        },
                        onClick = {
                            onSelect(participant.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
