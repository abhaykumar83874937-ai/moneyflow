package com.pushkar.moneyflow.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.pushkar.moneyflow.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Centralized manager for Google AdMob Interstitial Ads.
 * - Enforces frequency capping, startup grace period, and Temporary Pro suppression via [AdController].
 * - Never blocks navigation or financial actions if an ad is not loaded or fails.
 * - Avoids memory leaks by holding no permanent [Activity] reference.
 * - Emits verification logs in DEBUG builds only.
 */
object InterstitialAdManager {

    private const val LOG_TAG = "MoneyFlowInterstitial"

    @Volatile
    private var cachedInterstitialAd: InterstitialAd? = null

    @Volatile
    private var isLoading: Boolean = false

    fun isAdReady(): Boolean = cachedInterstitialAd != null

    fun preloadIfEligible(context: Context, adController: AdController) {
        val config = adController.config.value
        if (config.temporaryProActive || config.activeTier.isPro) {
            logDebug("Pro active and therefore skipped")
            clearCachedAd()
            return
        }
        if (!config.isSlotEnabled(AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW)) {
            clearCachedAd()
            return
        }
        if (cachedInterstitialAd != null || isLoading) {
            return
        }
        isLoading = true
        val appContext = context.applicationContext
        val adRequest = AdMobConfig.buildAdRequest(config.personalizationPreference)
        val adUnitId = AdMobConfig.interstitialAdUnitId()

        logDebug("Interstitial requested (adUnitId=$adUnitId)")
        try {
            InterstitialAd.load(
                appContext,
                adUnitId,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isLoading = false
                        val latestConfig = adController.config.value
                        if (latestConfig.shouldShowAds && !latestConfig.temporaryProActive) {
                            cachedInterstitialAd = ad
                            logDebug("Interstitial loaded")
                        } else {
                            cachedInterstitialAd = null
                            logDebug("Pro active and therefore skipped")
                        }
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isLoading = false
                        cachedInterstitialAd = null
                        logDebug("Interstitial failed: ${loadAdError.message} (code=${loadAdError.code})")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoading = false
            cachedInterstitialAd = null
            logDebug("Interstitial failed: ${t.message}")
        }
    }

    /**
     * Records a completed meaningful action and shows an interstitial ONLY if:
     * 1. Frequency control criteria in [adController] are met.
     * 2. An interstitial ad is already loaded and ready.
     * 3. A valid non-finishing [Activity] is available.
     *
     * Always invokes [onContinue] whether the ad is shown, skipped, or fails.
     */
    fun onMeaningfulActionCompleted(
        activity: Activity?,
        adController: AdController,
        onContinue: () -> Unit = {}
    ) {
        val eligible = adController.recordMeaningfulActionAndCheckEligible()
        showCachedInterstitialIfEligible(
            eligible = eligible,
            activity = activity,
            adController = adController,
            onContinue = onContinue
        )
    }

    /**
     * Checks if already-accumulated meaningful actions qualify for an interstitial on a natural
     * screen transition (e.g., navigating to Reports, Monthly Summary, Budget, or Home after
     * completing >= 3 meaningful actions).
     */
    fun showOnNaturalTransitionIfEligible(
        activity: Activity?,
        adController: AdController,
        onContinue: () -> Unit = {}
    ) {
        val eligible = adController.canShowInterstitialNow()
        showCachedInterstitialIfEligible(
            eligible = eligible,
            activity = activity,
            adController = adController,
            onContinue = onContinue
        )
    }

    private fun showCachedInterstitialIfEligible(
        eligible: Boolean,
        activity: Activity?,
        adController: AdController,
        onContinue: () -> Unit
    ) {
        val config = adController.config.value
        if (config.temporaryProActive || config.activeTier.isPro) {
            logDebug("Pro active and therefore skipped")
            clearCachedAd()
            onContinue()
            return
        }

        if (!eligible || activity == null || activity.isFinishing || activity.isDestroyed) {
            if (activity != null && config.shouldShowAds) {
                preloadIfEligible(activity.applicationContext, adController)
            }
            onContinue()
            return
        }

        val adToShow = cachedInterstitialAd
        if (adToShow == null) {
            logDebug("Interstitial eligible but not loaded yet; continuing and preloading next")
            preloadIfEligible(activity.applicationContext, adController)
            onContinue()
            return
        }

        cachedInterstitialAd = null
        adController.onInterstitialShown()
        logDebug("Interstitial shown")

        adToShow.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                adToShow.fullScreenContentCallback = null
                logDebug("Interstitial dismissed")
                adController.onInterstitialDismissedOrFailed()
                preloadIfEligible(activity.applicationContext, adController)
                onContinue()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                adToShow.fullScreenContentCallback = null
                logDebug("Interstitial failed to show: ${adError.message}")
                adController.onInterstitialDismissedOrFailed()
                preloadIfEligible(activity.applicationContext, adController)
                onContinue()
            }
        }

        try {
            adToShow.show(activity)
        } catch (t: Throwable) {
            adToShow.fullScreenContentCallback = null
            logDebug("Interstitial failed exception: ${t.message}")
            adController.onInterstitialDismissedOrFailed()
            onContinue()
        }
    }

    fun clearCachedAd() {
        cachedInterstitialAd?.fullScreenContentCallback = null
        cachedInterstitialAd = null
        isLoading = false
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) {
            try {
                Log.d(LOG_TAG, message)
            } catch (_: Throwable) {
                // Safe no-op in local JVM unit tests
            }
        }
    }
}
