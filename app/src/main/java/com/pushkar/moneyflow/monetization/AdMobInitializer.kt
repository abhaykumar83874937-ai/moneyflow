package com.pushkar.moneyflow.monetization

import android.content.Context
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class SdkInitState {
    UNINITIALIZED,
    INITIALIZING,
    INITIALIZED,
    FAILED
}

/**
 * Clean AdMob initialization layer.
 * - Initializes the Google Mobile Ads SDK at most once per process startup.
 * - Separates SDK startup from financial/business logic.
 * - Catches any initialization or runtime exceptions so ads can never crash the app.
 */
object AdMobInitializer {

    private val hasStartedInit = AtomicBoolean(false)
    private val _initState = MutableStateFlow(SdkInitState.UNINITIALIZED)
    val initState: StateFlow<SdkInitState> = _initState.asStateFlow()

    fun initializeOnce(applicationContext: Context, adsEnabled: Boolean = AdMobConfig.DEFAULT_ADS_ENABLED) {
        if (!adsEnabled) {
            return
        }
        if (!hasStartedInit.compareAndSet(false, true)) {
            return
        }
        _initState.value = SdkInitState.INITIALIZING
        try {
            MobileAds.initialize(applicationContext.applicationContext) {
                try {
                    MobileAds.setAppMuted(true)
                    MobileAds.setAppVolume(0f)
                } catch (_: Throwable) {
                    // Ignore safely in headless/test environments
                }
                _initState.value = SdkInitState.INITIALIZED
            }
        } catch (_: Throwable) {
            // Safely recover if Play Services is unavailable or in JVM unit tests
            hasStartedInit.set(false)
            _initState.value = SdkInitState.FAILED
        }
    }

    internal fun resetForTesting() {
        hasStartedInit.set(false)
        _initState.value = SdkInitState.UNINITIALIZED
    }
}
