package com.pushkar.moneyflow.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnUserEarnedRewardListener
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

enum class RewardedAdLoadState {
    IDLE,
    LOADING,
    READY,
    UNAVAILABLE
}

private class PendingUserRewardedRequest(
    val activityRef: WeakReference<Activity>,
    val adController: AdController,
    val onRewardEarned: () -> Unit,
    val onClosedWithoutReward: () -> Unit,
    val onAdFailedOrUnavailable: (String) -> Unit
)

/**
 * Reusable manager for user-initiated Google AdMob Rewarded Ads.
 * - Strictly user-initiated (never auto-started without an explicit user click).
 * - Grants the reward ONLY inside Google's official [OnUserEarnedRewardListener] callback.
 * - Opening the ad or closing it early without earning the reward grants nothing.
 * - Holds no strong Activity references to prevent memory leaks.
 */
object RewardedAdManager {

    @Volatile
    private var cachedRewardedAd: RewardedAd? = null

    @Volatile
    private var pendingUserRequest: PendingUserRewardedRequest? = null

    @Volatile
    private var isShowingAd: Boolean = false

    private val _loadState = MutableStateFlow(RewardedAdLoadState.IDLE)
    val loadState: StateFlow<RewardedAdLoadState> = _loadState.asStateFlow()

    private val _isAwaitingUserRequestedAd = MutableStateFlow(false)
    val isAwaitingUserRequestedAd: StateFlow<Boolean> = _isAwaitingUserRequestedAd.asStateFlow()

    fun preloadIfEligible(context: Context, adController: AdController) {
        val config = adController.config.value
        if (config.temporaryProActive || config.activeTier.isPro || !config.isSlotEnabled(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW)) {
            clearCachedAd()
            return
        }
        if (isShowingAd || cachedRewardedAd != null || _loadState.value == RewardedAdLoadState.LOADING) {
            return
        }
        _loadState.value = RewardedAdLoadState.LOADING
        val appContext = context.applicationContext
        val adRequest = AdMobConfig.buildAdRequest(config.personalizationPreference)
        val adUnitId = AdMobConfig.rewardedAdUnitId()

        try {
            RewardedAd.load(
                appContext,
                adUnitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        val latest = adController.config.value
                        if (latest.shouldShowAds && !latest.temporaryProActive) {
                            cachedRewardedAd = ad
                            _loadState.value = RewardedAdLoadState.READY
                            val pending = pendingUserRequest
                            if (pending != null) {
                                pendingUserRequest = null
                                _isAwaitingUserRequestedAd.value = false
                                val act = pending.activityRef.get()
                                if (act != null && !act.isFinishing && !act.isDestroyed) {
                                    presentLoadedRewardedAd(
                                        adToShow = ad,
                                        activity = act,
                                        adController = pending.adController,
                                        onRewardEarned = pending.onRewardEarned,
                                        onClosedWithoutReward = pending.onClosedWithoutReward,
                                        onAdFailedOrUnavailable = pending.onAdFailedOrUnavailable
                                    )
                                }
                            }
                        } else {
                            cachedRewardedAd = null
                            pendingUserRequest = null
                            _isAwaitingUserRequestedAd.value = false
                            _loadState.value = RewardedAdLoadState.IDLE
                        }
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        cachedRewardedAd = null
                        _loadState.value = RewardedAdLoadState.UNAVAILABLE
                        val pending = pendingUserRequest
                        pendingUserRequest = null
                        _isAwaitingUserRequestedAd.value = false
                        pending?.onAdFailedOrUnavailable(
                            "Unable to load rewarded ad right now (${loadAdError.message}). Please check your connection and try again."
                        )
                    }
                }
            )
        } catch (_: Throwable) {
            cachedRewardedAd = null
            _loadState.value = RewardedAdLoadState.UNAVAILABLE
            val pending = pendingUserRequest
            pendingUserRequest = null
            _isAwaitingUserRequestedAd.value = false
            pending?.onAdFailedOrUnavailable("Rewarded ad is unavailable right now.")
        }
    }

    /**
     * Shows a user-initiated rewarded ad after the user explicitly chooses to watch.
     * - [onRewardEarned] is invoked ONLY if Google's [OnUserEarnedRewardListener] fires.
     * - [onClosedWithoutReward] is invoked if the user closes the ad early before earning the reward.
     * - [onAdFailedOrUnavailable] is invoked if no ad could be loaded/shown (e.g. offline).
     */
    fun showRewardedAd(
        activity: Activity?,
        adController: AdController,
        onRewardEarned: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onAdFailedOrUnavailable: (String) -> Unit
    ) {
        val config = adController.config.value
        if (config.temporaryProActive || config.activeTier.isPro) {
            onAdFailedOrUnavailable("MoneyFlow Pro is already active!")
            return
        }
        if (!config.isSlotEnabled(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW)) {
            onAdFailedOrUnavailable("Ads are currently disabled in settings.")
            return
        }
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onAdFailedOrUnavailable("Unable to display ad right now.")
            return
        }

        val adToShow = cachedRewardedAd
        if (adToShow == null) {
            // Queue this explicit user-initiated request so it displays as soon as loading completes
            pendingUserRequest = PendingUserRewardedRequest(
                activityRef = WeakReference(activity),
                adController = adController,
                onRewardEarned = onRewardEarned,
                onClosedWithoutReward = onClosedWithoutReward,
                onAdFailedOrUnavailable = onAdFailedOrUnavailable
            )
            _isAwaitingUserRequestedAd.value = true
            preloadIfEligible(activity.applicationContext, adController)
            return
        }

        pendingUserRequest = null
        _isAwaitingUserRequestedAd.value = false
        presentLoadedRewardedAd(
            adToShow = adToShow,
            activity = activity,
            adController = adController,
            onRewardEarned = onRewardEarned,
            onClosedWithoutReward = onClosedWithoutReward,
            onAdFailedOrUnavailable = onAdFailedOrUnavailable
        )
    }

    private fun presentLoadedRewardedAd(
        adToShow: RewardedAd,
        activity: Activity,
        adController: AdController,
        onRewardEarned: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onAdFailedOrUnavailable: (String) -> Unit
    ) {
        cachedRewardedAd = null
        _loadState.value = RewardedAdLoadState.IDLE
        var rewardEarnedFromCallback = false
        val appContext = activity.applicationContext

        adToShow.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                adToShow.fullScreenContentCallback = null
                isShowingAd = false
                if (!adController.config.value.temporaryProActive) {
                    preloadIfEligible(appContext, adController)
                }
                if (!rewardEarnedFromCallback) {
                    onClosedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                adToShow.fullScreenContentCallback = null
                isShowingAd = false
                if (!adController.config.value.temporaryProActive) {
                    preloadIfEligible(appContext, adController)
                }
                onAdFailedOrUnavailable("Rewarded ad failed to display. No changes were made.")
            }
        }

        try {
            isShowingAd = true
            adToShow.show(
                activity,
                OnUserEarnedRewardListener { rewardItem ->
                    rewardEarnedFromCallback = true
                    val credits = rewardItem.amount.coerceAtLeast(1)
                    val granted = adController.onRewardedAdCompletedCallback(
                        rewardConfirmedBySdk = true,
                        credits = credits
                    )
                    if (granted) {
                        onRewardEarned()
                    }
                }
            )
        } catch (_: Throwable) {
            isShowingAd = false
            adToShow.fullScreenContentCallback = null
            onAdFailedOrUnavailable("Rewarded ad is unavailable right now.")
        }
    }

    fun clearCachedAd() {
        cachedRewardedAd?.fullScreenContentCallback = null
        cachedRewardedAd = null
        pendingUserRequest = null
        isShowingAd = false
        _isAwaitingUserRequestedAd.value = false
        _loadState.value = RewardedAdLoadState.IDLE
    }
}
