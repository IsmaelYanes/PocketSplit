package com.develop.pocketsplit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.develop.pocketsplit.R
import com.develop.pocketsplit.domain.GroupExpenseFormData
import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.model.displayName
import java.time.LocalDate

@Composable
fun GroupExpenseDialog(
    groupId: String,
    participants: List<GroupParticipant>,
    expense: SharedExpense?,
    shares: List<ExpenseShare>,
    ambiguousPayerId: String?,
    isLoading: Boolean,
    loadFailed: Boolean,
    isSaving: Boolean,
    submissionError: String?,
    currentUid: String = "",
    onDismiss: () -> Unit,
    onInputChanged: () -> Unit,
    onSubmit: (GroupExpenseFormData) -> Unit
) {
    val initialBeneficiaryIds = remember(expense?.id, shares) {
        shares.filter { it.isBeneficiary == true }.map { it.participantId }
    }
    val originalShareIds = remember(expense?.id, shares) { shares.map { it.participantId }.toSet() }
    var description by remember(expense?.id) {
        mutableStateOf(expense?.description.orEmpty())
    }
    var amountText by remember(expense?.id) {
        mutableStateOf(expense?.amountCents?.let(::formatCentsInput).orEmpty())
    }
    var date by remember(expense?.id) {
        mutableStateOf(expense?.date ?: LocalDate.now().toString())
    }
    var payerId by remember(expense?.id, participants) {
        mutableStateOf(
            expense?.payerId
                ?: participants.firstOrNull { it.isActive }?.id.orEmpty()
        )
    }
    var splitMethod by remember(expense?.id) {
        mutableStateOf(expense?.splitMethod ?: SplitMethod.EQUAL)
    }
    var beneficiaryIds by remember(expense?.id, shares) {
        mutableStateOf(initialBeneficiaryIds)
    }
    var splitValues by remember(expense?.id, shares) {
        mutableStateOf(
            shares.mapNotNull { share ->
                share.inputValue?.let {
                    share.participantId to formatSplitValue(it, splitMethod)
                }
            }.toMap()
        )
    }
    var legacyPayerIncluded by remember(expense?.id, ambiguousPayerId) {
        mutableStateOf<Boolean?>(null)
    }
    var payerMenuExpanded by remember { mutableStateOf(false) }
    var methodMenuExpanded by remember { mutableStateOf(false) }

    val payerOptions = participants.filter { it.isActive || it.id == expense?.payerId }
    val beneficiaryOptions = participants.filter {
        it.isActive || it.id in originalShareIds || it.id == expense?.payerId
    }

    Dialog(
        onDismissRequest = { if (!isLoading && !isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isLoading && !isSaving
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_cancel)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (expense == null && !loadFailed) {
                                R.string.group_expense_create_title
                            } else {
                                R.string.group_expense_edit_title
                            }
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (loadFailed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = submissionError.orEmpty(),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = description,
                            onValueChange = {
                                description = it
                                onInputChanged()
                            },
                            label = { Text(stringResource(R.string.group_expense_description_label)) },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = {
                                amountText = it
                                onInputChanged()
                            },
                            label = { Text(stringResource(R.string.group_expense_amount_label)) },
                            singleLine = true,
                            enabled = !isSaving,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = date,
                            onValueChange = {
                                date = it
                                onInputChanged()
                            },
                            label = { Text(stringResource(R.string.group_expense_date_label)) },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = stringResource(R.string.group_expense_payer_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Box {
                            OutlinedButton(
                                onClick = { payerMenuExpanded = true },
                                enabled = !isSaving && payerOptions.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    payerOptions.firstOrNull { it.id == payerId }?.displayName(currentUid)
                                        ?: stringResource(R.string.group_expense_payer_required)
                                )
                            }
                            DropdownMenu(
                                expanded = payerMenuExpanded,
                                onDismissRequest = { payerMenuExpanded = false }
                            ) {
                                payerOptions.forEach { participant ->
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
                                            payerId = participant.id
                                            payerMenuExpanded = false
                                            onInputChanged()
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.group_expense_method_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Box {
                            OutlinedButton(
                                onClick = { methodMenuExpanded = true },
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(splitMethodLabel(splitMethod)))
                            }
                            DropdownMenu(
                                expanded = methodMenuExpanded,
                                onDismissRequest = { methodMenuExpanded = false }
                            ) {
                                SplitMethod.entries.forEach { method ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(splitMethodLabel(method))) },
                                        onClick = {
                                            if (method != splitMethod) {
                                                splitMethod = method
                                                splitValues = emptyMap()
                                                onInputChanged()
                                            }
                                            methodMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (ambiguousPayerId != null) {
                            val ambiguousPayerName =
                                participants.firstOrNull { it.id == ambiguousPayerId }?.name
                                    ?: ambiguousPayerId
                            Text(
                                text = stringResource(
                                    R.string.group_expense_legacy_beneficiary_confirmation
                                ),
                                color = MaterialTheme.colorScheme.error
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = legacyPayerIncluded == true,
                                    onClick = {
                                        legacyPayerIncluded = true
                                        beneficiaryIds = (beneficiaryIds + ambiguousPayerId).distinct()
                                        onInputChanged()
                                    },
                                    enabled = !isSaving
                                )
                                Text(
                                    text = stringResource(
                                        R.string.group_expense_legacy_include_payer,
                                        ambiguousPayerName
                                    )
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = legacyPayerIncluded == false,
                                    onClick = {
                                        legacyPayerIncluded = false
                                        beneficiaryIds = beneficiaryIds - ambiguousPayerId
                                        onInputChanged()
                                    },
                                    enabled = !isSaving
                                )
                                Text(
                                    text = stringResource(
                                        R.string.group_expense_legacy_exclude_payer,
                                        ambiguousPayerName
                                    )
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.group_expense_beneficiaries_heading),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = stringResource(R.string.group_expense_split_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        beneficiaryOptions.forEach { participant ->
                            val isSelected = participant.id in beneficiaryIds
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            beneficiaryIds = if (checked) {
                                                (beneficiaryIds + participant.id).distinct()
                                            } else {
                                                beneficiaryIds - participant.id
                                            }
                                            if (participant.id == ambiguousPayerId) {
                                                legacyPayerIncluded = checked
                                            }
                                            onInputChanged()
                                        },
                                        enabled = !isSaving
                                    )
                                    Text(
                                        text = if (participant.isActive) participant.displayName(currentUid)
                                        else stringResource(
                                            R.string.group_participant_inactive_name,
                                            participant.displayName(currentUid)
                                        )
                                    )
                                }
                                if (isSelected && splitMethod != SplitMethod.EQUAL) {
                                    OutlinedTextField(
                                        value = splitValues[participant.id].orEmpty(),
                                        onValueChange = { value ->
                                            splitValues = splitValues + (participant.id to value)
                                            onInputChanged()
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    splitValueLabel(splitMethod),
                                                    participant.displayName(currentUid)
                                                )
                                            )
                                        },
                                        singleLine = true,
                                        enabled = !isSaving,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = if (splitMethod == SplitMethod.QUOTAS) {
                                                KeyboardType.Number
                                            } else {
                                                KeyboardType.Decimal
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 48.dp)
                                    )
                                }
                            }
                        }

                        if (submissionError != null) {
                            Text(
                                text = submissionError,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isLoading && !isSaving
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Button(
                        onClick = {
                            onSubmit(
                                GroupExpenseFormData(
                                    groupId = groupId,
                                    amountText = amountText,
                                    description = description,
                                    date = date,
                                    payerId = payerId,
                                    splitMethod = splitMethod,
                                    beneficiaryIds = beneficiaryIds,
                                    splitValues = splitValues,
                                    legacyAmbiguousPayerId = ambiguousPayerId,
                                    legacyPayerBeneficiaryIncluded = legacyPayerIncluded
                                )
                            )
                        },
                        enabled = !isLoading && !loadFailed && !isSaving
                    ) {
                        Text(
                            stringResource(
                                if (isSaving) R.string.common_saving
                                else if (expense == null && !loadFailed) {
                                    R.string.group_expense_create_save
                                } else {
                                    R.string.group_expense_edit_save
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun splitMethodLabel(method: SplitMethod): Int = when (method) {
    SplitMethod.EQUAL -> R.string.group_expense_method_equal
    SplitMethod.EXACT -> R.string.group_expense_method_exact
    SplitMethod.PERCENTAGE -> R.string.group_expense_method_percentage
    SplitMethod.QUOTAS -> R.string.group_expense_method_quotas
}

@Composable
private fun splitValueLabel(method: SplitMethod): Int = when (method) {
    SplitMethod.EQUAL -> R.string.group_expense_split_value_label
    SplitMethod.EXACT -> R.string.group_expense_exact_value_label
    SplitMethod.PERCENTAGE -> R.string.group_expense_percentage_value_label
    SplitMethod.QUOTAS -> R.string.group_expense_quota_value_label
}

private fun formatCentsInput(amountCents: Long): String =
    "${amountCents / 100}.${(amountCents % 100).toString().padStart(2, '0')}"

private fun formatSplitValue(value: Long, method: SplitMethod): String =
    when (method) {
        SplitMethod.EQUAL -> ""
        SplitMethod.EXACT, SplitMethod.PERCENTAGE -> formatCentsInput(value)
        SplitMethod.QUOTAS -> value.toString()
    }
