package com.develop.pocketsplit.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.develop.pocketsplit.R
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.FinanceTransaction
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndividualTransactionDialog(
    transactionToEdit: FinanceTransaction? = null,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onInputChanged: () -> Unit,
    onSubmit: (amountText: String, type: CategoryType, description: String, category: String, date: String) -> Unit
) {
    val isEditing = transactionToEdit != null
    var description by remember { mutableStateOf(transactionToEdit?.description.orEmpty()) }
    var amountText by remember { 
        mutableStateOf(
            if (transactionToEdit != null) (transactionToEdit.amountCents / 100.0).toString() else ""
        ) 
    }
    var selectedType by remember { mutableStateOf(transactionToEdit?.type ?: CategoryType.EXPENSE) }
    var dateText by remember { mutableStateOf(transactionToEdit?.date ?: LocalDate.now().toString()) }

    val incomeCategories = listOf("Salario / Ingresos", "Inversiones", "Regalos", "Otros")
    val expenseCategories = listOf("Alimentación", "Transporte", "Entretenimiento", "Vivienda", "Servicios", "Salud", "Educación", "Otros")
    val defaultCategories = if (selectedType == CategoryType.INCOME) incomeCategories else expenseCategories

    val initialCategory = transactionToEdit?.category ?: defaultCategories.first()
    var selectedCategory by remember(selectedType) { 
        mutableStateOf(
            if (initialCategory in defaultCategories) initialCategory else "Otros"
        )
    }
    var customCategoryText by remember { 
        mutableStateOf(
            if (initialCategory !in defaultCategories) initialCategory else ""
        )
    }
    var categoryExpanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_cancel)
                        )
                    }
                    Text(
                        text = if (isEditing) "Editar Movimiento" else stringResource(R.string.finance_add_movement),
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
                    Text(
                        text = stringResource(R.string.finance_movement_type),
                        style = MaterialTheme.typography.titleSmall
                    )

                    // Sliding Toggle Segmented Button for Type (Income vs Expense)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isIncome = selectedType == CategoryType.INCOME
                        val isDark = isSystemInDarkTheme()
                        val incomeContainer = if (isDark) Color(0xFF1B5E20) else Color(0xFFE8F5E9)
                        val incomeOnContainer = if (isDark) Color(0xFFE8F5E9) else Color(0xFF1B5E20)

                        val expenseContainer = if (isDark) Color(0xFF5C1D1D) else Color(0xFFFFEBEE)
                        val expenseOnContainer = if (isDark) Color(0xFFFFEBEE) else Color(0xFFB71C1C)

                        val incomeBg by animateColorAsState(
                            targetValue = if (isIncome) incomeContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                            animationSpec = tween(200)
                        )
                        val incomeTint = if (isIncome) incomeOnContainer else MaterialTheme.colorScheme.onSurfaceVariant

                        val expenseBg by animateColorAsState(
                            targetValue = if (!isIncome) expenseContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                            animationSpec = tween(200)
                        )
                        val expenseTint = if (!isIncome) expenseOnContainer else MaterialTheme.colorScheme.onSurfaceVariant

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                                .background(incomeBg)
                                .clickable(enabled = !isSaving) {
                                    selectedType = CategoryType.INCOME
                                    selectedCategory = incomeCategories.first()
                                    customCategoryText = ""
                                    onInputChanged()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = incomeTint, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.finance_income), color = incomeTint, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                                .background(expenseBg)
                                .clickable(enabled = !isSaving) {
                                    selectedType = CategoryType.EXPENSE
                                    selectedCategory = expenseCategories.first()
                                    customCategoryText = ""
                                    onInputChanged()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = expenseTint, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.finance_expense), color = expenseTint, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            onInputChanged()
                        },
                        label = { Text(stringResource(R.string.finance_amount_label)) },
                        singleLine = true,
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            onInputChanged()
                        },
                        label = { Text(stringResource(R.string.finance_description_label)) },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            onInputChanged()
                        },
                        label = { Text("Fecha (AAAA-MM-DD)") },
                        placeholder = { Text(LocalDate.now().toString()) },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { if (!isSaving) categoryExpanded = !categoryExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Categoría") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            defaultCategories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category) },
                                    onClick = {
                                        selectedCategory = category
                                        categoryExpanded = false
                                        onInputChanged()
                                    }
                                )
                            }
                        }
                    }

                    if (selectedCategory == "Otros") {
                        OutlinedTextField(
                            value = customCategoryText,
                            onValueChange = {
                                customCategoryText = it
                                onInputChanged()
                            },
                            label = { Text("Escribe la categoría personalizada") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Button(
                    onClick = {
                        val finalCategory = if (selectedCategory == "Otros") customCategoryText.trim().ifBlank { "Otros" } else selectedCategory
                        onSubmit(
                            amountText,
                            selectedType,
                            description,
                            finalCategory,
                            dateText.ifBlank { LocalDate.now().toString() }
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 48.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    Text(
                        stringResource(
                            if (isSaving) R.string.common_saving else R.string.finance_save
                        )
                    )
                }
            }
        }
    }
}
