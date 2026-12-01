package com.develop.pocketsplit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.develop.pocketsplit.R

@Composable
fun AddGroupDialog(
    onDismiss: () -> Unit,
    isSaving: Boolean,
    submissionError: String?,
    onInputChanged: () -> Unit,
    onConfirm: (name: String, participantNames: List<String>) -> Unit
) {
    var groupName by rememberSaveable { mutableStateOf("") }
    var participantNames by rememberSaveable { mutableStateOf(listOf("", "")) }
    var groupNameError by rememberSaveable { mutableStateOf(false) }
    var participantNameErrors by rememberSaveable { mutableStateOf(listOf(false, false)) }
    var tooFewParticipantsError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.group_create_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = {
                        groupName = it
                        groupNameError = false
                        onInputChanged()
                    },
                    label = { Text(stringResource(R.string.group_name_label)) },
                    singleLine = true,
                    enabled = !isSaving,
                    isError = groupNameError,
                    supportingText = {
                        if (groupNameError) Text(stringResource(R.string.group_name_required))
                    }
                )

                participantNames.forEachIndexed { index, participantName ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = participantName,
                            onValueChange = { value ->
                                participantNames = participantNames.mapIndexed { itemIndex, item ->
                                    if (itemIndex == index) value else item
                                }
                                participantNameErrors = participantNameErrors.mapIndexed {
                                        itemIndex, error ->
                                    if (itemIndex == index) false else error
                                }
                                onInputChanged()
                            },
                            modifier = Modifier.weight(1f),
                            label = {
                                Text(
                                    stringResource(
                                        R.string.group_participant_label,
                                        index + 1
                                    )
                                )
                            },
                            singleLine = true,
                            enabled = !isSaving,
                            isError = participantNameErrors.getOrElse(index) { false },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words
                            ),
                            supportingText = {
                                if (participantNameErrors.getOrElse(index) { false }) {
                                    Text(stringResource(R.string.group_participant_required))
                                }
                            }
                        )
                        if (participantNames.size > 2) {
                            IconButton(
                                onClick = {
                                    participantNames = participantNames.filterIndexed {
                                            itemIndex, _ ->
                                        itemIndex != index
                                    }
                                    participantNameErrors = participantNameErrors.filterIndexed {
                                            itemIndex, _ ->
                                        itemIndex != index
                                    }
                                    tooFewParticipantsError = false
                                    onInputChanged()
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(
                                        R.string.group_participant_remove,
                                        index + 1
                                    )
                                )
                            }
                        }
                    }
                }

                if (tooFewParticipantsError) {
                    Text(
                        text = stringResource(R.string.group_participants_too_few),
                        color = MaterialTheme.colorScheme.error
                    )
                }

                TextButton(
                    onClick = {
                        participantNames = participantNames + ""
                        participantNameErrors = participantNameErrors + false
                        onInputChanged()
                    },
                    enabled = !isSaving
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.group_participant_add))
                }

                if (submissionError != null) {
                    Text(
                        text = submissionError,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val validation =
                        GroupCreationFormValidator.validate(groupName, participantNames)
                    groupNameError = validation.groupNameMissing
                    participantNameErrors = validation.participantNameMissing
                    tooFewParticipantsError = validation.tooFewParticipants
                    if (validation.isValid) onConfirm(groupName, participantNames)
                },
                enabled = !isSaving
            ) {
                Text(
                    stringResource(
                        if (isSaving) R.string.common_saving else R.string.common_create
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
