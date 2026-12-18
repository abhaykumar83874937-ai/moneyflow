package com.pushkar.moneyflow.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.ui.components.AddEditTransactionDialog
import com.pushkar.moneyflow.ui.components.ConfirmDeleteDialog
import com.pushkar.moneyflow.ui.components.LoadingStateBox
import com.pushkar.moneyflow.ui.components.TransactionDetailsDialog
import com.pushkar.moneyflow.ui.components.hasNotificationPermission
import com.pushkar.moneyflow.ui.screens.BudgetScreen
import com.pushkar.moneyflow.ui.screens.GoalsScreen
import com.pushkar.moneyflow.ui.screens.HomeScreen
import com.pushkar.moneyflow.ui.screens.MoneyFlowProScreen
import com.pushkar.moneyflow.ui.screens.MonthlySummaryScreen
import com.pushkar.moneyflow.ui.screens.OnboardingScreen
import com.pushkar.moneyflow.ui.screens.RecurringTransactionsScreen
import com.pushkar.moneyflow.ui.screens.ReportsScreen
import com.pushkar.moneyflow.ui.screens.SettingsScreen
import com.pushkar.moneyflow.ui.screens.TransactionsScreen
import com.pushkar.moneyflow.ui.theme.MoneyFlowTheme
import com.pushkar.moneyflow.util.RecurringReminderScheduler
import com.pushkar.moneyflow.viewmodel.MainTab
import com.pushkar.moneyflow.viewmodel.MoneyFlowViewModel
import com.pushkar.moneyflow.viewmodel.SecondaryDestination

@Composable
fun MoneyFlowApp(
    viewModel: MoneyFlowViewModel
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var secondaryDestination by remember { mutableStateOf(SecondaryDestination.NONE) }
    var notificationPermGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var hasRequestedStartupPermissions by rememberSaveable { mutableStateOf(false) }

    val startupPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPermGranted = granted || hasNotificationPermission(context)
    }

    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading && !hasRequestedStartupPermissions) {
            hasRequestedStartupPermissions = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission(context)) {
                startupPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTemporaryProStatus()
                notificationPermGranted = hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(
        uiState.isOnboardingRequired,
        uiState.settings.recurringAlertsEnabled,
        uiState.recurringTransactions,
        notificationPermGranted
    ) {
        val shouldSchedule = !uiState.isOnboardingRequired &&
            notificationPermGranted &&
            uiState.settings.recurringAlertsEnabled &&
            uiState.recurringTransactions.any { it.isEnabled }
        RecurringReminderScheduler.syncSchedule(context, enabled = shouldSchedule)
    }

    LaunchedEffect(
        uiState.isOnboardingRequired,
        uiState.monetizationConfig.shouldShowAds,
        uiState.monetizationConfig.completedActionsSinceLastInterstitial,
        currentTab,
        secondaryDestination
    ) {
        if (!uiState.isOnboardingRequired && uiState.monetizationConfig.shouldShowAds) {
            kotlinx.coroutines.delay(800L)
            val shouldPreloadInterstitial =
                uiState.monetizationConfig.completedActionsSinceLastInterstitial >= 1
            val shouldPreloadRewarded =
                secondaryDestination == SecondaryDestination.MONEYFLOW_PRO ||
                    currentTab == MainTab.REPORTS ||
                    currentTab == MainTab.SETTINGS
            viewModel.preloadAdsIfNeeded(
                context = context,
                preloadInterstitial = shouldPreloadInterstitial,
                preloadRewarded = shouldPreloadRewarded
            )
        }
    }

    // Shared Transaction Modal State
    var showTransactionDialog by remember { mutableStateOf(false) }
    var dialogInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var viewingTransactionDetails by remember { mutableStateOf<TransactionEntity?>(null) }
    var transactionToDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    if (!uiState.isOnboardingRequired) {
        if (secondaryDestination != SecondaryDestination.NONE) {
            BackHandler {
                secondaryDestination = SecondaryDestination.NONE
            }
        } else if (currentTab != MainTab.HOME) {
            BackHandler {
                currentTab = MainTab.HOME
            }
        }
    }

    MoneyFlowTheme(
        themeMode = uiState.settings.themeMode,
        dynamicColorEnabled = uiState.settings.dynamicColorEnabled
    ) {
        if (uiState.isLoading) {
            LoadingStateBox(modifier = Modifier.fillMaxSize())
            return@MoneyFlowTheme
        }

        if (uiState.isOnboardingRequired) {
            OnboardingScreen(
                initialDraftName = uiState.settings.draftProfileName.ifBlank { uiState.settings.profileName },
                initialCurrencyCode = uiState.settings.currencyCode,
                onDraftChanged = { draftName, currencyCode ->
                    viewModel.saveOnboardingDraft(draftName, currencyCode)
                },
                onCompleteOnboarding = { name, currencyCode ->
                    currentTab = MainTab.HOME
                    secondaryDestination = SecondaryDestination.NONE
                    viewModel.completeOnboarding(name, currencyCode)
                }
            )
            return@MoneyFlowTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 640.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (secondaryDestination == SecondaryDestination.NONE &&
                        (currentTab == MainTab.HOME || currentTab == MainTab.TRANSACTIONS)
                    ) {
                        FloatingActionButton(
                            onClick = {
                                editingTransaction = null
                                dialogInitialType = TransactionType.EXPENSE
                                showTransactionDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_transaction")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Transaction"
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!isExpandedScreen) {
                        NavigationBar(
                            modifier = Modifier.testTag("bottom_navigation_bar")
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab && secondaryDestination == SecondaryDestination.NONE
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity) {
                                            secondaryDestination = SecondaryDestination.NONE
                                            currentTab = tab
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpandedScreen) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("side_navigation_rail"),
                            header = {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = "MoneyFlow",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab && secondaryDestination == SecondaryDestination.NONE
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity) {
                                            secondaryDestination = SecondaryDestination.NONE
                                            currentTab = tab
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 840.dp)
                                .fillMaxSize()
                        ) {
                            when (secondaryDestination) {
                                SecondaryDestination.RECURRING_TRANSACTIONS -> {
                                    RecurringTransactionsScreen(
                                        uiState = uiState,
                                        onBack = { secondaryDestination = SecondaryDestination.NONE },
                                        onSaveRecurring = { id, amt, type, cat, method, note, freq, start, enabled, reminderDays, autoRecord ->
                                            viewModel.saveRecurringTransaction(
                                                editingId = id,
                                                amount = amt,
                                                type = type,
                                                category = cat,
                                                paymentMethod = method,
                                                note = note,
                                                frequency = freq,
                                                startDateMillis = start,
                                                isEnabled = enabled,
                                                reminderDaysBefore = reminderDays,
                                                autoRecordEnabled = autoRecord
                                            )
                                        },
                                        onToggleEnabled = viewModel::toggleRecurringEnabled,
                                        onRecordOccurrenceNow = viewModel::recordRecurringOccurrenceNow,
                                        onDeleteRecurring = viewModel::deleteRecurringTransaction,
                                        onProcessDueNow = viewModel::processDueRecurringNow,
                                        onToggleRecurringAlerts = viewModel::updateRecurringAlerts,
                                        onOpenProScreen = {
                                            secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                        }
                                    )
                                }

                                SecondaryDestination.FINANCIAL_GOALS -> {
                                    GoalsScreen(
                                        uiState = uiState,
                                        onBack = { secondaryDestination = SecondaryDestination.NONE },
                                        onSaveGoal = { id, name, target, saved, targetDate, iconKey, colorHex, note ->
                                            viewModel.saveFinancialGoal(
                                                editingId = id,
                                                name = name,
                                                targetAmount = target,
                                                savedAmount = saved,
                                                targetDateMillis = targetDate,
                                                iconKey = iconKey,
                                                colorHex = colorHex,
                                                note = note
                                            )
                                        },
                                        onAdjustGoalAmount = viewModel::depositOrWithdrawGoal,
                                        onDeleteGoal = viewModel::deleteFinancialGoal,
                                        onOpenProScreen = {
                                            secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                        }
                                    )
                                }

                                SecondaryDestination.MONTHLY_SUMMARY -> {
                                    MonthlySummaryScreen(
                                        uiState = uiState,
                                        onBack = { secondaryDestination = SecondaryDestination.NONE },
                                        onPreviousMonth = { viewModel.changeMonth(-1) },
                                        onNextMonth = { viewModel.changeMonth(1) },
                                        onResetMonth = { viewModel.selectCurrentMonth() }
                                    )
                                }

                                SecondaryDestination.MONEYFLOW_PRO -> {
                                    MoneyFlowProScreen(
                                        uiState = uiState,
                                        onBack = { secondaryDestination = SecondaryDestination.NONE },
                                        onWatchRewardedAd = {
                                            viewModel.requestUserInitiatedRewardedUnlock(activity)
                                        }
                                    )
                                }

                                SecondaryDestination.NONE -> {
                                    Crossfade(
                                        targetState = currentTab,
                                        label = "main_tab_crossfade",
                                        modifier = Modifier.fillMaxSize()
                                    ) { tab ->
                                        when (tab) {
                                            MainTab.HOME -> HomeScreen(
                                                uiState = uiState,
                                                onQuickAddExpense = {
                                                    editingTransaction = null
                                                    dialogInitialType = TransactionType.EXPENSE
                                                    showTransactionDialog = true
                                                },
                                                onQuickAddIncome = {
                                                    editingTransaction = null
                                                    dialogInitialType = TransactionType.INCOME
                                                    showTransactionDialog = true
                                                },
                                                onViewTransactionDetails = { tx ->
                                                    viewingTransactionDetails = tx
                                                },
                                                onEditTransaction = { tx ->
                                                    editingTransaction = tx
                                                    dialogInitialType = runCatching { TransactionType.valueOf(tx.type) }
                                                        .getOrDefault(TransactionType.EXPENSE)
                                                    showTransactionDialog = true
                                                },
                                                onDeleteTransaction = { tx ->
                                                    transactionToDelete = tx
                                                },
                                                onNavigateToTransactions = {
                                                    viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity) {
                                                        currentTab = MainTab.TRANSACTIONS
                                                    }
                                                },
                                                onNavigateToBudget = {
                                                    viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity) {
                                                        currentTab = MainTab.BUDGET
                                                    }
                                                },
                                                onNavigateToReports = {
                                                    viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity) {
                                                        currentTab = MainTab.REPORTS
                                                    }
                                                },
                                                onOpenGoals = {
                                                    secondaryDestination = SecondaryDestination.FINANCIAL_GOALS
                                                },
                                                onOpenRecurring = {
                                                    secondaryDestination = SecondaryDestination.RECURRING_TRANSACTIONS
                                                },
                                                onOpenMonthlySummary = {
                                                    viewModel.onMeaningfulNavigationWithOptionalInterstitial(activity) {
                                                        secondaryDestination = SecondaryDestination.MONTHLY_SUMMARY
                                                    }
                                                },
                                                onPreviousMonth = { viewModel.changeMonth(-1) },
                                                onNextMonth = { viewModel.changeMonth(1) },
                                                onResetMonth = { viewModel.selectCurrentMonth() },
                                                onRetryError = { viewModel.initializeAndProcessRecurring() },
                                                onDismissError = { viewModel.clearError() },
                                                onOpenProScreen = {
                                                    secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                                },
                                                onWatchRewardedAd = {
                                                    viewModel.requestUserInitiatedRewardedUnlock(activity)
                                                }
                                            )

                                            MainTab.TRANSACTIONS -> TransactionsScreen(
                                                uiState = uiState,
                                                onAddExpense = {
                                                    editingTransaction = null
                                                    dialogInitialType = TransactionType.EXPENSE
                                                    showTransactionDialog = true
                                                },
                                                onAddIncome = {
                                                    editingTransaction = null
                                                    dialogInitialType = TransactionType.INCOME
                                                    showTransactionDialog = true
                                                },
                                                onOpenRecurring = {
                                                    secondaryDestination = SecondaryDestination.RECURRING_TRANSACTIONS
                                                },
                                                onViewTransactionDetails = { tx ->
                                                    viewingTransactionDetails = tx
                                                },
                                                onEditTransaction = { tx ->
                                                    editingTransaction = tx
                                                    dialogInitialType = runCatching { TransactionType.valueOf(tx.type) }
                                                        .getOrDefault(TransactionType.EXPENSE)
                                                    showTransactionDialog = true
                                                },
                                                onDeleteTransaction = { tx ->
                                                    transactionToDelete = tx
                                                },
                                                onSearchQueryChange = viewModel::updateSearchQuery,
                                                onTypeFilterChange = viewModel::updateTypeFilter,
                                                onCategoryFilterChange = viewModel::updateCategoryFilter,
                                                onToggleCategoryFilter = viewModel::toggleCategoryFilter,
                                                onSelectedCategoriesChange = viewModel::updateSelectedCategories,
                                                onPaymentMethodFilterChange = viewModel::updatePaymentMethodFilter,
                                                onDateFilterChange = viewModel::updateDateFilter,
                                                onCustomDateRangeSelected = viewModel::updateCustomDateRange,
                                                onPreviousMonth = { viewModel.changeMonth(-1) },
                                                onNextMonth = { viewModel.changeMonth(1) },
                                                onResetMonth = { viewModel.selectCurrentMonth() },
                                                onSortOrderChange = viewModel::updateSortOrder,
                                                onResetFilters = viewModel::resetFilters,
                                                onMinAmountFilterChange = viewModel::updateMinAmountFilter,
                                                onMaxAmountFilterChange = viewModel::updateMaxAmountFilter,
                                                onRecurringOnlyFilterChange = viewModel::updateRecurringOnlyFilter,
                                                onHighValueOnlyFilterChange = viewModel::updateHighValueOnlyFilter,
                                                onOpenProScreen = {
                                                    secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                                }
                                            )

                                            MainTab.BUDGET -> BudgetScreen(
                                                uiState = uiState,
                                                onPreviousMonth = { viewModel.changeMonth(-1) },
                                                onNextMonth = { viewModel.changeMonth(1) },
                                                onResetMonth = { viewModel.selectCurrentMonth() },
                                                onSaveBudget = viewModel::saveBudget,
                                                onDeleteBudget = viewModel::deleteBudget,
                                                onExportBudgetCsvToUri = { uri ->
                                                    viewModel.exportBudgetSummariesCsvToUri(context, uri)
                                                },
                                                onShareBudgetCsv = {
                                                    viewModel.shareBudgetSummariesCsv(context)
                                                },
                                                onExportFullReportCsvToUri = { uri ->
                                                    viewModel.exportFullReportCsvToUri(context, uri)
                                                },
                                                onShareFullReportCsv = {
                                                    viewModel.shareFullFinancialReportCsv(context)
                                                }
                                            )

                                            MainTab.REPORTS -> ReportsScreen(
                                                uiState = uiState,
                                                onPreviousMonth = { viewModel.changeMonth(-1) },
                                                onNextMonth = { viewModel.changeMonth(1) },
                                                onResetMonth = { viewModel.selectCurrentMonth() },
                                                onToggleAllTime = viewModel::setReportsAllTime,
                                                onOpenMonthlySummary = {
                                                    viewModel.onMeaningfulNavigationWithOptionalInterstitial(activity) {
                                                        secondaryDestination = SecondaryDestination.MONTHLY_SUMMARY
                                                    }
                                                },
                                                onShareCsv = {
                                                    viewModel.shareTransactionsCsv(context)
                                                },
                                                onShareBudgetCsv = {
                                                    viewModel.shareBudgetSummariesCsv(context)
                                                },
                                                onShareFullReportCsv = {
                                                    viewModel.shareFullFinancialReportCsv(context)
                                                },
                                                onExportTransactionsCsvToUri = { uri ->
                                                    viewModel.exportCsvToUri(context, uri)
                                                },
                                                onExportBudgetCsvToUri = { uri ->
                                                    viewModel.exportBudgetSummariesCsvToUri(context, uri)
                                                },
                                                onExportFullReportCsvToUri = { uri ->
                                                    viewModel.exportFullReportCsvToUri(context, uri)
                                                },
                                                onRequestRewardedUnlock = {
                                                    viewModel.requestUserInitiatedRewardedUnlock(activity)
                                                },
                                                onOpenProScreen = {
                                                    secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                                },
                                                onShareProAuditReport = {
                                                    viewModel.shareProFinancialAuditReport(context)
                                                }
                                            )

                                            MainTab.SETTINGS -> SettingsScreen(
                                                uiState = uiState,
                                                onUpdateProfileName = viewModel::updateProfileName,
                                                onUpdateCurrency = viewModel::updateCurrency,
                                                onUpdateThemeMode = viewModel::updateThemeMode,
                                                onUpdateDynamicColor = viewModel::updateDynamicColor,
                                                onUpdateBudgetAlerts = viewModel::updateBudgetAlerts,
                                                onUpdateDailyReminder = viewModel::updateDailyReminder,
                                                onUpdateRecurringAlerts = viewModel::updateRecurringAlerts,
                                                onUpdateGoalReminders = viewModel::updateGoalReminders,
                                                onCreateCustomCategory = { name, type, iconKey, colorHex ->
                                                    viewModel.createCustomCategory(name, type, iconKey, colorHex)
                                                },
                                                onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                                onOpenRecurringScreen = {
                                                    secondaryDestination = SecondaryDestination.RECURRING_TRANSACTIONS
                                                },
                                                onOpenGoalsScreen = {
                                                    secondaryDestination = SecondaryDestination.FINANCIAL_GOALS
                                                },
                                                onExportCsvToUri = { uri ->
                                                    viewModel.exportCsvToUri(context, uri)
                                                },
                                                onShareCsv = {
                                                    viewModel.shareTransactionsCsv(context)
                                                },
                                                onExportBudgetCsvToUri = { uri ->
                                                    viewModel.exportBudgetSummariesCsvToUri(context, uri)
                                                },
                                                onShareBudgetCsv = {
                                                    viewModel.shareBudgetSummariesCsv(context)
                                                },
                                                onExportFullReportCsvToUri = { uri ->
                                                    viewModel.exportFullReportCsvToUri(context, uri)
                                                },
                                                onShareFullReportCsv = {
                                                    viewModel.shareFullFinancialReportCsv(context)
                                                },
                                                onExportBackupToUri = { uri ->
                                                    viewModel.exportBackupToUri(context, uri)
                                                },
                                                onShareBackup = {
                                                    viewModel.shareBackupJson(context)
                                                },
                                                onInspectBackupUri = { uri ->
                                                    viewModel.inspectBackupFileForRestore(context, uri)
                                                },
                                                onCancelPendingRestore = viewModel::cancelPendingRestore,
                                                onConfirmRestoreBackup = viewModel::confirmRestoreBackup,
                                                onClearAllData = viewModel::clearAllData,
                                                onSetAdPersonalization = viewModel::setAdPersonalizationPreference,
                                                onOpenProScreen = {
                                                    secondaryDestination = SecondaryDestination.MONEYFLOW_PRO
                                                },
                                                onWatchRewardedAd = {
                                                    viewModel.requestUserInitiatedRewardedUnlock(activity)
                                                },
                                                onShareProAuditReport = {
                                                    viewModel.shareProFinancialAuditReport(context)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transaction Details Screen / Dialog
        viewingTransactionDetails?.let { tx ->
            TransactionDetailsDialog(
                transaction = tx,
                currencyCode = uiState.settings.currencyCode,
                onDismiss = { viewingTransactionDetails = null },
                onEdit = { target ->
                    viewingTransactionDetails = null
                    editingTransaction = target
                    dialogInitialType = runCatching { TransactionType.valueOf(target.type) }
                        .getOrDefault(TransactionType.EXPENSE)
                    showTransactionDialog = true
                },
                onDelete = { target ->
                    viewingTransactionDetails = null
                    transactionToDelete = target
                }
            )
        }

        // Add / Edit Transaction Modal
        if (showTransactionDialog) {
            AddEditTransactionDialog(
                initialType = dialogInitialType,
                editingTransaction = editingTransaction,
                expenseCategories = uiState.expenseCategories,
                incomeCategories = uiState.incomeCategories,
                currencyCode = uiState.settings.currencyCode,
                onDismiss = {
                    showTransactionDialog = false
                    editingTransaction = null
                },
                onSave = { id, amount, type, category, dateMillis, note, paymentMethod ->
                    viewModel.saveTransaction(
                        editingId = id,
                        amount = amount,
                        type = type,
                        category = category,
                        dateMillis = dateMillis,
                        note = note,
                        paymentMethod = paymentMethod,
                        onComplete = {
                            showTransactionDialog = false
                            editingTransaction = null
                            viewModel.onNaturalNavigationTransitionWithOptionalInterstitial(activity)
                        }
                    )
                },
                onCreateCustomCategory = { name, type, iconKey, colorHex, onCreated ->
                    viewModel.createCustomCategory(name, type, iconKey, colorHex, onCreated)
                }
            )
        }

        // Confirm Delete Transaction Dialog
        transactionToDelete?.let { tx ->
            ConfirmDeleteDialog(
                title = "Delete Transaction?",
                message = "Are you sure you want to delete '${tx.note.ifBlank { tx.categoryName }}' (${tx.categoryName})? Your balance, budgets, and reports will update immediately.",
                onConfirm = { viewModel.deleteTransaction(tx.id) },
                onDismiss = { transactionToDelete = null }
            )
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector {
    return when (tab) {
        MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        MainTab.TRANSACTIONS -> if (selected) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
        MainTab.BUDGET -> if (selected) Icons.Filled.PieChart else Icons.Outlined.PieChart
        MainTab.REPORTS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
        MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
}
