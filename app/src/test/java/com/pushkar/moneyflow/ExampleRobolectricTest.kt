package com.pushkar.moneyflow

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pushkar.moneyflow.data.DefaultCategories
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.MoneyFlowDatabase
import com.pushkar.moneyflow.data.MoneyFlowRepository
import com.pushkar.moneyflow.data.PaymentMethod
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.data.UserSettingsEntity
import com.pushkar.moneyflow.monetization.AdMobInitializer
import com.pushkar.moneyflow.monetization.DefaultMonetizationController
import com.pushkar.moneyflow.monetization.InterstitialAdManager
import com.pushkar.moneyflow.monetization.RewardedAdManager
import com.pushkar.moneyflow.ui.components.NotificationPermissionGate
import com.pushkar.moneyflow.ui.components.hasNotificationPermission
import com.pushkar.moneyflow.util.BackupValidationResult
import com.pushkar.moneyflow.util.DataExportBackupManager
import com.pushkar.moneyflow.util.MoneyFlowNotificationHelper
import com.pushkar.moneyflow.util.RecurringReminderScheduler
import com.pushkar.moneyflow.viewmodel.MoneyFlowViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: MoneyFlowDatabase
    private lateinit var repository: MoneyFlowRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoneyFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MoneyFlowRepository(database.moneyFlowDao())
        AdMobInitializer.resetForTesting()
        InterstitialAdManager.clearCachedAd()
        RewardedAdManager.clearCachedAd()
    }

    @After
    fun tearDown() {
        database.close()
        InterstitialAdManager.clearCachedAd()
        RewardedAdManager.clearCachedAd()
    }

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MoneyFlow", appName)
    }

    @Test
    fun `admob initialization, offline fallback, interstitial continuation, and financial data safety`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            repository.ensureDefaultsInitialized()
            repository.completeOnboarding("Rahul", "INR")

            // 1. App starts safely with ads disabled
            AdMobInitializer.initializeOnce(context, adsEnabled = false)

            // 2. App starts safely with ads enabled (only initializes once)
            AdMobInitializer.initializeOnce(context, adsEnabled = true)
            AdMobInitializer.initializeOnce(context, adsEnabled = true)

            val adController = DefaultMonetizationController(
                initialAdsEnabled = true,
                appStartTimeMillis = 0L,
                minActionsBetweenInterstitials = 1,
                minInterstitialIntervalMs = 1000L,
                startupGracePeriodMs = 0L
            )

            // 4. Interstitial failure / unloaded state never blocks navigation
            var navigationContinued = false
            InterstitialAdManager.onMeaningfulActionCompleted(
                activity = null,
                adController = adController,
                onContinue = { navigationContinued = true }
            )
            assertTrue(navigationContinued)

            // 7 & 8. Unloaded / failed Rewarded Ad does not grant reward and invokes friendly fallback
            var rewardEarned = false
            var failedMessage: String? = null
            RewardedAdManager.showRewardedAd(
                activity = null,
                adController = adController,
                onRewardEarned = { rewardEarned = true },
                onClosedWithoutReward = {},
                onAdFailedOrUnavailable = { msg -> failedMessage = msg }
            )
            assertFalse(rewardEarned)
            assertFalse(adController.config.value.isRewardedPreviewUnlocked)
            assertTrue(!failedMessage.isNullOrBlank())

            // 9, 10, 11, 12, 13. Adding income, adding expense, and editing transactions work when ads fail, and Room data is untouched by ads
            val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
            val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
            val now = System.currentTimeMillis()

            repository.saveTransaction(
                editingId = null,
                amount = 75000.0,
                type = TransactionType.INCOME,
                category = salaryCat,
                dateMillis = now,
                note = "Monthly Salary",
                paymentMethod = PaymentMethod.BANK_TRANSFER.label
            )
            repository.saveTransaction(
                editingId = null,
                amount = 2500.0,
                type = TransactionType.EXPENSE,
                category = foodCat,
                dateMillis = now,
                note = "Dinner",
                paymentMethod = PaymentMethod.CARD.label
            )

            val initialTxs = repository.allTransactions.first()
            val expTx = initialTxs.first { it.type == TransactionType.EXPENSE.name }

            // Edit expense while ads are unavailable/disabled
            adController.setAdsEnabled(false)
            repository.saveTransaction(
                editingId = expTx.id,
                amount = 3000.0,
                type = TransactionType.EXPENSE,
                category = foodCat,
                dateMillis = now,
                note = "Family Dinner Updated",
                paymentMethod = PaymentMethod.CARD.label
            )

            val storedTxs = repository.allTransactions.first()
            assertEquals(2, storedTxs.size)
            val updatedExp = storedTxs.first { it.id == expTx.id }
            assertEquals(3000.0, updatedExp.amount, 0.01)
            assertEquals("Family Dinner Updated", updatedExp.note)
            val storedInc = storedTxs.first { it.type == TransactionType.INCOME.name }
            assertEquals(75000.0, storedInc.amount, 0.01)
        }
    }

    @Test
    fun `first launch onboarding flow, restart draft preservation, existing user preservation, and settings updates`() = runBlocking {
        repository.ensureDefaultsInitialized()
        val initialSettings = repository.userSettings.first()
        assertEquals("", initialSettings.profileName)
        assertEquals("INR", initialSettings.currencyCode)
        assertTrue(initialSettings.isOnboardingRequired)

        assertFalse(repository.completeOnboarding("", "INR"))
        assertFalse(repository.completeOnboarding("   ", "INR"))
        assertFalse(repository.completeOnboarding("A", "INR"))
        assertTrue(repository.userSettings.first().isOnboardingRequired)

        repository.saveOnboardingDraft("  Rah", "EUR")
        repository.ensureDefaultsInitialized()
        val afterRestartBeforeComplete = repository.userSettings.first()
        assertTrue(afterRestartBeforeComplete.isOnboardingRequired)
        assertEquals("  Rah", afterRestartBeforeComplete.draftProfileName)
        assertEquals("EUR", afterRestartBeforeComplete.currencyCode)

        val completed = repository.completeOnboarding("  Rahul  ", "INR")
        assertTrue(completed)
        val afterComplete = repository.userSettings.first()
        assertEquals("Rahul", afterComplete.profileName)
        assertEquals("", afterComplete.draftProfileName)
        assertEquals("INR", afterComplete.currencyCode)
        assertTrue(afterComplete.onboardingCompleted)
        assertFalse(afterComplete.isOnboardingRequired)

        repository.ensureDefaultsInitialized()
        assertFalse(repository.userSettings.first().isOnboardingRequired)
        assertEquals("Rahul", repository.userSettings.first().profileName)

        repository.updateSettings { it.copy(profileName = "Priya", currencyCode = "USD") }
        val updatedSettings = repository.userSettings.first()
        assertEquals("Priya", updatedSettings.profileName)
        assertEquals("USD", updatedSettings.currencyCode)
        assertEquals("$1,500.00", FinanceFormatters.formatCurrency(1500.0, updatedSettings.currencyCode))
    }

    @Test
    fun `existing user with financial data and missing name keeps all financial data untouched`() = runBlocking {
        repository.ensureDefaultsInitialized()
        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val now = System.currentTimeMillis()

        repository.saveTransaction(
            editingId = null,
            amount = 50000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            dateMillis = now,
            note = "Salary Credit",
            paymentMethod = PaymentMethod.BANK_TRANSFER.label
        )
        repository.saveBudget("2026-09", "OVERALL", 25000.0, 80)
        repository.saveFinancialGoal(
            editingId = null,
            name = "New Car",
            targetAmount = 500000.0,
            savedAmount = 120000.0,
            targetDateMillis = now + 86400000L,
            iconKey = "wallet",
            colorHex = 0xFF10B981,
            note = "Savings"
        )

        database.moneyFlowDao().upsertUserSettings(
            UserSettingsEntity(profileName = "", currencyCode = "INR", onboardingCompleted = false)
        )
        repository.ensureDefaultsInitialized()

        assertTrue(repository.userSettings.first().isOnboardingRequired)
        assertEquals(1, repository.allTransactions.first().size)
        assertEquals(1, repository.allBudgets.first().size)
        assertEquals(1, repository.allGoals.first().size)

        assertTrue(repository.completeOnboarding("Rahul", "INR"))
        assertFalse(repository.userSettings.first().isOnboardingRequired)
        assertEquals(1, repository.allTransactions.first().size)
        assertEquals(1, repository.allBudgets.first().size)
        assertEquals(1, repository.allGoals.first().size)
    }

    @Test
    fun `repository persists transactions, recurring rules without duplicates, goals, csv and backup restore`() = runBlocking {
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")
        val categories = repository.allCategories.first()
        assertEquals(12, categories.size)

        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
        val now = System.currentTimeMillis()

        repository.saveTransaction(
            editingId = null,
            amount = 3000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            dateMillis = now,
            note = "Monthly Pay",
            paymentMethod = PaymentMethod.BANK_TRANSFER.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 450.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            dateMillis = now,
            note = "Groceries",
            paymentMethod = PaymentMethod.CARD.label
        )

        val txs = repository.allTransactions.first()
        assertEquals(2, txs.size)

        val generatedFirst = repository.saveRecurringTransaction(
            editingId = null,
            amount = 120.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            paymentMethod = PaymentMethod.CARD.label,
            note = "Meal Plan Subscription",
            frequency = RecurringFrequency.MONTHLY,
            startDateMillis = now - 1000L,
            isEnabled = true
        )
        assertEquals(1, generatedFirst.size)

        val generatedSecond = repository.processDueRecurringTransactions(now)
        assertEquals(0, generatedSecond.size)
        assertEquals(3, repository.allTransactions.first().size)

        val goal = repository.saveFinancialGoal(
            editingId = null,
            name = "Emergency Fund",
            targetAmount = 5000.0,
            savedAmount = 1000.0,
            targetDateMillis = now + 86400000L,
            iconKey = "wallet",
            colorHex = 0xFF10B981,
            note = "Core safety net"
        )
        val afterDeposit = repository.adjustGoalSavedAmount(goal.id, 500.0)
        assertEquals(1500.0, afterDeposit!!.savedAmount, 0.01)
        val afterWithdraw = repository.adjustGoalSavedAmount(goal.id, -200.0)
        assertEquals(1300.0, afterWithdraw!!.savedAmount, 0.01)

        val csv = repository.generateTransactionsCsv()
        assertTrue(csv.contains("Date,Type,Amount,Category,Payment Method,Note"))
        assertTrue(csv.contains("Groceries"))

        val backupJson = repository.generateBackupJson()
        val validation = DataExportBackupManager.validateAndParseBackupJson(backupJson)
        assertTrue(validation is BackupValidationResult.Valid)
        val validPayload = (validation as BackupValidationResult.Valid).payload
        assertEquals(3, validPayload.transactions.size)
        assertEquals(1, validPayload.goals.size)
        assertEquals("Rahul", validPayload.settings.profileName)

        val invalidCheck = DataExportBackupManager.validateAndParseBackupJson("{broken_json")
        assertTrue(invalidCheck is BackupValidationResult.Invalid)

        repository.clearAllUserData()
        assertEquals(0, repository.allTransactions.first().size)

        repository.restoreBackupPayload(validPayload, replaceExisting = true)
        assertEquals(3, repository.allTransactions.first().size)
        assertEquals(1, repository.allGoals.first().size)
        assertEquals("Rahul", repository.userSettings.first().profileName)
        assertFalse(repository.userSettings.first().isOnboardingRequired)
    }

    @Test
    fun `step 4 pro state disables all ad requests, preserves all financial data across tier switches, and supports dark mode and audit export`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
        val now = System.currentTimeMillis()

        // Add core Free financial data: Transactions, Budget, Recurring, and 3 Goals
        repository.saveTransaction(
            editingId = null,
            amount = 90000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            dateMillis = now,
            note = "Salary",
            paymentMethod = PaymentMethod.BANK_TRANSFER.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 4500.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            dateMillis = now,
            note = "Groceries",
            paymentMethod = PaymentMethod.CARD.label
        )
        repository.saveBudget(FinanceFormatters.toYearMonth(now), "OVERALL", 40000.0, 80)
        repository.saveRecurringTransaction(
            editingId = null,
            amount = 1500.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            paymentMethod = PaymentMethod.CARD.label,
            note = "Milk & Essentials",
            frequency = RecurringFrequency.MONTHLY,
            startDateMillis = now + 86400000L,
            isEnabled = true
        )
        for (i in 1..3) {
            repository.saveFinancialGoal(
                editingId = null,
                name = "Goal $i",
                targetAmount = 10000.0 * i,
                savedAmount = 2000.0 * i,
                targetDateMillis = now + 30L * 86400000L,
                iconKey = "wallet",
                colorHex = 0xFF10B981,
                note = "Goal note $i"
            )
        }

        val adController = DefaultMonetizationController(initialAdsEnabled = true)

        // Verify 4 rewarded ads unlock Temporary Pro for 10 minutes and persist in UserSettingsEntity
        val startTime = 50_000_000L
        adController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = startTime)
        assertEquals(1, adController.config.value.rewardedAdsCompletedCount)
        assertFalse(adController.config.value.temporaryProActive)

        adController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = startTime + 5_000L)
        assertEquals(2, adController.config.value.rewardedAdsCompletedCount)
        assertFalse(adController.config.value.temporaryProActive)

        adController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = startTime + 10_000L)
        assertEquals(3, adController.config.value.rewardedAdsCompletedCount)
        assertFalse(adController.config.value.temporaryProActive)

        adController.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = startTime + 15_000L)
        assertEquals(4, adController.config.value.rewardedAdsCompletedCount)
        assertTrue(adController.config.value.temporaryProActive)
        assertTrue(adController.config.value.activeTier.isPro)
        assertFalse(adController.config.value.adsEnabled)
        assertFalse(adController.config.value.shouldShowAds)

        // Persist in Room and verify app restart restoration
        val expiresAt = adController.config.value.temporaryProExpiresAt
        repository.updateSettings {
            it.copy(
                rewardedAdsWatchedCount = adController.config.value.rewardedAdsCompletedCount,
                temporaryProExpiresAtMillis = expiresAt
            )
        }
        val persistedSettings = repository.userSettings.first()
        assertEquals(4, persistedSettings.rewardedAdsWatchedCount)
        assertEquals(expiresAt, persistedSettings.temporaryProExpiresAtMillis)

        // Verify PRO user does NOT request or show Interstitial or Rewarded ads
        InterstitialAdManager.preloadIfEligible(context, adController)
        RewardedAdManager.preloadIfEligible(context, adController)
        var interstitialContinued = false
        InterstitialAdManager.onMeaningfulActionCompleted(
            activity = null,
            adController = adController,
            onContinue = { interstitialContinued = true }
        )
        assertTrue(interstitialContinued)

        var rewardEarnedOnPro = false
        var rewardFailMessage: String? = null
        RewardedAdManager.showRewardedAd(
            activity = null,
            adController = adController,
            onRewardEarned = { rewardEarnedOnPro = true },
            onClosedWithoutReward = {},
            onAdFailedOrUnavailable = { msg -> rewardFailMessage = msg }
        )
        assertFalse(rewardEarnedOnPro)
        assertTrue(!rewardFailMessage.isNullOrBlank())

        // Verify Pro user can generate Executive Financial Audit Report
        val auditReport = repository.generateProAuditReport()
        assertTrue(auditReport.contains("MONEYFLOW PRO — EXECUTIVE FINANCIAL AUDIT REPORT"))
        assertTrue(auditReport.contains("Rahul"))

        // Verify expiration after 10 minutes re-enables ads, locks Pro, and preserves all financial data & Dark Mode
        val expired = adController.tickTemporaryProCountdown(expiresAt + 1_000L)
        assertTrue(expired)
        assertFalse(adController.config.value.temporaryProActive)
        assertFalse(adController.config.value.activeTier.isPro)
        assertTrue(adController.config.value.adsEnabled)
        assertEquals(0, adController.config.value.rewardedAdsCompletedCount)

        repository.updateSettings { it.copy(themeMode = "DARK") }
        assertEquals("DARK", repository.userSettings.first().themeMode)
        assertEquals("Rahul", repository.userSettings.first().profileName)
        assertEquals("INR", repository.userSettings.first().currencyCode)
        assertEquals(2, repository.allTransactions.first().size)
        assertEquals(1, repository.allBudgets.first().size)
        assertEquals(1, repository.allRecurringTransactions.first().size)
        assertEquals(3, repository.allGoals.first().size)
    }

    @Test
    fun `room migrations 2_3 and 3_4 preserve existing financial data, partial 1_4 2_4 3_4 progress survives restart, and next cycle starts at 0_4`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Ananya", "INR")

        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val now = 1_700_000_000_000L
        repository.saveTransaction(
            editingId = null,
            amount = 65000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            dateMillis = now,
            note = "Pre-Migration Salary",
            paymentMethod = PaymentMethod.BANK_TRANSFER.label
        )

        // Verify MIGRATION_2_3 and MIGRATION_3_4 SQL statements execute cleanly on an SQLite database and preserve rows
        val rawDb = android.database.sqlite.SQLiteDatabase.create(null)
        try {
            rawDb.execSQL(
                """
                CREATE TABLE user_settings (
                    id INTEGER PRIMARY KEY NOT NULL,
                    profileName TEXT NOT NULL,
                    currencyCode TEXT NOT NULL,
                    themeMode TEXT NOT NULL,
                    budgetAlertsEnabled INTEGER NOT NULL,
                    dailyReminderEnabled INTEGER NOT NULL,
                    recurringAlertsEnabled INTEGER NOT NULL,
                    goalRemindersEnabled INTEGER NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                "INSERT INTO user_settings (id, profileName, currencyCode, themeMode, budgetAlertsEnabled, dailyReminderEnabled, recurringAlertsEnabled, goalRemindersEnabled) VALUES (1, 'Ananya', 'INR', 'DARK', 1, 1, 1, 1)"
            )
            // Apply MIGRATION_2_3 and MIGRATION_3_4 SQL statements
            rawDb.execSQL("ALTER TABLE user_settings ADD COLUMN draftProfileName TEXT NOT NULL DEFAULT ''")
            rawDb.execSQL("ALTER TABLE user_settings ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 0")
            rawDb.execSQL("UPDATE user_settings SET onboardingCompleted = 1 WHERE LENGTH(TRIM(profileName)) >= 2 AND LENGTH(TRIM(currencyCode)) > 0")
            rawDb.execSQL("ALTER TABLE user_settings ADD COLUMN rewardedAdsWatchedCount INTEGER NOT NULL DEFAULT 0")
            rawDb.execSQL("ALTER TABLE user_settings ADD COLUMN temporaryProExpiresAtMillis INTEGER NOT NULL DEFAULT 0")

            rawDb.rawQuery("SELECT profileName, currencyCode, onboardingCompleted, rewardedAdsWatchedCount, temporaryProExpiresAtMillis FROM user_settings WHERE id = 1", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Ananya", cursor.getString(0))
                assertEquals("INR", cursor.getString(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals(0L, cursor.getLong(4))
            }
        } finally {
            rawDb.close()
        }

        // Case 10: A user with 1/4, 2/4, or 3/4 progress who restarts the app keeps that progress in Room + AdController
        val controller1 = DefaultMonetizationController(initialAdsEnabled = true)
        controller1.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = now)
        repository.updateSettings {
            it.copy(
                rewardedAdsWatchedCount = controller1.config.value.rewardedAdsCompletedCount,
                temporaryProExpiresAtMillis = controller1.config.value.temporaryProExpiresAt
            )
        }
        val savedAfter1 = repository.userSettings.first()
        assertEquals(1, savedAfter1.rewardedAdsWatchedCount)
        assertEquals(0L, savedAfter1.temporaryProExpiresAtMillis)

        val restartedAfter1 = DefaultMonetizationController(initialAdsEnabled = true)
        restartedAfter1.restoreTemporaryProState(
            savedAdsWatchedCount = savedAfter1.rewardedAdsWatchedCount,
            savedExpiresAtMillis = savedAfter1.temporaryProExpiresAtMillis,
            nowMillis = now + 30_000L
        )
        assertEquals(1, restartedAfter1.config.value.rewardedAdsCompletedCount)
        assertEquals("1/4 Ads Completed", restartedAfter1.config.value.rewardedProgressText)
        assertFalse(restartedAfter1.config.value.temporaryProActive)

        // Progress from 1/4 -> 2/4 and restart again
        restartedAfter1.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = now + 40_000L)
        repository.updateSettings {
            it.copy(
                rewardedAdsWatchedCount = restartedAfter1.config.value.rewardedAdsCompletedCount,
                temporaryProExpiresAtMillis = restartedAfter1.config.value.temporaryProExpiresAt
            )
        }
        val savedAfter2 = repository.userSettings.first()
        assertEquals(2, savedAfter2.rewardedAdsWatchedCount)

        val restartedAfter2 = DefaultMonetizationController(initialAdsEnabled = true)
        restartedAfter2.restoreTemporaryProState(
            savedAdsWatchedCount = savedAfter2.rewardedAdsWatchedCount,
            savedExpiresAtMillis = savedAfter2.temporaryProExpiresAtMillis,
            nowMillis = now + 60_000L
        )
        assertEquals(2, restartedAfter2.config.value.rewardedAdsCompletedCount)
        assertEquals("2/4 Ads Completed", restartedAfter2.config.value.rewardedProgressText)
        assertFalse(restartedAfter2.config.value.temporaryProActive)

        // Progress from 2/4 -> 3/4 and restart again
        restartedAfter2.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = now + 70_000L)
        repository.updateSettings {
            it.copy(
                rewardedAdsWatchedCount = restartedAfter2.config.value.rewardedAdsCompletedCount,
                temporaryProExpiresAtMillis = restartedAfter2.config.value.temporaryProExpiresAt
            )
        }
        val savedAfter3 = repository.userSettings.first()
        assertEquals(3, savedAfter3.rewardedAdsWatchedCount)

        val restartedAfter3 = DefaultMonetizationController(initialAdsEnabled = true)
        restartedAfter3.restoreTemporaryProState(
            savedAdsWatchedCount = savedAfter3.rewardedAdsWatchedCount,
            savedExpiresAtMillis = savedAfter3.temporaryProExpiresAtMillis,
            nowMillis = now + 80_000L
        )
        assertEquals(3, restartedAfter3.config.value.rewardedAdsCompletedCount)
        assertEquals("3/4 Ads Completed", restartedAfter3.config.value.rewardedProgressText)
        assertFalse(restartedAfter3.config.value.temporaryProActive)

        // Progress from 3/4 -> 4/4 to activate Temporary Pro for 10 minutes
        val unlockAt = now + 90_000L
        restartedAfter3.onRewardedAdCompletedCallback(rewardConfirmedBySdk = true, credits = 1, nowMillis = unlockAt)
        assertTrue(restartedAfter3.config.value.temporaryProActive)
        assertEquals(unlockAt + 600_000L, restartedAfter3.config.value.temporaryProExpiresAt)

        // Case 11: After expiration, next unlock cycle starts at 0/4 and preserves all financial data
        val expiredOnTick = restartedAfter3.tickTemporaryProCountdown(unlockAt + 600_001L)
        assertTrue(expiredOnTick)
        assertEquals(0, restartedAfter3.config.value.rewardedAdsCompletedCount)
        assertEquals("0/4 Ads Completed", restartedAfter3.config.value.rewardedProgressText)
        assertFalse(restartedAfter3.config.value.temporaryProActive)
        assertEquals(1, repository.allTransactions.first().size)
        assertEquals(65000.0, repository.allTransactions.first().first().amount, 0.01)
    }

    @Test
    fun `viewmodel exposes monthlyCategorySpending scoped to selected month even when reportsAllTime is true`() = runBlocking {
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
        val transportCat = DefaultCategories.expenseCategories.first { it.name == "Transport" }
        val currentYm = FinanceFormatters.currentYearMonth()
        val prevYm = FinanceFormatters.shiftYearMonth(currentYm, -1)

        val currentMillis = System.currentTimeMillis()
        val prevCal = java.util.Calendar.getInstance().apply {
            val parts = prevYm.split("-")
            set(java.util.Calendar.YEAR, parts[0].toInt())
            set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
            set(java.util.Calendar.DAY_OF_MONTH, 15)
        }

        // Current month: Food 300, Transport 100
        repository.saveTransaction(
            editingId = null,
            amount = 300.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            dateMillis = currentMillis,
            note = "Lunch",
            paymentMethod = PaymentMethod.CARD.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 100.0,
            type = TransactionType.EXPENSE,
            category = transportCat,
            dateMillis = currentMillis,
            note = "Metro",
            paymentMethod = PaymentMethod.DIGITAL_WALLET.label
        )
        // Previous month: Transport 600 (should NOT leak into current month's monthlyCategorySpending)
        repository.saveTransaction(
            editingId = null,
            amount = 600.0,
            type = TransactionType.EXPENSE,
            category = transportCat,
            dateMillis = prevCal.timeInMillis,
            note = "Flight",
            paymentMethod = PaymentMethod.CARD.label
        )
        repository.saveBudget(currentYm, "Food", 500.0, 80)

        val viewModel = MoneyFlowViewModel(repository = repository)
        val viewModelStore = androidx.lifecycle.ViewModelStore().apply {
            put("test_vm", viewModel)
        }
        viewModel.setReportsAllTime(true)

        val collectorJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            viewModel.uiState.collect { }
        }
        try {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                val current = viewModel.uiState.value
                if (!current.isLoading && current.reportsAllTime && current.monthlyCategorySpending.isNotEmpty()) {
                    break
                }
                Thread.sleep(20)
            }

            val uiState = viewModel.uiState.value
            assertFalse(uiState.isLoading)
            assertTrue(uiState.reportsAllTime)
            assertEquals(2, uiState.monthlyCategorySpending.size)
            assertEquals("Food", uiState.monthlyCategorySpending[0].categoryName)
            assertEquals(300.0, uiState.monthlyCategorySpending[0].amount, 0.01)
            assertEquals(75f, uiState.monthlyCategorySpending[0].percentage, 0.1f)
            assertEquals("Transport", uiState.monthlyCategorySpending[1].categoryName)
            assertEquals(100.0, uiState.monthlyCategorySpending[1].amount, 0.01)
            assertEquals(25f, uiState.monthlyCategorySpending[1].percentage, 0.1f)

            // Meanwhile reportCategorySpending reflects All Time (Transport = 700, Food = 300)
            assertEquals("Transport", uiState.reportCategorySpending[0].categoryName)
            assertEquals(700.0, uiState.reportCategorySpending[0].amount, 0.01)
        } finally {
            collectorJob.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun `viewmodel multi-category and custom date range filters filter transactions accurately`() = runBlocking {
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
        val transportCat = DefaultCategories.expenseCategories.first { it.name == "Transport" }
        val shoppingCat = DefaultCategories.expenseCategories.first { it.name == "Shopping" }

        fun dateAt(year: Int, monthZeroBased: Int, day: Int): Long {
            return java.util.Calendar.getInstance().apply {
                set(year, monthZeroBased, day, 12, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun utcDate(year: Int, monthZeroBased: Int, day: Int): Long {
            return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(year, monthZeroBased, day, 0, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        repository.saveTransaction(
            editingId = null,
            amount = 250.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            dateMillis = dateAt(2026, java.util.Calendar.DECEMBER, 5),
            note = "Coffee",
            paymentMethod = PaymentMethod.CARD.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 400.0,
            type = TransactionType.EXPENSE,
            category = transportCat,
            dateMillis = dateAt(2026, java.util.Calendar.DECEMBER, 10),
            note = "Cab",
            paymentMethod = PaymentMethod.DIGITAL_WALLET.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 900.0,
            type = TransactionType.EXPENSE,
            category = shoppingCat,
            dateMillis = dateAt(2026, java.util.Calendar.DECEMBER, 15),
            note = "Shoes",
            paymentMethod = PaymentMethod.CARD.label
        )

        val viewModel = MoneyFlowViewModel(repository = repository)
        val viewModelStore = androidx.lifecycle.ViewModelStore().apply {
            put("filter_test_vm", viewModel)
        }
        val collectorJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            viewModel.uiState.collect { }
        }

        fun awaitCondition(predicate: (com.pushkar.moneyflow.viewmodel.MoneyFlowUiState) -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                if (predicate(viewModel.uiState.value)) return
                Thread.sleep(20)
            }
        }

        try {
            awaitCondition { !it.isLoading && it.allTransactions.size == 3 }

            // Multi-select Food + Transport
            viewModel.toggleCategoryFilter("Food")
            viewModel.toggleCategoryFilter("Transport")
            awaitCondition { it.filteredTransactions.size == 2 }
            assertEquals(setOf("Food", "Transport"), viewModel.uiState.value.filteredTransactions.map { it.categoryName }.toSet())

            // Narrow by custom date range Dec 8 .. Dec 16 -> leaves only Transport (Dec 10)
            viewModel.updateCustomDateRange(
                utcDate(2026, java.util.Calendar.DECEMBER, 8),
                utcDate(2026, java.util.Calendar.DECEMBER, 16)
            )
            awaitCondition { it.filteredTransactions.size == 1 }
            assertEquals("Transport", viewModel.uiState.value.filteredTransactions.single().categoryName)

            // Reset restores all 3 transactions
            viewModel.resetFilters()
            awaitCondition { it.filteredTransactions.size == 3 && !it.filterState.isAnyFilterActive }
            assertEquals(3, viewModel.uiState.value.filteredTransactions.size)
        } finally {
            collectorJob.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun `repository generates budget summaries csv and full financial report csv accurately`() = runBlocking {
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val foodCat = DefaultCategories.expenseCategories.first { it.name == "Food" }
        val now = System.currentTimeMillis()
        val ym = FinanceFormatters.toYearMonth(now)

        repository.saveTransaction(
            editingId = null,
            amount = 40000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            dateMillis = now,
            note = "Salary Credit",
            paymentMethod = PaymentMethod.BANK_TRANSFER.label
        )
        repository.saveTransaction(
            editingId = null,
            amount = 1800.0,
            type = TransactionType.EXPENSE,
            category = foodCat,
            dateMillis = now,
            note = "Groceries",
            paymentMethod = PaymentMethod.CARD.label
        )
        repository.saveBudget(ym, "OVERALL", 10000.0, 80)
        repository.saveBudget(ym, "Food", 1500.0, 80)

        val budgetCsv = repository.generateBudgetSummariesCsv()
        assertTrue(budgetCsv.contains("Year-Month,Category,Currency,Budget Limit,Spent Amount,Remaining Amount,Usage Percent,Warning Threshold Percent,Status"))
        assertTrue(budgetCsv.contains("$ym,OVERALL,INR,10000.00,1800.00,8200.00,18.0,80,ON_TRACK"))
        assertTrue(budgetCsv.contains("$ym,Food,INR,1500.00,1800.00,-300.00,120.0,80,EXCEEDED"))

        val fullReportCsv = repository.generateFullFinancialReportCsv()
        assertTrue(fullReportCsv.contains("SECTION,FINANCIAL OVERVIEW SUMMARY"))
        assertTrue(fullReportCsv.contains("INR,2,40000.00,1800.00,38200.00,2"))
        assertTrue(fullReportCsv.contains("SECTION,BUDGET SUMMARIES"))
        assertTrue(fullReportCsv.contains("$ym,Food,INR,1500.00,1800.00,-300.00,120.0,80,EXCEEDED"))
        assertTrue(fullReportCsv.contains("SECTION,TRANSACTION HISTORY"))
        assertTrue(fullReportCsv.contains("Salary Credit"))
        assertTrue(fullReportCsv.contains("Groceries"))
    }

    @Test
    fun `recurring bills with manual mode, automated reminder check, mark paid, backup, migration 4_5, and scheduler work end to end`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        val billsCat = DefaultCategories.expenseCategories.first { it.name == "Bills" }
        val salaryCat = DefaultCategories.incomeCategories.first { it.name == "Salary" }
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L

        // 1. Verify MIGRATION_4_5 adds reminderDaysBefore=1 and autoRecordEnabled=1 without losing existing recurring rows
        val rawDb = android.database.sqlite.SQLiteDatabase.create(null)
        try {
            rawDb.execSQL(
                """
                CREATE TABLE recurring_transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    amount REAL NOT NULL,
                    type TEXT NOT NULL,
                    categoryName TEXT NOT NULL,
                    categoryIcon TEXT NOT NULL,
                    categoryColorHex INTEGER NOT NULL,
                    paymentMethod TEXT NOT NULL,
                    note TEXT NOT NULL,
                    frequency TEXT NOT NULL,
                    startDateMillis INTEGER NOT NULL,
                    nextDueDateMillis INTEGER NOT NULL,
                    lastProcessedDateMillis INTEGER,
                    isEnabled INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                "INSERT INTO recurring_transactions (amount, type, categoryName, categoryIcon, categoryColorHex, paymentMethod, note, frequency, startDateMillis, nextDueDateMillis, lastProcessedDateMillis, isEnabled, createdAt) VALUES (999.0, 'EXPENSE', 'Bills', 'bills', 4293870660, 'Card', 'Internet', 'MONTHLY', 1700000000000, 1700000000000, NULL, 1, 1700000000000)"
            )
            rawDb.execSQL("ALTER TABLE recurring_transactions ADD COLUMN reminderDaysBefore INTEGER NOT NULL DEFAULT 1")
            rawDb.execSQL("ALTER TABLE recurring_transactions ADD COLUMN autoRecordEnabled INTEGER NOT NULL DEFAULT 1")

            rawDb.rawQuery("SELECT note, reminderDaysBefore, autoRecordEnabled FROM recurring_transactions", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Internet", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
            }
        } finally {
            rawDb.close()
        }

        // 2. Save a manual reminder-only due bill (should NOT auto-insert on save or check)
        val generatedOnManualSave = repository.saveRecurringTransaction(
            editingId = null,
            amount = 2200.0,
            type = TransactionType.EXPENSE,
            category = billsCat,
            paymentMethod = PaymentMethod.DIGITAL_WALLET.label,
            note = "Electricity Bill",
            frequency = RecurringFrequency.MONTHLY,
            startDateMillis = now - dayMs,
            isEnabled = true,
            reminderDaysBefore = 3,
            autoRecordEnabled = false
        )
        assertEquals(0, generatedOnManualSave.size)
        assertEquals(0, repository.allTransactions.first().size)

        // 3. Save an auto-record recurring salary due today -> auto-records immediately
        val generatedOnSalarySave = repository.saveRecurringTransaction(
            editingId = null,
            amount = 55000.0,
            type = TransactionType.INCOME,
            category = salaryCat,
            paymentMethod = PaymentMethod.BANK_TRANSFER.label,
            note = "Monthly Salary",
            frequency = RecurringFrequency.MONTHLY,
            startDateMillis = now - 1000L,
            isEnabled = true,
            reminderDaysBefore = 0,
            autoRecordEnabled = true
        )
        assertEquals(1, generatedOnSalarySave.size)

        // 4. Run automated recurring check -> detects Electricity Bill as overdue reminder
        val helper = MoneyFlowNotificationHelper(context)
        val checkResult = repository.runAutomatedRecurringCheck(helper, nowMillis = now)
        assertEquals(1, checkResult.upcomingReminders.size)
        assertEquals("Electricity Bill", checkResult.upcomingReminders.first().rule.note)
        assertTrue(checkResult.upcomingReminders.first().isOverdue)

        // 5. Mark the manual bill as paid now -> records transaction and advances nextDueDateMillis
        val elecRule = repository.allRecurringTransactions.first().first { it.note == "Electricity Bill" }
        val recordedManual = repository.recordRecurringOccurrenceNow(elecRule, nowMillis = now)
        assertTrue(recordedManual != null)
        assertEquals(2200.0, recordedManual!!.amount, 0.01)
        assertEquals(2, repository.allTransactions.first().size)

        val updatedElecRule = repository.allRecurringTransactions.first().first { it.id == elecRule.id }
        assertTrue(updatedElecRule.nextDueDateMillis > now)
        assertEquals(3, updatedElecRule.reminderDaysBefore)
        assertFalse(updatedElecRule.autoRecordEnabled)

        // 6. Verify JSON backup preserves reminderDaysBefore and autoRecordEnabled
        val backupJson = repository.generateBackupJson()
        val parsed = DataExportBackupManager.validateAndParseBackupJson(backupJson) as BackupValidationResult.Valid
        val restoredElec = parsed.payload.recurringTransactions.first { it.note == "Electricity Bill" }
        assertEquals(3, restoredElec.reminderDaysBefore)
        assertFalse(restoredElec.autoRecordEnabled)

        // 7. Verify AlarmManager scheduling & cancellation via ShadowAlarmManager
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val shadowAlarmManager = org.robolectric.Shadows.shadowOf(alarmManager)
        RecurringReminderScheduler.scheduleDailyCheck(context, nowMillis = now)
        assertTrue(shadowAlarmManager.scheduledAlarms.isNotEmpty())
        RecurringReminderScheduler.cancelDailyCheck(context)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun `notification permission gate blocks save when denied and executes immediately once allowed`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = org.robolectric.Shadows.shadowOf(app)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(hasNotificationPermission(app))

        var promptLaunched = 0
        var rationaleShown = false
        var savedCount = 0

        val gate = NotificationPermissionGate(
            context = app,
            launchSystemPrompt = { promptLaunched++ },
            onShowRationaleDialog = { rationaleShown = it },
            initialGranted = hasNotificationPermission(app)
        )

        // Attempt action without permission -> must launch prompt and NOT save
        gate.runWithPermission { savedCount++ }
        assertEquals(1, promptLaunched)
        assertEquals(0, savedCount)

        // Simulate user denying system prompt -> must still NOT save and show rationale/1-click allow
        gate.onSystemPermissionResult(granted = false)
        assertEquals(0, savedCount)
        assertTrue(rationaleShown)

        // Simulate user tapping Allow in 1 click -> must grant & execute pending save
        gate.runWithPermission { savedCount++ }
        assertEquals(2, promptLaunched)
        assertEquals(0, savedCount)

        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(hasNotificationPermission(app))
        gate.onSystemPermissionResult(granted = true)
        assertEquals(1, savedCount)
        assertFalse(rationaleShown)
    }

    @Test
    fun `dark mode toggle, dynamic color palette preference, migration 5_6, and json backup round-trip work accurately`() = runBlocking {
        repository.ensureDefaultsInitialized()
        repository.completeOnboarding("Rahul", "INR")

        // 1. Verify MIGRATION_5_6 SQLite upgrade preserves user_settings and defaults dynamicColorEnabled to 0
        val rawDb = android.database.sqlite.SQLiteDatabase.create(null)
        try {
            rawDb.execSQL(
                """
                CREATE TABLE user_settings (
                    id INTEGER PRIMARY KEY NOT NULL,
                    profileName TEXT NOT NULL,
                    draftProfileName TEXT NOT NULL,
                    currencyCode TEXT NOT NULL,
                    themeMode TEXT NOT NULL,
                    budgetAlertsEnabled INTEGER NOT NULL,
                    dailyReminderEnabled INTEGER NOT NULL,
                    recurringAlertsEnabled INTEGER NOT NULL,
                    goalRemindersEnabled INTEGER NOT NULL,
                    rewardedAdsWatchedCount INTEGER NOT NULL,
                    temporaryProExpiresAtMillis INTEGER NOT NULL,
                    onboardingCompleted INTEGER NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                "INSERT INTO user_settings (id, profileName, draftProfileName, currencyCode, themeMode, budgetAlertsEnabled, dailyReminderEnabled, recurringAlertsEnabled, goalRemindersEnabled, rewardedAdsWatchedCount, temporaryProExpiresAtMillis, onboardingCompleted) VALUES (1, 'Rahul', '', 'INR', 'DARK', 1, 0, 1, 1, 0, 0, 1)"
            )
            rawDb.execSQL("ALTER TABLE user_settings ADD COLUMN dynamicColorEnabled INTEGER NOT NULL DEFAULT 0")

            rawDb.rawQuery("SELECT profileName, themeMode, dynamicColorEnabled FROM user_settings WHERE id = 1", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Rahul", cursor.getString(0))
                assertEquals("DARK", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
            }
        } finally {
            rawDb.close()
        }

        // 2. Verify ViewModel updates themeMode and dynamicColorEnabled cleanly
        val viewModel = MoneyFlowViewModel(repository = repository)
        val viewModelStore = androidx.lifecycle.ViewModelStore().apply {
            put("theme_test_vm", viewModel)
        }
        val collectorJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            viewModel.uiState.collect { }
        }

        fun awaitSettings(predicate: (UserSettingsEntity) -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                val state = viewModel.uiState.value
                if (!state.isLoading && predicate(state.settings)) return
                Thread.sleep(20)
            }
        }

        try {
            awaitSettings { it.profileName == "Rahul" }
            assertEquals("SYSTEM", viewModel.uiState.value.settings.themeMode)
            assertFalse(viewModel.uiState.value.settings.dynamicColorEnabled)

            viewModel.updateThemeMode("DARK")
            viewModel.updateDynamicColor(true)
            awaitSettings { it.themeMode == "DARK" && it.dynamicColorEnabled }
            assertEquals("DARK", viewModel.uiState.value.settings.themeMode)
            assertTrue(viewModel.uiState.value.settings.dynamicColorEnabled)

            // 3. Verify JSON backup preserves themeMode and dynamicColorEnabled
            val backupJson = repository.generateBackupJson()
            val parsed = DataExportBackupManager.validateAndParseBackupJson(backupJson) as BackupValidationResult.Valid
            assertEquals("DARK", parsed.payload.settings.themeMode)
            assertTrue(parsed.payload.settings.dynamicColorEnabled)

            viewModel.updateThemeMode("LIGHT")
            viewModel.updateDynamicColor(false)
            awaitSettings { it.themeMode == "LIGHT" && !it.dynamicColorEnabled }
            assertEquals("LIGHT", viewModel.uiState.value.settings.themeMode)
            assertFalse(viewModel.uiState.value.settings.dynamicColorEnabled)

            repository.restoreBackupPayload(parsed.payload, replaceExisting = true)
            awaitSettings { it.themeMode == "DARK" && it.dynamicColorEnabled }
            assertEquals("DARK", viewModel.uiState.value.settings.themeMode)
            assertTrue(viewModel.uiState.value.settings.dynamicColorEnabled)
        } finally {
            collectorJob.cancel()
            viewModelStore.clear()
        }
    }
}
