package com.pushkar.moneyflow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.PaymentMethod
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.util.RecurringReminderEngine

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringEditorDialog(
    editingItem: RecurringTransactionEntity?,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        editingId: Long?,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        paymentMethod: String,
        note: String,
        frequency: RecurringFrequency,
        startDateMillis: Long,
        isEnabled: Boolean,
        reminderDaysBefore: Int,
        autoRecordEnabled: Boolean
    ) -> Unit
) {
    var selectedType by remember(editingItem) {
        mutableStateOf(
            editingItem?.let {
                runCatching { TransactionType.valueOf(it.type) }.getOrDefault(TransactionType.EXPENSE)
            } ?: TransactionType.EXPENSE
        )
    }

    val availableCategories = if (selectedType == TransactionType.EXPENSE) {
        expenseCategories
    } else {
        incomeCategories
    }

    var amountInput by remember(editingItem) {
        mutableStateOf(
            editingItem?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }

    var selectedCategoryName by remember(editingItem, selectedType, availableCategories) {
        mutableStateOf(
            editingItem?.categoryName?.takeIf { name ->
                availableCategories.any { it.name.equals(name, ignoreCase = true) }
            } ?: availableCategories.firstOrNull()?.name.orEmpty()
        )
    }

    var selectedFrequency by remember(editingItem) {
        mutableStateOf(
            editingItem?.let {
                runCatching { RecurringFrequency.valueOf(it.frequency) }.getOrDefault(RecurringFrequency.MONTHLY)
            } ?: RecurringFrequency.MONTHLY
        )
    }

    var selectedPaymentMethod by remember(editingItem) {
        mutableStateOf(editingItem?.paymentMethod ?: PaymentMethod.BANK_TRANSFER.label)
    }

    var startDateMillis by remember(editingItem) {
        mutableLongStateOf(editingItem?.startDateMillis ?: System.currentTimeMillis())
    }

    var noteInput by remember(editingItem) {
        mutableStateOf(editingItem?.note ?: "")
    }

    var isEnabled by remember(editingItem) {
        mutableStateOf(editingItem?.isEnabled ?: true)
    }

    var reminderDaysBefore by remember(editingItem) {
        mutableIntStateOf(editingItem?.reminderDaysBefore ?: 1)
    }

    var autoRecordEnabled by remember(editingItem) {
        mutableStateOf(editingItem?.autoRecordEnabled ?: true)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val symbol = SupportedCurrencies.symbolFor(currencyCode)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingItem != null) "Edit Recurring Rule" else "New Subscription or Bill",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (editingItem == null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Quick Templates",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecurringReminderEngine.quickTemplates.forEach { template ->
                            AssistChip(
                                onClick = {
                                    selectedType = template.type
                                    val targetCats = if (template.type == TransactionType.EXPENSE) {
                                        expenseCategories
                                    } else {
                                        incomeCategories
                                    }
                                    selectedCategoryName = targetCats.firstOrNull {
                                        it.name.equals(template.suggestedCategoryName, ignoreCase = true)
                                    }?.name ?: targetCats.firstOrNull()?.name.orEmpty()
                                    selectedFrequency = template.frequency
                                    selectedPaymentMethod = template.paymentMethod
                                    noteInput = template.title
                                    reminderDaysBefore = template.defaultReminderDaysBefore
                                    autoRecordEnabled = template.defaultAutoRecord
                                    errorMessage = null
                                },
                                label = { Text(template.title) },
                                modifier = Modifier.testTag(
                                    "template_chip_${template.title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Expense / Income Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionType.entries.forEach { type ->
                        val isSelected = selectedType == type
                        val activeColor = if (type == TransactionType.EXPENSE) ExpenseRed else IncomeGreen
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedType = type
                                    val newCats = if (type == TransactionType.EXPENSE) expenseCategories else incomeCategories
                                    selectedCategoryName = newCats.firstOrNull()?.name.orEmpty()
                                }
                                .testTag("recurring_type_${type.name.lowercase()}"),
                            color = if (isSelected) activeColor else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (type == TransactionType.EXPENSE) "Bill / Expense" else "Recurring Income",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Schedule Name / Note") },
                    placeholder = { Text("e.g., Monthly Rent, Netflix, Salary") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_note_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { valStr ->
                        if (valStr.count { it == '.' } <= 1 && valStr.all { it.isDigit() || it == '.' }) {
                            amountInput = valStr
                            errorMessage = null
                        }
                    },
                    label = { Text("Amount ($symbol)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_amount_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Recurrence Frequency",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurringFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = selectedFrequency == freq,
                            onClick = { selectedFrequency = freq },
                            label = { Text(freq.label) },
                            modifier = Modifier.testTag("freq_chip_${freq.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCategories.forEach { cat ->
                        val isSelected = cat.name.equals(selectedCategoryName, ignoreCase = true)
                        val catColor = Color(cat.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryName = cat.name },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = CategoryIconCatalog.iconFor(cat.iconKey),
                                    contentDescription = null,
                                    tint = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catColor.copy(alpha = 0.18f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Start / Next Due Date",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("recurring_due_date_button")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(FinanceFormatters.formatDateDisplay(startDateMillis))
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Automated Reminder Timing
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Automated Reminder",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurringReminderEngine.reminderDayOptions.forEach { (days, label) ->
                        FilterChip(
                            selected = reminderDaysBefore == days,
                            onClick = { reminderDaysBefore = days },
                            label = { Text(label) },
                            modifier = Modifier.testTag("reminder_days_chip_$days")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Auto-record vs Reminder-only toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Auto-record when due",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (autoRecordEnabled) {
                                    "Automatically logs this transaction on the due date."
                                } else {
                                    "Reminder only — mark as paid manually when ready."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoRecordEnabled,
                            onCheckedChange = { autoRecordEnabled = it },
                            modifier = Modifier.testTag("recurring_auto_record_switch")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = selectedPaymentMethod.equals(method.label, ignoreCase = true),
                            onClick = { selectedPaymentMethod = method.label },
                            label = { Text(method.label) }
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val parsed = amountInput.trim().toDoubleOrNull()
                            if (parsed == null || parsed <= 0.0) {
                                errorMessage = "Please enter a valid amount greater than 0."
                                return@Button
                            }
                            val chosenCat = availableCategories.firstOrNull {
                                it.name.equals(selectedCategoryName, ignoreCase = true)
                            } ?: availableCategories.firstOrNull()
                            if (chosenCat == null) {
                                errorMessage = "Please select a category."
                                return@Button
                            }
                            onSave(
                                editingItem?.id,
                                parsed,
                                selectedType,
                                chosenCat,
                                selectedPaymentMethod,
                                noteInput,
                                selectedFrequency,
                                startDateMillis,
                                isEnabled,
                                reminderDaysBefore,
                                autoRecordEnabled
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_recurring_button")
                    ) {
                        Text(if (editingItem != null) "Update" else "Save")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { startDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
