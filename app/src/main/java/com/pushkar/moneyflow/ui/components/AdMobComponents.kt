package com.pushkar.moneyflow.ui.components

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button as AndroidButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.monetization.AdMobConfig
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.MonetizationConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Reusable Jetpack Compose Banner Ad component.
 * - Makes zero ad requests and renders zero UI if [monetizationConfig] disables ads or the slot.
 * - Collapses cleanly on network/load failure so no empty or broken box remains.
 * - Clearly labeled as an advertisement and separated from financial controls.
 * - Properly handles pause, resume, and destroy lifecycle events to prevent memory leaks.
 */
@Composable
fun BannerAd(
    slot: AdPlacementSlot,
    monetizationConfig: MonetizationConfig,
    modifier: Modifier = Modifier
) {
    if (!monetizationConfig.isSlotEnabled(slot)) {
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adUnitId = remember(slot) { AdMobConfig.bannerAdUnitId(slot) }

    var isAdLoaded by remember(adUnitId, monetizationConfig.personalizationPreference) {
        mutableStateOf(false)
    }
    var hasAdFailed by remember(adUnitId, monetizationConfig.personalizationPreference) {
        mutableStateOf(false)
    }
    var hasRequestedLoad by remember(adUnitId, monetizationConfig.personalizationPreference) {
        mutableStateOf(false)
    }

    val adView = remember(adUnitId) {
        try {
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                this.adUnitId = adUnitId
            }
        } catch (_: Throwable) {
            null
        }
    }

    DisposableEffect(lifecycleOwner, adView, monetizationConfig.personalizationPreference) {
        if (adView == null) {
            hasAdFailed = true
            return@DisposableEffect onDispose { }
        }

        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                isAdLoaded = true
                hasAdFailed = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                isAdLoaded = false
                hasAdFailed = true
            }
        }

        if (!hasRequestedLoad) {
            hasRequestedLoad = true
            try {
                val request = AdMobConfig.buildAdRequest(monetizationConfig.personalizationPreference)
                adView.loadAd(request)
            } catch (_: Throwable) {
                hasAdFailed = true
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            try {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            } catch (_: Throwable) {
                // Ignore safely in headless environments
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                adView.adListener = object : AdListener() {}
                adView.destroy()
            } catch (_: Throwable) {
                // Ignore safely
            }
        }
    }

    if (hasAdFailed || adView == null) {
        return
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_ad_container_${slot.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Ad",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "Sponsored Advertisement",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            AndroidView(
                factory = {
                    (adView.parent as? ViewGroup)?.removeView(adView)
                    adView
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isAdLoaded) 52.dp else 1.dp)
            )
        }
    }
}

/**
 * Reusable Jetpack Compose Native Ad component using Google's official [NativeAdView].
 * - Collapses completely (renders nothing) when ads are disabled, while loading, or on failure.
 * - Includes Google's required "Ad" attribution badge and never mimics a transaction row.
 * - Destroys the underlying [NativeAd] on disposal to prevent memory leaks.
 */
@Composable
fun NativeAdCard(
    slot: AdPlacementSlot = AdPlacementSlot.REPORTS_NATIVE,
    monetizationConfig: MonetizationConfig,
    modifier: Modifier = Modifier
) {
    if (!monetizationConfig.isSlotEnabled(slot)) {
        return
    }

    val context = LocalContext.current
    val adUnitId = remember { AdMobConfig.nativeAdUnitId() }
    var loadedNativeAd by remember(adUnitId, monetizationConfig.personalizationPreference) {
        mutableStateOf<NativeAd?>(null)
    }
    var hasFailed by remember(adUnitId, monetizationConfig.personalizationPreference) {
        mutableStateOf(false)
    }

    DisposableEffect(adUnitId, monetizationConfig.personalizationPreference, monetizationConfig.shouldShowAds) {
        if (!monetizationConfig.shouldShowAds) {
            loadedNativeAd?.destroy()
            loadedNativeAd = null
            return@DisposableEffect onDispose { }
        }

        var isDisposed = false
        var currentAdInstance: NativeAd? = null

        try {
            val adLoader = AdLoader.Builder(context.applicationContext, adUnitId)
                .forNativeAd { nativeAd ->
                    if (isDisposed || !monetizationConfig.shouldShowAds) {
                        nativeAd.destroy()
                    } else {
                        currentAdInstance?.destroy()
                        currentAdInstance = nativeAd
                        loadedNativeAd = nativeAd
                        hasFailed = false
                    }
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (!isDisposed) {
                            hasFailed = true
                            loadedNativeAd = null
                        }
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setVideoOptions(
                            VideoOptions.Builder()
                                .setStartMuted(true)
                                .build()
                        )
                        .build()
                )
                .build()

            adLoader.loadAd(AdMobConfig.buildAdRequest(monetizationConfig.personalizationPreference))
        } catch (_: Throwable) {
            hasFailed = true
        }

        onDispose {
            isDisposed = true
            try {
                currentAdInstance?.destroy()
                loadedNativeAd?.destroy()
            } catch (_: Throwable) {
                // Ignore safely
            }
            loadedNativeAd = null
        }
    }

    val ad = loadedNativeAd
    if (hasFailed || ad == null) {
        return
    }

    val headlineColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val bodyColorArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val primaryColorArgb = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimaryColorArgb = MaterialTheme.colorScheme.onPrimary.toArgb()
    val badgeBgColorArgb = MaterialTheme.colorScheme.tertiaryContainer.toArgb()
    val badgeTextColorArgb = MaterialTheme.colorScheme.onTertiaryContainer.toArgb()

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("native_ad_card_${slot.name.lowercase()}"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                factory = { ctx ->
                    NativeAdView(ctx)
                },
                update = { nativeAdView ->
                    if (nativeAdView.tag === ad) {
                        return@AndroidView
                    }
                    nativeAdView.tag = ad
                    nativeAdView.removeAllViews()
                    val ctx = nativeAdView.context
                    val density = ctx.resources.displayMetrics.density

                    val rootLayout = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    // Top row: Required "Ad" badge + Advertiser
                    val headerRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    val adBadge = TextView(ctx).apply {
                        text = "Ad • Sponsored"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(badgeTextColorArgb)
                        setPadding(
                            (8 * density).toInt(),
                            (2 * density).toInt(),
                            (8 * density).toInt(),
                            (2 * density).toInt()
                        )
                        background = GradientDrawable().apply {
                            cornerRadius = 6f * density
                            setColor(badgeBgColorArgb)
                        }
                    }
                    headerRow.addView(adBadge)

                    val advertiserView = TextView(ctx).apply {
                        text = ad.advertiser ?: "Google AdMob Partner"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(bodyColorArgb)
                        setPadding((10 * density).toInt(), 0, 0, 0)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    headerRow.addView(advertiserView)
                    rootLayout.addView(headerRow)

                    // Headline
                    val headlineView = TextView(ctx).apply {
                        text = ad.headline ?: ""
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(headlineColorArgb)
                        setPadding(0, (8 * density).toInt(), 0, (4 * density).toInt())
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    rootLayout.addView(headlineView)

                    // Body
                    val bodyView = TextView(ctx).apply {
                        text = ad.body ?: ""
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(bodyColorArgb)
                        setPadding(0, 0, 0, (10 * density).toInt())
                        maxLines = 3
                        ellipsize = TextUtils.TruncateAt.END
                        visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
                    }
                    rootLayout.addView(bodyView)

                    // Call To Action Button
                    val ctaButton = AndroidButton(ctx).apply {
                        text = ad.callToAction ?: "Learn More"
                        isAllCaps = false
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(onPrimaryColorArgb)
                        background = GradientDrawable().apply {
                            cornerRadius = 10f * density
                            setColor(primaryColorArgb)
                        }
                        visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
                    }
                    rootLayout.addView(ctaButton)

                    nativeAdView.addView(rootLayout)
                    nativeAdView.headlineView = headlineView
                    nativeAdView.bodyView = bodyView
                    nativeAdView.advertiserView = advertiserView
                    nativeAdView.callToActionView = ctaButton
                    nativeAdView.setNativeAd(ad)
                }
            )
        }
    }
}

/**
 * User-initiated Rewarded Ad feature card on the Reports screen.
 * - Uses the single unified 4-rewarded-ad Temporary Pro system.
 * - Never forces the user to watch an ad.
 * - Shows current progress (0/4, 1/4, 2/4, 3/4 Ads Completed) and unlocks all Pro features for 10 minutes after 4 ads.
 */
@Composable
fun RewardedInsightsUnlockSection(
    monetizationConfig: MonetizationConfig,
    currencyCode: String,
    reportIncome: Double,
    reportExpenses: Double,
    reportSavings: Double,
    transactionCount: Int,
    onRequestWatchRewardedAd: () -> Unit,
    onOpenProScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    if (monetizationConfig.isRewardedPreviewUnlocked) {
        val dailyBurnRate = reportExpenses / 30.0
        val projectedAnnualSavings = (reportSavings * 12.0).coerceAtLeast(0.0)
        val expenseToIncomeRatio = if (reportIncome > 0.0) {
            ((reportExpenses / reportIncome) * 100.0).toInt()
        } else {
            0
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("rewarded_unlocked_insights_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Unlocked",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Advanced Financial Health Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Pro Active • ${monetizationConfig.formattedRemainingTime}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Deep-dive metrics computed from your $transactionCount recorded transaction(s):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InsightMiniStat(
                        label = "Avg Daily Burn",
                        value = FinanceFormatters.formatCurrency(dailyBurnRate, currencyCode),
                        modifier = Modifier.weight(1f)
                    )
                    InsightMiniStat(
                        label = "Expense / Income",
                        value = "$expenseToIncomeRatio%",
                        modifier = Modifier.weight(1f)
                    )
                    InsightMiniStat(
                        label = "12-Mo Run Rate",
                        value = FinanceFormatters.formatCurrency(projectedAnnualSavings, currencyCode),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    if (!monetizationConfig.isSlotEnabled(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW)) {
        return
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rewarded_ad_offer_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Unlock Pro for 10 Minutes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = monetizationConfig.rewardedProgressText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Watch 4 short ads to unlock all Pro features for 10 minutes, including Advanced Financial Health Insights & ad-free browsing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showConfirmDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rewarded_ad_open_prompt_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch Ad (${monetizationConfig.rewardedAdsCompletedCount}/${monetizationConfig.requiredRewardedAdsForPro})")
                }

                OutlinedButton(
                    onClick = onOpenProScreen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("rewarded_card_open_pro_screen_button")
                ) {
                    Text("Details")
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.LockOpen,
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
                Text(
                    text = "Watch 4 short ads to unlock all Pro features for 10 minutes.\n\nCurrent progress: ${monetizationConfig.rewardedProgressText}\n\nOnly completed ads count toward your 4-ad unlock. Your 10-minute ad-free Pro timer starts immediately after the 4th completed ad.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onRequestWatchRewardedAd()
                    },
                    modifier = Modifier.testTag("rewarded_ad_confirm_watch_button")
                ) {
                    Text("Watch Ad")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("rewarded_ad_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun InsightMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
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
        }
    }
}
