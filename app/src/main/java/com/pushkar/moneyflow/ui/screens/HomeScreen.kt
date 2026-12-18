package com.pushkar.moneyflow.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pushkar.moneyflow.R
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.monetization.RewardedAdManager
import com.pushkar.moneyflow.ui.components.AnimatedPremiumAccessCard
import com.pushkar.moneyflow.ui.components.AnimatedProStatusChip
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.ErrorStateBanner
import com.pushkar.moneyflow.ui.components.LoadingStateBox
import com.pushkar.moneyflow.ui.components.MonthSelectorBar
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.components.ProFinancialInsightsPanel
import com.pushkar.moneyflow.ui.components.ProLockedFeatureCard
import com.pushkar.moneyflow.ui.components.StatBadgeRow
import com.pushkar.moneyflow.ui.components.TransactionItemCard
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.HeroGoldAccent
import com.pushkar.moneyflow.ui.theme.HeroGradientStart
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.ui.theme.WarningAmber
import com.pushkar.moneyflow.util.RecurringReminderEngine
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState

@Composable
fun HomeScreen(
    uiState: MoneyFlowUiState,
    onQuickAddExpense: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onViewTransactionDetails: (TransactionEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToBudget: () -> Unit,
    onNavigateToReports: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenMonthlySummary: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    onRetryError: () -> Unit,
    onDismissError: () -> Unit,
    onOpenProScreen: () -> Unit = {},
    onWatchRewardedAd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (uiState.isLoading) {
        LoadingStateBox(modifier = modifier)
        return
    }

    val currency = uiState.settings.currencyCode
    val isAwaitingAd by RewardedAdManager.isAwaitingUserRequestedAd.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.errorMessage != null) {
            item {
                ErrorStateBanner(
                    errorMessage = uiState.errorMessage,
                    onRetry = onRetryError,
                    onDismiss = onDismissError
                )
            }
        }

        // 1. Greeting, Animated Pro/Ad-Free Pill & Currency Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = if (uiState.settings.profileName.isNotBlank()) {
                            "Welcome back, ${uiState.settings.profileName}"
                        } else {
                            "Welcome back"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_welcome_greeting")
                    )
                    Text(
                        text = "Personal Finance Overview",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val monetization = uiState.monetizationConfig
                    val isPro = monetization.temporaryProActive || monetization.activeTier.isPro
                    val completedAds = monetization.rewardedAdsCompletedCount
                    val chipText = when {
                        isPro -> "PRO • ${monetization.formattedRemainingTime}"
                        completedAds > 0 -> "Pro $completedAds/${monetization.requiredRewardedAdsForPro}"
                        else -> "Ad-Free"
                    }
                    AnimatedProStatusChip(
                        isProActive = isPro,
                        labelText = chipText,
                        onClick = onOpenProScreen,
                        modifier = Modifier.testTag("home_pro_status_chip")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Selected Currency",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = currency,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 2. Hero Current Balance Card with crisp, visible background banner artwork
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_balance_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(HeroGradientStart)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_finance_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.95f)
                    )

                    // Directional readability scrim: keeps balance typography crisp while letting glowing waves shine on the right
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        HeroGradientStart.copy(alpha = 0.88f),
                                        HeroGradientStart.copy(alpha = 0.56f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        HeroGradientStart.copy(alpha = 0.14f),
                                        HeroGradientStart.copy(alpha = 0.44f)
                                    )
                                )
                            )
                    )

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
                            Text(
                                text = "Current Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.90f)
                            )

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.28f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Savings,
                                        contentDescription = "Net Savings",
                                        tint = HeroGoldAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Savings: ${
                                            FinanceFormatters.formatCurrency(
                                                uiState.overallSavings,
                                                currency,
                                                showSign = true
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = FinanceFormatters.formatCurrency(
                                amount = uiState.currentBalance,
                                currencyCode = currency,
                                showSign = uiState.currentBalance < 0
                            ),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.testTag("current_balance_text")
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        StatBadgeRow(
                            incomeText = FinanceFormatters.formatCurrency(uiState.totalIncome, currency),
                            expenseText = FinanceFormatters.formatCurrency(uiState.totalExpenses, currency)
                        )
                    }
                }
            }
        }

        // 3. Quick Add Expense & Quick Add Income Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onQuickAddExpense,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpenseRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RemoveCircleOutline,
                        contentDescription = "Quick Add Expense",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Expense",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onQuickAddIncome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = "Quick Add Income",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add Income",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3b. Prominent Animated Go Ad-Free / MoneyFlow Pro Access Strip (always easy to find above the fold)
        item {
            AnimatedPremiumAccessCard(
                monetizationConfig = uiState.monetizationConfig,
                isAwaitingAd = isAwaitingAd,
                onWatchRewardedAd = onWatchRewardedAd,
                onOpenProScreen = onOpenProScreen
            )
        }

        // 4. Quick Access Hub (Goals, Recurring, Monthly Summary, Budgets)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickAccessTile(
                    icon = Icons.Default.Savings,
                    label = "Goals",
                    subtitle = "${uiState.financialGoals.size} active",
                    testTag = "quick_hub_goals",
                    onClick = onOpenGoals,
                    modifier = Modifier.weight(1f)
                )
                val dueSoonCount = uiState.recurringCashflowSummary.dueWithin7DaysCount
                QuickAccessTile(
                    icon = Icons.Default.Autorenew,
                    label = "Recurring",
                    subtitle = if (dueSoonCount > 0) {
                        "$dueSoonCount due soon"
                    } else {
                        "${uiState.recurringTransactions.count { it.isEnabled }} rules"
                    },
                    testTag = "quick_hub_recurring",
                    onClick = onOpenRecurring,
                    modifier = Modifier.weight(1f)
                )
                QuickAccessTile(
                    icon = Icons.Default.Assessment,
                    label = "Summary",
                    subtitle = "MoM report",
                    testTag = "quick_hub_summary",
                    onClick = onOpenMonthlySummary,
                    modifier = Modifier.weight(1f)
                )
                QuickAccessTile(
                    icon = Icons.Default.PieChart,
                    label = "Budgets",
                    subtitle = "Limits",
                    testTag = "quick_hub_budgets",
                    onClick = onNavigateToBudget,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4b. Upcoming Recurring Bills & Subscriptions Reminder Banner
        if (uiState.upcomingRecurringReminders.isNotEmpty()) {
            item {
                val nextReminder = uiState.upcomingRecurringReminders.first()
                val nextRule = nextReminder.rule
                val extraCount = (uiState.upcomingRecurringReminders.size - 1).coerceAtLeast(0)
                val accentColor = when {
                    nextReminder.isOverdue -> ExpenseRed
                    nextReminder.daysUntilDue <= 1 -> WarningAmber
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenRecurring)
                        .testTag("home_upcoming_recurring_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = accentColor.copy(alpha = 0.10f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = "Upcoming recurring bill or income",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${nextRule.note.ifBlank { nextRule.categoryName }} • ${
                                        RecurringReminderEngine.formatDueBadgeText(nextRule)
                                    }",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (extraCount > 0) {
                                        "Plus $extraCount more upcoming bill/subscription schedule(s)"
                                    } else {
                                        "Tap to manage schedules & reminders"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = FinanceFormatters.formatCurrency(
                                amount = nextRule.amount,
                                currencyCode = currency,
                                isIncome = nextRule.type == com.pushkar.moneyflow.data.TransactionType.INCOME.name
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }
        }

        // 5. Month Switcher for Monthly Summary
        item {
            MonthSelectorBar(
                selectedYearMonth = uiState.selectedYearMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onResetToCurrent = onResetMonth
            )
        }

        // 6. Spending Summary & Insights Card
        item {
            SpendingSummaryCard(
                uiState = uiState,
                currencyCode = currency,
                onNavigateToBudget = onNavigateToBudget,
                onOpenMonthlySummary = onOpenMonthlySummary,
                onNavigateToReports = onNavigateToReports
            )
        }

        // 6b. Pro Financial Insights (Burn Rate, Daily Avg, Safe Daily Spend, Savings Efficiency, Projected Annual)
        item {
            if (uiState.monetizationConfig.isFeatureUnlocked(ProFeature.ADVANCED_FINANCIAL_INSIGHTS)) {
                ProFinancialInsightsPanel(
                    insights = uiState.proFinancialInsights,
                    currencyCode = currency,
                    isTemporaryRewardPreview = !uiState.monetizationConfig.activeTier.isPro &&
                        uiState.monetizationConfig.isRewardedFeatureCurrentlyUnlocked
                )
            } else {
                ProLockedFeatureCard(
                    feature = ProFeature.ADVANCED_FINANCIAL_INSIGHTS,
                    onOpenProScreen = onOpenProScreen,
                    customSubtitle = "Unlock daily burn rate, safe daily spend, savings efficiency score & 12-month projections."
                )
            }
        }

        // 7. Recent Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.recentTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onNavigateToTransactions,
                        modifier = Modifier.testTag("see_all_transactions_button")
                    ) {
                        Text("See All")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "See all transactions",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 8. Recent Transactions List or Empty State
        if (uiState.recentTransactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_empty_transactions_card"),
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
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "No transactions",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No transactions recorded yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Use 'Add Expense' or 'Add Income' above to record your first entry and track your budgets, reports, and savings goals.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.recentTransactions,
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
        }

        // Single Native Ad near the bottom when there is sufficient content
        if (uiState.recentTransactions.isNotEmpty()) {
            item {
                NativeAdCard(
                    slot = AdPlacementSlot.HOME_NATIVE,
                    monetizationConfig = uiState.monetizationConfig,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Non-critical single Banner Ad slot at the bottom of the Home screen
        item {
            BannerAd(
                slot = AdPlacementSlot.HOME_BANNER,
                monetizationConfig = uiState.monetizationConfig,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickAccessTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpendingSummaryCard(
    uiState: MoneyFlowUiState,
    currencyCode: String,
    onNavigateToBudget: () -> Unit,
    onOpenMonthlySummary: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val summary = uiState.monthlySummary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spending_summary_card"),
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "Monthly Spending Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FinanceFormatters.formatYearMonthDisplay(uiState.selectedYearMonth)} • ${summary.totalTransactionCount} tx(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    TextButton(
                        onClick = onOpenMonthlySummary,
                        modifier = Modifier.testTag("home_open_monthly_summary_button")
                    ) {
                        Text("Full Summary")
                    }
                    TextButton(onClick = onNavigateToReports) {
                        Text("Charts")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricTile(
                    label = "This Month Spent",
                    value = FinanceFormatters.formatCurrency(uiState.thisMonthSpending, currencyCode),
                    valueColor = ExpenseRed,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "Month Income",
                    value = FinanceFormatters.formatCurrency(uiState.thisMonthIncome, currencyCode),
                    valueColor = IncomeGreen,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "Month Savings",
                    value = FinanceFormatters.formatCurrency(
                        uiState.thisMonthSavings,
                        currencyCode,
                        showSign = true
                    ),
                    valueColor = if (uiState.thisMonthSavings >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        ExpenseRed
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Monthly Insights Strip (Top Category & MoM comparison)
            val topCat = summary.topSpendingCategory
            if (topCat != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Top category: ${topCat.categoryName} (${topCat.percentage.toInt()}%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(topCat.amount, currencyCode),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed
                        )
                    }
                }
            }

            // Monthly Budget Progress inside Summary Card if configured
            val overallBudget = uiState.overallMonthlyBudget
            Spacer(modifier = Modifier.height(14.dp))
            if (overallBudget != null) {
                val animatedProgress by animateFloatAsState(
                    targetValue = overallBudget.progressFraction,
                    label = "home_budget_progress"
                )
                val barColor = when {
                    overallBudget.isExceeded -> ExpenseRed
                    overallBudget.isNearLimit -> WarningAmber
                    else -> MaterialTheme.colorScheme.primary
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Monthly Budget (${overallBudget.usagePercent.toInt()}%)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${FinanceFormatters.formatCurrency(overallBudget.spentAmount, currencyCode)} / ${
                                    FinanceFormatters.formatCurrency(overallBudget.limitAmount, currencyCode)
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        if (uiState.settings.budgetAlertsEnabled && (overallBudget.isNearLimit || overallBudget.isExceeded)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = "Budget warning",
                                    tint = barColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (overallBudget.isExceeded) {
                                        "Over monthly budget by ${
                                            FinanceFormatters.formatCurrency(
                                                kotlin.math.abs(overallBudget.remainingAmount),
                                                currencyCode
                                            )
                                        }"
                                    } else {
                                        "Approaching monthly budget limit (${
                                            FinanceFormatters.formatCurrency(
                                                overallBudget.remainingAmount,
                                                currencyCode
                                            )
                                        } left)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No monthly budget set for this month",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onNavigateToBudget) {
                        Text("Set Budget")
                    }
                }
            }

            // Top 3 Categories this month
            val topCategories = uiState.reportCategorySpending.take(3)
            if (topCategories.isNotEmpty() && !uiState.reportsAllTime) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Top Categories This Month",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                topCategories.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(item.iconKey),
                            contentDescription = item.categoryName,
                            tint = Color(item.colorHex),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(96.dp)
                        )
                        LinearProgressIndicator(
                            progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                            color = Color(item.colorHex),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = FinanceFormatters.formatCurrency(item.amount, currencyCode),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}
