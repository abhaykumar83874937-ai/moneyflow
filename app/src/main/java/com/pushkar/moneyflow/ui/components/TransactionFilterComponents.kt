package com.pushkar.moneyflow.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.viewmodel.FilterState
import com.pushkar.moneyflow.viewmodel.TxDateFilter
import com.pushkar.moneyflow.viewmodel.TxTypeFilter

@Composable
fun QuickCategoryFilterStrip(
    categories: List<CategoryEntity>,
    selectedCategories: Set<String>,
    onToggleCategory: (String) -> Unit,
    onClearCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("quick_category_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedCategories.isEmpty(),
            onClick = onClearCategories,
            label = { Text("All Categories") },
            modifier = Modifier.testTag("quick_category_chip_all")
        )

        categories.forEach { cat ->
            val isSelected = selectedCategories.any { it.equals(cat.name, ignoreCase = true) }
            val catColor = Color(cat.colorHex)
            FilterChip(
                selected = isSelected,
                onClick = { onToggleCategory(cat.name) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(catColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(cat.iconKey),
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                },
                label = {
                    Text(
                        text = cat.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("quick_category_chip_${cat.name}")
            )
        }
    }
}

@Composable
fun ActiveFiltersSummaryStrip(
    filterState: FilterState,
    selectedYearMonth: String,
    categoryColorMap: Map<String, Long>,
    onClearSearch: () -> Unit,
    onResetType: () -> Unit,
    onRemoveCategory: (String) -> Unit,
    onResetPaymentMethod: () -> Unit,
    onResetDateFilter: () -> Unit,
    onResetProFilters: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = filterState.isAnyFilterActive,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val selectedCats = filterState.effectiveSelectedCategories
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp)
                .testTag("active_filters_summary_strip"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filterState.searchQuery.isNotBlank()) {
                InputChip(
                    selected = true,
                    onClick = onClearSearch,
                    label = { Text("Search: \"${filterState.searchQuery.trim()}\"") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove search filter",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            if (filterState.typeFilter != TxTypeFilter.ALL) {
                InputChip(
                    selected = true,
                    onClick = onResetType,
                    label = { Text("Type: ${filterState.typeFilter.label}") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove type filter",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            selectedCats.forEach { catName ->
                val colorHex = categoryColorMap[catName]
                InputChip(
                    selected = true,
                    onClick = { onRemoveCategory(catName) },
                    leadingIcon = if (colorHex != null) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorHex))
                            )
                        }
                    } else null,
                    label = { Text(catName) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove $catName filter",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("active_filter_cat_$catName")
                )
            }

            if (filterState.dateFilter != TxDateFilter.ALL_TIME) {
                InputChip(
                    selected = true,
                    onClick = onResetDateFilter,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(filterState.formattedDateSummary(selectedYearMonth)) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove date filter",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("active_filter_date_chip")
                )
            }

            if (filterState.paymentMethodFilter != "ALL") {
                InputChip(
                    selected = true,
                    onClick = onResetPaymentMethod,
                    label = { Text(filterState.paymentMethodFilter) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove payment method filter",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            if (filterState.isProFilterActive) {
                InputChip(
                    selected = true,
                    onClick = onResetProFilters,
                    label = { Text("Pro Filters") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove Pro filters",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            TextButton(
                onClick = onClearAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("active_strip_clear_all_button")
            ) {
                Text("Clear All", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilterBottomSheet(
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    allTransactions: List<TransactionEntity>,
    typeFilter: TxTypeFilter,
    initialSelectedCategories: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftSelection by remember(initialSelectedCategories) {
        mutableStateOf(initialSelectedCategories)
    }
    var categoryQuery by remember { mutableStateOf("") }

    val txCountByCategory = remember(allTransactions) {
        allTransactions.groupingBy { it.categoryName }.eachCount()
    }

    val visibleExpenseCats = remember(expenseCategories, typeFilter, categoryQuery) {
        if (typeFilter == TxTypeFilter.INCOME) emptyList()
        else expenseCategories.filter {
            categoryQuery.isBlank() || it.name.contains(categoryQuery.trim(), ignoreCase = true)
        }
    }
    val visibleIncomeCats = remember(incomeCategories, typeFilter, categoryQuery) {
        if (typeFilter == TxTypeFilter.EXPENSE) emptyList()
        else incomeCategories.filter {
            categoryQuery.isBlank() || it.name.contains(categoryQuery.trim(), ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("category_filter_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Filter by Categories",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (draftSelection.isEmpty()) {
                            "Showing all categories"
                        } else {
                            "${draftSelection.size} category(s) selected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (draftSelection.isNotEmpty()) {
                    TextButton(
                        onClick = { draftSelection = emptySet() },
                        modifier = Modifier.testTag("category_sheet_clear_button")
                    ) {
                        Text("Clear")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = categoryQuery,
                onValueChange = { categoryQuery = it },
                placeholder = { Text("Find a category…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (categoryQuery.isNotEmpty()) {
                        IconButton(onClick = { categoryQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear category search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_sheet_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (visibleExpenseCats.isNotEmpty()) {
                    item {
                        Text(
                            text = "EXPENSE CATEGORIES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(
                        items = visibleExpenseCats,
                        key = { "exp_${it.name}" }
                    ) { cat ->
                        val isChecked = draftSelection.any { it.equals(cat.name, ignoreCase = true) }
                        CategoryFilterSheetRow(
                            category = cat,
                            transactionCount = txCountByCategory[cat.name] ?: 0,
                            selected = isChecked,
                            onToggle = {
                                draftSelection = if (isChecked) {
                                    draftSelection.filterNot { it.equals(cat.name, ignoreCase = true) }.toSet()
                                } else {
                                    draftSelection + cat.name
                                }
                            }
                        )
                    }
                }

                if (visibleIncomeCats.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "INCOME CATEGORIES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(
                        items = visibleIncomeCats,
                        key = { "inc_${it.name}" }
                    ) { cat ->
                        val isChecked = draftSelection.any { it.equals(cat.name, ignoreCase = true) }
                        CategoryFilterSheetRow(
                            category = cat,
                            transactionCount = txCountByCategory[cat.name] ?: 0,
                            selected = isChecked,
                            onToggle = {
                                draftSelection = if (isChecked) {
                                    draftSelection.filterNot { it.equals(cat.name, ignoreCase = true) }.toSet()
                                } else {
                                    draftSelection + cat.name
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onApply(emptySet())
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("category_sheet_show_all_button")
                ) {
                    Text("All Categories")
                }

                Button(
                    onClick = {
                        onApply(draftSelection)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("category_sheet_apply_button")
                ) {
                    Text(
                        if (draftSelection.isEmpty()) "Apply"
                        else "Apply (${draftSelection.size})"
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterSheetRow(
    category: CategoryEntity,
    transactionCount: Int,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val catColor = Color(category.colorHex)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .testTag("category_sheet_item_${category.name}"),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(catColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconCatalog.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    Text(
                        text = "$transactionCount logged",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateFilterBottomSheet(
    currentDateFilter: TxDateFilter,
    selectedYearMonth: String,
    customStartDateMillis: Long?,
    customEndDateMillis: Long?,
    onSelectPreset: (TxDateFilter) -> Unit,
    onOpenCustomRangePicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lastMonthDisplay = FinanceFormatters.formatYearMonthDisplay(
        FinanceFormatters.shiftYearMonth(FinanceFormatters.currentYearMonth(), -1)
    )
    val selectedMonthDisplay = FinanceFormatters.formatYearMonthDisplay(selectedYearMonth)
    val customRangeSubtitle = if (customStartDateMillis != null) {
        val end = customEndDateMillis ?: customStartDateMillis
        "${FinanceFormatters.formatDateDisplay(customStartDateMillis)} – ${FinanceFormatters.formatDateDisplay(end)}"
    } else {
        "Pick start & end dates on calendar"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .testTag("date_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Filter by Date",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose a quick preset or custom calendar range",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val options = listOf(
                Triple(TxDateFilter.ALL_TIME, "All Time", "Show every transaction"),
                Triple(TxDateFilter.TODAY, "Today", "Transactions from today"),
                Triple(TxDateFilter.LAST_7_DAYS, "Last 7 Days", "Past 7 calendar days"),
                Triple(TxDateFilter.LAST_30_DAYS, "Last 30 Days", "Past 30 calendar days"),
                Triple(TxDateFilter.THIS_MONTH, "Selected Month", selectedMonthDisplay),
                Triple(TxDateFilter.LAST_MONTH, "Last Month", lastMonthDisplay)
            )

            options.forEach { (preset, title, subtitle) ->
                val isSelected = currentDateFilter == preset
                DateFilterSheetOptionRow(
                    title = title,
                    subtitle = subtitle,
                    selected = isSelected,
                    onClick = {
                        onSelectPreset(preset)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("date_sheet_option_${preset.name.lowercase()}")
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            DateFilterSheetOptionRow(
                title = "Custom Date Range…",
                subtitle = customRangeSubtitle,
                selected = currentDateFilter == TxDateFilter.CUSTOM_RANGE,
                onClick = {
                    onDismiss()
                    onOpenCustomRangePicker()
                },
                trailingBadge = if (currentDateFilter == TxDateFilter.CUSTOM_RANGE) "Active" else "Pick",
                modifier = Modifier.testTag("date_sheet_option_custom_range")
            )
        }
    }
}

@Composable
private fun DateFilterSheetOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                RadioButton(
                    selected = selected,
                    onClick = onClick
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (trailingBadge != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangePickerDialog(
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    onConfirmRange: (startUtcMillis: Long?, endUtcMillis: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val dateRangePickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartMillis,
        initialSelectedEndDateMillis = initialEndMillis
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmRange(
                        dateRangePickerState.selectedStartDateMillis,
                        dateRangePickerState.selectedEndDateMillis
                    )
                    onDismiss()
                },
                enabled = dateRangePickerState.selectedStartDateMillis != null,
                modifier = Modifier.testTag("custom_date_range_confirm_button")
            ) {
                Text("Apply Range")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("custom_date_range_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    ) {
        DateRangePicker(
            state = dateRangePickerState,
            title = {
                Text(
                    text = "Select Date Range",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                )
            },
            showModeToggle = false,
            modifier = Modifier
                .height(460.dp)
                .testTag("custom_date_range_picker")
        )
    }
}
