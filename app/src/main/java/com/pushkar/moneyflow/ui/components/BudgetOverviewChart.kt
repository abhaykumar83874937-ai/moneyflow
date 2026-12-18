package com.pushkar.moneyflow.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.ExpenseRedSoft
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.ui.theme.IncomeGreenSoft
import com.pushkar.moneyflow.ui.theme.WarningAmber
import com.pushkar.moneyflow.ui.theme.WarningAmberSoft
import com.pushkar.moneyflow.viewmodel.BudgetStatusItem
import com.pushkar.moneyflow.viewmodel.CategorySpendSummary
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot

enum class BudgetOverviewChartMode {
    DISTRIBUTION,
    BUDGET_VS_SPENT
}

enum class CategoryBudgetHealth {
    ON_TRACK,
    NEAR_LIMIT,
    EXCEEDED,
    UNBUDGETED
}

data class MonthlyBudgetOverviewEntry(
    val categoryName: String,
    val iconKey: String,
    val colorHex: Long,
    val spentAmount: Double,
    val spendingSharePercent: Float,
    val transactionCount: Int,
    val budgetLimit: Double?,
    val warningThresholdPercent: Int,
    val budgetUsagePercent: Float?,
    val remainingBudget: Double?,
    val health: CategoryBudgetHealth
)

fun buildMonthlyBudgetOverviewEntries(
    monthlyCategorySpending: List<CategorySpendSummary>,
    categoryBudgets: List<BudgetStatusItem>
): List<MonthlyBudgetOverviewEntry> {
    val budgetByCategory = categoryBudgets.associateBy { it.categoryName }
    val spendByCategory = monthlyCategorySpending.associateBy { it.categoryName }
    val totalMonthSpent = monthlyCategorySpending.sumOf { it.amount }

    val allCategoryNames = linkedSetOf<String>().apply {
        monthlyCategorySpending.forEach { add(it.categoryName) }
        categoryBudgets.forEach { add(it.categoryName) }
    }

    return allCategoryNames.map { categoryName ->
        val spend = spendByCategory[categoryName]
        val budget = budgetByCategory[categoryName]
        val spentAmount = spend?.amount ?: budget?.spentAmount ?: 0.0
        val sharePercent = when {
            spend != null -> spend.percentage
            totalMonthSpent > 0.0 -> ((spentAmount / totalMonthSpent) * 100.0).toFloat()
            else -> 0f
        }
        val limit = budget?.limitAmount
        val usagePercent = if (limit != null && limit > 0.0) {
            ((spentAmount / limit) * 100.0).toFloat()
        } else {
            null
        }
        val remaining = if (limit != null) limit - spentAmount else null
        val threshold = budget?.warningThresholdPercent ?: 80
        val health = when {
            limit == null -> CategoryBudgetHealth.UNBUDGETED
            spentAmount > limit -> CategoryBudgetHealth.EXCEEDED
            usagePercent != null && usagePercent >= threshold -> CategoryBudgetHealth.NEAR_LIMIT
            else -> CategoryBudgetHealth.ON_TRACK
        }

        MonthlyBudgetOverviewEntry(
            categoryName = categoryName,
            iconKey = spend?.iconKey ?: budget?.iconKey ?: "other",
            colorHex = spend?.colorHex ?: budget?.colorHex ?: 0xFF6366F1,
            spentAmount = spentAmount,
            spendingSharePercent = sharePercent,
            transactionCount = spend?.transactionCount ?: 0,
            budgetLimit = limit,
            warningThresholdPercent = threshold,
            budgetUsagePercent = usagePercent,
            remainingBudget = remaining,
            health = health
        )
    }.sortedWith(
        compareByDescending<MonthlyBudgetOverviewEntry> { it.spentAmount }
            .thenByDescending { it.budgetLimit ?: 0.0 }
            .thenBy { it.categoryName }
    )
}

@Composable
fun MonthlyBudgetOverviewChartCard(
    monthlyCategorySpending: List<CategorySpendSummary>,
    categoryBudgets: List<BudgetStatusItem>,
    overallBudget: BudgetStatusItem?,
    monthSpent: Double,
    selectedYearMonth: String,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val entries = remember(monthlyCategorySpending, categoryBudgets) {
        buildMonthlyBudgetOverviewEntries(monthlyCategorySpending, categoryBudgets)
    }
    val distributionEntries = remember(entries) {
        entries.filter { it.spentAmount > 0.0 }
    }
    var chartMode by remember { mutableStateOf(BudgetOverviewChartMode.DISTRIBUTION) }
    var selectedCategoryName by remember(selectedYearMonth, entries) {
        mutableStateOf<String?>(null)
    }
    val selectedEntry = remember(entries, selectedCategoryName) {
        entries.firstOrNull { it.categoryName == selectedCategoryName }
    }

    val chartProgress by animateFloatAsState(
        targetValue = if (entries.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "budget_overview_chart_progress"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("budget_overview_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monthly Budget Overview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = FinanceFormatters.formatYearMonthDisplay(selectedYearMonth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (overallBudget != null && overallBudget.limitAmount > 0.0) {
                    val statusColor = when {
                        overallBudget.isExceeded -> ExpenseRed
                        overallBudget.isNearLimit -> WarningAmber
                        else -> IncomeGreen
                    }
                    val statusBg = when {
                        overallBudget.isExceeded -> ExpenseRedSoft
                        overallBudget.isNearLimit -> WarningAmberSoft
                        else -> IncomeGreenSoft
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusBg
                    ) {
                        Text(
                            text = "${overallBudget.usagePercent.toInt()}% of budget",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                } else if (distributionEntries.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "${distributionEntries.size} categories",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = chartMode == BudgetOverviewChartMode.DISTRIBUTION,
                    onClick = { chartMode = BudgetOverviewChartMode.DISTRIBUTION },
                    label = { Text("Distribution") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("budget_chart_mode_distribution")
                )
                FilterChip(
                    selected = chartMode == BudgetOverviewChartMode.BUDGET_VS_SPENT,
                    onClick = { chartMode = BudgetOverviewChartMode.BUDGET_VS_SPENT },
                    label = { Text("Budget vs Spent") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("budget_chart_mode_comparison")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (entries.isEmpty()) {
                BudgetChartEmptyState(
                    message = "No monthly spending or budgets yet",
                    subtitle = "Add an expense or set a category budget to visualize spending distribution."
                )
            } else {
                AnimatedVisibility(
                    visible = selectedEntry != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    selectedEntry?.let { item ->
                        Column {
                            CategoryTooltipDetailCard(
                                entry = item,
                                currencyCode = currencyCode,
                                onDismiss = { selectedCategoryName = null }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }
                }

                when (chartMode) {
                    BudgetOverviewChartMode.DISTRIBUTION -> {
                        if (distributionEntries.isEmpty()) {
                            BudgetChartEmptyState(
                                message = "No expenses recorded this month",
                                subtitle = "Switch to Budget vs Spent to view your configured category limits."
                            )
                        } else {
                            SpendingDistributionSection(
                                entries = distributionEntries,
                                totalMonthSpent = monthSpent.takeIf { it > 0.0 }
                                    ?: distributionEntries.sumOf { it.spentAmount },
                                overallBudget = overallBudget,
                                categoryBudgetsTotal = categoryBudgets.sumOf { it.limitAmount },
                                selectedCategoryName = selectedCategoryName,
                                chartProgress = chartProgress,
                                currencyCode = currencyCode,
                                onSelectCategory = { name ->
                                    selectedCategoryName =
                                        if (selectedCategoryName == name) null else name
                                }
                            )
                        }
                    }

                    BudgetOverviewChartMode.BUDGET_VS_SPENT -> {
                        BudgetVsSpentSection(
                            entries = entries,
                            selectedCategoryName = selectedCategoryName,
                            chartProgress = chartProgress,
                            currencyCode = currencyCode,
                            onSelectCategory = { name ->
                                selectedCategoryName =
                                    if (selectedCategoryName == name) null else name
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpendingDistributionSection(
    entries: List<MonthlyBudgetOverviewEntry>,
    totalMonthSpent: Double,
    overallBudget: BudgetStatusItem?,
    categoryBudgetsTotal: Double,
    selectedCategoryName: String?,
    chartProgress: Float,
    currencyCode: String,
    onSelectCategory: (String) -> Unit
) {
    val activeEntry = entries.firstOrNull { it.categoryName == selectedCategoryName }
    val sliceRanges = remember(entries) {
        var cursor = 0f
        entries.map { entry ->
            val sweep = (entry.spendingSharePercent / 100f).coerceIn(0f, 1f) * 360f
            val range = cursor to (cursor + sweep)
            cursor += sweep
            entry to range
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 520.dp
        val donutBlock: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(184.dp)
                    .testTag("budget_distribution_donut"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(172.dp)
                        .pointerInput(sliceRanges) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val radius = hypot(dx, dy)
                                val outer = minOf(size.width, size.height) / 2f
                                val inner = outer * 0.42f
                                if (radius in inner..outer) {
                                    var angleFromTop =
                                        Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                                            .toFloat() + 90f
                                    if (angleFromTop < 0f) angleFromTop += 360f
                                    val hit = sliceRanges.firstOrNull { (_, range) ->
                                        angleFromTop >= range.first && angleFromTop <= range.second
                                    }?.first
                                    if (hit != null) {
                                        onSelectCategory(hit.categoryName)
                                    }
                                }
                            }
                        }
                ) {
                    val baseStroke = 26.dp.toPx()
                    val selectedStroke = 32.dp.toPx()
                    val gapDegrees = if (entries.size > 1) 1.8f else 0f

                    sliceRanges.forEach { (item, range) ->
                        val isSelected = selectedCategoryName == item.categoryName
                        val hasSelection = selectedCategoryName != null
                        val sweepFull = (range.second - range.first)
                        val animatedSweep = ((sweepFull - gapDegrees).coerceAtLeast(1.5f)) * chartProgress
                        val sliceAlpha = if (!hasSelection || isSelected) 1f else 0.38f

                        drawArc(
                            color = Color(item.colorHex).copy(alpha = sliceAlpha),
                            startAngle = -90f + range.first * chartProgress,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(
                                width = if (isSelected) selectedStroke else baseStroke,
                                cap = StrokeCap.Butt
                            )
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    if (activeEntry != null) {
                        Text(
                            text = activeEntry.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(activeEntry.spentAmount, currencyCode),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", activeEntry.spendingSharePercent)}% share",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(activeEntry.colorHex),
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Total Spent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(totalMonthSpent, currencyCode),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (overallBudget != null && overallBudget.limitAmount > 0.0) {
                            Text(
                                text = "of ${FinanceFormatters.formatCurrency(overallBudget.limitAmount, currencyCode)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val legendBlock: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                entries.forEach { entry ->
                    DistributionLegendRow(
                        entry = entry,
                        isSelected = selectedCategoryName == entry.categoryName,
                        currencyCode = currencyCode,
                        onClick = { onSelectCategory(entry.categoryName) }
                    )
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                donutBlock()
                legendBlock(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                donutBlock()
                Spacer(modifier = Modifier.height(10.dp))
                legendBlock(Modifier.fillMaxWidth())
            }
        }
    }

    if (overallBudget != null || categoryBudgetsTotal > 0.0) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (overallBudget != null) {
                val remLabel = if (overallBudget.remainingAmount >= 0) "Remaining" else "Over Limit"
                val remColor = if (overallBudget.remainingAmount >= 0) IncomeGreen else ExpenseRed
                Column {
                    Text(
                        text = "Monthly Limit $remLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FinanceFormatters.formatCurrency(
                            kotlin.math.abs(overallBudget.remainingAmount),
                            currencyCode
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = remColor
                    )
                }
            }

            if (categoryBudgetsTotal > 0.0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Category Budgets Allocated",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FinanceFormatters.formatCurrency(categoryBudgetsTotal, currencyCode),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DistributionLegendRow(
    entry: MonthlyBudgetOverviewEntry,
    isSelected: Boolean,
    currencyCode: String,
    onClick: () -> Unit
) {
    val catColor = Color(entry.colorHex)
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("budget_chart_legend_item_${entry.categoryName}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(catColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = entry.categoryName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subLabel = when {
                    entry.budgetLimit != null -> {
                        val pct = entry.budgetUsagePercent?.toInt() ?: 0
                        "Budget: ${FinanceFormatters.formatCurrency(entry.budgetLimit, currencyCode)} ($pct%)"
                    }
                    else -> "${entry.transactionCount} expense(s) • Unbudgeted"
                }
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = FinanceFormatters.formatCurrency(entry.spentAmount, currencyCode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", entry.spendingSharePercent)}%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = catColor
            )
        }
    }
}

@Composable
private fun BudgetVsSpentSection(
    entries: List<MonthlyBudgetOverviewEntry>,
    selectedCategoryName: String?,
    chartProgress: Float,
    currencyCode: String,
    onSelectCategory: (String) -> Unit
) {
    val maxScaleValue = remember(entries) {
        entries.maxOfOrNull { maxOf(it.spentAmount, it.budgetLimit ?: 0.0) }
            ?.coerceAtLeast(1.0)
            ?: 1.0
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val limitOutlineColor = MaterialTheme.colorScheme.outline

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Spent",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(trackColor.copy(alpha = 0.65f))
                    .border(1.dp, limitOutlineColor.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Budget Limit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_vs_spent_chart"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { entry ->
            val isSelected = selectedCategoryName == entry.categoryName
            val barColor = when (entry.health) {
                CategoryBudgetHealth.EXCEEDED -> ExpenseRed
                CategoryBudgetHealth.NEAR_LIMIT -> WarningAmber
                CategoryBudgetHealth.ON_TRACK -> IncomeGreen
                CategoryBudgetHealth.UNBUDGETED -> Color(entry.colorHex)
            }
            val rowBg = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                Color.Transparent
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(rowBg)
                    .clickable { onSelectCategory(entry.categoryName) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("budget_chart_bar_item_${entry.categoryName}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(entry.colorHex))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = entry.categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val amountSummary = if (entry.budgetLimit != null) {
                        "${FinanceFormatters.formatCurrency(entry.spentAmount, currencyCode)} / ${
                            FinanceFormatters.formatCurrency(entry.budgetLimit, currencyCode)
                        }"
                    } else {
                        "${FinanceFormatters.formatCurrency(entry.spentAmount, currencyCode)} (No limit)"
                    }
                    Text(
                        text = amountSummary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (entry.health == CategoryBudgetHealth.EXCEEDED) {
                            ExpenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    // Full scale subtle backdrop
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.28f),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )

                    // Budget limit track if budgeted
                    val limit = entry.budgetLimit
                    if (limit != null && limit > 0.0) {
                        val limitRatio = (limit / maxScaleValue).toFloat().coerceIn(0f, 1f)
                        val limitWidth = size.width * limitRatio
                        drawRoundRect(
                            color = trackColor.copy(alpha = 0.75f),
                            topLeft = Offset.Zero,
                            size = Size(limitWidth, size.height),
                            cornerRadius = corner
                        )
                        // Warning threshold marker line
                        val thresholdRatio =
                            (limitRatio * (entry.warningThresholdPercent / 100f)).coerceIn(0f, 1f)
                        val markerX = size.width * thresholdRatio
                        drawLine(
                            color = limitOutlineColor.copy(alpha = 0.55f),
                            start = Offset(markerX, 1.dp.toPx()),
                            end = Offset(markerX, size.height - 1.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }

                    // Spent bar
                    if (entry.spentAmount > 0.0) {
                        val spentRatio =
                            ((entry.spentAmount / maxScaleValue).toFloat().coerceIn(0f, 1f)) * chartProgress
                        val spentWidth = (size.width * spentRatio).coerceAtLeast(6.dp.toPx())
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(spentWidth, size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTooltipDetailCard(
    entry: MonthlyBudgetOverviewEntry,
    currencyCode: String,
    onDismiss: () -> Unit
) {
    val catColor = Color(entry.colorHex)
    val badgeColor = when (entry.health) {
        CategoryBudgetHealth.ON_TRACK -> IncomeGreen
        CategoryBudgetHealth.NEAR_LIMIT -> WarningAmber
        CategoryBudgetHealth.EXCEEDED -> ExpenseRed
        CategoryBudgetHealth.UNBUDGETED -> catColor
    }
    val badgeBg = when (entry.health) {
        CategoryBudgetHealth.ON_TRACK -> IncomeGreenSoft
        CategoryBudgetHealth.NEAR_LIMIT -> WarningAmberSoft
        CategoryBudgetHealth.EXCEEDED -> ExpenseRedSoft
        CategoryBudgetHealth.UNBUDGETED -> catColor.copy(alpha = 0.14f)
    }
    val badgeLabel = when (entry.health) {
        CategoryBudgetHealth.ON_TRACK -> "On Track"
        CategoryBudgetHealth.NEAR_LIMIT -> "Near Limit"
        CategoryBudgetHealth.EXCEEDED -> "Exceeded"
        CategoryBudgetHealth.UNBUDGETED -> "Unbudgeted"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_chart_tooltip"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(catColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(entry.iconKey),
                            contentDescription = entry.categoryName,
                            tint = catColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = entry.categoryName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${entry.transactionCount} expense(s) • ${
                                String.format(Locale.US, "%.1f", entry.spendingSharePercent)
                            }% of monthly spending",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("budget_chart_tooltip_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear selection",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Spent",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FinanceFormatters.formatCurrency(entry.spentAmount, currencyCode),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (entry.budgetLimit != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Budget Limit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(entry.budgetLimit, currencyCode),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val rem = entry.remainingBudget ?: 0.0
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (rem >= 0) "Remaining" else "Over By",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(kotlin.math.abs(rem), currencyCode),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (rem >= 0) IncomeGreen else ExpenseRed
                        )
                    }
                }
            }

            if (entry.budgetUsagePercent != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (entry.budgetUsagePercent / 100f).coerceIn(0f, 1f) },
                    color = badgeColor,
                    trackColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun BudgetChartEmptyState(
    message: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 8.dp)
            .testTag("budget_chart_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PieChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
