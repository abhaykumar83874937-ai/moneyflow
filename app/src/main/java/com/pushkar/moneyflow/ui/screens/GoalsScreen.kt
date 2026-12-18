package com.pushkar.moneyflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.FinancialGoalEntity
import com.pushkar.moneyflow.data.SupportedCurrencies
import com.pushkar.moneyflow.monetization.AdPlacementSlot
import com.pushkar.moneyflow.monetization.GoalPaceAnalytics
import com.pushkar.moneyflow.monetization.PremiumFeatureGate
import com.pushkar.moneyflow.monetization.ProFeature
import com.pushkar.moneyflow.ui.components.BannerAd
import com.pushkar.moneyflow.ui.components.CategoryIconCatalog
import com.pushkar.moneyflow.ui.components.ConfirmDeleteDialog
import com.pushkar.moneyflow.ui.components.NativeAdCard
import com.pushkar.moneyflow.ui.components.ProBadgePill
import com.pushkar.moneyflow.ui.components.ProLockedFeatureCard
import com.pushkar.moneyflow.ui.components.ProUpgradePromptDialog
import com.pushkar.moneyflow.ui.theme.IncomeGreen
import com.pushkar.moneyflow.viewmodel.MoneyFlowUiState

@Composable
fun GoalsScreen(
    uiState: MoneyFlowUiState,
    onBack: () -> Unit,
    onSaveGoal: (
        editingId: Long?,
        name: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        iconKey: String,
        colorHex: Long,
        note: String
    ) -> Unit,
    onAdjustGoalAmount: (goalId: Long, deltaAmount: Double) -> Unit,
    onDeleteGoal: (goalId: Long) -> Unit,
    onOpenProScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val currency = uiState.settings.currencyCode
    val isProGoalsUnlocked = uiState.monetizationConfig.isFeatureUnlocked(ProFeature.UNLIMITED_SAVINGS_GOALS)
    var showGoalEditor by remember { mutableStateOf(false) }
    var showGoalLimitProPrompt by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    var goalForDepositWithdraw by remember { mutableStateOf<Pair<FinancialGoalEntity, Boolean>?>(null) }
    var goalToDelete by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    val paceByGoalId = remember(uiState.proGoalPaceAnalytics) {
        uiState.proGoalPaceAnalytics.associateBy { it.goalId }
    }

    val totalSavedAcrossGoals = uiState.financialGoals.sumOf { it.savedAmount }
    val totalTargetAcrossGoals = uiState.financialGoals.sumOf { it.targetAmount }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("financial_goals_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("goals_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Savings Goals",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Track targets, deposits & milestones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    val canCreate = PremiumFeatureGate.canCreateAnotherSavingsGoal(
                        currentGoalCount = uiState.financialGoals.size,
                        config = uiState.monetizationConfig
                    )
                    if (canCreate) {
                        editingGoal = null
                        showGoalEditor = true
                    } else {
                        showGoalLimitProPrompt = true
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("add_goal_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Goal")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Summary Banner
        if (uiState.financialGoals.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Saved in Goals",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(totalSavedAcrossGoals, currency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Combined Target",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = FinanceFormatters.formatCurrency(totalTargetAcrossGoals, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (uiState.financialGoals.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_goals_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No savings goals yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Create a goal for your Emergency Fund, Vacation, New Car, or Home Down Payment and track every deposit.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                editingGoal = null
                                showGoalEditor = true
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create First Goal")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            BannerAd(
                slot = AdPlacementSlot.GOALS_BANNER,
                monetizationConfig = uiState.monetizationConfig
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = uiState.financialGoals,
                    key = { it.id }
                ) { goal ->
                    FinancialGoalCard(
                        goal = goal,
                        paceAnalytics = if (isProGoalsUnlocked) paceByGoalId[goal.id] else null,
                        currencyCode = currency,
                        onAddMoney = { goalForDepositWithdraw = goal to true },
                        onWithdrawMoney = { goalForDepositWithdraw = goal to false },
                        onEdit = {
                            editingGoal = goal
                            showGoalEditor = true
                        },
                        onDelete = { goalToDelete = goal }
                    )
                }

                if (!isProGoalsUnlocked) {
                    item {
                        ProLockedFeatureCard(
                            feature = ProFeature.UNLIMITED_SAVINGS_GOALS,
                            onOpenProScreen = onOpenProScreen,
                            customSubtitle = "Free plan includes up to ${PremiumFeatureGate.FREE_MAX_SAVINGS_GOALS} active goals (${uiState.financialGoals.size}/${PremiumFeatureGate.FREE_MAX_SAVINGS_GOALS} used). Watch 4 ads to unlock unlimited goals & pace forecasting for 10 minutes."
                        )
                    }
                }

                item {
                    NativeAdCard(
                        slot = AdPlacementSlot.GOALS_NATIVE,
                        monetizationConfig = uiState.monetizationConfig
                    )
                }

                item {
                    BannerAd(
                        slot = AdPlacementSlot.GOALS_BANNER,
                        monetizationConfig = uiState.monetizationConfig
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showGoalEditor) {
        GoalEditorDialog(
            editingGoal = editingGoal,
            currencyCode = currency,
            onDismiss = {
                showGoalEditor = false
                editingGoal = null
            },
            onSave = { id, name, target, saved, targetDate, iconKey, colorHex, note ->
                onSaveGoal(id, name, target, saved, targetDate, iconKey, colorHex, note)
                showGoalEditor = false
                editingGoal = null
            }
        )
    }

    goalForDepositWithdraw?.let { (goal, isDeposit) ->
        GoalDepositWithdrawDialog(
            goal = goal,
            isDeposit = isDeposit,
            currencyCode = currency,
            onDismiss = { goalForDepositWithdraw = null },
            onConfirm = { amount ->
                val signed = if (isDeposit) amount else -amount
                onAdjustGoalAmount(goal.id, signed)
                goalForDepositWithdraw = null
            }
        )
    }

    goalToDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete '${target.name}' Goal?",
            message = "Are you sure you want to permanently delete this savings goal? This action cannot be undone.",
            onConfirm = { onDeleteGoal(target.id) },
            onDismiss = { goalToDelete = null }
        )
    }

    if (showGoalLimitProPrompt) {
        ProUpgradePromptDialog(
            feature = ProFeature.UNLIMITED_SAVINGS_GOALS,
            extraMessage = "You have reached the Free tier limit of ${PremiumFeatureGate.FREE_MAX_SAVINGS_GOALS} savings goals. Watch 4 short ads to unlock unlimited savings goals plus required monthly & daily pace forecasting for 10 minutes.",
            onDismiss = { showGoalLimitProPrompt = false },
            onOpenProScreen = onOpenProScreen
        )
    }
}

@Composable
private fun FinancialGoalCard(
    goal: FinancialGoalEntity,
    paceAnalytics: GoalPaceAnalytics? = null,
    currencyCode: String,
    onAddMoney: () -> Unit,
    onWithdrawMoney: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val goalColor = Color(goal.colorHex)
    val animatedProgress by animateFloatAsState(
        targetValue = goal.progressFraction,
        label = "goal_progress_${goal.id}"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_card_${goal.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(goalColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconFor(goal.iconKey),
                            contentDescription = goal.name,
                            tint = goalColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Target Date: ${FinanceFormatters.formatDateDisplay(goal.targetDateMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_goal_${goal.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit goal", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_goal_${goal.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete goal",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (goal.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = goal.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Saved, Target, Remaining Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FinanceFormatters.formatCurrency(goal.savedAmount, currencyCode),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IncomeGreen
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Progress",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${String.format("%.1f", goal.progressPercent)}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = goalColor
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (goal.isCompleted) "Status" else "Remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (goal.isCompleted) {
                            "COMPLETED"
                        } else {
                            FinanceFormatters.formatCurrency(goal.remainingAmount, currencyCode)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = if (goal.isCompleted) IncomeGreen else goalColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Target: ${FinanceFormatters.formatCurrency(goal.targetAmount, currencyCode)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (paceAnalytics != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_goal_pace_${goal.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pro Pace: ${paceAnalytics.statusLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ProBadgePill(text = "PRO", isUnlocked = true)
                        }
                        if (!goal.isCompleted) {
                            Text(
                                text = "Required: ${FinanceFormatters.formatCurrency(paceAnalytics.requiredMonthlySaving, currencyCode)}/mo (${FinanceFormatters.formatCurrency(paceAnalytics.requiredDailySaving, currencyCode)}/day) • ${paceAnalytics.daysRemaining}d left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Add Money / Withdraw Money Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onWithdrawMoney,
                    enabled = goal.savedAmount > 0.0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("withdraw_goal_${goal.id}")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Withdraw")
                }

                Button(
                    onClick = onAddMoney,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("deposit_goal_${goal.id}")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Money")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GoalEditorDialog(
    editingGoal: FinancialGoalEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        editingId: Long?,
        name: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        iconKey: String,
        colorHex: Long,
        note: String
    ) -> Unit
) {
    var nameInput by remember(editingGoal) { mutableStateOf(editingGoal?.name ?: "") }
    var targetInput by remember(editingGoal) {
        mutableStateOf(
            editingGoal?.targetAmount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var savedInput by remember(editingGoal) {
        mutableStateOf(
            editingGoal?.savedAmount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: "0"
        )
    }
    var targetDateMillis by remember(editingGoal) {
        mutableLongStateOf(
            editingGoal?.targetDateMillis ?: (System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000L)
        )
    }
    var selectedIconKey by remember(editingGoal) { mutableStateOf(editingGoal?.iconKey ?: "wallet") }
    var selectedColorHex by remember(editingGoal) { mutableLongStateOf(editingGoal?.colorHex ?: 0xFF10B981) }
    var noteInput by remember(editingGoal) { mutableStateOf(editingGoal?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val symbol = SupportedCurrencies.symbolFor(currencyCode)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingGoal != null) "Edit Savings Goal" else "Create Savings Goal",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMessage = null
                    },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g., Emergency Fund, Vacation") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_name_input")
                )

                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { valStr ->
                        if (valStr.count { it == '.' } <= 1 && valStr.all { it.isDigit() || it == '.' }) {
                            targetInput = valStr
                            errorMessage = null
                        }
                    },
                    label = { Text("Target Amount ($symbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_target_amount_input")
                )

                OutlinedTextField(
                    value = savedInput,
                    onValueChange = { valStr ->
                        if (valStr.count { it == '.' } <= 1 && valStr.all { it.isDigit() || it == '.' }) {
                            savedInput = valStr
                            errorMessage = null
                        }
                    },
                    label = { Text("Current Saved Amount ($symbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_saved_amount_input")
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Target Date: ${FinanceFormatters.formatDateDisplay(targetDateMillis)}")
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Color Accent", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconCatalog.colorPalette.forEach { hex ->
                        val isSelected = selectedColorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameInput.isBlank()) {
                        errorMessage = "Please enter a goal name."
                        return@Button
                    }
                    val target = targetInput.trim().toDoubleOrNull()
                    if (target == null || target <= 0.0) {
                        errorMessage = "Target amount must be greater than 0."
                        return@Button
                    }
                    val saved = savedInput.trim().ifEmpty { "0" }.toDoubleOrNull()
                    if (saved == null || saved < 0.0) {
                        errorMessage = "Saved amount cannot be negative."
                        return@Button
                    }
                    onSave(
                        editingGoal?.id,
                        nameInput.trim(),
                        target,
                        saved,
                        targetDateMillis,
                        selectedIconKey,
                        selectedColorHex,
                        noteInput
                    )
                },
                modifier = Modifier.testTag("save_goal_button")
            ) {
                Text("Save Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = targetDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { targetDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun GoalDepositWithdrawDialog(
    goal: FinancialGoalEntity,
    isDeposit: Boolean,
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val symbol = SupportedCurrencies.symbolFor(currencyCode)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isDeposit) "Add Money to '${goal.name}'" else "Withdraw from '${goal.name}'",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current saved: ${FinanceFormatters.formatCurrency(goal.savedAmount, currencyCode)} / ${
                        FinanceFormatters.formatCurrency(goal.targetAmount, currencyCode)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { valStr ->
                        if (valStr.count { it == '.' } <= 1 && valStr.all { it.isDigit() || it == '.' }) {
                            amountInput = valStr
                            errorMessage = null
                        }
                    },
                    label = { Text("Amount ($symbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_adjust_amount_input")
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountInput.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Please enter an amount greater than 0."
                        return@Button
                    }
                    if (!isDeposit && amount > goal.savedAmount) {
                        errorMessage = "Cannot withdraw more than current saved amount."
                        return@Button
                    }
                    onConfirm(amount)
                },
                modifier = Modifier.testTag("confirm_goal_adjust_button")
            ) {
                Text(if (isDeposit) "Add Money" else "Withdraw")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
