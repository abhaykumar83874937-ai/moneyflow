package com.pushkar.moneyflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.ConfirmDeleteDialog
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.components.ProBadgePill
import com.pushkar.moneyflow.ui.components.ProLockedFeatureCard
import com.pushkar.moneyflow.ui.components.ProMetricCell
import com.pushkar.moneyflow.ui.components.RecurringEditorDialog
import com.pushkar.moneyflow.ui.components.rememberNotificationPermissionGate
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.ui.theme.WarningAmber
import com.pushkar.moneyflow.util.RecurringReminderEngine
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState

private enum class RecurringTabFilter(val label: String) {
    ALL("All"),
    BILLS_SUBS("Bills & Subs"),
    INCOME("Income"),
    DUE_SOON("Due Soon"),
    PAUSED("Paused")
}

@Composable
fun RecurringTransactionsScreen(
    uiState: MoneyFlowUiState,
    onBack: () -> Unit,
    onSaveRecurring: (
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
    ) -> Unit,
    onToggleEnabled: (RecurringTransactionEntity, Boolean) -> Unit,
    onRecordOccurrenceNow: (RecurringTransactionEntity) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onProcessDueNow: () -> Unit,
    onToggleRecurringAlerts: (Boolean) -> Unit = {},
    onOpenProScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val currency = uiState.settings.currencyCode
    val isProRecurringUnlocked = uiState.monetizationConfig.isFeatureUnlocked(ProFeature.RECURRING_CASHFLOW_INSIGHTS)
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var selectedFilter by remember { mutableStateOf(RecurringTabFilter.ALL) }

    val permissionGate = rememberNotificationPermissionGate(
        reasonDescription = "Notification permission is required before enabling automated bill & subscription reminders."
    )

    val filteredRules = remember(uiState.recurringTransactions, selectedFilter) {
        val now = System.currentTimeMillis()
        when (selectedFilter) {
            RecurringTabFilter.ALL -> uiState.recurringTransactions
            RecurringTabFilter.BILLS_SUBS -> uiState.recurringTransactions.filter {
                it.type == TransactionType.EXPENSE.name
            }
            RecurringTabFilter.INCOME -> uiState.recurringTransactions.filter {
                it.type == TransactionType.INCOME.name
            }
            RecurringTabFilter.DUE_SOON -> uiState.recurringTransactions.filter {
                it.isEnabled && RecurringReminderEngine.daysUntilDue(it.nextDueDateMillis, now) <= 7
            }
            RecurringTabFilter.PAUSED -> uiState.recurringTransactions.filter { !it.isEnabled }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("recurring_transactions_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("recurring_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = "Recurring & Bills",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Subscriptions, bills & income reminders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = {
                    editingItem = null
                    showEditorDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_recurring_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Rule")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Automated Reminders & Check Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (uiState.settings.recurringAlertsEnabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.recurringAlertsEnabled) {
                                Icons.Default.NotificationsActive
                            } else {
                                Icons.Default.NotificationsOff
                            },
                            contentDescription = "Automated Reminders Status",
                            tint = if (uiState.settings.recurringAlertsEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (uiState.settings.recurringAlertsEnabled) {
                                    "Automated Reminders Active"
                                } else {
                                    "Automated Reminders Paused"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val dueCount = uiState.recurringCashflowSummary.dueWithin7DaysCount
                            Text(
                                text = "${uiState.recurringCashflowSummary.activeCount} active • $dueCount due within 7 days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.settings.recurringAlertsEnabled && permissionGate.hasPermission,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                permissionGate.runWithPermission {
                                    onToggleRecurringAlerts(true)
                                }
                            } else {
                                onToggleRecurringAlerts(false)
                            }
                        },
                        modifier = Modifier.testTag("recurring_alerts_master_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.recurringCashflowSummary.overdueCount > 0) {
                            "${uiState.recurringCashflowSummary.overdueCount} bill(s) awaiting payment"
                        } else {
                            "Daily background bill & income checks"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.recurringCashflowSummary.overdueCount > 0) {
                            ExpenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (uiState.recurringCashflowSummary.overdueCount > 0) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        }
                    )
                    TextButton(
                        onClick = onProcessDueNow,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("process_due_recurring_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Check Due Now")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.recurringTransactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_recurring_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No subscriptions or bills yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Set up monthly rent, streaming subscriptions, utility bills, or salary with automated reminders and optional auto-recording.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                editingItem = null
                                showEditorDialog = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Recurring Schedule")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            BannerAd(
                slot = AdPlacementSlot.RECURRING_BANNER,
                monetizationConfig = uiState.monetizationConfig
            )
        } else {
            // Monthly Recurring Summary Card
            val summary = uiState.recurringCashflowSummary
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recurring_summary_strip"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecurringSummaryCell(
                        label = "Bills / mo",
                        value = FinanceFormatters.formatCurrency(summary.monthlyExpense, currency),
                        color = ExpenseRed,
                        modifier = Modifier.weight(1f)
                    )
                    RecurringSummaryCell(
                        label = "Income / mo",
                        value = FinanceFormatters.formatCurrency(summary.monthlyIncome, currency),
                        color = IncomeGreen,
                        modifier = Modifier.weight(1f)
                    )
                    RecurringSummaryCell(
                        label = "Net / mo",
                        value = FinanceFormatters.formatCurrency(
                            summary.netMonthlyRecurring,
                            currency,
                            showSign = true
                        ),
                        color = if (summary.netMonthlyRecurring >= 0) IncomeGreen else ExpenseRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecurringTabFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedFilter == tab,
                        onClick = { selectedFilter = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("recurring_filter_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredRules.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No matching schedules in '${selectedFilter.label}'",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { selectedFilter = RecurringTabFilter.ALL },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Show All Schedules")
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredRules,
                        key = { it.id }
                    ) { item ->
                        RecurringTransactionCard(
                            item = item,
                            currencyCode = currency,
                            onToggleEnabled = { enabled -> onToggleEnabled(item, enabled) },
                            onRecordNow = { onRecordOccurrenceNow(item) },
                            onEdit = {
                                editingItem = item
                                showEditorDialog = true
                            },
                            onDelete = { itemToDelete = item }
                        )
                    }
                }

                // Pro Recurring Commitment & Cashflow Insights Card
                item {
                    if (isProRecurringUnlocked) {
                        val recInsights = uiState.proRecurringInsights
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pro_recurring_insights_card"),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Recurring Commitment Analysis",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Normalized monthly & annual fixed cashflow load",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    ProBadgePill(text = "PRO ACTIVE", isUnlocked = true)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProMetricCell(
                                        label = "Monthly Load",
                                        value = FinanceFormatters.formatCurrency(recInsights.monthlyRecurringExpenseCommitment, currency),
                                        subtext = "Fixed bills/mo",
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProMetricCell(
                                        label = "Annual Load",
                                        value = FinanceFormatters.formatCurrency(recInsights.annualRecurringExpenseProjection, currency),
                                        subtext = "12-mo fixed",
                                        modifier = Modifier.weight(1f)
                                    )
                                    ProMetricCell(
                                        label = "Due in 7 Days",
                                        value = FinanceFormatters.formatCurrency(recInsights.upcomingSevenDayTotal, currency),
                                        subtext = "${recInsights.upcomingSevenDayDueCount} rule(s)",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        ProLockedFeatureCard(
                            feature = ProFeature.RECURRING_CASHFLOW_INSIGHTS,
                            onOpenProScreen = onOpenProScreen,
                            customSubtitle = "Unlock normalized monthly & annual fixed-cost load, recurring net baseline, and 7-day due projections."
                        )
                    }
                }

                item {
                    NativeAdCard(
                        slot = AdPlacementSlot.RECURRING_NATIVE,
                        monetizationConfig = uiState.monetizationConfig
                    )
                }

                item {
                    BannerAd(
                        slot = AdPlacementSlot.RECURRING_BANNER,
                        monetizationConfig = uiState.monetizationConfig
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showEditorDialog) {
        RecurringEditorDialog(
            editingItem = editingItem,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            currencyCode = currency,
            onDismiss = {
                showEditorDialog = false
                editingItem = null
            },
            onSave = { id, amount, type, cat, method, note, freq, startMillis, enabled, reminderDays, autoRecord ->
                val performSave = {
                    onSaveRecurring(
                        id,
                        amount,
                        type,
                        cat,
                        method,
                        note,
                        freq,
                        startMillis,
                        enabled,
                        reminderDays,
                        autoRecord
                    )
                    showEditorDialog = false
                    editingItem = null
                }
                if (reminderDays >= 0) {
                    permissionGate.runWithPermission {
                        if (!uiState.settings.recurringAlertsEnabled) {
                            onToggleRecurringAlerts(true)
                        }
                        performSave()
                    }
                } else {
                    performSave()
                }
            }
        )
    }

    itemToDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Recurring Rule?",
            message = "Are you sure you want to delete '${target.note.ifBlank { target.categoryName }}'? Already recorded past transactions will remain in your history.",
            onConfirm = { onDeleteRecurring(target.id) },
            onDismiss = { itemToDelete = null }
        )
    }
}

@Composable
private fun RecurringSummaryCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun RecurringTransactionCard(
    item: RecurringTransactionEntity,
    currencyCode: String,
    onToggleEnabled: (Boolean) -> Unit,
    onRecordNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = item.type == TransactionType.INCOME.name
    val amountColor = if (isIncome) IncomeGreen else ExpenseRed
    val catColor = Color(item.categoryColorHex)
    val freqLabel = runCatching { RecurringFrequency.valueOf(item.frequency).label }
        .getOrDefault(item.frequency)
    val daysUntilDue = RecurringReminderEngine.daysUntilDue(item.nextDueDateMillis)
    val dueBadgeText = RecurringReminderEngine.formatDueBadgeText(item)
    val dueBadgeColor = when {
        !item.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        daysUntilDue < 0 -> ExpenseRed
        daysUntilDue <= 1 -> WarningAmber
        daysUntilDue <= 7 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val modeLabel = if (item.autoRecordEnabled) "Auto-record" else "Reminder only"
    val reminderLabel = RecurringReminderEngine.formatReminderTimingLabel(item.reminderDaysBefore)
    val showRecordNowAction = item.isEnabled && (!item.autoRecordEnabled || daysUntilDue <= 7)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recurring_item_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(catColor.copy(alpha = if (item.isEnabled) 0.16f else 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(item.categoryIcon),
                            contentDescription = item.categoryName,
                            tint = if (item.isEnabled) catColor else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = item.note.ifBlank { item.categoryName },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isEnabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = "$freqLabel • ${item.categoryName} • ${item.paymentMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$modeLabel • $reminderLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (item.isEnabled) 0.9f else 0.5f)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FinanceFormatters.formatCurrency(
                            amount = item.amount,
                            currencyCode = currencyCode,
                            isIncome = isIncome
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isEnabled) amountColor else MaterialTheme.colorScheme.outline
                    )
                    Switch(
                        checked = item.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("toggle_recurring_${item.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = dueBadgeColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = dueBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = dueBadgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showRecordNowAction) {
                        TextButton(
                            onClick = onRecordNow,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("record_now_recurring_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = "Record occurrence now",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isIncome) "Record" else "Mark Paid")
                        }
                    }

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_recurring_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit recurring schedule",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_recurring_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete recurring schedule",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
