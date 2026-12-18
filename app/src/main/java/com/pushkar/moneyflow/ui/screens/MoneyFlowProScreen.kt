package com.pushkar.moneyflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.monetization.RewardedAdManager
import com.pushkar.moneyflow.ui.components.AnimatedProStatusChip
import com.pushkar.moneyflow.ui.components.ProBadgePill
import com.pushkar.moneyflow.ui.theme.HeroGoldAccent
import com.pushkar.moneyflow.ui.theme.HeroGoldInk
import com.pushkar.moneyflow.ui.theme.HeroGoldVibrant
import com.pushkar.moneyflow.ui.theme.HeroGradientEnd
import com.pushkar.moneyflow.ui.theme.HeroGradientStart
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState

private data class TierComparisonRow(
    val capability: String,
    val freeValue: String,
    val proValue: String
)

private val freeVsProComparisonRows = listOf(
    TierComparisonRow(
        capability = "Income, Expense & Balance Tracking",
        freeValue = "Included",
        proValue = "Included"
    ),
    TierComparisonRow(
        capability = "Budgets, Custom Categories & Monthly Summary",
        freeValue = "Included",
        proValue = "Included"
    ),
    TierComparisonRow(
        capability = "CSV Export & Local JSON Backup / Restore",
        freeValue = "Included",
        proValue = "Included + Audit Export"
    ),
    TierComparisonRow(
        capability = "Advertisements",
        freeValue = "Ad-Supported",
        proValue = "100% Ad-Free (10 Min)"
    ),
    TierComparisonRow(
        capability = "Burn Rate, Safe Daily Spend & Efficiency Score",
        freeValue = "Locked",
        proValue = "Unlocked"
    ),
    TierComparisonRow(
        capability = "Extended Reports & Payment Method Breakdown",
        freeValue = "Basic Charts",
        proValue = "Full Multi-Period & Method Split"
    ),
    TierComparisonRow(
        capability = "Advanced Transaction Filters & Live Stats",
        freeValue = "Standard Search/Filters",
        proValue = "Amount Range, High-Value & Live Analytics"
    ),
    TierComparisonRow(
        capability = "Financial Savings Goals",
        freeValue = "Up to 3 Active Goals",
        proValue = "Unlimited Goals + Pace Forecast"
    ),
    TierComparisonRow(
        capability = "Recurring Transactions",
        freeValue = "Full Automation",
        proValue = "Automation + Annual Fixed-Cost Load"
    )
)

@Composable
fun MoneyFlowProScreen(
    uiState: MoneyFlowUiState,
    onBack: () -> Unit,
    onWatchRewardedAd: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val monetization = uiState.monetizationConfig
    val isProActive = monetization.temporaryProActive || monetization.activeTier.isPro
    val requiredAds = monetization.requiredRewardedAdsForPro
    val completedAds = monetization.rewardedAdsCompletedCount.coerceIn(0, requiredAds)
    val isAwaitingAd by RewardedAdManager.isAwaitingUserRequestedAd.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("moneyflow_pro_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Navigation Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pro_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column {
                        Text(
                            text = "Unlock Pro for 10 Minutes",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("pro_screen_title")
                        )
                        Text(
                            text = "Watch 4 short ads to unlock all Pro features for 10 minutes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("pro_screen_subtitle")
                        )
                    }
                }

                AnimatedProStatusChip(
                    isProActive = isProActive,
                    labelText = if (isProActive) {
                        "PRO • ${monetization.formattedRemainingTime}"
                    } else {
                        "Ad-Free $completedAds/$requiredAds"
                    }
                )
            }
        }

        // Dedicated 4 Rewarded Ads Unlock & 10-Minute Countdown Hero Card
        item {
            val infiniteTransition = rememberInfiniteTransition(label = "pro_hero_shimmer")
            val shimmerX by infiniteTransition.animateFloat(
                initialValue = -250f,
                targetValue = 950f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pro_hero_offset"
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_hero_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    HeroGradientStart,
                                    HeroGradientEnd,
                                    HeroGoldVibrant.copy(alpha = 0.25f),
                                    HeroGradientEnd
                                ),
                                start = Offset(shimmerX - 240f, 0f),
                                end = Offset(shimmerX + 240f, 260f)
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isProActive) Icons.Default.Verified else Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Unlock Pro for 10 Minutes",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Watch 4 short ads to unlock all Pro features for 10 minutes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }

                        // Progress Pill: "0/4 Ads Completed" .. "4/4 Ads Completed"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = monetization.rewardedProgressText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFDE68A),
                                        modifier = Modifier.testTag("pro_rewarded_progress_text")
                                    )
                                    Text(
                                        text = if (isProActive) "Pro Active" else "Free",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.testTag("pro_current_plan_status")
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { (completedAds.toFloat() / requiredAds.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .testTag("pro_rewarded_progress_bar"),
                                    color = Color(0xFFFDE68A),
                                    trackColor = Color.White.copy(alpha = 0.25f)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    for (step in 1..requiredAds) {
                                        val stepDone = completedAds >= step
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (stepDone) {
                                                    Icons.Default.CheckCircle
                                                } else {
                                                    Icons.Default.RadioButtonUnchecked
                                                },
                                                contentDescription = null,
                                                tint = if (stepDone) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.65f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Ad $step",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (stepDone) FontWeight.Bold else FontWeight.Normal,
                                                color = if (stepDone) Color.White else Color.White.copy(alpha = 0.75f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isProActive) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pro_active_countdown_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Pro Active",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.testTag("pro_active_label")
                                            )
                                            Text(
                                                text = "All Pro features unlocked • All ads disabled",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = monetization.formattedRemainingTime,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFDE68A),
                                        modifier = Modifier.testTag("pro_countdown_timer_text")
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = onWatchRewardedAd,
                                enabled = !isAwaitingAd,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HeroGoldAccent,
                                    contentColor = HeroGoldInk,
                                    disabledContainerColor = HeroGoldAccent.copy(alpha = 0.75f),
                                    disabledContentColor = HeroGoldInk
                                ),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("pro_screen_watch_ad_button")
                            ) {
                                if (isAwaitingAd) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF0F172A)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Loading Short Ad (${completedAds + 1} of $requiredAds)...",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircleFilled,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Watch Short Ad (${completedAds + 1} of $requiredAds)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            Text(
                                text = "The 10-minute Pro timer starts immediately after you complete the 4th rewarded ad. No payments or subscriptions.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }
        }

        // Benefits List Section
        item {
            Text(
                text = "All Pro Features Included for 10 Minutes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(
            items = ProFeature.entries,
            key = { it.name }
        ) { feature ->
            val unlocked = monetization.isFeatureUnlocked(feature)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_benefit_item_${feature.name.lowercase()}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (unlocked) IncomeGreen else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = feature.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            ProBadgePill(
                                text = if (unlocked) "UNLOCKED" else "PRO",
                                isUnlocked = unlocked
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = feature.detailedDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Free vs Pro Comparison Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pro_comparison_table_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Free vs Temporary Pro (10 Minutes)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Feature",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.3f)
                        )
                        Text(
                            text = "Free",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.85f)
                        )
                        Text(
                            text = "Pro (10m)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(0.95f)
                        )
                    }

                    HorizontalDivider()

                    freeVsProComparisonRows.forEachIndexed { index, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.capability,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1.3f)
                            )
                            Text(
                                text = row.freeValue,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.85f)
                            )
                            Text(
                                text = row.proValue,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(0.95f)
                            )
                        }
                        if (index < freeVsProComparisonRows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }

        // Data Safety Note
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Your transactions, budgets, recurring rules, and savings goals are always stored safely on your device. When your 10-minute Pro session expires, you can watch 4 ads again anytime to unlock another session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
