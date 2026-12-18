package com.pushkar.moneyflow.monetization

import android.util.Log
import com.pushkar.moneyflow.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Centralized placement slots managed by [AdController].
 */
enum class AdPlacementSlot {
    HOME_BANNER,
    TRANSACTIONS_BANNER,
    BUDGET_BANNER,
    REPORTS_BANNER,
    GOALS_BANNER,
    RECURRING_BANNER,
    CATEGORIES_BANNER,
    MONTHLY_SUMMARY_BANNER,

    HOME_NATIVE,
    TRANSACTIONS_NATIVE,
    BUDGET_NATIVE,
    REPORTS_NATIVE,
    GOALS_NATIVE,
    RECURRING_NATIVE,

    INTERSTITIAL_TRANSACTION_FLOW,
    REWARDED_PREMIUM_PREVIEW,

    // Legacy aliases preserved for compatibility
    HOME_BOTTOM_BANNER,
    TRANSACTIONS_INLINE_NATIVE,
    REPORTS_EXPORT_INTERSTITIAL,
    BUDGET_UNLOCK_REWARDED
}

/**
 * Simplified MoneyFlow tier model:
 * - [FREE]: Default experience with ads and locked Pro features.
 * - [TEMPORARY_PRO]: Unlocked for 10 minutes by completing 4 rewarded ads (no paid billing).
 */
enum class PremiumTier(val displayName: String) {
    FREE("Free"),
    TEMPORARY_PRO("Temporary Pro");

    val isPro: Boolean
        get() = this == TEMPORARY_PRO

    companion object {
        val PRO: PremiumTier
            get() = TEMPORARY_PRO
    }
}

/**
 * Identifies how the current [PremiumTier] was granted.
 * - [NONE]: Standard Free tier.
 * - [TEMPORARY_REWARDED_UNLOCK]: Unlocked for 10 minutes after completing 4 rewarded ads.
 */
enum class EntitlementSource(val label: String) {
    NONE("Standard Free Tier"),
    TEMPORARY_REWARDED_UNLOCK("Rewarded Ad Unlock (10 Minutes)")
}

typealias PremiumEntitlementSource = EntitlementSource
typealias PremiumFeature = ProFeature
typealias PremiumFeatureGate = PremiumAccessGate

/**
 * Enumeration of all premium capabilities gated by [PremiumAccessGate] / [PremiumFeatureGate].
 */
enum class ProFeature(
    val title: String,
    val shortBenefit: String,
    val detailedDescription: String
) {
    ADVANCED_FINANCIAL_INSIGHTS(
        title = "Advanced Financial Insights",
        shortBenefit = "Burn rate, daily average spend, savings efficiency & runway",
        detailedDescription = "Track your daily burn rate, 30-day average spending, safe daily spend limit, savings efficiency score, and projected 12-month savings."
    ),
    EXTENDED_REPORTS_ANALYTICS(
        title = "Advanced Reports",
        shortBenefit = "Payment method breakdown, 6-month averages & velocity",
        detailedDescription = "Compare current month performance against your 6-month baseline, inspect spending by payment method, and spot best/worst cashflow months."
    ),
    UNLIMITED_SAVINGS_GOALS(
        title = "Unlimited Savings Goals",
        shortBenefit = "Create unlimited savings goals (Free includes up to 3)",
        detailedDescription = "Track as many concurrent savings targets as you need without the 3-goal Free tier creation limit, plus required monthly & daily pace forecasts."
    ),
    ADVANCED_TRANSACTION_TOOLS(
        title = "Advanced Transaction Tools",
        shortBenefit = "Amount-range filters, high-value filter & live filter analytics",
        detailedDescription = "Filter transactions by custom amount ranges, high-value thresholds, or recurring origin, and view instant summary metrics for any filtered view."
    ),
    ADVANCED_RECURRING_INSIGHTS(
        title = "Enhanced Recurring Transactions",
        shortBenefit = "Annualized fixed-cost load & monthly equivalent cashflow",
        detailedDescription = "Analyze your total monthly equivalent recurring bills, 12-month fixed-cost commitment, and fixed-cost-to-income ratio."
    ),
    AD_FREE_EXPERIENCE(
        title = "Ad-Free Experience",
        shortBenefit = "Zero Banner, Interstitial, Native, or Rewarded ads while active",
        detailedDescription = "Enjoy a completely distraction-free financial workspace with all Google AdMob ad requests and placements disabled during your 10-minute session."
    ),
    ADVANCED_GOAL_ANALYTICS(
        title = "Advanced Goal Pace Analytics",
        shortBenefit = "Required monthly savings & target completion pace",
        detailedDescription = "See exact monthly and daily deposit targets needed to hit each goal deadline on time."
    ),
    ADVANCED_AUDIT_EXPORT(
        title = "Executive Financial Audit Report",
        shortBenefit = "Executive summary & category audit report export",
        detailedDescription = "Export a comprehensive financial audit report combining executive cashflow metrics, category breakdowns, recurring commitments, and transactions."
    );

    companion object {
        val ADVANCED_INSIGHTS: ProFeature get() = ADVANCED_FINANCIAL_INSIGHTS
        val ADVANCED_REPORTS: ProFeature get() = EXTENDED_REPORTS_ANALYTICS
        val EXTENDED_REPORTS: ProFeature get() = EXTENDED_REPORTS_ANALYTICS
        val UNLIMITED_GOALS: ProFeature get() = UNLIMITED_SAVINGS_GOALS
        val ADVANCED_TRANSACTIONS: ProFeature get() = ADVANCED_TRANSACTION_TOOLS
        val ENHANCED_RECURRING: ProFeature get() = ADVANCED_RECURRING_INSIGHTS
        val RECURRING_CASHFLOW_INSIGHTS: ProFeature get() = ADVANCED_RECURRING_INSIGHTS
        val AD_FREE: ProFeature get() = AD_FREE_EXPERIENCE
        val ADVANCED_DATA_TOOLS: ProFeature get() = ADVANCED_AUDIT_EXPORT
    }
}

/**
 * Centralized single-source-of-truth gate for Free vs Temporary Pro feature access and countdown calculations.
 */
object PremiumAccessGate {
    const val FREE_TIER_MAX_SAVINGS_GOALS: Int = 3
    const val FREE_MAX_SAVINGS_GOALS: Int = FREE_TIER_MAX_SAVINGS_GOALS
    const val REQUIRED_REWARDED_ADS_FOR_PRO: Int = 4
    const val TEMPORARY_PRO_DURATION_MS: Long = 10L * 60L * 1000L // 10 minutes = 600,000 ms

    /**
     * Resolves the effective [PremiumTier] safely.
     */
    fun resolveEffectiveTier(
        requestedTier: PremiumTier,
        source: EntitlementSource
    ): PremiumTier {
        return when (source) {
            EntitlementSource.TEMPORARY_REWARDED_UNLOCK -> requestedTier
            EntitlementSource.NONE -> PremiumTier.FREE
        }
    }

    /**
     * Calculates remaining time in milliseconds from the stored expiration timestamp:
     * remainingTime = expirationTimestamp - currentTime
     */
    fun calculateRemainingProMillis(
        expirationTimestampMillis: Long,
        currentTimeMillis: Long = System.currentTimeMillis()
    ): Long {
        if (expirationTimestampMillis <= currentTimeMillis) return 0L
        return expirationTimestampMillis - currentTimeMillis
    }

    /**
     * Formats a remaining duration in milliseconds as MM:SS (e.g. "59:59", "42:18", "00:00").
     */
    fun formatCountdownMMSS(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "00:00"
        val totalSeconds = (remainingMillis / 1000L).coerceIn(0L, 3599L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    /**
     * Centralized check for whether a [ProFeature] is available for a given [PremiumTier].
     * A single temporary-Pro state controls all Pro features.
     */
    fun isFeatureAvailable(
        feature: ProFeature,
        premiumTier: PremiumTier,
        isTemporaryProActive: Boolean = premiumTier.isPro
    ): Boolean {
        return isTemporaryProActive || premiumTier.isPro
    }

    /**
     * Determines whether a specific [ProFeature] is unlocked under the current [MonetizationConfig].
     */
    fun isFeatureUnlocked(config: MonetizationConfig, feature: ProFeature): Boolean {
        return isFeatureAvailable(
            feature = feature,
            premiumTier = config.activeTier,
            isTemporaryProActive = config.temporaryProActive
        )
    }

    /**
     * Free users can create up to [FREE_TIER_MAX_SAVINGS_GOALS] goals; Temporary Pro users have unlimited goals.
     * Existing goals are never deleted or hidden.
     */
    fun canCreateAdditionalSavingsGoal(config: MonetizationConfig, currentGoalCount: Int): Boolean {
        return isFeatureUnlocked(config, ProFeature.UNLIMITED_SAVINGS_GOALS) ||
            currentGoalCount < FREE_TIER_MAX_SAVINGS_GOALS
    }

    fun canCreateAnotherSavingsGoal(currentGoalCount: Int, config: MonetizationConfig): Boolean {
        return canCreateAdditionalSavingsGoal(config, currentGoalCount)
    }
}

/**
 * Snapshot of current monetization, ad-enablement, privacy/consent, 4-ad rewarded progress,
 * and 10-minute Temporary Pro countdown state.
 * Serves as the single source of truth across the entire application.
 */
data class MonetizationConfig(
    val adsEnabled: Boolean = AdMobConfig.DEFAULT_ADS_ENABLED,
    val userAdsPreferenceEnabled: Boolean = AdMobConfig.DEFAULT_ADS_ENABLED,
    val liveAdsIntegrated: Boolean = true,
    val temporaryProActive: Boolean = false,
    val temporaryProExpiresAt: Long = 0L,
    val remainingProTimeMillis: Long = 0L,
    val rewardedAdsCompletedCount: Int = 0,
    val requiredRewardedAdsForPro: Int = PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO,
    val premiumEnabled: Boolean = false,
    val activeTier: PremiumTier = PremiumTier.FREE,
    val entitlementSource: EntitlementSource = EntitlementSource.NONE,
    val consentStatus: AdConsentStatus = AdConsentStatus.OBTAINED,
    val personalizationPreference: AdPersonalizationPreference = AdPersonalizationPreference.PERSONALIZED,
    val completedActionsSinceLastInterstitial: Int = 0,
    val lastInterstitialShownAtMillis: Long = 0L,
    val lastRewardedAdShownAtMillis: Long = 0L,
    val isInterstitialCurrentlyShowing: Boolean = false
) {
    /**
     * Master gate: true only when ads are enabled, Temporary Pro is NOT active,
     * and privacy consent allows ad requests.
     * When Temporary Pro is active, this is ALWAYS false.
     */
    val shouldShowAds: Boolean
        get() = adsEnabled &&
            liveAdsIntegrated &&
            !temporaryProActive &&
            !activeTier.isPro &&
            consentStatus.canRequestAds

    /**
     * Single source of truth for whether Pro / Advanced Insights are unlocked.
     */
    val isRewardedPreviewUnlocked: Boolean
        get() = temporaryProActive || activeTier.isPro

    val isRewardedFeatureCurrentlyUnlocked: Boolean
        get() = isRewardedPreviewUnlocked

    val rewardedBonusCredits: Int
        get() = rewardedAdsCompletedCount

    val rewardedProgressText: String
        get() = "${rewardedAdsCompletedCount.coerceIn(0, requiredRewardedAdsForPro)}/$requiredRewardedAdsForPro Ads Completed"

    val formattedRemainingTime: String
        get() = PremiumAccessGate.formatCountdownMMSS(remainingProTimeMillis)

    val proStatusLabel: String
        get() = if (temporaryProActive || activeTier.isPro) "Pro Active" else "Free"

    val homeProBadgeText: String
        get() = "Pro Active • $formattedRemainingTime"

    fun isFeatureUnlocked(feature: ProFeature): Boolean =
        PremiumAccessGate.isFeatureUnlocked(this, feature)

    fun canCreateSavingsGoal(currentGoalCount: Int): Boolean =
        PremiumAccessGate.canCreateAdditionalSavingsGoal(this, currentGoalCount)

    fun isSlotEnabled(slot: AdPlacementSlot): Boolean {
        if (!shouldShowAds) return false
        return when (slot) {
            AdPlacementSlot.HOME_BANNER,
            AdPlacementSlot.HOME_BOTTOM_BANNER,
            AdPlacementSlot.TRANSACTIONS_BANNER,
            AdPlacementSlot.BUDGET_BANNER,
            AdPlacementSlot.REPORTS_BANNER,
            AdPlacementSlot.GOALS_BANNER,
            AdPlacementSlot.RECURRING_BANNER,
            AdPlacementSlot.CATEGORIES_BANNER,
            AdPlacementSlot.MONTHLY_SUMMARY_BANNER,
            AdPlacementSlot.HOME_NATIVE,
            AdPlacementSlot.TRANSACTIONS_NATIVE,
            AdPlacementSlot.BUDGET_NATIVE,
            AdPlacementSlot.REPORTS_NATIVE,
            AdPlacementSlot.GOALS_NATIVE,
            AdPlacementSlot.RECURRING_NATIVE,
            AdPlacementSlot.TRANSACTIONS_INLINE_NATIVE,
            AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW,
            AdPlacementSlot.REPORTS_EXPORT_INTERSTITIAL,
            AdPlacementSlot.REWARDED_PREMIUM_PREVIEW,
            AdPlacementSlot.BUDGET_UNLOCK_REWARDED -> true
        }
    }
}

interface AdController {
    val config: StateFlow<MonetizationConfig>
    fun isSlotActive(slot: AdPlacementSlot): Boolean
    fun isFeatureUnlocked(feature: ProFeature): Boolean
    fun setAdsEnabled(enabled: Boolean)
    fun setConsentStatus(status: AdConsentStatus)
    fun setPersonalizationPreference(preference: AdPersonalizationPreference)
    fun recordInterstitialActionTrigger(nowMillis: Long = System.currentTimeMillis())
    fun recordMeaningfulActionAndCheckEligible(nowMillis: Long = System.currentTimeMillis()): Boolean
    fun canShowInterstitialNow(nowMillis: Long = System.currentTimeMillis()): Boolean
    fun onInterstitialShown(nowMillis: Long = System.currentTimeMillis())
    fun onInterstitialDismissedOrFailed()
    fun grantRewardedFeatureUnlock(credits: Int = 1)
    fun onRewardedAdCompletedCallback(
        rewardConfirmedBySdk: Boolean,
        credits: Int = 1,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean
    fun restoreTemporaryProState(
        savedAdsWatchedCount: Int,
        savedExpiresAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean
    fun tickTemporaryProCountdown(nowMillis: Long = System.currentTimeMillis()): Boolean
    fun expireTemporaryProNow()
    fun setPremiumTier(tier: PremiumTier, nowMillis: Long = System.currentTimeMillis())
}

class DefaultMonetizationController(
    initialAdsEnabled: Boolean = AdMobConfig.DEFAULT_ADS_ENABLED,
    private val appStartTimeMillis: Long = System.currentTimeMillis(),
    private val minActionsBetweenInterstitials: Int = AdMobConfig.MIN_ACTIONS_BETWEEN_INTERSTITIALS,
    private val minInterstitialIntervalMs: Long = AdMobConfig.MIN_INTERSTITIAL_INTERVAL_MS,
    private val startupGracePeriodMs: Long = AdMobConfig.STARTUP_GRACE_PERIOD_MS,
    private val postRewardedCooldownMs: Long = AdMobConfig.POST_REWARDED_AD_COOLDOWN_MS
) : AdController {

    private val _config = MutableStateFlow(
        MonetizationConfig(
            adsEnabled = initialAdsEnabled,
            userAdsPreferenceEnabled = initialAdsEnabled
        )
    )
    override val config: StateFlow<MonetizationConfig> = _config.asStateFlow()

    override fun isSlotActive(slot: AdPlacementSlot): Boolean {
        return _config.value.isSlotEnabled(slot)
    }

    override fun isFeatureUnlocked(feature: ProFeature): Boolean {
        return _config.value.isFeatureUnlocked(feature)
    }

    override fun setAdsEnabled(enabled: Boolean) {
        val current = _config.value
        val effectiveAdsEnabled = if (current.temporaryProActive || current.activeTier.isPro) {
            false
        } else {
            enabled
        }
        _config.value = current.copy(
            userAdsPreferenceEnabled = enabled,
            adsEnabled = effectiveAdsEnabled,
            isInterstitialCurrentlyShowing = if (!effectiveAdsEnabled) false else current.isInterstitialCurrentlyShowing
        )
    }

    override fun setConsentStatus(status: AdConsentStatus) {
        _config.value = _config.value.copy(consentStatus = status)
    }

    override fun setPersonalizationPreference(preference: AdPersonalizationPreference) {
        _config.value = _config.value.copy(personalizationPreference = preference)
    }

    override fun recordInterstitialActionTrigger(nowMillis: Long) {
        recordMeaningfulActionAndCheckEligible(nowMillis)
    }

    override fun recordMeaningfulActionAndCheckEligible(nowMillis: Long): Boolean {
        val current = _config.value
        if (current.temporaryProActive || current.activeTier.isPro) {
            logDebug("Pro active and therefore skipped")
            return false
        }
        if (!current.shouldShowAds) {
            return false
        }
        val updatedCount = current.completedActionsSinceLastInterstitial + 1
        _config.value = current.copy(completedActionsSinceLastInterstitial = updatedCount)
        return canShowInterstitialNow(nowMillis)
    }

    override fun canShowInterstitialNow(nowMillis: Long): Boolean {
        val current = _config.value
        if (current.temporaryProActive || current.activeTier.isPro) {
            logDebug("Pro active and therefore skipped")
            return false
        }
        if (!current.isSlotEnabled(AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW)) {
            return false
        }
        if (current.isInterstitialCurrentlyShowing) {
            logDebug("Cooldown active (interstitial already showing)")
            return false
        }
        // Never show immediately on startup
        if (nowMillis - appStartTimeMillis < startupGracePeriodMs) {
            logDebug("Cooldown active (startup grace period)")
            return false
        }
        // Never show immediately after a rewarded ad
        if (current.lastRewardedAdShownAtMillis > 0L &&
            nowMillis - current.lastRewardedAdShownAtMillis < postRewardedCooldownMs
        ) {
            logDebug("Cooldown active (post-rewarded ad cooldown)")
            return false
        }
        // Require minimum number of meaningful actions
        if (current.completedActionsSinceLastInterstitial < minActionsBetweenInterstitials) {
            logDebug("Cooldown active (actions=${current.completedActionsSinceLastInterstitial}/$minActionsBetweenInterstitials)")
            return false
        }
        // Require minimum time interval between interstitial displays
        if (current.lastInterstitialShownAtMillis > 0L &&
            nowMillis - current.lastInterstitialShownAtMillis < minInterstitialIntervalMs
        ) {
            logDebug("Cooldown active (90s interval not yet elapsed)")
            return false
        }
        logDebug("Interstitial eligible")
        return true
    }

    override fun onInterstitialShown(nowMillis: Long) {
        logDebug("Interstitial shown")
        _config.value = _config.value.copy(
            completedActionsSinceLastInterstitial = 0,
            lastInterstitialShownAtMillis = nowMillis,
            isInterstitialCurrentlyShowing = true
        )
    }

    override fun onInterstitialDismissedOrFailed() {
        logDebug("Interstitial dismissed")
        _config.value = _config.value.copy(
            isInterstitialCurrentlyShowing = false
        )
    }

    override fun grantRewardedFeatureUnlock(credits: Int) {
        if (credits <= 0) return
        onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = credits)
    }

    /**
     * Records a completed rewarded ad ONLY when Google's official OnUserEarnedRewardListener
     * confirms that the user completed the ad.
     * - Ads 1, 2, and 3 increment progress (1/4, 2/4, 3/4) without starting the timer.
     * - Ad 4 (4/4) activates Temporary Pro for 10 minutes, sets temporaryProExpiresAt = nowMillis + 10 minutes,
     *   and disables all ads during the temporary Pro period.
     */
    override fun onRewardedAdCompletedCallback(
        rewardConfirmedBySdk: Boolean,
        credits: Int,
        nowMillis: Long
    ): Boolean {
        if (!rewardConfirmedBySdk || credits <= 0) {
            return false
        }
        val current = _config.value
        if (current.temporaryProActive && current.temporaryProExpiresAt > nowMillis) {
            return false
        }

        val nextCount = (current.rewardedAdsCompletedCount + 1)
            .coerceIn(1, PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO)

        if (nextCount >= PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO) {
            val expiresAt = nowMillis + PremiumAccessGate.TEMPORARY_PRO_DURATION_MS
            val remaining = PremiumAccessGate.calculateRemainingProMillis(expiresAt, nowMillis)
            _config.value = current.copy(
                adsEnabled = false,
                temporaryProActive = true,
                temporaryProExpiresAt = expiresAt,
                remainingProTimeMillis = remaining,
                rewardedAdsCompletedCount = PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO,
                premiumEnabled = true,
                activeTier = PremiumTier.TEMPORARY_PRO,
                entitlementSource = EntitlementSource.TEMPORARY_REWARDED_UNLOCK,
                lastRewardedAdShownAtMillis = nowMillis,
                isInterstitialCurrentlyShowing = false
            )
            InterstitialAdManager.clearCachedAd()
            RewardedAdManager.clearCachedAd()
        } else {
            _config.value = current.copy(
                adsEnabled = current.userAdsPreferenceEnabled,
                temporaryProActive = false,
                temporaryProExpiresAt = 0L,
                remainingProTimeMillis = 0L,
                rewardedAdsCompletedCount = nextCount,
                premiumEnabled = false,
                activeTier = PremiumTier.FREE,
                entitlementSource = EntitlementSource.NONE,
                lastRewardedAdShownAtMillis = nowMillis
            )
        }
        return true
    }

    /**
     * Restores persisted Temporary Pro state on app startup / recreation.
     * Returns true if a previously active Temporary Pro session had expired and was reset.
     */
    override fun restoreTemporaryProState(
        savedAdsWatchedCount: Int,
        savedExpiresAtMillis: Long,
        nowMillis: Long
    ): Boolean {
        val current = _config.value
        if (savedExpiresAtMillis > nowMillis) {
            val remaining = PremiumAccessGate.calculateRemainingProMillis(savedExpiresAtMillis, nowMillis)
            _config.value = current.copy(
                adsEnabled = false,
                temporaryProActive = true,
                temporaryProExpiresAt = savedExpiresAtMillis,
                remainingProTimeMillis = remaining,
                rewardedAdsCompletedCount = PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO,
                premiumEnabled = true,
                activeTier = PremiumTier.TEMPORARY_PRO,
                entitlementSource = EntitlementSource.TEMPORARY_REWARDED_UNLOCK,
                isInterstitialCurrentlyShowing = false
            )
            InterstitialAdManager.clearCachedAd()
            RewardedAdManager.clearCachedAd()
            return false
        }

        val hadExpiredSession = savedExpiresAtMillis in 1..nowMillis ||
            savedAdsWatchedCount >= PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO

        val restoredProgress = if (hadExpiredSession) {
            0
        } else {
            savedAdsWatchedCount.coerceIn(0, PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO - 1)
        }

        _config.value = current.copy(
            adsEnabled = current.userAdsPreferenceEnabled,
            temporaryProActive = false,
            temporaryProExpiresAt = 0L,
            remainingProTimeMillis = 0L,
            rewardedAdsCompletedCount = restoredProgress,
            premiumEnabled = false,
            activeTier = PremiumTier.FREE,
            entitlementSource = EntitlementSource.NONE
        )
        return hadExpiredSession
    }

    /**
     * Updates the countdown using `remainingTime = expirationTimestamp - currentTime`.
     * If expiration has passed, immediately expires Temporary Pro, locks Pro features,
     * re-enables ads, and resets progress to 0/4.
     * Returns true if Temporary Pro transitioned from active to expired on this tick.
     */
    override fun tickTemporaryProCountdown(nowMillis: Long): Boolean {
        val current = _config.value
        if (!current.temporaryProActive && current.temporaryProExpiresAt <= 0L) {
            return false
        }
        if (current.temporaryProExpiresAt <= nowMillis) {
            expireTemporaryProNow()
            return true
        }
        val remaining = PremiumAccessGate.calculateRemainingProMillis(current.temporaryProExpiresAt, nowMillis)
        _config.value = current.copy(
            adsEnabled = false,
            temporaryProActive = true,
            remainingProTimeMillis = remaining,
            activeTier = PremiumTier.TEMPORARY_PRO,
            premiumEnabled = true
        )
        return false
    }

    override fun expireTemporaryProNow() {
        val current = _config.value
        _config.value = current.copy(
            adsEnabled = current.userAdsPreferenceEnabled,
            temporaryProActive = false,
            temporaryProExpiresAt = 0L,
            remainingProTimeMillis = 0L,
            rewardedAdsCompletedCount = 0,
            premiumEnabled = false,
            activeTier = PremiumTier.FREE,
            entitlementSource = EntitlementSource.NONE
        )
    }

    override fun setPremiumTier(tier: PremiumTier, nowMillis: Long) {
        val current = _config.value
        if (tier.isPro) {
            val expiresAt = nowMillis + PremiumAccessGate.TEMPORARY_PRO_DURATION_MS
            val remaining = PremiumAccessGate.calculateRemainingProMillis(expiresAt, nowMillis)
            _config.value = current.copy(
                adsEnabled = false,
                temporaryProActive = true,
                temporaryProExpiresAt = expiresAt,
                remainingProTimeMillis = remaining,
                rewardedAdsCompletedCount = PremiumAccessGate.REQUIRED_REWARDED_ADS_FOR_PRO,
                activeTier = PremiumTier.TEMPORARY_PRO,
                premiumEnabled = true,
                entitlementSource = EntitlementSource.TEMPORARY_REWARDED_UNLOCK,
                isInterstitialCurrentlyShowing = false
            )
            InterstitialAdManager.clearCachedAd()
            RewardedAdManager.clearCachedAd()
        } else {
            expireTemporaryProNow()
        }
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) {
            try {
                Log.d("MoneyFlowInterstitial", message)
            } catch (_: Throwable) {
                // Safe no-op in local JVM unit tests
            }
        }
    }
}
