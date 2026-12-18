package com.pushkar.moneyflow.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.monetization.ExtendedReportAnalytics
import com.pushkar.moneyflow.monetization.MonetizationConfig
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.monetization.ProFinancialInsights
import com.pushkar.moneyflow.ui.theme.ExpenseRed
import com.pushkar.moneyflow.ui.theme.HeroGoldAccent
import com.pushkar.moneyflow.ui.theme.HeroGoldInk
import com.pushkar.moneyflow.ui.theme.HeroGoldVibrant
import com.pushkar.moneyflow.ui.theme.HeroGradientEnd
import com.pushkar.moneyflow.ui.theme.HeroGradientStart
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import java.util.Locale

@Composable
fun ProBadgePill(
    text: String = "PRO",
    isUnlocked: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (isUnlocked) {
            IncomeGreen.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isUnlocked) Icons.Default.Verified else Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = if (isUnlocked) IncomeGreen else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isUnlocked) IncomeGreen else MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
fun AnimatedProStatusChip(
    isProActive: Boolean,
    labelText: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pro_chip_anim")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -140f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pro_chip_shimmer"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pro_chip_pulse"
    )

    val gradientColors = if (isProActive) {
        listOf(
            IncomeGreen,
            HeroGradientEnd,
            IncomeGreen
        )
    } else {
        listOf(
            HeroGradientStart,
            HeroGradientEnd,
            HeroGoldVibrant.copy(alpha = 0.85f)
        )
    }

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            gradientColors[0],
            HeroGoldAccent.copy(alpha = if (isProActive) 0.42f else 0.55f),
            gradientColors[2]
        ),
        start = Offset(shimmerOffset - 90f, 0f),
        end = Offset(shimmerOffset + 90f, 80f)
    )

    val chipShape = RoundedCornerShape(50)
    Surface(
        shape = chipShape,
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = if (isProActive) HeroGoldAccent.copy(alpha = 0.65f) else HeroGoldAccent.copy(alpha = 0.85f)
        ),
        shadowElevation = 3.dp,
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(chipShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .background(shimmerBrush)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isProActive) Icons.Default.Verified else Icons.Default.AutoAwesome,
                    contentDescription = if (isProActive) "Pro Active" else "Go Ad-Free & Unlock Pro",
                    tint = HeroGoldAccent,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AnimatedPremiumAccessCard(
    monetizationConfig: MonetizationConfig,
    isAwaitingAd: Boolean,
    onWatchRewardedAd: () -> Unit,
    onOpenProScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isProActive = monetizationConfig.temporaryProActive || monetizationConfig.activeTier.isPro
    val requiredAds = monetizationConfig.requiredRewardedAdsForPro
    val completedAds = monetizationConfig.rewardedAdsCompletedCount.coerceIn(0, requiredAds)

    val infiniteTransition = rememberInfiniteTransition(label = "premium_card_anim")
    val shimmerX by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 950f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "premium_card_shimmer"
    )
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "premium_badge_pulse"
    )

    val animatedBrush = Brush.linearGradient(
        colors = listOf(
            HeroGradientStart,
            HeroGradientEnd,
            if (isProActive) IncomeGreen.copy(alpha = 0.85f) else HeroGoldVibrant.copy(alpha = 0.35f),
            HeroGradientEnd
        ),
        start = Offset(shimmerX - 240f, 0f),
        end = Offset(shimmerX + 240f, 220f)
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenProScreen)
            .testTag("home_unlock_pro_card"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, HeroGoldAccent.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(animatedBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (isProActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    scaleX = badgeScale
                                    scaleY = badgeScale
                                }
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Pro & Ad-Free Active",
                                tint = HeroGoldAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Pro & Ad-Free Active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "No ads • All Pro tools unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.86f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HeroGoldAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = HeroGoldInk,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = monetizationConfig.formattedRemainingTime,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = HeroGoldInk
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    scaleX = badgeScale
                                    scaleY = badgeScale
                                }
                                .clip(CircleShape)
                                .background(HeroGoldAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = "Go Ad-Free & Unlock Pro",
                                tint = HeroGoldAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Go Ad-Free & Unlock Pro",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${monetizationConfig.rewardedProgressText} • 10 min ad-free",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroGoldAccent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onWatchRewardedAd,
                        enabled = !isAwaitingAd,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HeroGoldAccent,
                            contentColor = HeroGoldInk,
                            disabledContainerColor = HeroGoldAccent.copy(alpha = 0.72f),
                            disabledContentColor = HeroGoldInk
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_unlock_pro_button")
                    ) {
                        if (isAwaitingAd) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = HeroGoldInk
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PlayCircleFilled,
                                contentDescription = "Watch ad to unlock Pro",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isAwaitingAd) "Loading..." else "Ad ${completedAds + 1}/$requiredAds",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProLockedFeatureCard(
    feature: ProFeature,
    onOpenProScreen: () -> Unit,
    modifier: Modifier = Modifier,
    customSubtitle: String? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_locked_card_${feature.name.lowercase()}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "MoneyFlow Pro Feature",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = feature.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = customSubtitle ?: feature.shortBenefit,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ProBadgePill(text = "PRO")
            }

            OutlinedButton(
                onClick = onOpenProScreen,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_pro_from_${feature.name.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Unlock Pro for 10 Minutes")
            }
        }
    }
}

@Composable
fun ProUpgradePromptDialog(
    feature: ProFeature,
    extraMessage: String? = null,
    onDismiss: () -> Unit,
    onOpenProScreen: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = "Unlock Pro for 10 Minutes",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Unlock Pro for 10 Minutes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProBadgePill(text = feature.title)
                Text(
                    text = "Watch 4 short ads to unlock all Pro features for 10 minutes.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = extraMessage ?: feature.detailedDescription,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "No subscriptions or payments required. All your existing Free features and stored financial data remain 100% accessible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenProScreen()
                },
                modifier = Modifier.testTag("dialog_explore_pro_button")
            ) {
                Text("Unlock Pro")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_dismiss_pro_button")
            ) {
                Text("Not Now")
            }
        }
    )
}

@Composable
fun ProFinancialInsightsPanel(
    insights: ProFinancialInsights,
    currencyCode: String,
    isTemporaryRewardPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_financial_insights_panel"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Advanced Financial Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Burn rate, daily velocity & efficiency",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ProBadgePill(
                    text = if (isTemporaryRewardPreview) "PREVIEW" else "PRO ACTIVE",
                    isUnlocked = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProMetricCell(
                    label = "Daily Burn Rate",
                    value = FinanceFormatters.formatCurrency(insights.dailyBurnRate, currencyCode),
                    subtext = "${insights.activeDaysInMonth}d active",
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "30-Day Daily Avg",
                    value = FinanceFormatters.formatCurrency(insights.dailyAverageSpending30d, currencyCode),
                    subtext = "Rolling 30d",
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "Safe Daily Spend",
                    value = FinanceFormatters.formatCurrency(insights.safeDailySpendRemaining, currencyCode),
                    subtext = "${insights.remainingDaysInMonth}d left",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProMetricCell(
                    label = "Savings Efficiency",
                    value = "${insights.savingsEfficiencyScore}/100",
                    subtext = insights.savingsEfficiencyLabel,
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "Projected Annual",
                    value = FinanceFormatters.formatCurrency(insights.projectedAnnualSavings, currencyCode),
                    subtext = "12-mo run rate",
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "Avg Expense Size",
                    value = FinanceFormatters.formatCurrency(insights.averageExpenseTicket, currencyCode),
                    subtext = "Expense/Inc: ${insights.expenseToIncomeRatioPercent.toInt()}%",
                    modifier = Modifier.weight(1f)
                )
            }

            if (insights.largestSingleExpenseAmount > 0.0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Largest Expense: ${insights.largestSingleExpenseNote}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = FinanceFormatters.formatCurrency(insights.largestSingleExpenseAmount, currencyCode),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProExtendedReportAnalyticsCard(
    analytics: ExtendedReportAnalytics,
    currencyCode: String,
    onExportAuditReport: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_extended_reports_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Extended Multi-Period Analytics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "6-Month Baseline & Payment Method Split",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ProBadgePill(text = "PRO ACTIVE", isUnlocked = true)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProMetricCell(
                    label = "6-Mo Avg Income",
                    value = FinanceFormatters.formatCurrency(analytics.averageMonthlyIncome6Mo, currencyCode),
                    subtext = "Monthly mean",
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "6-Mo Avg Spend",
                    value = FinanceFormatters.formatCurrency(analytics.averageMonthlyExpense6Mo, currencyCode),
                    subtext = analytics.currentVsSixMonthAvgExpensePercent?.let {
                        String.format(Locale.US, "%+.1f%% vs avg", it)
                    } ?: "Baseline",
                    modifier = Modifier.weight(1f)
                )
                ProMetricCell(
                    label = "Best Savings Mo",
                    value = analytics.bestSavingsMonthLabel,
                    subtext = FinanceFormatters.formatCurrency(analytics.bestSavingsMonthAmount, currencyCode),
                    modifier = Modifier.weight(1f)
                )
            }

            if (analytics.paymentMethodBreakdown.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Spending by Payment Method",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                analytics.paymentMethodBreakdown.forEach { pm ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${pm.methodLabel} (${pm.transactionCount} tx)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${FinanceFormatters.formatCurrency(pm.amount, currencyCode)} (${String.format(Locale.US, "%.1f", pm.percentage)}%)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (pm.percentage / 100f).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }

            if (onExportAuditReport != null) {
                HorizontalDivider()
                OutlinedButton(
                    onClick = onExportAuditReport,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_pro_audit_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Executive Financial Audit Report")
                }
            }
        }
    }
}

@Composable
fun ProMetricCell(
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}
