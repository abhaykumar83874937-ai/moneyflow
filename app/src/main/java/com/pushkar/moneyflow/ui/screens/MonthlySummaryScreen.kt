package com.pushkar.moneyflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.MonthSelectorBar
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.ui.theme.WarningAmber
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState
import java.util.Locale

@Composable
fun MonthlySummaryScreen(
    uiState: MoneyFlowUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val currency = uiState.settings.currencyCode
    val summary = uiState.monthlySummary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("monthly_summary_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("summary_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Monthly Financial Summary",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Detailed breakdown & month-over-month comparison",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

        // 1. Core Monthly Totals Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = FinanceFormatters.formatYearMonthDisplay(summary.yearMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (summary.netSavings >= 0) {
                                IncomeGreen.copy(alpha = 0.15f)
                            } else {
                                ExpenseRed.copy(alpha = 0.15f)
                            }
                        ) {
                            Text(
                                text = "Savings Rate: ${String.format(Locale.US, "%.1f", summary.savingsRatePercent)}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.netSavings >= 0) IncomeGreen else ExpenseRed,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryStatColumn(
                            label = "Total Income",
                            value = FinanceFormatters.formatCurrency(summary.totalIncome, currency),
                            color = IncomeGreen
                        )
                        SummaryStatColumn(
                            label = "Total Expenses",
                            value = FinanceFormatters.formatCurrency(summary.totalExpenses, currency),
                            color = ExpenseRed
                        )
                        SummaryStatColumn(
                            label = "Net Savings",
                            value = FinanceFormatters.formatCurrency(
                                summary.netSavings,
                                currency,
                                showSign = true
                            ),
                            color = if (summary.netSavings >= 0) MaterialTheme.colorScheme.primary else ExpenseRed
                        )
                    }

                    HorizontalDivider()

                    // Number of Transactions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Number of Transactions",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "${summary.totalTransactionCount} total (${summary.incomeTransactionCount} income, ${summary.expenseTransactionCount} expense)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 2. Budget Usage & Top Spending Category Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Budget Usage & Top Category",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Budget Usage
                    val limit = summary.budgetLimit
                    val usagePct = summary.budgetUsagePercent
                    val remaining = summary.budgetRemaining
                    if (limit != null && usagePct != null && remaining != null) {
                        val barColor = when {
                            usagePct >= 100f -> ExpenseRed
                            usagePct >= 80f -> WarningAmber
                            else -> IncomeGreen
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Monthly Budget Used (${String.format(Locale.US, "%.1f", usagePct)}%)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (remaining >= 0) {
                                        "${FinanceFormatters.formatCurrency(remaining, currency)} remaining"
                                    } else {
                                        "Over by ${FinanceFormatters.formatCurrency(kotlin.math.abs(remaining), currency)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (usagePct / 100f).coerceIn(0f, 1f) },
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    } else {
                        Text(
                            text = "Budget Usage: No overall monthly budget limit configured for ${
                                FinanceFormatters.formatYearMonthDisplay(summary.yearMonth)
                            }.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    // Top Spending Category
                    val topCat = summary.topSpendingCategory
                    if (topCat != null) {
                        val catColor = Color(topCat.colorHex)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconCatalog.iconFor(topCat.iconKey),
                                        contentDescription = topCat.categoryName,
                                        tint = catColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Top Spending Category: ${topCat.categoryName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${topCat.transactionCount} transaction(s) • ${
                                            String.format(Locale.US, "%.1f", topCat.percentage)
                                        }% of monthly expenses",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = FinanceFormatters.formatCurrency(topCat.amount, currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseRed
                            )
                        }
                    } else {
                        Text(
                            text = "Top Spending Category: No expenses recorded in ${
                                FinanceFormatters.formatYearMonthDisplay(summary.yearMonth)
                            }.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. Comparison with Previous Month Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("previous_month_comparison_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Comparison with Previous Month",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${FinanceFormatters.formatYearMonthDisplay(summary.yearMonth)} vs ${
                                    FinanceFormatters.formatYearMonthDisplay(summary.previousYearMonth)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ComparisonMetricRow(
                        label = "Income Change",
                        currentAmount = summary.totalIncome,
                        previousAmount = summary.previousMonthIncome,
                        deltaAmount = summary.incomeDeltaAmount,
                        deltaPercent = summary.incomeDeltaPercent,
                        currencyCode = currency
                    )

                    HorizontalDivider()

                    ComparisonMetricRow(
                        label = "Expenses Change",
                        currentAmount = summary.totalExpenses,
                        previousAmount = summary.previousMonthExpenses,
                        deltaAmount = summary.expenseDeltaAmount,
                        deltaPercent = summary.expenseDeltaPercent,
                        currencyCode = currency
                    )

                    HorizontalDivider()

                    ComparisonMetricRow(
                        label = "Net Savings Change",
                        currentAmount = summary.netSavings,
                        previousAmount = summary.previousMonthSavings,
                        deltaAmount = summary.savingsDeltaAmount,
                        deltaPercent = null,
                        currencyCode = currency
                    )
                }
            }
        }

        item {
            BannerAd(
                slot = AdPlacementSlot.MONTHLY_SUMMARY_BANNER,
                monetizationConfig = uiState.monetizationConfig
            )
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SummaryStatColumn(
    label: String,
    value: String,
    color: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun ComparisonMetricRow(
    label: String,
    currentAmount: Double,
    previousAmount: Double,
    deltaAmount: Double,
    deltaPercent: Float?,
    currencyCode: String
) {
    val icon = when {
        deltaAmount > 0.005 -> Icons.AutoMirrored.Filled.TrendingUp
        deltaAmount < -0.005 -> Icons.AutoMirrored.Filled.TrendingDown
        else -> Icons.AutoMirrored.Filled.TrendingFlat
    }

    val directionWord = when {
        deltaAmount > 0.005 -> "Increased by"
        deltaAmount < -0.005 -> "Decreased by"
        else -> "No change"
    }

    val deltaFormatted = FinanceFormatters.formatCurrency(kotlin.math.abs(deltaAmount), currencyCode)
    val pctText = if (deltaPercent != null) {
        " (${String.format(Locale.US, "%+.1f", deltaPercent)}%)"
    } else {
        ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = directionWord,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (kotlin.math.abs(deltaAmount) <= 0.005) {
                        "Unchanged"
                    } else {
                        "$directionWord $deltaFormatted$pctText"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Text(
            text = "Current: ${FinanceFormatters.formatCurrency(currentAmount, currencyCode)} • Previous month: ${
                FinanceFormatters.formatCurrency(previousAmount, currencyCode)
            }",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
