package com.pushkar.moneyflow.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.PaymentMethod
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.ui.components.ActiveFiltersSummaryStrip
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryFilterBottomSheet
import com.pushkar.moneyflow.ui.components.CustomDateRangePickerDialog
import com.pushkar.moneyflow.ui.components.DateFilterBottomSheet
import com.pushkar.moneyflow.ui.components.MonthSelectorBar
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.components.ProBadgePill
import com.pushkar.moneyflow.ui.components.ProUpgradePromptDialog
import com.pushkar.moneyflow.ui.components.QuickCategoryFilterStrip
import com.pushkar.moneyflow.ui.components.TransactionItemCard
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState
import com.pushkar.moneyflow.viewmodel.TxDateFilter
import com.pushkar.moneyflow.viewmodel.TxSortOrder
import com.pushkar.moneyflow.viewmodel.TxTypeFilter

@Composable
fun TransactionsScreen(
    uiState: MoneyFlowUiState,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onOpenRecurring: () -> Unit,
    onViewTransactionDetails: (TransactionEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TxTypeFilter) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onToggleCategoryFilter: (String) -> Unit = {},
    onSelectedCategoriesChange: (Set<String>) -> Unit = {},
    onPaymentMethodFilterChange: (String) -> Unit,
    onDateFilterChange: (TxDateFilter) -> Unit,
    onCustomDateRangeSelected: (Long?, Long?) -> Unit = { _, _ -> },
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onResetMonth: () -> Unit = {},
    onSortOrderChange: (TxSortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onMinAmountFilterChange: (String) -> Unit = {},
    onMaxAmountFilterChange: (String) -> Unit = {},
    onRecurringOnlyFilterChange: (Boolean) -> Unit = {},
    onHighValueOnlyFilterChange: (Boolean) -> Unit = {},
    onOpenProScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currency = uiState.settings.currencyCode
    val filter = uiState.filterState
    val isProTxToolsUnlocked = uiState.monetizationConfig.isFeatureUnlocked(ProFeature.ADVANCED_TRANSACTION_TOOLS)
    var showSortMenu by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showDateSheet by remember { mutableStateOf(false) }
    var showCustomDateRangePicker by remember { mutableStateOf(false) }
    var showPaymentMethodMenu by remember { mutableStateOf(false) }
    var showProToolsPanel by remember { mutableStateOf(false) }
    var showProUpgradePrompt by remember { mutableStateOf(false) }

    val selectedCategories = filter.effectiveSelectedCategories
    val quickStripCategories = remember(
        filter.typeFilter,
        uiState.expenseCategories,
        uiState.incomeCategories
    ) {
        when (filter.typeFilter) {
            TxTypeFilter.EXPENSE -> uiState.expenseCategories
            TxTypeFilter.INCOME -> uiState.incomeCategories
            TxTypeFilter.ALL -> uiState.expenseCategories + uiState.incomeCategories
        }.distinctBy { it.name.lowercase() }
    }
    val categoryColorMap = remember(uiState.expenseCategories, uiState.incomeCategories) {
        (uiState.expenseCategories + uiState.incomeCategories).associate { it.name to it.colorHex }
    }

    val isAnyFilterActive = filter.isAnyFilterActive

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Top Title & Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transactions",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenRecurring,
                    modifier = Modifier.testTag("tx_screen_open_recurring_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = "Recurring Transactions",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = onAddExpense,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpenseRed,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tx_screen_add_expense_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Expense", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = onAddIncome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tx_screen_add_income_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Income", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Input (Notes, Categories, Payment Methods, and Amounts)
        OutlinedTextField(
            value = filter.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search note, category, method, or amount…") },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search")
            },
            trailingIcon = {
                if (filter.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_transactions_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Primary Filter Row: Type, Category Sheet, Date Range Sheet, Quick Date Presets, Payment Method, Sort & Pro
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Type Filter Chips
            TxTypeFilter.entries.forEach { tf ->
                FilterChip(
                    selected = filter.typeFilter == tf,
                    onClick = { onTypeFilterChange(tf) },
                    label = { Text(tf.label) },
                    modifier = Modifier.testTag("filter_type_${tf.name.lowercase()}")
                )
            }

            // Category Multi-Select Sheet Chip
            FilterChip(
                selected = selectedCategories.isNotEmpty(),
                onClick = { showCategorySheet = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Category,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    val catLabel = when (selectedCategories.size) {
                        0 -> "Categories: All"
                        1 -> "Category: ${selectedCategories.first()}"
                        else -> "Categories (${selectedCategories.size})"
                    }
                    Text(catLabel)
                },
                modifier = Modifier.testTag("filter_category_dropdown")
            )

            // Date Filter Sheet Chip (Presets + Custom Range)
            FilterChip(
                selected = filter.dateFilter != TxDateFilter.ALL_TIME,
                onClick = { showDateSheet = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        if (filter.dateFilter == TxDateFilter.ALL_TIME) "Date: All Time"
                        else filter.formattedDateSummary(uiState.selectedYearMonth)
                    )
                },
                modifier = Modifier.testTag("filter_date_dropdown")
            )

            // Quick Date Preset Chips
            listOf(
                TxDateFilter.TODAY,
                TxDateFilter.LAST_7_DAYS,
                TxDateFilter.LAST_30_DAYS,
                TxDateFilter.THIS_MONTH,
                TxDateFilter.LAST_MONTH
            ).forEach { df ->
                FilterChip(
                    selected = filter.dateFilter == df,
                    onClick = { onDateFilterChange(df) },
                    label = { Text(df.label) },
                    modifier = Modifier.testTag("filter_date_${df.name.lowercase()}")
                )
            }

            FilterChip(
                selected = filter.dateFilter == TxDateFilter.CUSTOM_RANGE,
                onClick = { showCustomDateRangePicker = true },
                label = { Text("Custom Range") },
                modifier = Modifier.testTag("filter_date_custom_range")
            )

            // Payment Method Filter Dropdown Chip
            Box {
                FilterChip(
                    selected = filter.paymentMethodFilter != "ALL",
                    onClick = { showPaymentMethodMenu = true },
                    label = {
                        Text(
                            if (filter.paymentMethodFilter == "ALL") "Method: All"
                            else "Method: ${filter.paymentMethodFilter}"
                        )
                    },
                    modifier = Modifier.testTag("filter_payment_method_dropdown")
                )
                DropdownMenu(
                    expanded = showPaymentMethodMenu,
                    onDismissRequest = { showPaymentMethodMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Payment Methods") },
                        onClick = {
                            onPaymentMethodFilterChange("ALL")
                            showPaymentMethodMenu = false
                        }
                    )
                    PaymentMethod.entries.forEach { pm ->
                        DropdownMenuItem(
                            text = { Text(pm.label) },
                            onClick = {
                                onPaymentMethodFilterChange(pm.label)
                                showPaymentMethodMenu = false
                            }
                        )
                    }
                }
            }

            // Sort Dropdown Chip
            Box {
                FilterChip(
                    selected = true,
                    onClick = { showSortMenu = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort order",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(filter.sortOrder.label) },
                    modifier = Modifier.testTag("sort_order_dropdown")
                )
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    TxSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onSortOrderChange(order)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            // Pro Advanced Filter & Analysis Toggle Chip
            FilterChip(
                selected = showProToolsPanel || filter.isProFilterActive,
                onClick = {
                    if (isProTxToolsUnlocked) {
                        showProToolsPanel = !showProToolsPanel
                    } else {
                        showProUpgradePrompt = true
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isProTxToolsUnlocked) Icons.Default.Tune else Icons.Default.Lock,
                        contentDescription = "Pro Advanced Filters",
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Pro Filters & Stats") },
                modifier = Modifier.testTag("pro_tx_tools_chip")
            )
        }

        // One-Tap Visual Category Filter Strip
        QuickCategoryFilterStrip(
            categories = quickStripCategories,
            selectedCategories = selectedCategories,
            onToggleCategory = onToggleCategoryFilter,
            onClearCategories = { onSelectedCategoriesChange(emptySet()) }
        )

        // Month Navigator when "Selected Month" date filter is active
        AnimatedVisibility(
            visible = filter.dateFilter == TxDateFilter.THIS_MONTH,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            MonthSelectorBar(
                selectedYearMonth = uiState.selectedYearMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onResetToCurrent = onResetMonth,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Active Filters Removable Chips Strip
        ActiveFiltersSummaryStrip(
            filterState = filter,
            selectedYearMonth = uiState.selectedYearMonth,
            categoryColorMap = categoryColorMap,
            onClearSearch = { onSearchQueryChange("") },
            onResetType = { onTypeFilterChange(TxTypeFilter.ALL) },
            onRemoveCategory = { cat -> onToggleCategoryFilter(cat) },
            onResetPaymentMethod = { onPaymentMethodFilterChange("ALL") },
            onResetDateFilter = { onDateFilterChange(TxDateFilter.ALL_TIME) },
            onResetProFilters = {
                onMinAmountFilterChange("")
                onMaxAmountFilterChange("")
                onRecurringOnlyFilterChange(false)
                onHighValueOnlyFilterChange(false)
            },
            onClearAll = onResetFilters
        )

        // Pro Advanced Transaction Tools Panel (Unlocked for Pro)
        if (isProTxToolsUnlocked && (showProToolsPanel || filter.isProFilterActive)) {
            val stats = uiState.proTransactionAnalysis
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("pro_tx_tools_panel"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pro Advanced Filters & Live Analysis",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        ProBadgePill(text = "PRO ACTIVE", isUnlocked = true)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.minAmountFilter,
                            onValueChange = onMinAmountFilterChange,
                            label = { Text("Min Amount") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pro_min_amount_input")
                        )
                        OutlinedTextField(
                            value = filter.maxAmountFilter,
                            onValueChange = onMaxAmountFilterChange,
                            label = { Text("Max Amount") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pro_max_amount_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filter.highValueOnlyFilter,
                            onClick = { onHighValueOnlyFilterChange(!filter.highValueOnlyFilter) },
                            label = {
                                Text(
                                    if (stats.highValueThreshold > 0.0) {
                                        "High-Value (≥ ${FinanceFormatters.formatCurrency(stats.highValueThreshold, currency)})"
                                    } else {
                                        "High-Value Only"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("pro_high_value_chip")
                        )
                        FilterChip(
                            selected = filter.recurringOnlyFilter,
                            onClick = { onRecurringOnlyFilterChange(!filter.recurringOnlyFilter) },
                            label = { Text("Recurring Only") },
                            modifier = Modifier.testTag("pro_recurring_only_chip")
                        )
                    }

                    Text(
                        text = "Avg: ${FinanceFormatters.formatCurrency(stats.averageAmount, currency)} • Median: ${FinanceFormatters.formatCurrency(stats.medianAmount, currency)} • Max: ${FinanceFormatters.formatCurrency(stats.largestAmount, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("pro_tx_live_stats_text")
                    )
                }
            }
        }

        // Result Count & Clear All Filters Action
        val filteredNet = uiState.filteredTransactions.sumOf {
            if (it.type == TransactionType.INCOME.name) it.amount else -it.amount
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${uiState.filteredTransactions.size} result(s) • Net: ${
                    FinanceFormatters.formatCurrency(filteredNet, currency, showSign = true)
                }",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("tx_result_count_text")
            )

            if (isAnyFilterActive) {
                TextButton(
                    onClick = onResetFilters,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("reset_filters_button")
                ) {
                    Text("Clear All Filters", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Transactions List or Empty State
        if (uiState.filteredTransactions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transactions_empty_state"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isAnyFilterActive) Icons.Default.FilterListOff else Icons.Default.ReceiptLong,
                                contentDescription = "Empty transactions",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isAnyFilterActive) "No matching transactions found" else "No transactions yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isAnyFilterActive) {
                                "No entries matched your current search or combined filters (type, category, payment method, or date)."
                            } else {
                                "Tap '+ Expense' or '+ Income' above to log your first transaction."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (isAnyFilterActive) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onResetFilters,
                                modifier = Modifier.testTag("empty_state_clear_filters_button")
                            ) {
                                Text("Clear All Filters")
                            }
                        }
                    }
                }

                BannerAd(
                    slot = AdPlacementSlot.TRANSACTIONS_BANNER,
                    monetizationConfig = uiState.monetizationConfig,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("transactions_list"),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = uiState.filteredTransactions,
                    key = { it.id }
                ) { tx ->
                    TransactionItemCard(
                        transaction = tx,
                        currencyCode = currency,
                        onEdit = onEditTransaction,
                        onDelete = onDeleteTransaction,
                        onViewDetails = onViewTransactionDetails
                    )
                }

                // Single Native Ad after all transaction rows (never between rows)
                item {
                    NativeAdCard(
                        slot = AdPlacementSlot.TRANSACTIONS_NATIVE,
                        monetizationConfig = uiState.monetizationConfig,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Clearly separated Banner Ad at the bottom of the Transactions list
                item {
                    BannerAd(
                        slot = AdPlacementSlot.TRANSACTIONS_BANNER,
                        monetizationConfig = uiState.monetizationConfig,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showCategorySheet) {
        CategoryFilterBottomSheet(
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            allTransactions = uiState.allTransactions,
            typeFilter = filter.typeFilter,
            initialSelectedCategories = selectedCategories,
            onApply = { updatedSelection ->
                if (updatedSelection.size == 1) {
                    onCategoryFilterChange(updatedSelection.first())
                } else {
                    onSelectedCategoriesChange(updatedSelection)
                }
            },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showDateSheet) {
        DateFilterBottomSheet(
            currentDateFilter = filter.dateFilter,
            selectedYearMonth = uiState.selectedYearMonth,
            customStartDateMillis = filter.customStartDateMillis,
            customEndDateMillis = filter.customEndDateMillis,
            onSelectPreset = onDateFilterChange,
            onOpenCustomRangePicker = { showCustomDateRangePicker = true },
            onDismiss = { showDateSheet = false }
        )
    }

    if (showCustomDateRangePicker) {
        CustomDateRangePickerDialog(
            initialStartMillis = filter.customStartDateMillis,
            initialEndMillis = filter.customEndDateMillis,
            onConfirmRange = onCustomDateRangeSelected,
            onDismiss = { showCustomDateRangePicker = false }
        )
    }

    if (showProUpgradePrompt) {
        ProUpgradePromptDialog(
            feature = ProFeature.ADVANCED_TRANSACTION_TOOLS,
            onDismiss = { showProUpgradePrompt = false },
            onOpenProScreen = onOpenProScreen
        )
    }
}
