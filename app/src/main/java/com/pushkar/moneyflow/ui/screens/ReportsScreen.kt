package com.pushkar.moneyflow.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.MonthSelectorBar
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.components.ProExtendedReportAnalyticsCard
import com.pushkar.moneyflow.ui.components.ProFinancialInsightsPanel
import com.pushkar.moneyflow.ui.components.ProLockedFeatureCard
import com.pushkar.moneyflow.ui.components.RewardedInsightsUnlockSection
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.viewmodel.CategorySpendSummary
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState
import com.pushkar.moneyflow.viewmodel.MonthlyTrendPoint

@Composable
fun ReportsScreen(
    uiState: MoneyFlowUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    onToggleAllTime: (Boolean) -> Unit,
    onOpenMonthlySummary: () -> Unit,
    onShareCsv: () -> Unit,
    onShareBudgetCsv: () -> Unit = {},
    onShareFullReportCsv: () -> Unit = {},
    onExportTransactionsCsvToUri: (Uri) -> Unit = {},
    onExportBudgetCsvToUri: (Uri) -> Unit = {},
    onExportFullReportCsvToUri: (Uri) -> Unit = {},
    onRequestRewardedUnlock: () -> Unit = {},
    onOpenProScreen: () -> Unit = {},
    onShareProAuditReport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currency = uiState.settings.currencyCode
    var showExportMenu by remember { mutableStateOf(false) }

    val saveTxCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportTransactionsCsvToUri(uri)
    }
    val saveBudgetCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportBudgetCsvToUri(uri)
    }
    val saveFullReportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportFullReportCsvToUri(uri)
    }

    val savingsRate = if (uiState.reportIncome > 0.0) {
        ((uiState.reportSavings / uiState.reportIncome) * 100.0).toInt()
    } else {
        0
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("reports_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Period Mode Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Financial Reports",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (uiState.reportsAllTime) "All-Time Overview"
                        else FinanceFormatters.formatYearMonthDisplay(uiState.selectedYearMonth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !uiState.reportsAllTime,
                        onClick = { onToggleAllTime(false) },
                        label = { Text("Monthly") },
                        modifier = Modifier.testTag("reports_monthly_chip")
                    )
                    FilterChip(
                        selected = uiState.reportsAllTime,
                        onClick = { onToggleAllTime(true) },
                        label = { Text("All Time") },
                        modifier = Modifier.testTag("reports_all_time_chip")
                    )
                }
            }
        }

        // Action Strip: Detailed Monthly Summary & Export CSV
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenMonthlySummary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reports_open_monthly_summary_button")
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Monthly Summary")
                }

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { showExportMenu = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_export_csv_button")
                    ) {
                        Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }

                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share Full Report (Tx + Budgets)") },
                            leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onShareFullReportCsv()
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
                            text = { Text("Share Transactions CSV") },
                            leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onShareCsv()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Transactions CSV") },
                            leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                saveTxCsvLauncher.launch(
                                    "MoneyFlow_Transactions_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Budget Summaries CSV") },
                            leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onShareBudgetCsv()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Budget Summaries CSV") },
                            leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                saveBudgetCsvLauncher.launch(
                                    "MoneyFlow_Budget_Summaries_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
                                )
                            }
                        )
                    }
                }
            }
        }

        // Month Selector (visible when Monthly mode is active)
        if (!uiState.reportsAllTime) {
            item {
                MonthSelectorBar(
                    selectedYearMonth = uiState.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onResetToCurrent = onResetMonth
                )
            }
        }

        // KPI Summary Cards: Income, Expenses, Net Savings & Savings Rate
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reports_kpi_card"),
                shape = RoundedCornerShape(20.dp),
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
                        Text(
                            text = if (uiState.reportsAllTime) "Total Cashflow" else "Monthly Cashflow",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (uiState.reportSavings >= 0) {
                                IncomeGreen.copy(alpha = 0.15f)
                            } else {
                                ExpenseRed.copy(alpha = 0.15f)
                            }
                        ) {
                            Text(
                                text = "Savings Rate: $savingsRate%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.reportSavings >= 0) IncomeGreen else ExpenseRed,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportMetricBox(
                            title = "Income",
                            amountText = FinanceFormatters.formatCurrency(uiState.reportIncome, currency),
                            color = IncomeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricBox(
                            title = "Expenses",
                            amountText = FinanceFormatters.formatCurrency(uiState.reportExpenses, currency),
                            color = ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricBox(
                            title = "Net Savings",
                            amountText = FinanceFormatters.formatCurrency(
                                uiState.reportSavings,
                                currency,
                                showSign = true
                            ),
                            color = if (uiState.reportSavings >= 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                ExpenseRed
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 6-Month Income vs Expenses Trend Chart
        item {
            SixMonthTrendChartCard(
                trendPoints = uiState.sixMonthTrend
            )
        }

        // Category Spending Donut Chart & Breakdown
        item {
            CategoryDonutChartCard(
                categories = uiState.reportCategorySpending,
                totalExpense = uiState.reportExpenses,
                currencyCode = currency
            )
        }

        // Detailed Category Spending List
        if (uiState.reportCategorySpending.isNotEmpty()) {
            item {
                Text(
                    text = "Category Breakdown",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            items(
                items = uiState.reportCategorySpending,
                key = { it.categoryName }
            ) { catItem ->
                CategorySpendRowCard(
                    item = catItem,
                    currencyCode = currency
                )
            }
        }

        // Pro Extended Analytics & Multi-Period / Payment Method Breakdown
        item {
            if (uiState.monetizationConfig.isFeatureUnlocked(ProFeature.EXTENDED_REPORTS)) {
                ProExtendedReportAnalyticsCard(
                    analytics = uiState.extendedReportAnalytics,
                    currencyCode = currency,
                    onExportAuditReport = onShareProAuditReport
                )
            } else {
                ProLockedFeatureCard(
                    feature = ProFeature.EXTENDED_REPORTS,
                    onOpenProScreen = onOpenProScreen,
                    customSubtitle = "Unlock 6-month baseline comparisons, payment method spending breakdown & executive audit export."
                )
            }
        }

        // Pro Financial Insights Panel (Shown when Pro or Rewarded Ad preview is active)
        if (uiState.monetizationConfig.isFeatureUnlocked(ProFeature.ADVANCED_FINANCIAL_INSIGHTS)) {
            item {
                ProFinancialInsightsPanel(
                    insights = uiState.proFinancialInsights,
                    currencyCode = currency,
                    isTemporaryRewardPreview = !uiState.monetizationConfig.activeTier.isPro &&
                        uiState.monetizationConfig.isRewardedFeatureCurrentlyUnlocked
                )
            }
        }

        // User-Initiated Rewarded Ad Section (3-ad temporary Pro unlock)
        item {
            RewardedInsightsUnlockSection(
                monetizationConfig = uiState.monetizationConfig,
                currencyCode = currency,
                reportIncome = uiState.reportIncome,
                reportExpenses = uiState.reportExpenses,
                reportSavings = uiState.reportSavings,
                transactionCount = uiState.allTransactions.size,
                onRequestWatchRewardedAd = onRequestRewardedUnlock,
                onOpenProScreen = onOpenProScreen
            )
        }

        // Clearly separated Native Ad section near the bottom of Reports
        item {
            NativeAdCard(
                slot = AdPlacementSlot.REPORTS_NATIVE,
                monetizationConfig = uiState.monetizationConfig
            )
        }

        // Bottom Banner Ad on Reports screen
        item {
            BannerAd(
                slot = AdPlacementSlot.REPORTS_BANNER,
                monetizationConfig = uiState.monetizationConfig
            )
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ReportMetricBox(
    title: String,
    amountText: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SixMonthTrendChartCard(
    trendPoints: List<MonthlyTrendPoint>
) {
    val maxVal = trendPoints.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("six_month_trend_chart_card"),
        shape = RoundedCornerShape(20.dp),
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
                Text(
                    text = "6-Month Income vs Expenses",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(label = "Income", color = IncomeGreen)
                    LegendDot(label = "Expense", color = ExpenseRed)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val barTrackColor = MaterialTheme.colorScheme.surfaceVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                if (trendPoints.isEmpty()) return@Canvas
                val groupCount = trendPoints.size
                val groupWidth = size.width / groupCount
                val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
                val maxBarHeight = size.height - 8.dp.toPx()

                trendPoints.forEachIndexed { index, point ->
                    val centerX = index * groupWidth + groupWidth / 2f
                    val incX = centerX - barWidth - 3.dp.toPx()
                    val expX = centerX + 3.dp.toPx()

                    drawRoundRect(
                        color = barTrackColor.copy(alpha = 0.35f),
                        topLeft = Offset(incX, 0f),
                        size = Size(barWidth, maxBarHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = barTrackColor.copy(alpha = 0.35f),
                        topLeft = Offset(expX, 0f),
                        size = Size(barWidth, maxBarHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    val incRatio = (point.income / maxVal).toFloat().coerceIn(0f, 1f)
                    val expRatio = (point.expense / maxVal).toFloat().coerceIn(0f, 1f)

                    val incHeight = (incRatio * maxBarHeight).coerceAtLeast(if (point.income > 0) 6f else 0f)
                    val expHeight = (expRatio * maxBarHeight).coerceAtLeast(if (point.expense > 0) 6f else 0f)

                    if (incHeight > 0f) {
                        drawRoundRect(
                            color = IncomeGreen,
                            topLeft = Offset(incX, maxBarHeight - incHeight),
                            size = Size(barWidth, incHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    if (expHeight > 0f) {
                        drawRoundRect(
                            color = ExpenseRed,
                            topLeft = Offset(expX, maxBarHeight - expHeight),
                            size = Size(barWidth, expHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                trendPoints.forEach { point ->
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDonutChartCard(
    categories: List<CategorySpendSummary>,
    totalExpense: Double,
    currencyCode: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_donut_chart_card"),
        shape = RoundedCornerShape(20.dp),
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
            Text(
                text = "Category Spending Distribution",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (categories.isEmpty() || totalExpense <= 0.0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No expense data for this period",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier.size(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(132.dp)) {
                            val strokeWidth = 24.dp.toPx()
                            var startAngle = -90f
                            categories.forEach { item ->
                                val sweep = (item.percentage / 100f) * 360f
                                drawArc(
                                    color = Color(item.colorHex),
                                    startAngle = startAngle,
                                    sweepAngle = sweep.coerceAtLeast(2f),
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FinanceFormatters.formatCurrency(totalExpense, currencyCode),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.take(5).forEach { cat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(cat.colorHex))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = cat.categoryName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "${cat.percentage.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySpendRowCard(
    item: CategorySpendSummary,
    currencyCode: String
) {
    val catColor = Color(item.colorHex)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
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
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${item.transactionCount} transaction(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FinanceFormatters.formatCurrency(item.amount, currencyCode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format("%.1f", item.percentage)}% of total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                color = catColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
