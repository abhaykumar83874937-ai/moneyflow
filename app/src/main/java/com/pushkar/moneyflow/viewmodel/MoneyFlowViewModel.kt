package com.pushkar.moneyflow.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pushkar.moneyflow.data.BudgetEntity
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.DefaultCategories
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.FinancialGoalEntity
import com.pushkar.moneyflow.data.MoneyFlowRepository
import com.pushkar.moneyflow.data.OnboardingValidator
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.data.UserSettingsEntity
import com.pushkar.moneyflow.monetization.AdConsentStatus
import com.pushkar.moneyflow.monetization.AdController
import com.pushkar.moneyflow.monetization.AdPersonalizationPreference
import com.pushkar.moneyflow.monetization.DefaultMonetizationController
import com.pushkar.moneyflow.monetization.ExtendedReportAnalytics
import com.pushkar.moneyflow.monetization.FilteredTransactionAnalysis
import com.pushkar.moneyflow.monetization.GoalProAnalytics
import com.pushkar.moneyflow.monetization.InterstitialAdManager
import com.pushkar.moneyflow.monetization.MonetizationConfig
import com.pushkar.moneyflow.monetization.PremiumAccessGate
import com.pushkar.moneyflow.monetization.ProAnalyticsCalculator
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.monetization.ProFinancialInsights
import com.pushkar.moneyflow.monetization.RecurringProInsights
import com.pushkar.moneyflow.monetization.RewardedAdManager
import com.pushkar.moneyflow.util.BackupPayload
import com.pushkar.moneyflow.util.BackupValidationResult
import com.pushkar.moneyflow.util.DataExportBackupManager
import com.pushkar.moneyflow.util.MoneyFlowNotificationHelper
import com.pushkar.moneyflow.util.RecurringCashflowSummary
import com.pushkar.moneyflow.util.RecurringReminderEngine
import com.pushkar.moneyflow.util.UpcomingRecurringReminder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class MainTab(val route: String, val label: String) {
    HOME("home", "Home"),
    TRANSACTIONS("transactions", "Transactions"),
    BUDGET("budget", "Budget"),
    REPORTS("reports", "Reports"),
    SETTINGS("settings", "Settings")
}

enum class SecondaryDestination {
    NONE,
    RECURRING_TRANSACTIONS,
    FINANCIAL_GOALS,
    MONTHLY_SUMMARY,
    MONEYFLOW_PRO
}

enum class SettingsSubScreen {
    NONE,
    ABOUT,
    PRIVACY_POLICY,
    TERMS_OF_SERVICE,
    MANAGE_CATEGORIES
}

enum class TxTypeFilter(val label: String) {
    ALL("All"),
    EXPENSE("Expenses"),
    INCOME("Income")
}

enum class TxDateFilter(val label: String) {
    ALL_TIME("All Time"),
    THIS_MONTH("Selected Month"),
    LAST_MONTH("Last Month"),
    LAST_30_DAYS("Last 30 Days"),
    LAST_7_DAYS("Last 7 Days"),
    TODAY("Today"),
    CUSTOM_RANGE("Custom Range")
}

enum class TxSortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    HIGHEST("Highest Amount"),
    LOWEST("Lowest Amount")
}

data class BudgetStatusItem(
    val budgetId: Long,
    val yearMonth: String,
    val categoryName: String,
    val iconKey: String,
    val colorHex: Long,
    val limitAmount: Double,
    val spentAmount: Double,
    val warningThresholdPercent: Int
) {
    val remainingAmount: Double
        get() = limitAmount - spentAmount

    val usagePercent: Float
        get() = if (limitAmount > 0.0) ((spentAmount / limitAmount) * 100.0).toFloat() else 0f

    val progressFraction: Float
        get() = (usagePercent / 100f).coerceIn(0f, 1f)

    val isExceeded: Boolean
        get() = limitAmount > 0.0 && spentAmount > limitAmount

    val isNearLimit: Boolean
        get() = limitAmount > 0.0 && !isExceeded && usagePercent >= warningThresholdPercent
}

data class CategorySpendSummary(
    val categoryName: String,
    val iconKey: String,
    val colorHex: Long,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int
)

data class MonthlyTrendPoint(
    val yearMonth: String,
    val shortLabel: String,
    val income: Double,
    val expense: Double
)

data class MonthlySummaryMetrics(
    val yearMonth: String = FinanceFormatters.currentYearMonth(),
    val previousYearMonth: String = FinanceFormatters.shiftYearMonth(FinanceFormatters.currentYearMonth(), -1),
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netSavings: Double = 0.0,
    val savingsRatePercent: Float = 0f,
    val budgetLimit: Double? = null,
    val budgetUsagePercent: Float? = null,
    val budgetRemaining: Double? = null,
    val topSpendingCategory: CategorySpendSummary? = null,
    val totalTransactionCount: Int = 0,
    val incomeTransactionCount: Int = 0,
    val expenseTransactionCount: Int = 0,
    val previousMonthIncome: Double = 0.0,
    val previousMonthExpenses: Double = 0.0,
    val previousMonthSavings: Double = 0.0,
    val incomeDeltaAmount: Double = 0.0,
    val incomeDeltaPercent: Float? = null,
    val expenseDeltaAmount: Double = 0.0,
    val expenseDeltaPercent: Float? = null,
    val savingsDeltaAmount: Double = 0.0
)

data class FilterState(
    val searchQuery: String = "",
    val typeFilter: TxTypeFilter = TxTypeFilter.ALL,
    val categoryFilter: String = "ALL",
    val selectedCategories: Set<String> = emptySet(),
    val paymentMethodFilter: String = "ALL",
    val dateFilter: TxDateFilter = TxDateFilter.ALL_TIME,
    val customStartDateMillis: Long? = null,
    val customEndDateMillis: Long? = null,
    val sortOrder: TxSortOrder = TxSortOrder.NEWEST,
    val minAmountFilter: String = "",
    val maxAmountFilter: String = "",
    val recurringOnlyFilter: Boolean = false,
    val highValueOnlyFilter: Boolean = false
) {
    val minAmountValue: Double?
        get() = minAmountFilter.trim().toDoubleOrNull()?.takeIf { it >= 0.0 && !it.isNaN() }

    val maxAmountValue: Double?
        get() = maxAmountFilter.trim().toDoubleOrNull()?.takeIf { it >= 0.0 && !it.isNaN() }

    val effectiveSelectedCategories: Set<String>
        get() = when {
            selectedCategories.isNotEmpty() -> selectedCategories
            categoryFilter != "ALL" && categoryFilter.isNotBlank() -> setOf(categoryFilter)
            else -> emptySet()
        }

    fun formattedDateSummary(selectedYearMonth: String): String {
        return when (dateFilter) {
            TxDateFilter.ALL_TIME -> "All Time"
            TxDateFilter.THIS_MONTH -> FinanceFormatters.formatYearMonthDisplay(selectedYearMonth)
            TxDateFilter.LAST_MONTH -> FinanceFormatters.formatYearMonthDisplay(
                FinanceFormatters.shiftYearMonth(FinanceFormatters.currentYearMonth(), -1)
            )
            TxDateFilter.LAST_30_DAYS -> "Last 30 Days"
            TxDateFilter.LAST_7_DAYS -> "Last 7 Days"
            TxDateFilter.TODAY -> "Today"
            TxDateFilter.CUSTOM_RANGE -> {
                val start = customStartDateMillis
                val end = customEndDateMillis ?: start
                if (start != null && end != null) {
                    if (FinanceFormatters.toIsoDate(start) == FinanceFormatters.toIsoDate(end)) {
                        FinanceFormatters.formatDateDisplay(start)
                    } else {
                        "${FinanceFormatters.formatDateDisplay(start)} – ${FinanceFormatters.formatDateDisplay(end)}"
                    }
                } else {
                    "Custom Range"
                }
            }
        }
    }

    val isAnyFilterActive: Boolean
        get() = searchQuery.isNotBlank() ||
            typeFilter != TxTypeFilter.ALL ||
            effectiveSelectedCategories.isNotEmpty() ||
            paymentMethodFilter != "ALL" ||
            dateFilter != TxDateFilter.ALL_TIME ||
            minAmountValue != null ||
            maxAmountValue != null ||
            recurringOnlyFilter ||
            highValueOnlyFilter

    val isProFilterActive: Boolean
        get() = minAmountValue != null ||
            maxAmountValue != null ||
            recurringOnlyFilter ||
            highValueOnlyFilter
}

object TransactionFilterEngine {
    fun normalizePickerUtcDateToLocalStartOfDay(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun localStartOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun localEndOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun filterAndSort(
        transactions: List<TransactionEntity>,
        filterState: FilterState,
        selectedYearMonth: String,
        currencyCode: String,
        proTxToolsUnlocked: Boolean,
        highValueThreshold: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TransactionEntity> {
        val dayMs = 24 * 60 * 60 * 1000L
        val todayStart = localStartOfDay(nowMillis)
        val todayEnd = localEndOfDay(nowMillis)
        val lastMonthYm = FinanceFormatters.shiftYearMonth(FinanceFormatters.toYearMonth(nowMillis), -1)
        val selectedCats = filterState.effectiveSelectedCategories

        return transactions.filter { tx ->
            val matchesQuery = if (filterState.searchQuery.isBlank()) {
                true
            } else {
                val q = filterState.searchQuery.trim().lowercase()
                val rawAmountPlain = String.format(Locale.US, "%.2f", tx.amount)
                val rawAmountWhole = tx.amount.toLong().toString()
                val formattedCur = FinanceFormatters.formatCurrency(tx.amount, currencyCode).lowercase()
                tx.note.lowercase().contains(q) ||
                    tx.categoryName.lowercase().contains(q) ||
                    tx.paymentMethod.lowercase().contains(q) ||
                    rawAmountPlain.contains(q) ||
                    rawAmountWhole.contains(q) ||
                    formattedCur.contains(q)
            }

            val matchesType = when (filterState.typeFilter) {
                TxTypeFilter.ALL -> true
                TxTypeFilter.EXPENSE -> tx.type == TransactionType.EXPENSE.name
                TxTypeFilter.INCOME -> tx.type == TransactionType.INCOME.name
            }

            val matchesCategory = selectedCats.isEmpty() ||
                selectedCats.any { it.equals(tx.categoryName, ignoreCase = true) }

            val matchesPaymentMethod = filterState.paymentMethodFilter == "ALL" ||
                tx.paymentMethod.equals(filterState.paymentMethodFilter, ignoreCase = true)

            val matchesDate = when (filterState.dateFilter) {
                TxDateFilter.ALL_TIME -> true
                TxDateFilter.THIS_MONTH -> tx.yearMonth == selectedYearMonth
                TxDateFilter.LAST_MONTH -> tx.yearMonth == lastMonthYm
                TxDateFilter.LAST_30_DAYS -> tx.dateMillis >= (todayStart - 29L * dayMs) && tx.dateMillis <= todayEnd
                TxDateFilter.LAST_7_DAYS -> tx.dateMillis >= (todayStart - 6L * dayMs) && tx.dateMillis <= todayEnd
                TxDateFilter.TODAY -> tx.dateMillis in todayStart..todayEnd
                TxDateFilter.CUSTOM_RANGE -> {
                    val startRaw = filterState.customStartDateMillis
                    val endRaw = filterState.customEndDateMillis ?: startRaw
                    if (startRaw != null && endRaw != null) {
                        val rangeStart = localStartOfDay(minOf(startRaw, endRaw))
                        val rangeEnd = localEndOfDay(maxOf(startRaw, endRaw))
                        tx.dateMillis in rangeStart..rangeEnd
                    } else {
                        true
                    }
                }
            }

            val matchesProFilters = if (!proTxToolsUnlocked) {
                true
            } else {
                val minOk = filterState.minAmountValue?.let { tx.amount >= it } ?: true
                val maxOk = filterState.maxAmountValue?.let { tx.amount <= it } ?: true
                val recOk = !filterState.recurringOnlyFilter || tx.recurringSourceId != null
                val hvOk = !filterState.highValueOnlyFilter || tx.amount >= highValueThreshold
                minOk && maxOk && recOk && hvOk
            }

            matchesQuery && matchesType && matchesCategory && matchesPaymentMethod && matchesDate && matchesProFilters
        }.let { list ->
            when (filterState.sortOrder) {
                TxSortOrder.NEWEST -> list.sortedWith(compareByDescending<TransactionEntity> { it.dateMillis }.thenByDescending { it.id })
                TxSortOrder.OLDEST -> list.sortedWith(compareBy<TransactionEntity> { it.dateMillis }.thenBy { it.id })
                TxSortOrder.HIGHEST -> list.sortedByDescending { it.amount }
                TxSortOrder.LOWEST -> list.sortedBy { it.amount }
            }
        }
    }
}

data class MoneyFlowUiState(
    val isLoading: Boolean = false,
    val isOnboardingRequired: Boolean = false,
    val errorMessage: String? = null,
    val selectedYearMonth: String = FinanceFormatters.currentYearMonth(),
    val reportsAllTime: Boolean = false,
    val settings: UserSettingsEntity = UserSettingsEntity(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList(),
    val financialGoals: List<FinancialGoalEntity> = emptyList(),
    val expenseCategories: List<CategoryEntity> = DefaultCategories.expenseCategories,
    val incomeCategories: List<CategoryEntity> = DefaultCategories.incomeCategories,
    val filterState: FilterState = FilterState(),
    // Core Dashboard & Report Calculations
    val currentBalance: Double = 0.0,
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val overallSavings: Double = 0.0,
    val thisMonthIncome: Double = 0.0,
    val thisMonthSpending: Double = 0.0,
    val thisMonthSavings: Double = 0.0,
    // Detailed Monthly Summary
    val monthlySummary: MonthlySummaryMetrics = MonthlySummaryMetrics(),
    // Budgets for selectedYearMonth
    val overallMonthlyBudget: BudgetStatusItem? = null,
    val categoryBudgets: List<BudgetStatusItem> = emptyList(),
    val monthlyCategorySpending: List<CategorySpendSummary> = emptyList(),
    // Reports for selectedYearMonth (or All Time)
    val reportIncome: Double = 0.0,
    val reportExpenses: Double = 0.0,
    val reportSavings: Double = 0.0,
    val reportCategorySpending: List<CategorySpendSummary> = emptyList(),
    val sixMonthTrend: List<MonthlyTrendPoint> = emptyList(),
    // Step 4 MoneyFlow Pro Analytics
    val proFinancialInsights: ProFinancialInsights = ProFinancialInsights(),
    val extendedReportAnalytics: ExtendedReportAnalytics = ExtendedReportAnalytics(),
    val filteredTransactionAnalysis: FilteredTransactionAnalysis = FilteredTransactionAnalysis(),
    val goalProAnalyticsMap: Map<Long, GoalProAnalytics> = emptyMap(),
    val recurringProInsights: RecurringProInsights = RecurringProInsights(),
    val recurringCashflowSummary: RecurringCashflowSummary = RecurringCashflowSummary(),
    val upcomingRecurringReminders: List<UpcomingRecurringReminder> = emptyList(),
    val pendingRestorePayload: BackupPayload? = null,
    val monetizationConfig: MonetizationConfig = MonetizationConfig(),
    val snackbarMessage: String? = null
) {
    val proTransactionAnalysis: FilteredTransactionAnalysis
        get() = filteredTransactionAnalysis

    val proGoalPaceAnalytics: List<GoalProAnalytics>
        get() = goalProAnalyticsMap.values.toList()

    val proRecurringInsights: RecurringProInsights
        get() = recurringProInsights
}

class MoneyFlowViewModel(
    private val repository: MoneyFlowRepository,
    private val notificationHelper: MoneyFlowNotificationHelper? = null,
    private val adController: AdController = DefaultMonetizationController()
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(FinanceFormatters.currentYearMonth())
    private val _reportsAllTime = MutableStateFlow(false)
    private val _filterState = MutableStateFlow(FilterState())
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _pendingRestorePayload = MutableStateFlow<BackupPayload?>(null)

    private var lastSubmissionTimestamp = 0L

    init {
        initializeAndProcessRecurring()
        observeTemporaryProCountdown()
    }

    private fun observeTemporaryProCountdown() {
        viewModelScope.launch {
            adController.config
                .map { it.temporaryProActive to it.temporaryProExpiresAt }
                .distinctUntilChanged()
                .collectLatest { (isActive, expiresAt) ->
                    if (isActive && expiresAt > 0L) {
                        while (true) {
                            delay(1_000L)
                            val expiredNow = adController.tickTemporaryProCountdown()
                            if (expiredNow) {
                                repository.updateSettings {
                                    it.copy(
                                        rewardedAdsWatchedCount = 0,
                                        temporaryProExpiresAtMillis = 0L
                                    )
                                }
                                _snackbarMessage.value =
                                    "Your 10-minute MoneyFlow Pro session has ended. Watch 4 ads anytime to unlock again."
                                break
                            }
                        }
                    }
                }
        }
    }

    fun refreshTemporaryProStatus(nowMillis: Long = System.currentTimeMillis()) {
        val expiredNow = adController.tickTemporaryProCountdown(nowMillis)
        if (expiredNow) {
            viewModelScope.launch {
                repository.updateSettings {
                    it.copy(
                        rewardedAdsWatchedCount = 0,
                        temporaryProExpiresAtMillis = 0L
                    )
                }
            }
        }
    }

    fun initializeAndProcessRecurring() {
        viewModelScope.launch {
            runCatching {
                repository.ensureDefaultsInitialized()
                val currentSettings = repository.userSettings.first()
                val expiredOnRestart = adController.restoreTemporaryProState(
                    savedAdsWatchedCount = currentSettings.rewardedAdsWatchedCount,
                    savedExpiresAtMillis = currentSettings.temporaryProExpiresAtMillis
                )
                if (expiredOnRestart) {
                    repository.updateSettings {
                        it.copy(
                            rewardedAdsWatchedCount = 0,
                            temporaryProExpiresAtMillis = 0L
                        )
                    }
                }
                val checkResult = repository.runAutomatedRecurringCheck(notificationHelper)
                if (checkResult.recordedTransactions.isNotEmpty()) {
                    _snackbarMessage.value = "${checkResult.recordedTransactions.size} due recurring transaction(s) automatically recorded"
                }
            }.onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Failed to initialize database."
            }
        }
    }

    private data class CoreDataTuple(
        val transactions: List<TransactionEntity>,
        val categories: List<CategoryEntity>,
        val budgets: List<BudgetEntity>,
        val recurring: List<RecurringTransactionEntity>,
        val goals: List<FinancialGoalEntity>,
        val settings: UserSettingsEntity
    )

    private val coreDataFlow = combine(
        combine(
            repository.allTransactions,
            repository.allCategories,
            repository.allBudgets
        ) { txs, cats, budgets -> Triple(txs, cats, budgets) },
        combine(
            repository.allRecurringTransactions,
            repository.allGoals,
            repository.userSettings
        ) { rec, goals, settings -> Triple(rec, goals, settings) }
    ) { first, second ->
        CoreDataTuple(
            transactions = first.first,
            categories = first.second,
            budgets = first.third,
            recurring = second.first,
            goals = second.second,
            settings = second.third
        )
    }

    private data class UiControlTuple(
        val yearMonth: String,
        val reportsAllTime: Boolean,
        val filterState: FilterState,
        val snackbar: String?,
        val errorMsg: String?,
        val pendingRestore: BackupPayload?,
        val monetization: MonetizationConfig
    )

    private val uiControlFlow = combine(
        combine(
            _selectedYearMonth,
            _reportsAllTime,
            _filterState,
            _snackbarMessage
        ) { ym, allTime, filter, snack ->
            listOf(ym, allTime, filter, snack)
        },
        combine(
            _errorMessage,
            _pendingRestorePayload,
            adController.config
        ) { err, restore, mon ->
            Triple(err, restore, mon)
        }
    ) { first, second ->
        UiControlTuple(
            yearMonth = first[0] as String,
            reportsAllTime = first[1] as Boolean,
            filterState = first[2] as FilterState,
            snackbar = first[3] as String?,
            errorMsg = second.first,
            pendingRestore = second.second,
            monetization = second.third
        )
    }

    val uiState: StateFlow<MoneyFlowUiState> = combine(
        coreDataFlow,
        uiControlFlow
    ) { core, control ->
        val allTxs = core.transactions
        val allCats = core.categories.ifEmpty { DefaultCategories.allDefaults }
        val expenseCats = allCats.filter { it.type == TransactionType.EXPENSE.name }
        val incomeCats = allCats.filter { it.type == TransactionType.INCOME.name }
        val categoryMap = allCats.associateBy { it.name }
        val currencyCode = core.settings.currencyCode

        val totalInc = allTxs
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { it.amount }
        val totalExp = allTxs
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { it.amount }
        val balance = totalInc - totalExp

        val monthTxs = allTxs.filter { it.yearMonth == control.yearMonth }
        val monthIncomeTxs = monthTxs.filter { it.type == TransactionType.INCOME.name }
        val monthExpenseTxs = monthTxs.filter { it.type == TransactionType.EXPENSE.name }
        val monthIncome = monthIncomeTxs.sumOf { it.amount }
        val monthExpense = monthExpenseTxs.sumOf { it.amount }
        val monthSavings = monthIncome - monthExpense

        // Previous month comparison for Monthly Financial Summary
        val prevYm = FinanceFormatters.shiftYearMonth(control.yearMonth, -1)
        val prevMonthTxs = allTxs.filter { it.yearMonth == prevYm }
        val prevIncome = prevMonthTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
        val prevExpense = prevMonthTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
        val prevSavings = prevIncome - prevExpense

        // Filter & Sort Transactions (including multi-category, custom date range, payment method, and Pro filters)
        val now = System.currentTimeMillis()
        val proTxToolsUnlocked = control.monetization.isFeatureUnlocked(ProFeature.ADVANCED_TRANSACTION_TOOLS)
        val avgTxAmountOverall = if (allTxs.isNotEmpty()) allTxs.sumOf { it.amount } / allTxs.size.toDouble() else 0.0
        val highValueThreshold = (avgTxAmountOverall * 1.5).coerceAtLeast(100.0)

        val filtered = TransactionFilterEngine.filterAndSort(
            transactions = allTxs,
            filterState = control.filterState,
            selectedYearMonth = control.yearMonth,
            currencyCode = currencyCode,
            proTxToolsUnlocked = proTxToolsUnlocked,
            highValueThreshold = highValueThreshold,
            nowMillis = now
        )

        // Budgets for selectedYearMonth
        val monthBudgets = core.budgets.filter { it.yearMonth == control.yearMonth }
        val overallBudgetEntity = monthBudgets.firstOrNull { it.categoryName == "OVERALL" }
        val overallBudgetStatus = overallBudgetEntity?.let { b ->
            BudgetStatusItem(
                budgetId = b.id,
                yearMonth = b.yearMonth,
                categoryName = "OVERALL",
                iconKey = "wallet",
                colorHex = 0xFF0A6851,
                limitAmount = b.limitAmount,
                spentAmount = monthExpense,
                warningThresholdPercent = b.warningThresholdPercent
            )
        }

        val categoryBudgetStatuses = monthBudgets
            .filter { it.categoryName != "OVERALL" }
            .map { b ->
                val cat = categoryMap[b.categoryName]
                val spentInCat = monthExpenseTxs
                    .filter { it.categoryName.equals(b.categoryName, ignoreCase = true) }
                    .sumOf { it.amount }
                BudgetStatusItem(
                    budgetId = b.id,
                    yearMonth = b.yearMonth,
                    categoryName = b.categoryName,
                    iconKey = cat?.iconKey ?: "other",
                    colorHex = cat?.colorHex ?: 0xFF64748B,
                    limitAmount = b.limitAmount,
                    spentAmount = spentInCat,
                    warningThresholdPercent = b.warningThresholdPercent
                )
            }
            .sortedByDescending { it.usagePercent }

        // Dispatch local budget warnings if enabled and not yet notified
        if (overallBudgetStatus != null && (overallBudgetStatus.isNearLimit || overallBudgetStatus.isExceeded)) {
            val stateTag = if (overallBudgetStatus.isExceeded) "exceeded" else "near"
            notificationHelper?.notifyBudgetWarningIfNeeded(
                uniqueKey = "${overallBudgetStatus.yearMonth}_OVERALL_$stateTag",
                title = if (overallBudgetStatus.isExceeded) "Monthly Budget Exceeded" else "Approaching Monthly Budget",
                message = if (overallBudgetStatus.isExceeded) {
                    "You have spent ${FinanceFormatters.formatCurrency(overallBudgetStatus.spentAmount, currencyCode)} of your ${
                        FinanceFormatters.formatCurrency(overallBudgetStatus.limitAmount, currencyCode)
                    } monthly limit."
                } else {
                    "You have used ${overallBudgetStatus.usagePercent.toInt()}% of your monthly budget."
                },
                enabledInSettings = core.settings.budgetAlertsEnabled
            )
        }

        // Monthly Category Breakdown (always computed for Monthly Summary + Home)
        val monthExpenseByCategory = monthExpenseTxs
            .groupBy { it.categoryName }
            .map { (catName, txs) ->
                val sum = txs.sumOf { it.amount }
                val first = txs.first()
                val pct = if (monthExpense > 0.0) ((sum / monthExpense) * 100.0).toFloat() else 0f
                CategorySpendSummary(
                    categoryName = catName,
                    iconKey = first.categoryIcon,
                    colorHex = first.categoryColorHex,
                    amount = sum,
                    percentage = pct,
                    transactionCount = txs.size
                )
            }
            .sortedByDescending { it.amount }

        // Reports Calculations (Selected Month or All Time)
        val reportSourceTxs = if (control.reportsAllTime) allTxs else monthTxs
        val repIncome = reportSourceTxs
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { it.amount }
        val repExpense = reportSourceTxs
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { it.amount }
        val repSavings = repIncome - repExpense

        val expenseByCategory = if (control.reportsAllTime) {
            reportSourceTxs
                .filter { it.type == TransactionType.EXPENSE.name }
                .groupBy { it.categoryName }
                .map { (catName, txs) ->
                    val sum = txs.sumOf { it.amount }
                    val first = txs.first()
                    val pct = if (repExpense > 0.0) ((sum / repExpense) * 100.0).toFloat() else 0f
                    CategorySpendSummary(
                        categoryName = catName,
                        iconKey = first.categoryIcon,
                        colorHex = first.categoryColorHex,
                        amount = sum,
                        percentage = pct,
                        transactionCount = txs.size
                    )
                }
                .sortedByDescending { it.amount }
        } else {
            monthExpenseByCategory
        }

        val monthlySummary = MonthlySummaryMetrics(
            yearMonth = control.yearMonth,
            previousYearMonth = prevYm,
            totalIncome = monthIncome,
            totalExpenses = monthExpense,
            netSavings = monthSavings,
            savingsRatePercent = if (monthIncome > 0.0) ((monthSavings / monthIncome) * 100.0).toFloat() else 0f,
            budgetLimit = overallBudgetStatus?.limitAmount,
            budgetUsagePercent = overallBudgetStatus?.usagePercent,
            budgetRemaining = overallBudgetStatus?.remainingAmount,
            topSpendingCategory = monthExpenseByCategory.firstOrNull(),
            totalTransactionCount = monthTxs.size,
            incomeTransactionCount = monthIncomeTxs.size,
            expenseTransactionCount = monthExpenseTxs.size,
            previousMonthIncome = prevIncome,
            previousMonthExpenses = prevExpense,
            previousMonthSavings = prevSavings,
            incomeDeltaAmount = monthIncome - prevIncome,
            incomeDeltaPercent = if (prevIncome > 0.0) (((monthIncome - prevIncome) / prevIncome) * 100.0).toFloat() else null,
            expenseDeltaAmount = monthExpense - prevExpense,
            expenseDeltaPercent = if (prevExpense > 0.0) (((monthExpense - prevExpense) / prevExpense) * 100.0).toFloat() else null,
            savingsDeltaAmount = monthSavings - prevSavings
        )

        val trendMonths = FinanceFormatters.lastSixYearMonths(control.yearMonth)
        val trendPoints = trendMonths.map { ym ->
            val ymTxs = allTxs.filter { it.yearMonth == ym }
            MonthlyTrendPoint(
                yearMonth = ym,
                shortLabel = FinanceFormatters.formatShortMonth(ym),
                income = ymTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount },
                expense = ymTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
            )
        }

        val proFinancialInsights = ProAnalyticsCalculator.computeFinancialInsights(
            selectedYearMonth = control.yearMonth,
            allTransactions = allTxs,
            monthTransactions = monthTxs,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            overallBudget = overallBudgetStatus,
            nowMillis = now
        )

        val extendedReportAnalytics = ProAnalyticsCalculator.computeExtendedReportAnalytics(
            reportTransactions = reportSourceTxs,
            sixMonthTrend = trendPoints,
            currentMonthExpense = monthExpense
        )

        val filteredTransactionAnalysis = ProAnalyticsCalculator.computeFilteredTransactionAnalysis(
            filteredTransactions = filtered,
            highValueThreshold = highValueThreshold
        )

        val goalProAnalyticsMap = ProAnalyticsCalculator.computeGoalAnalytics(
            goals = core.goals,
            nowMillis = now
        )

        val recurringProInsights = ProAnalyticsCalculator.computeRecurringInsights(
            recurringTransactions = core.recurring,
            thisMonthIncome = monthIncome,
            nowMillis = now
        )

        val recurringCashflowSummary = RecurringReminderEngine.computeCashflowSummary(
            rules = core.recurring,
            nowMillis = now
        )

        val upcomingRecurringReminders = RecurringReminderEngine.findDueSoonForDisplay(
            rules = core.recurring,
            windowDays = 7,
            nowMillis = now
        )

        MoneyFlowUiState(
            isLoading = false,
            isOnboardingRequired = core.settings.isOnboardingRequired,
            errorMessage = control.errorMsg,
            selectedYearMonth = control.yearMonth,
            reportsAllTime = control.reportsAllTime,
            settings = core.settings,
            allTransactions = allTxs,
            filteredTransactions = filtered,
            recentTransactions = allTxs.take(6),
            recurringTransactions = core.recurring,
            financialGoals = core.goals,
            expenseCategories = expenseCats,
            incomeCategories = incomeCats,
            filterState = control.filterState,
            currentBalance = balance,
            totalIncome = totalInc,
            totalExpenses = totalExp,
            overallSavings = balance,
            thisMonthIncome = monthIncome,
            thisMonthSpending = monthExpense,
            thisMonthSavings = monthSavings,
            monthlySummary = monthlySummary,
            overallMonthlyBudget = overallBudgetStatus,
            categoryBudgets = categoryBudgetStatuses,
            monthlyCategorySpending = monthExpenseByCategory,
            reportIncome = repIncome,
            reportExpenses = repExpense,
            reportSavings = repSavings,
            reportCategorySpending = expenseByCategory,
            sixMonthTrend = trendPoints,
            proFinancialInsights = proFinancialInsights,
            extendedReportAnalytics = extendedReportAnalytics,
            filteredTransactionAnalysis = filteredTransactionAnalysis,
            goalProAnalyticsMap = goalProAnalyticsMap,
            recurringProInsights = recurringProInsights,
            recurringCashflowSummary = recurringCashflowSummary,
            upcomingRecurringReminders = upcomingRecurringReminders,
            pendingRestorePayload = control.pendingRestore,
            monetizationConfig = control.monetization,
            snackbarMessage = control.snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MoneyFlowUiState(isLoading = true)
    )

    fun clearError() {
        _errorMessage.value = null
    }

    // Month Navigation
    fun changeMonth(delta: Int) {
        _selectedYearMonth.value = FinanceFormatters.shiftYearMonth(_selectedYearMonth.value, delta)
    }

    fun selectCurrentMonth() {
        _selectedYearMonth.value = FinanceFormatters.currentYearMonth()
    }

    fun setReportsAllTime(allTime: Boolean) {
        _reportsAllTime.value = allTime
    }

    // Filter & Search Actions
    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updateTypeFilter(filter: TxTypeFilter) {
        _filterState.value = _filterState.value.copy(typeFilter = filter)
    }

    fun updateCategoryFilter(categoryName: String) {
        val nextSet = if (categoryName == "ALL" || categoryName.isBlank()) emptySet() else setOf(categoryName)
        _filterState.value = _filterState.value.copy(
            categoryFilter = if (nextSet.isEmpty()) "ALL" else categoryName,
            selectedCategories = nextSet
        )
    }

    fun toggleCategoryFilter(categoryName: String) {
        val current = _filterState.value.effectiveSelectedCategories.toMutableSet()
        val existingMatch = current.firstOrNull { it.equals(categoryName, ignoreCase = true) }
        if (existingMatch != null) {
            current.remove(existingMatch)
        } else {
            current.add(categoryName)
        }
        updateSelectedCategories(current)
    }

    fun updateSelectedCategories(categories: Set<String>) {
        val cleaned = categories.filter { it.isNotBlank() && it != "ALL" }.toSet()
        _filterState.value = _filterState.value.copy(
            categoryFilter = when {
                cleaned.isEmpty() -> "ALL"
                cleaned.size == 1 -> cleaned.first()
                else -> "ALL"
            },
            selectedCategories = cleaned
        )
    }

    fun updatePaymentMethodFilter(paymentMethod: String) {
        _filterState.value = _filterState.value.copy(paymentMethodFilter = paymentMethod)
    }

    fun updateDateFilter(filter: TxDateFilter) {
        _filterState.value = _filterState.value.copy(dateFilter = filter)
    }

    fun updateCustomDateRange(startUtcMillis: Long?, endUtcMillis: Long?) {
        if (startUtcMillis == null) return
        val startLocal = TransactionFilterEngine.normalizePickerUtcDateToLocalStartOfDay(startUtcMillis)
        val endLocal = TransactionFilterEngine.localEndOfDay(
            TransactionFilterEngine.normalizePickerUtcDateToLocalStartOfDay(endUtcMillis ?: startUtcMillis)
        )
        _filterState.value = _filterState.value.copy(
            dateFilter = TxDateFilter.CUSTOM_RANGE,
            customStartDateMillis = minOf(startLocal, endLocal),
            customEndDateMillis = maxOf(startLocal, endLocal)
        )
    }

    fun updateSortOrder(order: TxSortOrder) {
        _filterState.value = _filterState.value.copy(sortOrder = order)
    }

    fun updateMinAmountFilter(value: String) {
        _filterState.value = _filterState.value.copy(minAmountFilter = value)
    }

    fun updateMaxAmountFilter(value: String) {
        _filterState.value = _filterState.value.copy(maxAmountFilter = value)
    }

    fun updateAmountRangeFilter(minAmount: Double?, maxAmount: Double?) {
        _filterState.value = _filterState.value.copy(
            minAmountFilter = minAmount?.toString() ?: "",
            maxAmountFilter = maxAmount?.toString() ?: ""
        )
    }

    fun toggleRecurringOnlyFilter(enabled: Boolean) {
        _filterState.value = _filterState.value.copy(recurringOnlyFilter = enabled)
    }

    fun updateRecurringOnlyFilter(enabled: Boolean) {
        toggleRecurringOnlyFilter(enabled)
    }

    fun toggleHighValueOnlyFilter(enabled: Boolean) {
        _filterState.value = _filterState.value.copy(highValueOnlyFilter = enabled)
    }

    fun updateHighValueOnlyFilter(enabled: Boolean) {
        toggleHighValueOnlyFilter(enabled)
    }

    fun resetFilters() {
        _filterState.value = FilterState()
    }

    // Transaction CRUD
    fun saveTransaction(
        editingId: Long?,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        dateMillis: Long,
        note: String,
        paymentMethod: String,
        onComplete: () -> Unit = {}
    ) {
        val now = System.currentTimeMillis()
        if (now - lastSubmissionTimestamp < 450L) {
            return
        }
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            _snackbarMessage.value = "Amount must be greater than zero."
            return
        }
        lastSubmissionTimestamp = now

        viewModelScope.launch {
            runCatching {
                repository.saveTransaction(
                    editingId = editingId,
                    amount = amount,
                    type = type,
                    category = category,
                    dateMillis = dateMillis,
                    note = note,
                    paymentMethod = paymentMethod
                )
                _selectedYearMonth.value = FinanceFormatters.toYearMonth(dateMillis)
                adController.recordInterstitialActionTrigger()
                _snackbarMessage.value = if (editingId != null && editingId > 0L) {
                    "Transaction updated"
                } else {
                    "${type.label} saved"
                }
                onComplete()
            }.onFailure { e ->
                _snackbarMessage.value = "Could not save transaction: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _snackbarMessage.value = "Transaction deleted"
        }
    }

    // Recurring Transactions Actions
    fun saveRecurringTransaction(
        editingId: Long?,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        paymentMethod: String,
        note: String,
        frequency: RecurringFrequency,
        startDateMillis: Long,
        isEnabled: Boolean = true,
        reminderDaysBefore: Int = 1,
        autoRecordEnabled: Boolean = true,
        onComplete: () -> Unit = {}
    ) {
        if (amount <= 0.0 || amount.isNaN()) {
            _snackbarMessage.value = "Recurring amount must be greater than zero."
            return
        }
        viewModelScope.launch {
            runCatching {
                val generated = repository.saveRecurringTransaction(
                    editingId = editingId,
                    amount = amount,
                    type = type,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    frequency = frequency,
                    startDateMillis = startDateMillis,
                    isEnabled = isEnabled,
                    reminderDaysBefore = reminderDaysBefore,
                    autoRecordEnabled = autoRecordEnabled
                )
                val settings = uiState.value.settings
                if (generated.isNotEmpty()) {
                    notificationHelper?.notifyRecurringProcessed(
                        uniqueKey = "rec_${generated.first().id}",
                        title = "Recurring ${type.label} Recorded",
                        message = "${category.name}: ${
                            FinanceFormatters.formatCurrency(amount, settings.currencyCode)
                        } was automatically added.",
                        enabledInSettings = settings.recurringAlertsEnabled
                    )
                }
                repository.runAutomatedRecurringCheck(notificationHelper)
                _snackbarMessage.value = if (editingId != null && editingId > 0L) {
                    "Recurring schedule updated"
                } else {
                    "Recurring ${type.label.lowercase()} created"
                }
                adController.recordInterstitialActionTrigger()
                onComplete()
            }.onFailure { e ->
                _snackbarMessage.value = "Failed to save recurring transaction: ${e.localizedMessage}"
            }
        }
    }

    fun toggleRecurringEnabled(item: RecurringTransactionEntity, enabled: Boolean) {
        viewModelScope.launch {
            val generated = repository.toggleRecurringEnabled(item, enabled)
            if (enabled) {
                repository.runAutomatedRecurringCheck(notificationHelper)
            }
            _snackbarMessage.value = if (enabled) {
                if (generated.isNotEmpty()) "Recurring rule enabled & ${generated.size} due item(s) recorded"
                else "Recurring rule enabled"
            } else {
                "Recurring rule paused"
            }
        }
    }

    fun recordRecurringOccurrenceNow(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            runCatching {
                val tx = repository.recordRecurringOccurrenceNow(item)
                val settings = uiState.value.settings
                val title = item.note.ifBlank { item.categoryName }
                if (tx != null) {
                    notificationHelper?.notifyRecurringProcessed(
                        uniqueKey = "manual_${tx.id}",
                        title = "Recurring ${if (item.type == TransactionType.INCOME.name) "Income" else "Bill"} Recorded",
                        message = "$title (${FinanceFormatters.formatCurrency(item.amount, settings.currencyCode)}) recorded & schedule advanced.",
                        enabledInSettings = settings.recurringAlertsEnabled
                    )
                    _snackbarMessage.value = "'$title' recorded and next due date updated"
                } else {
                    _snackbarMessage.value = "'$title' was already recorded for this cycle; moved to next cycle"
                }
                adController.recordInterstitialActionTrigger()
            }.onFailure { e ->
                _snackbarMessage.value = "Could not record recurring entry: ${e.localizedMessage}"
            }
        }
    }

    fun deleteRecurringTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringTransaction(id)
            _snackbarMessage.value = "Recurring transaction deleted"
        }
    }

    fun processDueRecurringNow() {
        viewModelScope.launch {
            val result = repository.runAutomatedRecurringCheck(notificationHelper)
            val generated = result.recordedTransactions
            val upcoming = result.upcomingReminders
            _snackbarMessage.value = when {
                generated.isNotEmpty() && upcoming.isNotEmpty() ->
                    "${generated.size} due item(s) recorded • ${upcoming.size} upcoming reminder(s) checked"
                generated.isNotEmpty() ->
                    "${generated.size} due recurring transaction(s) recorded"
                upcoming.isNotEmpty() ->
                    "${upcoming.size} upcoming bill/subscription reminder(s) active"
                else ->
                    "All recurring schedules are up to date"
            }
        }
    }

    // Financial Goals Actions
    fun saveFinancialGoal(
        editingId: Long?,
        name: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        iconKey: String,
        colorHex: Long,
        note: String,
        onComplete: () -> Unit = {}
    ) {
        if (name.isBlank()) {
            _snackbarMessage.value = "Please enter a goal name."
            return
        }
        if (targetAmount <= 0.0 || targetAmount.isNaN()) {
            _snackbarMessage.value = "Target amount must be greater than zero."
            return
        }
        if (savedAmount < 0.0 || savedAmount.isNaN()) {
            _snackbarMessage.value = "Saved amount cannot be negative."
            return
        }
        val isNewGoal = editingId == null || editingId <= 0L
        if (isNewGoal && !adController.config.value.canCreateSavingsGoal(uiState.value.financialGoals.size)) {
            _snackbarMessage.value = "Free tier includes up to ${PremiumAccessGate.FREE_TIER_MAX_SAVINGS_GOALS} active savings goals. Upgrade to MoneyFlow Pro for unlimited goals."
            return
        }
        viewModelScope.launch {
            val savedGoal = repository.saveFinancialGoal(
                editingId = editingId,
                name = name,
                targetAmount = targetAmount,
                savedAmount = savedAmount,
                targetDateMillis = targetDateMillis,
                iconKey = iconKey,
                colorHex = colorHex,
                note = note
            )
            if (savedGoal.isCompleted) {
                val settings = uiState.value.settings
                notificationHelper?.notifyGoalMilestone(
                    uniqueKey = "goal_complete_${savedGoal.id}",
                    title = "Savings Goal Reached!",
                    message = "Congratulations! You reached your '${savedGoal.name}' goal of ${
                        FinanceFormatters.formatCurrency(savedGoal.targetAmount, settings.currencyCode)
                    }.",
                    enabledInSettings = settings.goalRemindersEnabled
                )
            }
            _snackbarMessage.value = if (editingId != null && editingId > 0L) {
                "Goal updated"
            } else {
                "Savings goal '${savedGoal.name}' created"
            }
            adController.recordInterstitialActionTrigger()
            onComplete()
        }
    }

    fun depositOrWithdrawGoal(goalId: Long, deltaAmount: Double) {
        viewModelScope.launch {
            val updated = repository.adjustGoalSavedAmount(goalId, deltaAmount)
            if (updated != null) {
                val settings = uiState.value.settings
                if (updated.isCompleted && deltaAmount > 0) {
                    notificationHelper?.notifyGoalMilestone(
                        uniqueKey = "goal_complete_${updated.id}",
                        title = "Savings Goal Completed!",
                        message = "You've reached 100% of your '${updated.name}' target!",
                        enabledInSettings = settings.goalRemindersEnabled
                    )
                }
                _snackbarMessage.value = if (deltaAmount >= 0) {
                    "Added ${FinanceFormatters.formatCurrency(deltaAmount, settings.currencyCode)} to ${updated.name}"
                } else {
                    "Withdrew ${FinanceFormatters.formatCurrency(kotlin.math.abs(deltaAmount), settings.currencyCode)} from ${updated.name}"
                }
                adController.recordInterstitialActionTrigger()
            }
        }
    }

    fun deleteFinancialGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteFinancialGoal(goalId)
            _snackbarMessage.value = "Savings goal deleted"
        }
    }

    // Custom Category Creation
    fun createCustomCategory(
        name: String,
        type: TransactionType,
        iconKey: String,
        colorHex: Long,
        onCreated: (CategoryEntity) -> Unit = {}
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _snackbarMessage.value = "Category name cannot be empty."
            return
        }
        viewModelScope.launch {
            val created = repository.addCustomCategory(trimmed, type, iconKey, colorHex)
            _snackbarMessage.value = "Category '${created.name}' added"
            adController.recordInterstitialActionTrigger()
            onCreated(created)
        }
    }

    fun deleteCustomCategory(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomCategory(id)
            _snackbarMessage.value = "Custom category removed"
        }
    }

    // Budgets
    fun saveBudget(
        categoryName: String,
        limitAmount: Double,
        warningThresholdPercent: Int = 80
    ) {
        if (limitAmount <= 0.0 || limitAmount.isNaN()) {
            _snackbarMessage.value = "Budget limit must be greater than zero."
            return
        }
        viewModelScope.launch {
            repository.saveBudget(
                yearMonth = _selectedYearMonth.value,
                categoryName = categoryName,
                limitAmount = limitAmount,
                warningThresholdPercent = warningThresholdPercent.coerceIn(50, 100)
            )
            _snackbarMessage.value = if (categoryName == "OVERALL") {
                "Monthly budget updated"
            } else {
                "$categoryName budget saved"
            }
            adController.recordInterstitialActionTrigger()
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            repository.deleteBudget(budgetId)
            _snackbarMessage.value = "Budget removed"
        }
    }

    // Onboarding & Settings & Notifications
    fun saveOnboardingDraft(draftName: String, currencyCode: String) {
        viewModelScope.launch {
            repository.saveOnboardingDraft(draftName, currencyCode)
        }
    }

    fun completeOnboarding(profileName: String, currencyCode: String) {
        val validation = OnboardingValidator.validateName(profileName)
        if (!validation.isValid) {
            _snackbarMessage.value = validation.errorMessage ?: "Please enter a valid name."
            return
        }
        if (!SupportedCurrencies.isSupported(currencyCode)) {
            _snackbarMessage.value = "Please select a valid currency."
            return
        }
        viewModelScope.launch {
            repository.completeOnboarding(profileName, currencyCode)
        }
    }

    fun updateProfileName(name: String) {
        val validation = OnboardingValidator.validateName(name)
        if (!validation.isValid) {
            _snackbarMessage.value = validation.errorMessage ?: "Please enter a valid name."
            return
        }
        val clean = name.trim()
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    profileName = clean,
                    draftProfileName = "",
                    onboardingCompleted = true
                )
            }
            _snackbarMessage.value = "Profile updated"
        }
    }

    fun updateCurrency(currencyCode: String) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(currencyCode = currencyCode) }
            _snackbarMessage.value = "Currency changed to $currencyCode"
        }
    }

    fun updateThemeMode(themeMode: String) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(themeMode = themeMode) }
        }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(dynamicColorEnabled = enabled) }
        }
    }

    fun updateBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(budgetAlertsEnabled = enabled) }
        }
    }

    fun updateDailyReminder(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(dailyReminderEnabled = enabled) }
        }
    }

    fun updateRecurringAlerts(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(recurringAlertsEnabled = enabled) }
        }
    }

    fun updateGoalReminders(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(goalRemindersEnabled = enabled) }
        }
    }

    // Monetization, AdMob & Privacy Consent Actions
    fun preloadAdsIfNeeded(
        context: Context,
        preloadInterstitial: Boolean = true,
        preloadRewarded: Boolean = true
    ) {
        if (preloadInterstitial) {
            InterstitialAdManager.preloadIfEligible(context, adController)
        }
        if (preloadRewarded) {
            RewardedAdManager.preloadIfEligible(context, adController)
        }
    }

    fun setAdsEnabled(enabled: Boolean) {
        adController.setAdsEnabled(enabled)
        if (!enabled) {
            InterstitialAdManager.clearCachedAd()
            RewardedAdManager.clearCachedAd()
        }
        _snackbarMessage.value = if (enabled) "Ads enabled" else "Ads disabled"
    }

    fun setAdPersonalizationPreference(preference: AdPersonalizationPreference) {
        adController.setPersonalizationPreference(preference)
        _snackbarMessage.value = "Ad preference set to ${preference.label}"
    }

    fun setAdConsentStatus(status: AdConsentStatus) {
        adController.setConsentStatus(status)
        if (!status.canRequestAds) {
            InterstitialAdManager.clearCachedAd()
            RewardedAdManager.clearCachedAd()
        }
        _snackbarMessage.value = "Privacy consent updated: ${status.label}"
    }

    fun onMeaningfulNavigationWithOptionalInterstitial(
        activity: Activity?,
        onContinue: () -> Unit
    ) {
        InterstitialAdManager.onMeaningfulActionCompleted(
            activity = activity,
            adController = adController,
            onContinue = onContinue
        )
    }

    fun onNaturalNavigationTransitionWithOptionalInterstitial(
        activity: Activity?,
        onContinue: () -> Unit = {}
    ) {
        InterstitialAdManager.showOnNaturalTransitionIfEligible(
            activity = activity,
            adController = adController,
            onContinue = onContinue
        )
    }

    fun requestUserInitiatedRewardedUnlock(activity: Activity?) {
        RewardedAdManager.showRewardedAd(
            activity = activity,
            adController = adController,
            onRewardEarned = {
                persistCurrentRewardedProStateAndNotify()
            },
            onClosedWithoutReward = {
                _snackbarMessage.value =
                    "Ad closed early (${adController.config.value.rewardedProgressText}). Watch the full ad to earn progress."
            },
            onAdFailedOrUnavailable = { friendlyReason ->
                _snackbarMessage.value = friendlyReason
            }
        )
    }

    private fun persistCurrentRewardedProStateAndNotify() {
        val updated = adController.config.value
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    rewardedAdsWatchedCount = updated.rewardedAdsCompletedCount,
                    temporaryProExpiresAtMillis = updated.temporaryProExpiresAt
                )
            }
        }
        _snackbarMessage.value = if (updated.temporaryProActive) {
            "${updated.requiredRewardedAdsForPro}/${updated.requiredRewardedAdsForPro} Ads Completed! MoneyFlow Pro Active for 10 minutes (${updated.formattedRemainingTime} remaining)."
        } else {
            val remainingAds = (updated.requiredRewardedAdsForPro - updated.rewardedAdsCompletedCount).coerceAtLeast(1)
            "${updated.rewardedProgressText} — Watch $remainingAds more short ad(s) to unlock Pro for 10 minutes."
        }
    }

    fun shareProAuditReport(context: Context) {
        if (!adController.isFeatureUnlocked(ProFeature.ADVANCED_AUDIT_EXPORT)) {
            _snackbarMessage.value = "Executive Financial Audit Export is a MoneyFlow Pro feature."
            return
        }
        viewModelScope.launch {
            val report = repository.generateProAuditReport()
            val fileName = "MoneyFlow_Pro_Audit_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.txt"
            DataExportBackupManager.shareFileContent(
                context = context,
                fileName = fileName,
                mimeType = "text/plain",
                chooserTitle = "Export MoneyFlow Pro Financial Audit Report",
                content = report
            ).onFailure { e ->
                _snackbarMessage.value = "Unable to export audit report: ${e.localizedMessage}"
            }
        }
    }

    fun shareProFinancialAuditReport(context: Context) {
        shareProAuditReport(context)
    }

    // CSV Export & Backup / Restore
    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val csv = repository.generateTransactionsCsv()
            DataExportBackupManager.writeTextToUri(context, uri, csv)
                .onSuccess {
                    _snackbarMessage.value = "Transactions exported to CSV file"
                    InterstitialAdManager.onMeaningfulActionCompleted(
                        activity = context as? Activity,
                        adController = adController
                    )
                }
                .onFailure { e ->
                    _snackbarMessage.value = "CSV export failed: ${e.localizedMessage}"
                }
        }
    }

    fun shareTransactionsCsv(context: Context) {
        viewModelScope.launch {
            val csv = repository.generateTransactionsCsv()
            val fileName = "MoneyFlow_Transactions_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
            DataExportBackupManager.shareFileContent(
                context = context,
                fileName = fileName,
                mimeType = "text/csv",
                chooserTitle = "Export Transactions CSV",
                content = csv
            ).onSuccess {
                InterstitialAdManager.onMeaningfulActionCompleted(
                    activity = context as? Activity,
                    adController = adController
                )
            }.onFailure { e ->
                _snackbarMessage.value = "Unable to share CSV: ${e.localizedMessage}"
            }
        }
    }

    fun exportBudgetSummariesCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val csv = repository.generateBudgetSummariesCsv()
            DataExportBackupManager.writeTextToUri(context, uri, csv)
                .onSuccess {
                    _snackbarMessage.value = "Budget summaries exported to CSV file"
                    InterstitialAdManager.onMeaningfulActionCompleted(
                        activity = context as? Activity,
                        adController = adController
                    )
                }
                .onFailure { e ->
                    _snackbarMessage.value = "Budget CSV export failed: ${e.localizedMessage}"
                }
        }
    }

    fun shareBudgetSummariesCsv(context: Context) {
        viewModelScope.launch {
            val csv = repository.generateBudgetSummariesCsv()
            val fileName = "MoneyFlow_Budget_Summaries_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
            DataExportBackupManager.shareFileContent(
                context = context,
                fileName = fileName,
                mimeType = "text/csv",
                chooserTitle = "Export Budget Summaries CSV",
                content = csv
            ).onSuccess {
                InterstitialAdManager.onMeaningfulActionCompleted(
                    activity = context as? Activity,
                    adController = adController
                )
            }.onFailure { e ->
                _snackbarMessage.value = "Unable to share Budget CSV: ${e.localizedMessage}"
            }
        }
    }

    fun exportFullReportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val csv = repository.generateFullFinancialReportCsv()
            DataExportBackupManager.writeTextToUri(context, uri, csv)
                .onSuccess {
                    _snackbarMessage.value = "Transactions & budget report exported to CSV"
                    InterstitialAdManager.onMeaningfulActionCompleted(
                        activity = context as? Activity,
                        adController = adController
                    )
                }
                .onFailure { e ->
                    _snackbarMessage.value = "Report CSV export failed: ${e.localizedMessage}"
                }
        }
    }

    fun shareFullFinancialReportCsv(context: Context) {
        viewModelScope.launch {
            val csv = repository.generateFullFinancialReportCsv()
            val fileName = "MoneyFlow_Financial_Report_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.csv"
            DataExportBackupManager.shareFileContent(
                context = context,
                fileName = fileName,
                mimeType = "text/csv",
                chooserTitle = "Export Financial Report CSV",
                content = csv
            ).onSuccess {
                InterstitialAdManager.onMeaningfulActionCompleted(
                    activity = context as? Activity,
                    adController = adController
                )
            }.onFailure { e ->
                _snackbarMessage.value = "Unable to share Financial Report CSV: ${e.localizedMessage}"
            }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val json = repository.generateBackupJson()
            DataExportBackupManager.writeTextToUri(context, uri, json)
                .onSuccess {
                    _snackbarMessage.value = "Backup saved successfully"
                }
                .onFailure { e ->
                    _snackbarMessage.value = "Backup failed: ${e.localizedMessage}"
                }
        }
    }

    fun shareBackupJson(context: Context) {
        viewModelScope.launch {
            val json = repository.generateBackupJson()
            val fileName = "MoneyFlow_Backup_${FinanceFormatters.toIsoDate(System.currentTimeMillis())}.json"
            DataExportBackupManager.shareFileContent(
                context = context,
                fileName = fileName,
                mimeType = "application/json",
                chooserTitle = "Save or Share MoneyFlow Backup",
                content = json
            ).onFailure { e ->
                _snackbarMessage.value = "Unable to share backup: ${e.localizedMessage}"
            }
        }
    }

    fun inspectBackupFileForRestore(context: Context, uri: Uri) {
        viewModelScope.launch {
            DataExportBackupManager.readTextFromUri(context, uri)
                .onSuccess { rawJson ->
                    when (val result = DataExportBackupManager.validateAndParseBackupJson(rawJson)) {
                        is BackupValidationResult.Valid -> {
                            _pendingRestorePayload.value = result.payload
                        }
                        is BackupValidationResult.Invalid -> {
                            _snackbarMessage.value = result.reason
                        }
                    }
                }
                .onFailure { e ->
                    _snackbarMessage.value = "Could not read backup file: ${e.localizedMessage}"
                }
        }
    }

    fun cancelPendingRestore() {
        _pendingRestorePayload.value = null
    }

    fun confirmRestoreBackup(replaceExisting: Boolean) {
        val payload = _pendingRestorePayload.value ?: return
        _pendingRestorePayload.value = null
        viewModelScope.launch {
            runCatching {
                repository.restoreBackupPayload(payload, replaceExisting = replaceExisting)
                _snackbarMessage.value = if (replaceExisting) {
                    "Backup restored (replaced existing data)"
                } else {
                    "Backup merged with existing data"
                }
            }.onFailure { e ->
                _snackbarMessage.value = "Restore failed: ${e.localizedMessage}"
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllUserData()
            _snackbarMessage.value = "All user data cleared"
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }
}

class MoneyFlowViewModelFactory(
    private val repository: MoneyFlowRepository,
    private val notificationHelper: MoneyFlowNotificationHelper? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MoneyFlowViewModel::class.java)) {
            return MoneyFlowViewModel(repository, notificationHelper) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
