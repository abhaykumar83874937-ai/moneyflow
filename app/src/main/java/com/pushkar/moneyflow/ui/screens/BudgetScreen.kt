package com.pushkar.moneyflow.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.ConfirmDeleteDialog
import com.pushkar.moneyflow.ui.components.MonthSelectorBar
import com.pushkar.moneyflow.ui.components.MonthlyBudgetOverviewChartCard
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.ui.theme.WarningAmber
import com.pushkar.moneyflow.viewmodel.BudgetStatusItem
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState

@Composable
fun BudgetScreen(
    uiState: MoneyFlowUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    onSaveBudget: (categoryName: String, limitAmount: Double, warningPercent: Int) -> Unit,
    onDeleteBudget: (budgetId: Long) -> Unit,
    onExportBudgetCsvToUri: (Uri) -> Unit = {},
    onShareBudgetCsv: () -> Unit = {},
    onExportFullReportCsvToUri: (Uri) -> Unit = {},
    onShareFullReportCsv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currency = uiState.settings.currencyCode
    var showOverallBudgetDialog by remember { mutableStateOf(false) }
    var editingCategoryBudget by remember { mutableStateOf<BudgetStatusItem?>(null) }
    var showAddCategoryBudgetDialog by remember { mutableStateOf(false) }
    var budgetToDelete by remember { mutableStateOf<BudgetStatusItem?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val saveBudgetCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportBudgetCsvToUri(uri)
        }
    }

    val saveFullReportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportFullReportCsvToUri(uri)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("budget_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Budget Planner",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Track monthly & category limits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            modifier = Modifier.testTag("budget_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.IosShare,
                                contentDescription = "Export Budget CSV",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save Budgets CSV") },
                                leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    saveBudgetCsvLauncher.launch(
                                        "MoneyFlow_Budget_Summaries_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Budgets CSV") },
                                leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    onShareBudgetCsv()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Save Full Report CSV") },
                                leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    saveFullReportCsvLauncher.launch(
                                        "MoneyFlow_Financial_Report_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Full Report CSV") },
                                leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    onShareFullReportCsv()
                                }
                            )
                        }
                    }

                    Button(
                        onClick = { showAddCategoryBudgetDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_category_budget_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Category Budget")
                    }
                }
            }
        }

        // Month Selector
        item {
            MonthSelectorBar(
                selectedYearMonth = uiState.selectedYearMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onResetToCurrent = onResetMonth
            )
        }

        // Overall Monthly Budget Card
        item {
            OverallMonthlyBudgetCard(
                overallBudget = uiState.overallMonthlyBudget,
                monthSpent = uiState.thisMonthSpending,
                currencyCode = currency,
                onEditOverallBudget = { showOverallBudgetDialog = true },
                onDeleteOverallBudget = { item -> budgetToDelete = item }
            )
        }

        // Monthly Budget Overview Chart (Distribution & Budget vs Spent)
        item {
            MonthlyBudgetOverviewChartCard(
                monthlyCategorySpending = uiState.monthlyCategorySpending,
                categoryBudgets = uiState.categoryBudgets,
                overallBudget = uiState.overallMonthlyBudget,
                monthSpent = uiState.thisMonthSpending,
                selectedYearMonth = uiState.selectedYearMonth,
                currencyCode = currency
            )
        }

        // Category Budgets Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category-Wise Budgets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showAddCategoryBudgetDialog = true }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Limit")
                }
            }
        }

        // Category Budgets List or Empty State
        if (uiState.categoryBudgets.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_category_budgets_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No category budgets set for this month",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Set spending limits for Food, Shopping, Bills, Transport, or custom categories to receive early warnings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { showAddCategoryBudgetDialog = true },
                            modifier = Modifier.testTag("empty_state_add_cat_budget_button")
                        ) {
                            Text("Create Category Budget")
                        }
                    }
                }
            }
        } else {
            items(
                items = uiState.categoryBudgets,
                key = { it.budgetId }
            ) { budgetItem ->
                CategoryBudgetCard(
                    item = budgetItem,
                    currencyCode = currency,
                    onEdit = { editingCategoryBudget = budgetItem },
                    onDelete = { budgetToDelete = budgetItem }
                )
            }

            item {
                NativeAdCard(
                    slot = AdPlacementSlot.BUDGET_NATIVE,
                    monetizationConfig = uiState.monetizationConfig,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        item {
            BannerAd(
                slot = AdPlacementSlot.BUDGET_BANNER,
                monetizationConfig = uiState.monetizationConfig,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showOverallBudgetDialog) {
        BudgetEditorDialog(
            title = "Monthly Total Budget",
            fixedCategoryName = "OVERALL",
            initialCategoryName = "OVERALL",
            initialLimit = uiState.overallMonthlyBudget?.limitAmount,
            initialWarningPercent = uiState.overallMonthlyBudget?.warningThresholdPercent ?: 80,
            expenseCategories = uiState.expenseCategories,
            currencyCode = currency,
            onDismiss = { showOverallBudgetDialog = false },
            onSave = { _, limit, warningPct ->
                onSaveBudget("OVERALL", limit, warningPct)
                showOverallBudgetDialog = false
            }
        )
    }

    if (showAddCategoryBudgetDialog || editingCategoryBudget != null) {
        val editing = editingCategoryBudget
        BudgetEditorDialog(
            title = if (editing != null) "Edit ${editing.categoryName} Budget" else "Set Category Budget",
            fixedCategoryName = editing?.categoryName,
            initialCategoryName = editing?.categoryName ?: uiState.expenseCategories.firstOrNull()?.name.orEmpty(),
            initialLimit = editing?.limitAmount,
            initialWarningPercent = editing?.warningThresholdPercent ?: 80,
            expenseCategories = uiState.expenseCategories,
            currencyCode = currency,
            onDismiss = {
                showAddCategoryBudgetDialog = false
                editingCategoryBudget = null
            },
            onSave = { categoryName, limit, warningPct ->
                onSaveBudget(categoryName, limit, warningPct)
                showAddCategoryBudgetDialog = false
                editingCategoryBudget = null
            }
        )
    }

    budgetToDelete?.let { target ->
        val label = if (target.categoryName == "OVERALL") "Monthly Total Budget" else "${target.categoryName} Budget"
        ConfirmDeleteDialog(
            title = "Delete $label?",
            message = "Are you sure you want to remove this budget limit? Your transactions will not be affected.",
            onConfirm = { onDeleteBudget(target.budgetId) },
            onDismiss = { budgetToDelete = null }
        )
    }
}

@Composable
private fun OverallMonthlyBudgetCard(
    overallBudget: BudgetStatusItem?,
    monthSpent: Double,
    currencyCode: String,
    onEditOverallBudget: () -> Unit,
    onDeleteOverallBudget: (BudgetStatusItem) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overall_monthly_budget_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Monthly Budget",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Total Monthly Budget",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (overallBudget != null) {
                                "Alert threshold at ${overallBudget.warningThresholdPercent}%"
                            } else {
                                "Set a cap for your total monthly spending"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onEditOverallBudget,
                        modifier = Modifier.testTag("edit_overall_budget_button")
                    ) {
                        Icon(
                            imageVector = if (overallBudget != null) Icons.Default.Edit else Icons.Default.Add,
                            contentDescription = "Set or edit monthly budget"
                        )
                    }
                    if (overallBudget != null) {
                        IconButton(
                            onClick = { onDeleteOverallBudget(overallBudget) },
                            modifier = Modifier.testTag("delete_overall_budget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete monthly budget",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (overallBudget != null) {
                val animatedProgress by animateFloatAsState(
                    targetValue = overallBudget.progressFraction,
                    label = "overall_budget_progress"
                )
                val statusColor = when {
                    overallBudget.isExceeded -> ExpenseRed
                    overallBudget.isNearLimit -> WarningAmber
                    else -> IncomeGreen
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Amount Spent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(overallBudget.spentAmount, currencyCode),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Monthly Limit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(overallBudget.limitAmount, currencyCode),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (overallBudget.remainingAmount >= 0) "Remaining" else "Over Limit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(
                                kotlin.math.abs(overallBudget.remainingAmount),
                                currencyCode
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (overallBudget.remainingAmount >= 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                ExpenseRed
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${overallBudget.usagePercent.toInt()}% of monthly budget used",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            overallBudget.isExceeded -> "LIMIT EXCEEDED"
                            overallBudget.isNearLimit -> "APPROACHING LIMIT"
                            else -> "ON TRACK"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }

                if (overallBudget.isNearLimit || overallBudget.isExceeded) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overall_budget_warning_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Budget Warning",
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (overallBudget.isExceeded) {
                                    "Warning: You have exceeded your monthly budget by ${
                                        FinanceFormatters.formatCurrency(
                                            kotlin.math.abs(overallBudget.remainingAmount),
                                            currencyCode
                                        )
                                    }."
                                } else {
                                    "Warning: Spending has reached ${overallBudget.usagePercent.toInt()}% of your monthly budget."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Current month spending: ${FinanceFormatters.formatCurrency(monthSpent, currencyCode)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onEditOverallBudget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_overall_budget_cta")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set Monthly Budget")
                }
            }
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    item: BudgetStatusItem,
    currencyCode: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        label = "cat_budget_${item.categoryName}"
    )
    val catColor = Color(item.colorHex)
    val statusColor = when {
        item.isExceeded -> ExpenseRed
        item.isNearLimit -> WarningAmber
        else -> catColor
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cat_budget_card_${item.categoryName.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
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
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(catColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(item.iconKey),
                            contentDescription = item.categoryName,
                            tint = catColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Spent ${FinanceFormatters.formatCurrency(item.spentAmount, currencyCode)} of ${
                                FinanceFormatters.formatCurrency(item.limitAmount, currencyCode)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit category budget",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete category budget",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.usagePercent.toInt()}% used",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (item.remainingAmount >= 0) {
                        "${FinanceFormatters.formatCurrency(item.remainingAmount, currencyCode)} remaining"
                    } else {
                        "Over by ${FinanceFormatters.formatCurrency(kotlin.math.abs(item.remainingAmount), currencyCode)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.remainingAmount >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
                )
            }

            if (item.isNearLimit || item.isExceeded) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Limit Warning",
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (item.isExceeded) {
                            "${item.categoryName} budget limit exceeded!"
                        } else {
                            "Approaching ${item.categoryName} budget limit (${item.usagePercent.toInt()}%)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetEditorDialog(
    title: String,
    fixedCategoryName: String?,
    initialCategoryName: String,
    initialLimit: Double?,
    initialWarningPercent: Int,
    expenseCategories: List<CategoryEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (categoryName: String, limitAmount: Double, warningPercent: Int) -> Unit
) {
    var selectedCategory by remember {
        mutableStateOf(
            fixedCategoryName ?: initialCategoryName.ifBlank {
                expenseCategories.firstOrNull()?.name ?: "Food"
            }
        )
    }
    var limitInput by remember {
        mutableStateOf(
            initialLimit?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var warningPercent by remember { mutableFloatStateOf(initialWarningPercent.toFloat()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val symbol = SupportedCurrencies.symbolFor(currencyCode)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (fixedCategoryName == null) {
                    Text(
                        text = "Select Expense Category",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        expenseCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory.equals(cat.name, ignoreCase = true),
                                onClick = { selectedCategory = cat.name },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() || it == '.' }) {
                            limitInput = value
                            errorMessage = null
                        }
                    },
                    label = { Text("Monthly Limit ($symbol)") },
                    placeholder = { Text("e.g., 500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )

                Column {
                    Text(
                        text = "Warning Alert at ${warningPercent.toInt()}% of limit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = warningPercent,
                        onValueChange = { warningPercent = it },
                        valueRange = 50f..95f,
                        steps = 8
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = limitInput.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Please enter a valid budget limit greater than 0."
                        return@Button
                    }
                    onSave(selectedCategory, amount, warningPercent.toInt())
                },
                modifier = Modifier.testTag("save_budget_dialog_button")
            ) {
                Text("Save Budget")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
