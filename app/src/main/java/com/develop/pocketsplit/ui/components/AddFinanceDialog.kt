package com.develop.pocketsplit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.develop.pocketsplit.R
import com.develop.pocketsplit.util.EuroAmountParser

@Composable
fun AddFinanceDialog(
    onDismiss: () -> Unit,
    isSaving: Boolean,
    submissionError: String?,
    onInputChanged: () -> Unit,
    onConfirm: (name: String, openingBalanceCents: Long) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var openingBalance by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var openingBalanceError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(R.string.finance_create_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = false
                        onInputChanged()
                    },
                    label = { Text(stringResource(R.string.finance_name_label)) },
                    singleLine = true,
                    enabled = !isSaving,
                    isError = nameError,
                    supportingText = {
                        if (nameError) {
                            Text(stringResource(R.string.finance_name_required))
                        }
                    }
                )
                OutlinedTextField(
                    value = openingBalance,
                    onValueChange = {
                        openingBalance = it
                        openingBalanceError = false
                        onInputChanged()
                    },
                    label = { Text(stringResource(R.string.finance_opening_balance_label)) },
                    singleLine = true,
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = openingBalanceError,
                    supportingText = {
                        if (openingBalanceError) {
                            Text(stringResource(R.string.finance_opening_balance_invalid))
                        }
                    }
                )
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
                    val parsedBalance = EuroAmountParser.parseToCents(openingBalance)
                    nameError = name.isBlank()
                    openingBalanceError = parsedBalance == null
                    if (!nameError && parsedBalance != null) {
                        onConfirm(name, parsedBalance)
                    }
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
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}