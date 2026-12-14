package com.develop.pocketsplit.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.develop.pocketsplit.R

/**
 * Diálogo con un único campo de nombre. Se usa para añadir un participante, renombrarlo
 * y para elegir el nombre al unirse a un grupo.
 */
@Composable
fun AddGroupParticipantDialog(
    isSaving: Boolean,
    submissionError: String?,
    onDismiss: () -> Unit,
    onInputChanged: () -> Unit,
    onConfirm: (String) -> Unit,
    title: String = stringResource(R.string.group_participant_add_title),
    confirmLabel: String = stringResource(R.string.group_participant_add),
    initialName: String = ""
) {
    var name by rememberSaveable { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onInputChanged()
                    },
                    label = { Text(stringResource(R.string.group_participant_name_label)) },
                    singleLine = true,
                    enabled = !isSaving
                )
                if (submissionError != null) {
                    Text(
                        text = submissionError,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) stringResource(R.string.common_saving) else confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}