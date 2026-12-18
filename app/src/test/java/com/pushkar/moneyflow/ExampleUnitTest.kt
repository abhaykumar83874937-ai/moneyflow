package com.pushkar.moneyflow

import com.pushkar.moneyflow.data.BudgetEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.NameValidationResult
import com.pushkar.moneyflow.data.OnboardingValidator
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.data.UserSettingsEntity
import com.pushkar.moneyflow.util.DataExportBackupManager
import com.pushkar.moneyflow.util.RecurringReminderEngine
import com.pushkar.moneyflow.monetization.AdConsentStatus
import com.pushkar.moneyflow.monetization.AdEnvironment
import com.pushkar.moneyflow.monetization.AdMobConfig
import com.pushkar.moneyflow.monetization.AdPersonalizationPreference
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.DefaultMonetizationController
import com.pushkar.moneyflow.monetization.PremiumTier
import com.pushkar.moneyflow.ui.components.CategoryBudgetHealth
import com.pushkar.moneyflow.ui.components.buildMonthlyBudgetOverviewEntries
import com.pushkar.moneyflow.viewmodel.BudgetStatusItem
import com.pushkar.moneyflow.viewmodel.CategorySpendSummary
import com.pushkar.moneyflow.viewmodel.FilterState
import com.pushkar.moneyflow.viewmodel.TransactionFilterEngine
import com.pushkar.moneyflow.viewmodel.TxDateFilter
import com.pushkar.moneyflow.viewmodel.TxSortOrder
import com.pushkar.moneyflow.viewmodel.TxTypeFilter
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun onboardingValidation_and_defaultCurrencyRules_areCorrect() {
        val defaultSettings = UserSettingsEntity()
        assertEquals("", defaultSettings.profileName)
        assertEquals("INR", defaultSettings.currencyCode)
        assertFalse(defaultSettings.onboardingCompleted)
        assertTrue(defaultSettings.isOnboardingRequired)

        assertEquals(NameValidationResult.EMPTY, OnboardingValidator.validateName(""))
        assertFalse(OnboardingValidator.canCompleteOnboarding("", "INR"))

        val spacesValidation = OnboardingValidator.validateName("    ")
        assertEquals(NameValidationResult.ONLY_SPACES, spacesValidation)
        assertFalse(spacesValidation.isValid)
        assertFalse(OnboardingValidator.canCompleteOnboarding("    ", "INR"))

        val shortValidation = OnboardingValidator.validateName(" R ")
        assertEquals(NameValidationResult.TOO_SHORT, shortValidation)
        assertEquals("Name must be at least 2 characters.", shortValidation.errorMessage)
        assertFalse(OnboardingValidator.canCompleteOnboarding("R", "INR"))

        assertTrue(OnboardingValidator.canCompleteOnboarding("Rahul", "INR"))
        assertTrue(OnboardingValidator.canCompleteOnboarding("  Rahul  ", "INR"))

        for (currency in SupportedCurrencies.list) {
            assertTrue(OnboardingValidator.canCompleteOnboarding("Rahul", currency.code))
        }
        assertEquals("INR — Indian Rupee (₹)", SupportedCurrencies.optionFor("INR").fullDisplayLabel)
        assertEquals("CAD — Canadian Dollar (C$)", SupportedCurrencies.optionFor("CAD").fullDisplayLabel)
    }

    @Test
    fun adMobTestIds_frequencyCapping_rewardCallback_and_adsEnabledGate_areCorrect() {
        // Verify official Google Test Ad Unit IDs in TEST mode
        AdMobConfig.activeEnvironment = AdEnvironment.TEST
        assertEquals("ca-app-pub-3940256099942544/6300978111", AdMobConfig.bannerAdUnitId(AdPlacementSlot.HOME_BANNER))
        assertEquals("ca-app-pub-3940256099942544/6300978111", AdMobConfig.bannerAdUnitId(AdPlacementSlot.TRANSACTIONS_BANNER))
        assertEquals("ca-app-pub-3940256099942544/1033173712", AdMobConfig.interstitialAdUnitId())
        assertEquals("ca-app-pub-3940256099942544/2247696110", AdMobConfig.nativeAdUnitId())
        assertEquals("ca-app-pub-3940256099942544/5224354917", AdMobConfig.rewardedAdUnitId())

        val startTime = 1_000_000L
        val controller = DefaultMonetizationController(
            initialAdsEnabled = true,
            appStartTimeMillis = startTime,
            minActionsBetweenInterstitials = 3,
            minInterstitialIntervalMs = 90_000L,
            startupGracePeriodMs = 15_000L
        )

        // 1. Ads enabled -> slots active
        assertTrue(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))
        assertTrue(controller.isSlotActive(AdPlacementSlot.TRANSACTIONS_BANNER))
        assertTrue(controller.isSlotActive(AdPlacementSlot.REPORTS_NATIVE))
        assertTrue(controller.isSlotActive(AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW))
        assertTrue(controller.isSlotActive(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW))

        // 2. Startup grace period prevents immediate interstitial even after 3 actions
        controller.recordMeaningfulActionAndCheckEligible(startTime + 2_000L)
        controller.recordMeaningfulActionAndCheckEligible(startTime + 3_000L)
        val duringGrace = controller.recordMeaningfulActionAndCheckEligible(startTime + 5_000L)
        assertFalse(duringGrace)

        // 3. After startup grace period and >= 3 meaningful actions, interstitial is eligible
        val afterGraceTime = startTime + 20_000L
        assertTrue(controller.canShowInterstitialNow(afterGraceTime))

        // 4. Mark interstitial shown -> resets action count & blocks immediate repeat or simultaneous display
        controller.onInterstitialShown(afterGraceTime)
        assertFalse(controller.canShowInterstitialNow(afterGraceTime + 1_000L))
        controller.onInterstitialDismissedOrFailed()

        // Even after 3 more actions, cannot show before minimum 90s interval has passed
        controller.recordMeaningfulActionAndCheckEligible(afterGraceTime + 10_000L)
        controller.recordMeaningfulActionAndCheckEligible(afterGraceTime + 20_000L)
        val tooSoonAfterPrevious = controller.recordMeaningfulActionAndCheckEligible(afterGraceTime + 30_000L)
        assertFalse(tooSoonAfterPrevious)

        // Once 90s interval has elapsed, eligible again
        assertTrue(controller.canShowInterstitialNow(afterGraceTime + 95_000L))

        // 5. Rewarded Ad: closing early or failing grants NO reward
        assertFalse(controller.config.value.temporaryProActive)
        assertEquals("0/4 Ads Completed", controller.config.value.rewardedProgressText)
        val earlyCloseResult = controller.onRewardedAdCompletedCallback(
            rewardConfirmedBySdk = false,
            credits = 1,
            nowMillis = afterGraceTime + 100_000L
        )
        assertFalse(earlyCloseResult)
        assertEquals(0, controller.config.value.rewardedAdsCompletedCount)
        assertFalse(controller.config.value.temporaryProActive)

        // Rewarded Ad 1/4: official callback increments progress to 1/4, does NOT start timer yet
        val ad1Time = afterGraceTime + 110_000L
        val earned1 = controller.onRewardedAdCompletedCallback(
            rewardConfirmedBySdk = true,
            credits = 1,
            nowMillis = ad1Time
        )
        assertTrue(earned1)
        assertEquals(1, controller.config.value.rewardedAdsCompletedCount)
        assertEquals("1/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertEquals(0L, controller.config.value.temporaryProExpiresAt)

        // Rewarded Ad 2/4: official callback increments progress to 2/4, does NOT start timer yet
        val ad2Time = ad1Time + 30_000L
        val earned2 = controller.onRewardedAdCompletedCallback(
            rewardConfirmedBySdk = true,
            credits = 1,
            nowMillis = ad2Time
        )
        assertTrue(earned2)
        assertEquals(2, controller.config.value.rewardedAdsCompletedCount)
        assertEquals("2/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertEquals(0L, controller.config.value.temporaryProExpiresAt)

        // Rewarded Ad 3/4: official callback increments progress to 3/4, does NOT start timer yet
        val ad3Time = ad2Time + 30_000L
        val earned3 = controller.onRewardedAdCompletedCallback(
            rewardConfirmedBySdk = true,
            credits = 1,
            nowMillis = ad3Time
        )
        assertTrue(earned3)
        assertEquals(3, controller.config.value.rewardedAdsCompletedCount)
        assertEquals("3/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertEquals(0L, controller.config.value.temporaryProExpiresAt)

        // 6. Privacy consent REQUIRED or adsEnabled = false disables all ad slots
        controller.setConsentStatus(AdConsentStatus.REQUIRED)
        assertFalse(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))
        controller.setConsentStatus(AdConsentStatus.OBTAINED)
        assertTrue(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))

        controller.setPersonalizationPreference(AdPersonalizationPreference.NON_PERSONALIZED)
        assertEquals(AdPersonalizationPreference.NON_PERSONALIZED, controller.config.value.personalizationPreference)

        controller.setAdsEnabled(false)
        assertFalse(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))
        assertFalse(controller.isSlotActive(AdPlacementSlot.REPORTS_NATIVE))
        assertFalse(controller.canShowInterstitialNow(afterGraceTime + 200_000L))

        // 7. Rewarded Ad 4/4 activates 10-minute TEMPORARY_PRO, disables all ads, and starts countdown
        controller.setAdsEnabled(true)
        val ad4Time = ad3Time + 30_000L
        val earned4 = controller.onRewardedAdCompletedCallback(
            rewardConfirmedBySdk = true,
            credits = 1,
            nowMillis = ad4Time
        )
        assertTrue(earned4)
        assertEquals(4, controller.config.value.rewardedAdsCompletedCount)
        assertEquals("4/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertTrue(controller.config.value.temporaryProActive)
        assertEquals(PremiumTier.TEMPORARY_PRO, controller.config.value.activeTier)
        assertEquals(ad4Time + 600_000L, controller.config.value.temporaryProExpiresAt)
        assertFalse(controller.config.value.adsEnabled)
        assertFalse(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))
        assertTrue(controller.config.value.isRewardedPreviewUnlocked)
    }

    @Test
    fun temporaryPro4RewardedAds_countdownCalculation_appRestart_and_10MinuteExpiration_areCorrect() {
        val controller = DefaultMonetizationController(initialAdsEnabled = true)

        // 1. Default starts as FREE with adsEnabled = true and 0/4 Ads Completed
        assertEquals(PremiumTier.FREE, controller.config.value.activeTier)
        assertFalse(controller.config.value.temporaryProActive)
        assertEquals("0/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertTrue(controller.config.value.adsEnabled)
        assertTrue(controller.config.value.shouldShowAds)

        // 2. FREE user is gated from all Pro-only features initially
        for (feature in com.pushkar.moneyflow.monetization.ProFeature.entries) {
            assertFalse(
                "Feature ${feature.name} should be locked for Free user",
                controller.isFeatureUnlocked(feature)
            )
            assertFalse(
                com.pushkar.moneyflow.monetization.PremiumFeatureGate.isFeatureAvailable(feature, PremiumTier.FREE)
            )
        }

        // Free user can create up to 3 savings goals, gated at 3
        assertTrue(controller.config.value.canCreateSavingsGoal(0))
        assertTrue(controller.config.value.canCreateSavingsGoal(2))
        assertFalse(controller.config.value.canCreateSavingsGoal(3))

        // 3. Completing 1st, 2nd, and 3rd rewarded ads only updates progress (1/4, 2/4, 3/4) and does NOT unlock Pro
        val t0 = 10_000_000L
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = t0)
        assertEquals("1/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertFalse(controller.isFeatureUnlocked(com.pushkar.moneyflow.monetization.ProFeature.ADVANCED_FINANCIAL_INSIGHTS))

        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = t0 + 10_000L)
        assertEquals("2/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertFalse(controller.isFeatureUnlocked(com.pushkar.moneyflow.monetization.ProFeature.EXTENDED_REPORTS))

        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = t0 + 20_000L)
        assertEquals("3/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertFalse(controller.config.value.temporaryProActive)
        assertFalse(controller.isFeatureUnlocked(com.pushkar.moneyflow.monetization.ProFeature.UNLIMITED_SAVINGS_GOALS))

        // 4. Completing 4th rewarded ad activates Temporary Pro for 10 minutes, unlocks ALL Pro features, and disables all ads
        val activationTime = t0 + 30_000L
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = activationTime)
        assertEquals("4/4 Ads Completed", controller.config.value.rewardedProgressText)
        assertTrue(controller.config.value.temporaryProActive)
        assertEquals(PremiumTier.TEMPORARY_PRO, controller.config.value.activeTier)
        assertEquals("10:00", controller.config.value.formattedRemainingTime)
        assertFalse(controller.config.value.adsEnabled)
        assertFalse(controller.config.value.shouldShowAds)
        assertFalse(controller.isSlotActive(AdPlacementSlot.HOME_BANNER))
        assertFalse(controller.isSlotActive(AdPlacementSlot.TRANSACTIONS_BANNER))
        assertFalse(controller.isSlotActive(AdPlacementSlot.REPORTS_NATIVE))
        assertFalse(controller.isSlotActive(AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW))
        assertFalse(controller.isSlotActive(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW))

        for (feature in com.pushkar.moneyflow.monetization.ProFeature.entries) {
            assertTrue(
                "Feature ${feature.name} should be unlocked during 10-minute Temporary Pro",
                controller.isFeatureUnlocked(feature)
            )
        }
        assertTrue(controller.config.value.canCreateSavingsGoal(3))
        assertTrue(controller.config.value.canCreateSavingsGoal(25))

        // 5. Countdown calculation uses expirationTimestamp - currentTime and survives app restart
        val expiresAt = controller.config.value.temporaryProExpiresAt
        val restartTime = activationTime + (3 * 60 + 42) * 1000L // 3m 42s elapsed -> 06:18 remaining
        val restartedController = DefaultMonetizationController(initialAdsEnabled = true)
        val expiredOnRestart = restartedController.restoreTemporaryProState(
            savedAdsWatchedCount = 4,
            savedExpiresAtMillis = expiresAt,
            nowMillis = restartTime
        )
        assertFalse(expiredOnRestart)
        assertTrue(restartedController.config.value.temporaryProActive)
        assertEquals("06:18", restartedController.config.value.formattedRemainingTime)
        assertFalse(restartedController.config.value.adsEnabled)

        // 6. Expiration after 10 minutes locks Pro features, re-enables ads, and resets progress to 0/4
        val afterTenMinutes = activationTime + 600_000L
        val expiredNow = restartedController.tickTemporaryProCountdown(afterTenMinutes)
        assertTrue(expiredNow)
        assertFalse(restartedController.config.value.temporaryProActive)
        assertEquals(PremiumTier.FREE, restartedController.config.value.activeTier)
        assertEquals(0, restartedController.config.value.rewardedAdsCompletedCount)
        assertEquals("0/4 Ads Completed", restartedController.config.value.rewardedProgressText)
        assertTrue(restartedController.config.value.adsEnabled)
        assertTrue(restartedController.isSlotActive(AdPlacementSlot.HOME_BANNER))
        assertFalse(restartedController.isFeatureUnlocked(com.pushkar.moneyflow.monetization.ProFeature.ADVANCED_FINANCIAL_INSIGHTS))

        // 7. Partial progress (1/4, 2/4, and 3/4) is preserved across app restarts when not expired
        val partialController1 = DefaultMonetizationController(initialAdsEnabled = true)
        val expiredPartial1 = partialController1.restoreTemporaryProState(
            savedAdsWatchedCount = 1,
            savedExpiresAtMillis = 0L,
            nowMillis = afterTenMinutes + 5_000L
        )
        assertFalse(expiredPartial1)
        assertEquals(1, partialController1.config.value.rewardedAdsCompletedCount)
        assertEquals("1/4 Ads Completed", partialController1.config.value.rewardedProgressText)
        assertFalse(partialController1.config.value.temporaryProActive)
        assertEquals(PremiumTier.FREE, partialController1.config.value.activeTier)

        val partialController2 = DefaultMonetizationController(initialAdsEnabled = true)
        val expiredPartial2 = partialController2.restoreTemporaryProState(
            savedAdsWatchedCount = 2,
            savedExpiresAtMillis = 0L,
            nowMillis = afterTenMinutes + 10_000L
        )
        assertFalse(expiredPartial2)
        assertEquals(2, partialController2.config.value.rewardedAdsCompletedCount)
        assertEquals("2/4 Ads Completed", partialController2.config.value.rewardedProgressText)
        assertFalse(partialController2.config.value.temporaryProActive)
        assertEquals(PremiumTier.FREE, partialController2.config.value.activeTier)

        val partialController3 = DefaultMonetizationController(initialAdsEnabled = true)
        val expiredPartial3 = partialController3.restoreTemporaryProState(
            savedAdsWatchedCount = 3,
            savedExpiresAtMillis = 0L,
            nowMillis = afterTenMinutes + 15_000L
        )
        assertFalse(expiredPartial3)
        assertEquals(3, partialController3.config.value.rewardedAdsCompletedCount)
        assertEquals("3/4 Ads Completed", partialController3.config.value.rewardedProgressText)
        assertFalse(partialController3.config.value.temporaryProActive)
        assertEquals(PremiumTier.FREE, partialController3.config.value.activeTier)

        // 8. Next future unlock cycle after expiration starts at 0/4 and progresses 0 -> 1 -> 2 -> 3 -> 4 cleanly
        assertEquals(0, restartedController.config.value.rewardedAdsCompletedCount)
        val cycle2Start = afterTenMinutes + 60_000L
        restartedController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = cycle2Start)
        assertEquals(1, restartedController.config.value.rewardedAdsCompletedCount)
        assertFalse(restartedController.config.value.temporaryProActive)

        restartedController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = cycle2Start + 10_000L)
        assertEquals(2, restartedController.config.value.rewardedAdsCompletedCount)
        assertFalse(restartedController.config.value.temporaryProActive)

        restartedController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = cycle2Start + 20_000L)
        assertEquals(3, restartedController.config.value.rewardedAdsCompletedCount)
        assertFalse(restartedController.config.value.temporaryProActive)

        restartedController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = cycle2Start + 30_000L)
        assertEquals(4, restartedController.config.value.rewardedAdsCompletedCount)
        assertTrue(restartedController.config.value.temporaryProActive)
        assertEquals(PremiumTier.TEMPORARY_PRO, restartedController.config.value.activeTier)
        assertEquals(cycle2Start + 30_000L + 600_000L, restartedController.config.value.temporaryProExpiresAt)

        // 9. Verify EntitlementSource only permits TEMPORARY_REWARDED_UNLOCK for Pro access (no debug override exists)
        assertEquals(
            PremiumTier.FREE,
            com.pushkar.moneyflow.monetization.PremiumFeatureGate.resolveEffectiveTier(
                requestedTier = PremiumTier.TEMPORARY_PRO,
                source = com.pushkar.moneyflow.monetization.EntitlementSource.NONE
            )
        )
        assertEquals(
            PremiumTier.TEMPORARY_PRO,
            com.pushkar.moneyflow.monetization.PremiumFeatureGate.resolveEffectiveTier(
                requestedTier = PremiumTier.TEMPORARY_PRO,
                source = com.pushkar.moneyflow.monetization.EntitlementSource.TEMPORARY_REWARDED_UNLOCK
            )
        )
    }

    @Test
    fun bannerAndNativeAdPlacements_interstitialRules_and_noBillingModel_areVerified() {
        val startTime = 5_000_000L
        val controller = DefaultMonetizationController(
            initialAdsEnabled = true,
            appStartTimeMillis = startTime,
            minActionsBetweenInterstitials = 3,
            minInterstitialIntervalMs = 90_000L,
            startupGracePeriodMs = 15_000L
        )

        // Verify all 8 Banner placement slots and 6 Native placement slots are enabled for FREE user
        val bannerSlots = listOf(
            AdPlacementSlot.HOME_BANNER,
            AdPlacementSlot.TRANSACTIONS_BANNER,
            AdPlacementSlot.BUDGET_BANNER,
            AdPlacementSlot.REPORTS_BANNER,
            AdPlacementSlot.GOALS_BANNER,
            AdPlacementSlot.RECURRING_BANNER,
            AdPlacementSlot.CATEGORIES_BANNER,
            AdPlacementSlot.MONTHLY_SUMMARY_BANNER
        )
        val nativeSlots = listOf(
            AdPlacementSlot.HOME_NATIVE,
            AdPlacementSlot.TRANSACTIONS_NATIVE,
            AdPlacementSlot.BUDGET_NATIVE,
            AdPlacementSlot.REPORTS_NATIVE,
            AdPlacementSlot.GOALS_NATIVE,
            AdPlacementSlot.RECURRING_NATIVE
        )
        bannerSlots.forEach { slot -> assertTrue("Banner slot $slot should be active for FREE", controller.isSlotActive(slot)) }
        nativeSlots.forEach { slot -> assertTrue("Native slot $slot should be active for FREE", controller.isSlotActive(slot)) }

        // Interstitial never eligible on app launch or with 0/1/2 actions
        assertFalse(controller.canShowInterstitialNow(startTime))
        assertFalse(controller.canShowInterstitialNow(startTime + 20_000L))
        assertFalse(controller.recordMeaningfulActionAndCheckEligible(startTime + 20_000L)) // 1 action
        assertFalse(controller.recordMeaningfulActionAndCheckEligible(startTime + 25_000L)) // 2 actions
        assertTrue(controller.recordMeaningfulActionAndCheckEligible(startTime + 30_000L))  // 3rd action after 15s grace

        // Activate Temporary Pro -> all Banner, Native, Interstitial, and Rewarded slots are disabled
        val unlockTime = startTime + 40_000L
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = unlockTime)
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = unlockTime + 1_000L)
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = unlockTime + 2_000L)
        controller.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = unlockTime + 3_000L)

        bannerSlots.forEach { slot -> assertFalse("Banner slot $slot must be disabled during Temporary Pro", controller.isSlotActive(slot)) }
        nativeSlots.forEach { slot -> assertFalse("Native slot $slot must be disabled during Temporary Pro", controller.isSlotActive(slot)) }
        assertFalse(controller.isSlotActive(AdPlacementSlot.INTERSTITIAL_TRANSACTION_FLOW))
        assertFalse(controller.isSlotActive(AdPlacementSlot.REWARDED_PREMIUM_PREVIEW))
        assertFalse(controller.canShowInterstitialNow(unlockTime + 150_000L))

        // Verify PremiumTier only contains FREE and TEMPORARY_PRO, and EntitlementSource has no debug override or billing source
        assertEquals(listOf(PremiumTier.FREE, PremiumTier.TEMPORARY_PRO), PremiumTier.entries)
        assertEquals(
            listOf(
                com.pushkar.moneyflow.monetization.EntitlementSource.NONE,
                com.pushkar.moneyflow.monetization.EntitlementSource.TEMPORARY_REWARDED_UNLOCK
            ),
            com.pushkar.moneyflow.monetization.EntitlementSource.entries
        )
    }

    @Test
    fun currencyFormatting_including_INR_and_budgetStatusCalculations_areCorrect() {
        assertEquals("$1,250.50", FinanceFormatters.formatCurrency(1250.5, "USD"))
        assertEquals("+$500.00", FinanceFormatters.formatCurrency(500.0, "USD", isIncome = true))
        assertEquals("-€45.00", FinanceFormatters.formatCurrency(45.0, "EUR", isIncome = false))
        assertEquals("₹1,25,000.00", FinanceFormatters.formatCurrency(125000.0, "INR"))
        assertEquals("¥15,800", FinanceFormatters.formatCurrency(15800.0, "JPY"))
        assertEquals("C$320.00", FinanceFormatters.formatCurrency(320.0, "CAD"))

        val approachingBudget = BudgetStatusItem(
            budgetId = 1L,
            yearMonth = "2026-09",
            categoryName = "Food",
            iconKey = "food",
            colorHex = 0xFFF97316,
            limitAmount = 500.0,
            spentAmount = 425.0,
            warningThresholdPercent = 80
        )
        assertEquals(75.0, approachingBudget.remainingAmount, 0.01)
        assertTrue(approachingBudget.isNearLimit)
        assertFalse(approachingBudget.isExceeded)

        val exceededBudget = approachingBudget.copy(spentAmount = 540.0)
        assertTrue(exceededBudget.isExceeded)
        assertEquals(-40.0, exceededBudget.remainingAmount, 0.01)
    }

    @Test
    fun monthlyBudgetOverviewEntries_distributionAndBudgetHealth_areCalculatedCorrectly() {
        val spending = listOf(
            CategorySpendSummary(
                categoryName = "Food",
                iconKey = "food",
                colorHex = 0xFFF97316,
                amount = 600.0,
                percentage = 60f,
                transactionCount = 5
            ),
            CategorySpendSummary(
                categoryName = "Transport",
                iconKey = "transport",
                colorHex = 0xFF3B82F6,
                amount = 250.0,
                percentage = 25f,
                transactionCount = 3
            ),
            CategorySpendSummary(
                categoryName = "Entertainment",
                iconKey = "entertainment",
                colorHex = 0xFFF59E0B,
                amount = 150.0,
                percentage = 15f,
                transactionCount = 2
            )
        )

        val budgets = listOf(
            BudgetStatusItem(
                budgetId = 1L,
                yearMonth = "2026-10",
                categoryName = "Food",
                iconKey = "food",
                colorHex = 0xFFF97316,
                limitAmount = 500.0,
                spentAmount = 600.0,
                warningThresholdPercent = 80
            ),
            BudgetStatusItem(
                budgetId = 2L,
                yearMonth = "2026-10",
                categoryName = "Transport",
                iconKey = "transport",
                colorHex = 0xFF3B82F6,
                limitAmount = 300.0,
                spentAmount = 250.0,
                warningThresholdPercent = 80
            ),
            BudgetStatusItem(
                budgetId = 3L,
                yearMonth = "2026-10",
                categoryName = "Shopping",
                iconKey = "shopping",
                colorHex = 0xFFEC4899,
                limitAmount = 400.0,
                spentAmount = 0.0,
                warningThresholdPercent = 80
            )
        )

        val entries = buildMonthlyBudgetOverviewEntries(
            monthlyCategorySpending = spending,
            categoryBudgets = budgets
        )

        assertEquals(4, entries.size)
        assertEquals(listOf("Food", "Transport", "Entertainment", "Shopping"), entries.map { it.categoryName })

        val food = entries[0]
        assertEquals(60f, food.spendingSharePercent, 0.01f)
        assertEquals(120f, food.budgetUsagePercent!!, 0.01f)
        assertEquals(-100.0, food.remainingBudget!!, 0.01)
        assertEquals(CategoryBudgetHealth.EXCEEDED, food.health)

        val transport = entries[1]
        assertEquals(25f, transport.spendingSharePercent, 0.01f)
        assertEquals(83.33f, transport.budgetUsagePercent!!, 0.1f)
        assertEquals(50.0, transport.remainingBudget!!, 0.01)
        assertEquals(CategoryBudgetHealth.NEAR_LIMIT, transport.health)

        val entertainment = entries[2]
        assertEquals(15f, entertainment.spendingSharePercent, 0.01f)
        assertNull(entertainment.budgetLimit)
        assertNull(entertainment.budgetUsagePercent)
        assertEquals(CategoryBudgetHealth.UNBUDGETED, entertainment.health)

        val shopping = entries[3]
        assertEquals(0.0, shopping.spentAmount, 0.01)
        assertEquals(0f, shopping.spendingSharePercent, 0.01f)
        assertEquals(400.0, shopping.remainingBudget!!, 0.01)
        assertEquals(CategoryBudgetHealth.ON_TRACK, shopping.health)
    }

    @Test
    fun transactionFilterEngine_multiCategory_datePresets_and_customRange_workCorrectly() {
        fun localMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long {
            return Calendar.getInstance().apply {
                set(year, monthZeroBased, day, hour, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun utcDateMillis(year: Int, monthZeroBased: Int, day: Int): Long {
            return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(year, monthZeroBased, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val now = localMillis(2026, Calendar.DECEMBER, 17, 14)
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                amount = 450.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Food",
                categoryIcon = "food",
                categoryColorHex = 0xFFF97316,
                dateMillis = localMillis(2026, Calendar.DECEMBER, 17, 9),
                yearMonth = "2026-12",
                note = "Breakfast cafe",
                paymentMethod = "Card"
            ),
            TransactionEntity(
                id = 2L,
                amount = 180.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Transport",
                categoryIcon = "transport",
                categoryColorHex = 0xFF3B82F6,
                dateMillis = localMillis(2026, Calendar.DECEMBER, 12, 18),
                yearMonth = "2026-12",
                note = "Metro pass",
                paymentMethod = "Digital Wallet"
            ),
            TransactionEntity(
                id = 3L,
                amount = 1200.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Shopping",
                categoryIcon = "shopping",
                categoryColorHex = 0xFFEC4899,
                dateMillis = localMillis(2026, Calendar.DECEMBER, 3, 15),
                yearMonth = "2026-12",
                note = "Winter jacket",
                paymentMethod = "Card"
            ),
            TransactionEntity(
                id = 4L,
                amount = 50000.0,
                type = TransactionType.INCOME.name,
                categoryName = "Salary",
                categoryIcon = "salary",
                categoryColorHex = 0xFF10B981,
                dateMillis = localMillis(2026, Calendar.NOVEMBER, 28, 10),
                yearMonth = "2026-11",
                note = "November payroll",
                paymentMethod = "Bank Transfer"
            )
        )

        // 1. Multi-category selection (Food + Transport)
        val multiCatResult = TransactionFilterEngine.filterAndSort(
            transactions = txs,
            filterState = FilterState(selectedCategories = setOf("Food", "Transport")),
            selectedYearMonth = "2026-12",
            currencyCode = "INR",
            proTxToolsUnlocked = false,
            highValueThreshold = 100.0,
            nowMillis = now
        )
        assertEquals(listOf(1L, 2L), multiCatResult.map { it.id })

        // 2. Date presets: TODAY, LAST_7_DAYS, LAST_MONTH
        val todayResult = TransactionFilterEngine.filterAndSort(
            transactions = txs,
            filterState = FilterState(dateFilter = TxDateFilter.TODAY),
            selectedYearMonth = "2026-12",
            currencyCode = "INR",
            proTxToolsUnlocked = false,
            highValueThreshold = 100.0,
            nowMillis = now
        )
        assertEquals(listOf(1L), todayResult.map { it.id })

        val last7DaysResult = TransactionFilterEngine.filterAndSort(
            transactions = txs,
            filterState = FilterState(dateFilter = TxDateFilter.LAST_7_DAYS),
            selectedYearMonth = "2026-12",
            currencyCode = "INR",
            proTxToolsUnlocked = false,
            highValueThreshold = 100.0,
            nowMillis = now
        )
        assertEquals(listOf(1L, 2L), last7DaysResult.map { it.id })

        val lastMonthResult = TransactionFilterEngine.filterAndSort(
            transactions = txs,
            filterState = FilterState(dateFilter = TxDateFilter.LAST_MONTH),
            selectedYearMonth = "2026-12",
            currencyCode = "INR",
            proTxToolsUnlocked = false,
            highValueThreshold = 100.0,
            nowMillis = now
        )
        assertEquals(listOf(4L), lastMonthResult.map { it.id })

        // 3. Custom date range (Dec 1 .. Dec 13) normalized from UTC picker dates + sorted by lowest amount
        val customStartLocal = TransactionFilterEngine.normalizePickerUtcDateToLocalStartOfDay(
            utcDateMillis(2026, Calendar.DECEMBER, 1)
        )
        val customEndLocal = TransactionFilterEngine.localEndOfDay(
            TransactionFilterEngine.normalizePickerUtcDateToLocalStartOfDay(
                utcDateMillis(2026, Calendar.DECEMBER, 13)
            )
        )
        val customRangeResult = TransactionFilterEngine.filterAndSort(
            transactions = txs,
            filterState = FilterState(
                typeFilter = TxTypeFilter.EXPENSE,
                dateFilter = TxDateFilter.CUSTOM_RANGE,
                customStartDateMillis = customStartLocal,
                customEndDateMillis = customEndLocal,
                sortOrder = TxSortOrder.LOWEST
            ),
            selectedYearMonth = "2026-12",
            currencyCode = "INR",
            proTxToolsUnlocked = false,
            highValueThreshold = 100.0,
            nowMillis = now
        )
        assertEquals(listOf(2L, 3L), customRangeResult.map { it.id })
    }

    @Test
    fun budgetSummariesCsv_and_fullFinancialReportCsv_formatAndEscapeCorrectly() {
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                amount = 5000.0,
                type = TransactionType.INCOME.name,
                categoryName = "Salary",
                categoryIcon = "salary",
                categoryColorHex = 0xFF10B981,
                dateMillis = 1_765_000_000_000L,
                yearMonth = "2025-12",
                note = "Monthly, Payroll",
                paymentMethod = "Bank Transfer"
            ),
            TransactionEntity(
                id = 2L,
                amount = 650.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Food",
                categoryIcon = "food",
                categoryColorHex = 0xFFF97316,
                dateMillis = 1_765_100_000_000L,
                yearMonth = "2025-12",
                note = "Dinner \"Special\"",
                paymentMethod = "Card"
            ),
            TransactionEntity(
                id = 3L,
                amount = 250.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Transport",
                categoryIcon = "transport",
                categoryColorHex = 0xFF3B82F6,
                dateMillis = 1_765_200_000_000L,
                yearMonth = "2025-12",
                note = "Metro",
                paymentMethod = "Card"
            )
        )

        val budgets = listOf(
            BudgetEntity(id = 1L, yearMonth = "2025-12", categoryName = "OVERALL", limitAmount = 1000.0, warningThresholdPercent = 80),
            BudgetEntity(id = 2L, yearMonth = "2025-12", categoryName = "Food", limitAmount = 500.0, warningThresholdPercent = 80),
            BudgetEntity(id = 3L, yearMonth = "2025-12", categoryName = "Transport", limitAmount = 500.0, warningThresholdPercent = 80)
        )

        val budgetCsv = DataExportBackupManager.buildBudgetSummariesCsv(budgets, txs, "USD")
        assertTrue(budgetCsv.contains("Year-Month,Category,Currency,Budget Limit,Spent Amount,Remaining Amount,Usage Percent,Warning Threshold Percent,Status"))
        assertTrue(budgetCsv.contains("2025-12,OVERALL,USD,1000.00,900.00,100.00,90.0,80,NEAR_LIMIT"))
        assertTrue(budgetCsv.contains("2025-12,Food,USD,500.00,650.00,-150.00,130.0,80,EXCEEDED"))
        assertTrue(budgetCsv.contains("2025-12,Transport,USD,500.00,250.00,250.00,50.0,80,ON_TRACK"))

        val fullCsv = DataExportBackupManager.buildFinancialReportCsv(txs, budgets, "USD")
        assertTrue(fullCsv.contains("SECTION,FINANCIAL OVERVIEW SUMMARY"))
        assertTrue(fullCsv.contains("USD,3,5000.00,900.00,4100.00,3"))
        assertTrue(fullCsv.contains("SECTION,BUDGET SUMMARIES"))
        assertTrue(fullCsv.contains("2025-12,Food,USD,500.00,650.00,-150.00,130.0,80,EXCEEDED"))
        assertTrue(fullCsv.contains("SECTION,TRANSACTION HISTORY"))
        assertTrue(fullCsv.contains("\"Monthly, Payroll\""))
        assertTrue(fullCsv.contains("\"Dinner \"\"Special\"\"\""))
    }

    @Test
    fun recurringReminderEngine_detectsUpcomingBillsOverdueManualRules_and_computesCashflowSummary() {
        fun localNoon(year: Int, monthZeroBased: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(year, monthZeroBased, day, 12, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val now = localNoon(2026, Calendar.DECEMBER, 17)
        val dayMs = 24 * 60 * 60 * 1000L

        val rules = listOf(
            // 1. Overdue manual rent bill (2 days overdue, autoRecord = false) -> triggers overdue reminder
            RecurringTransactionEntity(
                id = 1L,
                amount = 15000.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Bills",
                categoryIcon = "bills",
                categoryColorHex = 0xFFEF4444,
                paymentMethod = "Bank Transfer",
                note = "Monthly Rent",
                frequency = RecurringFrequency.MONTHLY.name,
                startDateMillis = now - 32 * dayMs,
                nextDueDateMillis = now - 2 * dayMs,
                isEnabled = true,
                reminderDaysBefore = 3,
                autoRecordEnabled = false
            ),
            // 2. Streaming subscription due tomorrow (within 1-day lead window)
            RecurringTransactionEntity(
                id = 2L,
                amount = 499.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Entertainment",
                categoryIcon = "entertainment",
                categoryColorHex = 0xFFF59E0B,
                paymentMethod = "Card",
                note = "Streaming Plan",
                frequency = RecurringFrequency.MONTHLY.name,
                startDateMillis = now - 29 * dayMs,
                nextDueDateMillis = now + 1 * dayMs,
                isEnabled = true,
                reminderDaysBefore = 1,
                autoRecordEnabled = true
            ),
            // 3. Yearly domain bill due in 5 days, reminder set to 1 day before -> NOT in reminder window yet, but in 7-day display
            RecurringTransactionEntity(
                id = 3L,
                amount = 1200.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Bills",
                categoryIcon = "bills",
                categoryColorHex = 0xFFEF4444,
                paymentMethod = "Card",
                note = "Annual Domain",
                frequency = RecurringFrequency.YEARLY.name,
                startDateMillis = now - 360 * dayMs,
                nextDueDateMillis = now + 5 * dayMs,
                isEnabled = true,
                reminderDaysBefore = 1,
                autoRecordEnabled = true
            ),
            // 4. Monthly Salary income due today, reminderDaysBefore = 0
            RecurringTransactionEntity(
                id = 4L,
                amount = 60000.0,
                type = TransactionType.INCOME.name,
                categoryName = "Salary",
                categoryIcon = "salary",
                categoryColorHex = 0xFF10B981,
                paymentMethod = "Bank Transfer",
                note = "Monthly Salary",
                frequency = RecurringFrequency.MONTHLY.name,
                startDateMillis = now,
                nextDueDateMillis = now,
                isEnabled = true,
                reminderDaysBefore = 0,
                autoRecordEnabled = true
            ),
            // 5. Paused gym subscription -> ignored for reminders and cashflow summary
            RecurringTransactionEntity(
                id = 5L,
                amount = 1500.0,
                type = TransactionType.EXPENSE.name,
                categoryName = "Health",
                categoryIcon = "health",
                categoryColorHex = 0xFF14B8A6,
                paymentMethod = "Card",
                note = "Gym Membership",
                frequency = RecurringFrequency.MONTHLY.name,
                startDateMillis = now,
                nextDueDateMillis = now,
                isEnabled = false,
                reminderDaysBefore = 3,
                autoRecordEnabled = true
            )
        )

        val activeReminders = RecurringReminderEngine.findUpcomingReminders(rules, now)
        assertEquals(listOf(1L, 4L, 2L), activeReminders.map { it.rule.id })
        assertTrue(activeReminders[0].isOverdue)
        assertTrue(activeReminders[1].isDueToday)
        assertEquals(1, activeReminders[2].daysUntilDue)

        val displayUpcoming = RecurringReminderEngine.findDueSoonForDisplay(rules, windowDays = 7, nowMillis = now)
        assertEquals(listOf(1L, 4L, 2L, 3L), displayUpcoming.map { it.rule.id })

        val summary = RecurringReminderEngine.computeCashflowSummary(rules, now)
        assertEquals(4, summary.activeCount)
        assertEquals(1, summary.pausedCount)
        assertEquals(60000.0, summary.monthlyIncome, 0.01)
        assertEquals(15000.0 + 499.0 + 100.0, summary.monthlyExpense, 0.01)
        assertEquals(60000.0 - 15599.0, summary.netMonthlyRecurring, 0.01)
        assertEquals(4, summary.dueWithin7DaysCount)
        assertEquals(1, summary.overdueCount)
    }
}
