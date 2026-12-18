package com.pushkar.moneyflow.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.R
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.OnboardingValidator
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.monetization.AdPersonalizationPreference
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.MonetizationConfig
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.ui.components.AnimatedProStatusChip
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.ConfirmDeleteDialog
import com.pushkar.moneyflow.ui.components.CreateCustomCategoryDialog
import com.pushkar.moneyflow.ui.components.rememberNotificationPermissionGate
import com.pushkar.moneyflow.util.BackupPayload
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState
import com.pushkar.moneyflow.viewmodel.SettingsSubScreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MoneyFlowUiState,
    onUpdateProfileName: (String) -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateThemeMode: (String) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit = {},
    onUpdateBudgetAlerts: (Boolean) -> Unit,
    onUpdateDailyReminder: (Boolean) -> Unit,
    onUpdateRecurringAlerts: (Boolean) -> Unit,
    onUpdateGoalReminders: (Boolean) -> Unit,
    onCreateCustomCategory: (String, TransactionType, String, Long) -> Unit,
    onDeleteCustomCategory: (Long) -> Unit,
    onOpenRecurringScreen: () -> Unit,
    onOpenGoalsScreen: () -> Unit,
    onExportCsvToUri: (android.net.Uri) -> Unit,
    onShareCsv: () -> Unit,
    onExportBudgetCsvToUri: (android.net.Uri) -> Unit = {},
    onShareBudgetCsv: () -> Unit = {},
    onExportFullReportCsvToUri: (android.net.Uri) -> Unit = {},
    onShareFullReportCsv: () -> Unit = {},
    onExportBackupToUri: (android.net.Uri) -> Unit,
    onShareBackup: () -> Unit,
    onInspectBackupUri: (android.net.Uri) -> Unit,
    onCancelPendingRestore: () -> Unit,
    onConfirmRestoreBackup: (replaceExisting: Boolean) -> Unit,
    onClearAllData: () -> Unit,
    onSetAdPersonalization: (AdPersonalizationPreference) -> Unit = {},
    onOpenProScreen: () -> Unit = {},
    onWatchRewardedAd: () -> Unit = {},
    onShareProAuditReport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSubScreen by remember { mutableStateOf(SettingsSubScreen.NONE) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showCreateCatDialog by remember { mutableStateOf(false) }

    // Android File Picker Launchers for Export CSV, Export Backup, and Restore Backup
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsvToUri(uri)
        }
    }

    val createBudgetCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportBudgetCsvToUri(uri)
        }
    }

    val createFullReportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportFullReportCsvToUri(uri)
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackupToUri(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectBackupUri(uri)
        }
    }

    val permissionGate = rememberNotificationPermissionGate(
        reasonDescription = "Notification permission is required before enabling budget alerts, bill reminders, or goal notifications."
    )

    if (activeSubScreen != SettingsSubScreen.NONE) {
        BackHandler {
            activeSubScreen = SettingsSubScreen.NONE
        }
        when (activeSubScreen) {
            SettingsSubScreen.MANAGE_CATEGORIES -> {
                ManageCategoriesSubScreen(
                    expenseCategories = uiState.expenseCategories,
                    incomeCategories = uiState.incomeCategories,
                    monetizationConfig = uiState.monetizationConfig,
                    onBack = { activeSubScreen = SettingsSubScreen.NONE },
                    onOpenCreateDialog = { showCreateCatDialog = true },
                    onDeleteCustomCategory = onDeleteCustomCategory,
                    modifier = modifier
                )
            }
            SettingsSubScreen.ABOUT -> {
                LegalDocumentSubScreen(
                    title = "About MoneyFlow",
                    subtitle = "Version 2.0.0 • Complete Personal Finance Suite",
                    sections = listOf(
                        "Overview" to "MoneyFlow is a modern, privacy-first personal finance manager built with Jetpack Compose and Room persistence.",
                        "Core Capabilities" to "• Real-time balance, income, expense, and net savings tracking\n• Transaction details screen, multi-line notes & combined filters\n• Automated Recurring Transactions (Daily, Weekly, Monthly, Yearly)\n• Financial Savings Goals with deposit/withdraw tracking\n• Detailed Monthly Financial Summary with Month-over-Month comparisons\n• CSV Export & Validated Local Backup / Restore (Replace or Merge)",
                        "Temporary Pro Unlock" to "• Watch 4 short rewarded ads to unlock all MoneyFlow Pro features and disable all ads for 10 minutes\n• No subscriptions or payments required"
                    ),
                    onBack = { activeSubScreen = SettingsSubScreen.NONE },
                    modifier = modifier
                )
            }
            SettingsSubScreen.PRIVACY_POLICY -> {
                LegalDocumentSubScreen(
                    title = "Privacy Policy",
                    subtitle = "Effective Date: September 2026",
                    sections = listOf(
                        "1. Local-First Data Storage" to "All financial transactions, recurring rules, savings goals, custom categories, budgets, and profile preferences you enter into MoneyFlow are stored locally on your device using Room SQLite persistence.",
                        "2. Data Export & Backups" to "CSV exports and JSON backup files are generated locally on your device and saved or shared only to destinations you explicitly select via the Android system file picker or share sheet.",
                        "3. Data Deletion" to "You can permanently erase all stored transactions, budgets, recurring rules, and goals at any time using 'Clear All Data' in Settings > Data."
                    ),
                    onBack = { activeSubScreen = SettingsSubScreen.NONE },
                    modifier = modifier
                )
            }
            SettingsSubScreen.TERMS_OF_SERVICE -> {
                LegalDocumentSubScreen(
                    title = "Terms of Service",
                    subtitle = "MoneyFlow User Agreement",
                    sections = listOf(
                        "1. Informational Purpose" to "MoneyFlow is a personal budgeting, goal tracking, and expense organization tool. Summaries, budgets, and reports are provided for personal financial awareness and do not constitute certified accounting, tax, or investment advice.",
                        "2. User Responsibility & Backups" to "You are responsible for verifying the accuracy of transaction amounts, dates, recurring rules, and budgets entered into the application and maintaining regular local backups.",
                        "3. Temporary Pro Access" to "MoneyFlow is free to use. Advanced Pro features can be unlocked temporarily for 10 minutes by completing 4 rewarded ads with no monetary payment."
                    ),
                    onBack = { activeSubScreen = SettingsSubScreen.NONE },
                    modifier = modifier
                )
            }
            SettingsSubScreen.NONE -> Unit
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // SECTION 0: MONEYFLOW PRO (Temporary 10-Minute Rewarded Unlock Status)
            item {
                SettingsSectionHeader(title = "MONEYFLOW PRO")
            }

            item {
                val monetization = uiState.monetizationConfig
                val isProActive = monetization.temporaryProActive || monetization.activeTier.isPro
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenProScreen)
                        .testTag("settings_pro_entry_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isProActive) Icons.Default.Verified else Icons.Default.WorkspacePremium,
                                        contentDescription = "MoneyFlow Pro",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (isProActive) "Pro Active" else "Unlock Pro for 10 Minutes",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isProActive) {
                                            "Remaining: ${monetization.formattedRemainingTime}"
                                        } else {
                                            "Watch 4 short ads to unlock all Pro features for 10 minutes."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedProStatusChip(
                                isProActive = isProActive,
                                labelText = if (isProActive) {
                                    "PRO • ${monetization.formattedRemainingTime}"
                                } else {
                                    "Go Pro"
                                },
                                onClick = onOpenProScreen
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isProActive) {
                                        "Pro Active • Remaining: ${monetization.formattedRemainingTime}"
                                    } else {
                                        "Current status: Free (${monetization.rewardedProgressText})"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("settings_pro_current_plan_text")
                                )
                                Text(
                                    text = "Unlock Pro for 10 Minutes: Advanced Financial Insights, Advanced Reports, Unlimited Savings Goals, Advanced Transaction Tools, Enhanced Recurring & Ad-Free Experience.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isProActive) {
                                Button(
                                    onClick = onWatchRewardedAd,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_watch_ads_unlock_button")
                                ) {
                                    Text("Watch 4 Ads to Unlock")
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenProScreen,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_pro_screen_button")
                            ) {
                                Text(if (isProActive) "View Pro Status" else "Unlock Pro for 10 Minutes")
                            }
                        }
                    }
                }
            }

            // SECTION 1: ACCOUNT (Profile & Currency)
            item {
                SettingsSectionHeader(title = "ACCOUNT")
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_account_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Profile Name Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showEditNameDialog = true }
                                .testTag("settings_profile_name_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Profile Name",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Profile Name",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = uiState.settings.profileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("settings_profile_name_value")
                                    )
                                    Text(
                                        text = "${uiState.allTransactions.size} transactions • ${uiState.financialGoals.size} goals",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showEditNameDialog = true },
                                modifier = Modifier.testTag("edit_profile_name_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit profile name")
                            }
                        }

                        HorizontalDivider()

                        // Currency Row
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CurrencyExchange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Currency",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Formats all numbers & symbols across MoneyFlow",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SupportedCurrencies.list.forEach { option ->
                                FilterChip(
                                    selected = uiState.settings.currencyCode == option.code,
                                    onClick = { onUpdateCurrency(option.code) },
                                    label = { Text("${option.code} (${option.symbol})") },
                                    modifier = Modifier.testTag("currency_chip_${option.code.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // SECTION 2: PREFERENCES (Theme & Notifications)
            item {
                SettingsSectionHeader(title = "PREFERENCES")
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val systemDark = isSystemInDarkTheme()
                        val isDarkModeEffective = when (uiState.settings.themeMode.uppercase()) {
                            "DARK" -> true
                            "LIGHT" -> false
                            else -> systemDark
                        }
                        val isSystemTheme = uiState.settings.themeMode.equals("SYSTEM", ignoreCase = true)
                        val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        val themeIconRotation by animateFloatAsState(
                            targetValue = if (isDarkModeEffective) 360f else 0f,
                            animationSpec = tween(durationMillis = 420),
                            label = "dark_mode_icon_rotation"
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_appearance_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Smooth Dark Mode Toggle Switch with animated Sun/Moon badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Crossfade(
                                        targetState = isDarkModeEffective,
                                        animationSpec = tween(durationMillis = 320),
                                        label = "dark_mode_badge_crossfade"
                                    ) { dark ->
                                        Icon(
                                            imageVector = if (dark) Icons.Default.DarkMode else Icons.Default.LightMode,
                                            contentDescription = if (dark) "Dark mode enabled" else "Light mode enabled",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .rotate(themeIconRotation)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_dark_mode_title),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = when {
                                            isSystemTheme && isDarkModeEffective -> stringResource(R.string.settings_dark_mode_system_dark)
                                            isSystemTheme -> stringResource(R.string.settings_dark_mode_system_light)
                                            isDarkModeEffective -> stringResource(R.string.settings_dark_mode_on_desc)
                                            else -> stringResource(R.string.settings_dark_mode_off_desc)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isDarkModeEffective,
                                onCheckedChange = { enabled ->
                                    onUpdateThemeMode(if (enabled) "DARK" else "LIGHT")
                                },
                                thumbContent = {
                                    Crossfade(
                                        targetState = isDarkModeEffective,
                                        animationSpec = tween(durationMillis = 260),
                                        label = "dark_mode_switch_thumb"
                                    ) { dark ->
                                        Icon(
                                            imageVector = if (dark) Icons.Default.DarkMode else Icons.Default.LightMode,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("switch_dark_mode")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                                FilterChip(
                                    selected = uiState.settings.themeMode.equals(mode, ignoreCase = true),
                                    onClick = { onUpdateThemeMode(mode) },
                                    label = { Text(label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_chip_${mode.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Dynamic Color Palette (Material You) Toggle with Live Swatch Preview
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (supportsDynamicColor) {
                                        stringResource(R.string.settings_dynamic_color_desc)
                                    } else {
                                        stringResource(R.string.settings_dynamic_color_unsupported)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary
                                    ).forEach { swatchColor ->
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                    Text(
                                        text = if (uiState.settings.dynamicColorEnabled && supportsDynamicColor) {
                                            "Wallpaper Palette"
                                        } else {
                                            "Emerald Palette"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.settings.dynamicColorEnabled && supportsDynamicColor,
                                onCheckedChange = onUpdateDynamicColor,
                                enabled = supportsDynamicColor,
                                modifier = Modifier.testTag("switch_dynamic_color")
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Notifications",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!permissionGate.hasPermission) {
                                TextButton(
                                    onClick = { permissionGate.requestNow() },
                                    modifier = Modifier.testTag("settings_allow_notifications_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Allow")
                                }
                            }
                        }

                        if (!permissionGate.hasPermission) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Notifications are blocked. Allow notification permission before enabling any alert toggle.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        NotificationToggleRow(
                            title = "Budget Threshold & Exceeded Alerts",
                            subtitle = "Notify when spending approaches or exceeds monthly limits",
                            checked = uiState.settings.budgetAlertsEnabled && permissionGate.hasPermission,
                            testTag = "switch_budget_alerts",
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    permissionGate.runWithPermission { onUpdateBudgetAlerts(true) }
                                } else {
                                    onUpdateBudgetAlerts(false)
                                }
                            }
                        )

                        NotificationToggleRow(
                            title = "Recurring Transaction Due Alerts",
                            subtitle = "Notify when scheduled recurring transactions are recorded",
                            checked = uiState.settings.recurringAlertsEnabled && permissionGate.hasPermission,
                            testTag = "switch_recurring_alerts",
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    permissionGate.runWithPermission { onUpdateRecurringAlerts(true) }
                                } else {
                                    onUpdateRecurringAlerts(false)
                                }
                            }
                        )

                        NotificationToggleRow(
                            title = "Savings Goal Reminders & Milestones",
                            subtitle = "Celebrate goal completion and savings progress",
                            checked = uiState.settings.goalRemindersEnabled && permissionGate.hasPermission,
                            testTag = "switch_goal_reminders",
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    permissionGate.runWithPermission { onUpdateGoalReminders(true) }
                                } else {
                                    onUpdateGoalReminders(false)
                                }
                            }
                        )

                        NotificationToggleRow(
                            title = "Daily Expense Log Reminder",
                            subtitle = "Evening reminder to log daily cash and card expenses",
                            checked = uiState.settings.dailyReminderEnabled && permissionGate.hasPermission,
                            testTag = "switch_daily_reminder",
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    permissionGate.runWithPermission { onUpdateDailyReminder(true) }
                                } else {
                                    onUpdateDailyReminder(false)
                                }
                            }
                        )
                    }
                }
            }

            // SECTION 3: DATA (Export CSV, Backup, Restore, Clear Demo Data, Clear All Data)
            item {
                SettingsSectionHeader(title = "DATA")
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_data_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Export CSV
                        Text(
                            text = "Export Transactions (CSV)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Includes Date, Type, Amount, Category, Payment Method, and Note.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val defaultName = "MoneyFlow_Transactions_${
                                        FinanceFormatters.toIsoDate(System.currentTimeMillis())
                                    }.csv"
                                    createCsvLauncher.launch(defaultName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_csv_button")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save CSV")
                            }

                            Button(
                                onClick = onShareCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_share_csv_button")
                            ) {
                                Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share CSV")
                            }
                        }

                        // Export Budget Summaries CSV
                        Text(
                            text = "Export Budget Summaries (CSV)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Includes Year-Month, Category, Limit, Spent, Remaining, Usage %, and Status.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val defaultName = "MoneyFlow_Budget_Summaries_${
                                        FinanceFormatters.toIsoDate(System.currentTimeMillis())
                                    }.csv"
                                    createBudgetCsvLauncher.launch(defaultName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_budgets_csv_button")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Budgets")
                            }

                            Button(
                                onClick = onShareBudgetCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_share_budgets_csv_button")
                            ) {
                                Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Budgets")
                            }
                        }

                        // Export Full External Reporting CSV (Transactions + Budget Summaries)
                        Text(
                            text = "Full Financial Report (CSV)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Combined external report with overview KPIs, all budget summaries, and complete transaction history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val defaultName = "MoneyFlow_Financial_Report_${
                                        FinanceFormatters.toIsoDate(System.currentTimeMillis())
                                    }.csv"
                                    createFullReportCsvLauncher.launch(defaultName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_full_csv_button")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Report")
                            }

                            Button(
                                onClick = onShareFullReportCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_share_full_csv_button")
                            ) {
                                Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Report")
                            }
                        }

                        // Pro Executive Financial Audit Report Export
                        OutlinedButton(
                            onClick = {
                                if (uiState.monetizationConfig.isFeatureUnlocked(ProFeature.ADVANCED_DATA_TOOLS)) {
                                    onShareProAuditReport()
                                } else {
                                    onOpenProScreen()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_export_pro_audit_button")
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (uiState.monetizationConfig.isFeatureUnlocked(ProFeature.ADVANCED_DATA_TOOLS)) {
                                    "Share Executive Financial Audit Report (Pro)"
                                } else {
                                    "Unlock Executive Financial Audit Report (Pro)"
                                }
                            )
                        }

                        HorizontalDivider()

                        // Local Backup & Restore
                        Text(
                            text = "Backup & Restore (JSON)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Export all transactions, budgets, recurring rules, goals, and custom categories into a validated backup file, or restore from an existing backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val defaultName = "MoneyFlow_Backup_${
                                        FinanceFormatters.toIsoDate(System.currentTimeMillis())
                                    }.json"
                                    createBackupLauncher.launch(defaultName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_backup_button")
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Backup")
                            }

                            OutlinedButton(
                                onClick = onShareBackup,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_share_backup_button")
                            ) {
                                Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Backup")
                            }
                        }

                        Button(
                            onClick = {
                                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_restore_backup_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore from Backup File")
                        }

                        HorizontalDivider()

                        // Clear All Data
                        Text(
                            text = "Reset Data",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedButton(
                            onClick = { showClearAllConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_clear_all_data_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear All Data")
                        }
                    }
                }
            }

            // SECTION 4: CUSTOMIZATION (Categories, Recurring, Goals)
            item {
                SettingsSectionHeader(title = "CUSTOMIZATION")
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavItem(
                            icon = Icons.Default.Category,
                            title = "Categories",
                            subtitle = "${uiState.expenseCategories.size} expense • ${uiState.incomeCategories.size} income categories",
                            testTag = "settings_manage_categories_row",
                            onClick = { activeSubScreen = SettingsSubScreen.MANAGE_CATEGORIES }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavItem(
                            icon = Icons.Default.Autorenew,
                            title = "Recurring Transactions",
                            subtitle = "${uiState.recurringTransactions.size} recurring schedule(s)",
                            testTag = "settings_recurring_row",
                            onClick = onOpenRecurringScreen
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavItem(
                            icon = Icons.Default.Savings,
                            title = "Financial Savings Goals",
                            subtitle = "${uiState.financialGoals.size} goal(s) configured",
                            testTag = "settings_goals_row",
                            onClick = onOpenGoalsScreen
                        )
                    }
                }
            }

            // SECTION 5: PRIVACY & AD PREFERENCES
            item {
                SettingsSectionHeader(title = "PRIVACY & AD PREFERENCES")
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NotificationToggleRow(
                            title = "Non-Personalized Ads Only",
                            subtitle = "Request contextual ads without ad personalization. Your local financial data is never shared.",
                            checked = uiState.monetizationConfig.personalizationPreference == AdPersonalizationPreference.NON_PERSONALIZED,
                            testTag = "settings_non_personalized_ads_switch",
                            onCheckedChange = { nonPersonalized ->
                                onSetAdPersonalization(
                                    if (nonPersonalized) {
                                        AdPersonalizationPreference.NON_PERSONALIZED
                                    } else {
                                        AdPersonalizationPreference.PERSONALIZED
                                    }
                                )
                            }
                        )
                    }
                }
            }

            // SECTION 6: ABOUT (About MoneyFlow, Privacy Policy, Terms of Service)
            item {
                SettingsSectionHeader(title = "ABOUT")
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavItem(
                            icon = Icons.Default.Info,
                            title = "About MoneyFlow",
                            subtitle = "Version 2.0 • Architecture & Roadmap",
                            testTag = "settings_about_row",
                            onClick = { activeSubScreen = SettingsSubScreen.ABOUT }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavItem(
                            icon = Icons.Default.PrivacyTip,
                            title = "Privacy Policy",
                            subtitle = "How your local financial data is protected",
                            testTag = "settings_privacy_row",
                            onClick = { activeSubScreen = SettingsSubScreen.PRIVACY_POLICY }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavItem(
                            icon = Icons.Default.Description,
                            title = "Terms of Service",
                            subtitle = "Usage terms & conditions",
                            testTag = "settings_terms_row",
                            onClick = { activeSubScreen = SettingsSubScreen.TERMS_OF_SERVICE }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(uiState.settings.profileName) }
        val validation = OnboardingValidator.validateName(nameInput)
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Profile Name", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Your Name") },
                        placeholder = { Text("Enter your name") },
                        singleLine = true,
                        isError = !validation.isValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    if (!validation.isValid && validation.errorMessage != null) {
                        Text(
                            text = validation.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("profile_name_error")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (validation.isValid) {
                            onUpdateProfileName(nameInput.trim())
                            showEditNameDialog = false
                        }
                    },
                    enabled = validation.isValid,
                    modifier = Modifier.testTag("save_profile_name_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearAllConfirm) {
        ConfirmDeleteDialog(
            title = "Clear All Financial Data?",
            message = "This will permanently delete all stored transactions, monthly budgets, recurring rules, and financial goals from this device. Default categories and settings will be preserved.",
            confirmButtonText = "Clear All",
            onConfirm = onClearAllData,
            onDismiss = { showClearAllConfirm = false }
        )
    }

    // Validated Backup Restore Confirmation Dialog (Replace vs Merge)
    uiState.pendingRestorePayload?.let { payload ->
        RestoreConfirmationDialog(
            payload = payload,
            onConfirm = { replaceExisting ->
                onConfirmRestoreBackup(replaceExisting)
            },
            onDismiss = onCancelPendingRestore
        )
    }

    if (showCreateCatDialog) {
        CreateCustomCategoryDialog(
            initialType = TransactionType.EXPENSE,
            onDismiss = { showCreateCatDialog = false },
            onCreate = { name, type, iconKey, colorHex ->
                onCreateCustomCategory(name, type, iconKey, colorHex)
                showCreateCatDialog = false
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun RestoreConfirmationDialog(
    payload: BackupPayload,
    onConfirm: (replaceExisting: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var replaceExisting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.FileUpload,
                contentDescription = "Restore Backup",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Restore Validated Backup?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Backup verified (${FinanceFormatters.formatDateDisplay(payload.exportedAtMillis)}):\n" +
                        "• ${payload.transactions.size} transaction(s)\n" +
                        "• ${payload.budgets.size} budget(s)\n" +
                        "• ${payload.recurringTransactions.size} recurring rule(s)\n" +
                        "• ${payload.goals.size} savings goal(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Text(
                    text = "Choose how to import:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { replaceExisting = false }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    RadioButton(
                        selected = !replaceExisting,
                        onClick = { replaceExisting = false },
                        modifier = Modifier.testTag("restore_mode_merge_radio")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Merge with Existing Data (Safe)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Keeps your current records and adds non-duplicate items from the backup file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { replaceExisting = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    RadioButton(
                        selected = replaceExisting,
                        onClick = { replaceExisting = true },
                        modifier = Modifier.testTag("restore_mode_replace_radio")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Replace All Existing Data",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Erases current device data first and restores only the contents of this backup file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(replaceExisting) },
                colors = if (replaceExisting) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("confirm_restore_backup_button")
            ) {
                Text(if (replaceExisting) "Replace & Restore" else "Merge Backup")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SettingsNavItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open $title"
        )
    }
}

@Composable
private fun ManageCategoriesSubScreen(
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    monetizationConfig: MonetizationConfig,
    onBack: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    onDeleteCustomCategory: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = onOpenCreateDialog,
                modifier = Modifier.testTag("create_custom_category_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Category")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Expense Categories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(expenseCategories, key = { "exp_${it.id}_${it.name}" }) { cat ->
                CategoryRowItem(cat = cat, onDelete = { categoryToDelete = cat })
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Income Categories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(incomeCategories, key = { "inc_${it.id}_${it.name}" }) { cat ->
                CategoryRowItem(cat = cat, onDelete = { categoryToDelete = cat })
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                BannerAd(
                    slot = AdPlacementSlot.CATEGORIES_BANNER,
                    monetizationConfig = monetizationConfig
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    categoryToDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete '${target.name}' Category?",
            message = "Are you sure you want to remove this custom category? Existing transactions using it will keep their label.",
            onConfirm = { onDeleteCustomCategory(target.id) },
            onDismiss = { categoryToDelete = null }
        )
    }
}

@Composable
private fun CategoryRowItem(
    cat: CategoryEntity,
    onDelete: () -> Unit
) {
    val color = Color(cat.colorHex)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconCatalog.iconFor(cat.iconKey),
                        contentDescription = cat.name,
                        tint = color,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = cat.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (cat.isDefault) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Default",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete custom category",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalDocumentSubScreen(
    title: String,
    subtitle: String,
    sections: List<Pair<String, String>>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("legal_subscreen")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("subscreen_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sections) { (heading, body) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
