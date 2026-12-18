package com.pushkar.moneyflow.monetization

import android.os.Bundle
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdRequest

/**
 * Defines whether MoneyFlow uses Google's official Test Ad Unit IDs or Production Ad Unit IDs.
 * Step 3 uses TEST mode exclusively as required by Google AdMob policy during development.
 */
enum class AdEnvironment {
    TEST,
    PRODUCTION
}

/**
 * Privacy & consent state separated from financial/business logic.
 */
enum class AdConsentStatus(val label: String, val canRequestAds: Boolean) {
    UNKNOWN("Not Yet Reviewed", true),
    REQUIRED("Consent Required", false),
    OBTAINED("Consent Granted", true),
    NOT_REQUIRED("Not Applicable in Region", true)
}

/**
 * Controls whether AdMob requests personalized or non-personalized (NPA) ads.
 * Financial data is NEVER shared with AdMob regardless of this setting.
 */
enum class AdPersonalizationPreference(val label: String, val description: String) {
    PERSONALIZED(
        "Standard Ads",
        "Allows standard Google AdMob relevance without sharing any MoneyFlow financial data."
    ),
    NON_PERSONALIZED(
        "Non-Personalized Ads Only",
        "Requests non-personalized ads (npa=1) using contextual placement only."
    )
}

/**
 * Centralized AdMob configuration separating Google's official Test IDs from future Production IDs,
 * along with frequency capping and global enable/disable controls.
 */
object AdMobConfig {

    /**
     * Current environment. Keep set to [AdEnvironment.TEST] during development and testing.
     * Switch to [AdEnvironment.PRODUCTION] only before publishing/release when ready.
     */
    var activeEnvironment: AdEnvironment = AdEnvironment.TEST

    /**
     * Global kill-switch / master toggle for all advertisements across the app.
     * When false: no ad requests are made and no ad containers are rendered.
     */
    const val DEFAULT_ADS_ENABLED: Boolean = true

    /**
     * Interstitial frequency-capping rules:
     * - Never show immediately on startup (grace period).
     * - Require at least [MIN_ACTIONS_BETWEEN_INTERSTITIALS] meaningful completed actions.
     * - Require at least [MIN_INTERSTITIAL_INTERVAL_MS] between consecutive interstitials.
     * - Require at least [POST_REWARDED_AD_COOLDOWN_MS] after a rewarded ad before an interstitial.
     */
    const val MIN_ACTIONS_BETWEEN_INTERSTITIALS: Int = 3
    const val MIN_INTERSTITIAL_INTERVAL_MS: Long = 90_000L // 90 seconds
    const val STARTUP_GRACE_PERIOD_MS: Long = 15_000L      // 15 seconds after launch
    const val POST_REWARDED_AD_COOLDOWN_MS: Long = 15_000L // Never show interstitial immediately after rewarded ad

    /**
     * Google's official Android Test Ad Unit IDs (safe for development & emulator testing).
     * Reference: https://developers.google.com/admob/android/test-ads
     */
    object TestAdUnitIds {
        const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val BANNER = "ca-app-pub-3940256099942544/6300978111"
        const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
        const val NATIVE = "ca-app-pub-3940256099942544/2247696110"
        const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
    }

    /**
     * Production placeholders to be replaced before release.
     * If a placeholder is still present, the resolver safely falls back to the official Test ID.
     */
    object ProductionAdUnitIds {
        const val APP_ID = "ca-app-pub-5028963186744188~1482165643"
        const val HOME_BANNER = "ca-app-pub-5028963186744188/5526874941"
        const val TRANSACTIONS_BANNER = "ca-app-pub-5028963186744188/5526874941"
        const val INTERSTITIAL = "ca-app-pub-5028963186744188/4213793272"
        const val REPORTS_NATIVE = "ca-app-pub-5028963186744188/6908328666"
        const val REWARDED = "ca-app-pub-5028963186744188/9274548264"
    }

    fun bannerAdUnitId(slot: AdPlacementSlot): String {
        if (activeEnvironment == AdEnvironment.TEST) {
            return TestAdUnitIds.BANNER
        }
        val prodCandidate = when (slot) {
            AdPlacementSlot.TRANSACTIONS_BANNER -> ProductionAdUnitIds.TRANSACTIONS_BANNER
            else -> ProductionAdUnitIds.HOME_BANNER
        }
        return prodCandidate.takeUnless { it.startsWith("REPLACE_WITH_") } ?: TestAdUnitIds.BANNER
    }

    fun interstitialAdUnitId(): String {
        if (activeEnvironment == AdEnvironment.TEST) {
            return TestAdUnitIds.INTERSTITIAL
        }
        return ProductionAdUnitIds.INTERSTITIAL
            .takeUnless { it.startsWith("REPLACE_WITH_") }
            ?: TestAdUnitIds.INTERSTITIAL
    }

    fun nativeAdUnitId(): String {
        if (activeEnvironment == AdEnvironment.TEST) {
            return TestAdUnitIds.NATIVE
        }
        return ProductionAdUnitIds.REPORTS_NATIVE
            .takeUnless { it.startsWith("REPLACE_WITH_") }
            ?: TestAdUnitIds.NATIVE
    }

    fun rewardedAdUnitId(): String {
        if (activeEnvironment == AdEnvironment.TEST) {
            return TestAdUnitIds.REWARDED
        }
        return ProductionAdUnitIds.REWARDED
            .takeUnless { it.startsWith("REPLACE_WITH_") }
            ?: TestAdUnitIds.REWARDED
    }

    /**
     * Builds an [AdRequest] that respects the user's ad personalization preference
     * and never includes any personal or financial data.
     */
    fun buildAdRequest(
        personalization: AdPersonalizationPreference = AdPersonalizationPreference.PERSONALIZED
    ): AdRequest {
        val builder = AdRequest.Builder()
        if (personalization == AdPersonalizationPreference.NON_PERSONALIZED) {
            val extras = Bundle().apply {
                putString("npa", "1")
            }
            builder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
        }
        return builder.build()
    }
}
