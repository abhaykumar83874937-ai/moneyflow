package com.pushkar.moneyflow.data

import com.pushkar.moneyflow.util.BackupPayload
import com.pushkar.moneyflow.util.DataExportBackupManager
import com.pushkar.moneyflow.util.MoneyFlowNotificationHelper
import com.pushkar.moneyflow.util.RecurringReminderEngine
import com.pushkar.moneyflow.util.UpcomingRecurringReminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class AutomatedRecurringCheckResult(
    val recordedTransactions: List<TransactionEntity> = emptyList(),
    val upcomingReminders: List<UpcomingRecurringReminder> = emptyList()
)

class MoneyFlowRepository(private val dao: MoneyFlowDao) {

    private val settingsMutex = Mutex()

    val allTransactions: Flow<List<TransactionEntity>> = dao.observeAllTransactions()
    val allCategories: Flow<List<CategoryEntity>> = dao.observeAllCategories()
    val allBudgets: Flow<List<BudgetEntity>> = dao.observeAllBudgets()
    val allRecurringTransactions: Flow<List<RecurringTransactionEntity>> = dao.observeAllRecurringTransactions()
    val allGoals: Flow<List<FinancialGoalEntity>> = dao.observeAllGoals()
    val userSettings: Flow<UserSettingsEntity> = dao.observeUserSettings().map {
        it ?: UserSettingsEntity()
    }

    suspend fun ensureDefaultsInitialized() = withContext(Dispatchers.IO) {
        if (dao.getCategoryCount() == 0) {
            dao.insertCategories(DefaultCategories.allDefaults)
        }
        val currentSettings = dao.getUserSettingsOnce()
        if (currentSettings == null) {
            dao.upsertUserSettings(UserSettingsEntity())
        } else if (!currentSettings.onboardingCompleted && currentSettings.hasValidProfile) {
            dao.upsertUserSettings(currentSettings.copy(onboardingCompleted = true))
        }
    }

    suspend fun saveOnboardingDraft(
        draftName: String,
        currencyCode: String
    ) = withContext(Dispatchers.IO) {
        val current = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val validCurrency = if (SupportedCurrencies.isSupported(currencyCode)) {
            SupportedCurrencies.optionFor(currencyCode).code
        } else {
            current.currencyCode
        }
        dao.upsertUserSettings(
            current.copy(
                draftProfileName = draftName,
                currencyCode = validCurrency
            )
        )
    }

    suspend fun completeOnboarding(
        profileName: String,
        currencyCode: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!OnboardingValidator.canCompleteOnboarding(profileName, currencyCode)) {
            return@withContext false
        }
        val current = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val trimmedName = profileName.trim()
        val normalizedCurrency = SupportedCurrencies.optionFor(currencyCode).code
        dao.upsertUserSettings(
            current.copy(
                profileName = trimmedName,
                draftProfileName = "",
                currencyCode = normalizedCurrency,
                onboardingCompleted = true
            )
        )
        true
    }

    suspend fun processDueRecurringTransactions(nowMillis: Long = System.currentTimeMillis()): List<TransactionEntity> =
        withContext(Dispatchers.IO) {
            val dueList = dao.getDueRecurringTransactions(nowMillis)
            val generated = mutableListOf<TransactionEntity>()

            for (rule in dueList) {
                if (!rule.autoRecordEnabled) {
                    continue
                }
                val freq = runCatching { RecurringFrequency.valueOf(rule.frequency) }
                    .getOrDefault(RecurringFrequency.MONTHLY)
                var cursorMillis = rule.nextDueDateMillis
                var lastProcessed = rule.lastProcessedDateMillis
                var safetyCounter = 0

                while (cursorMillis <= nowMillis && safetyCounter < 36) {
                    safetyCounter++
                    val periodKey = "${rule.frequency}_${FinanceFormatters.toIsoDate(cursorMillis)}"
                    val alreadyExists = dao.countRecurringOccurrence(rule.id, periodKey) > 0
                    if (!alreadyExists) {
                        val tx = TransactionEntity(
                            amount = rule.amount,
                            type = rule.type,
                            categoryName = rule.categoryName,
                            categoryIcon = rule.categoryIcon,
                            categoryColorHex = rule.categoryColorHex,
                            dateMillis = cursorMillis,
                            yearMonth = FinanceFormatters.toYearMonth(cursorMillis),
                            note = rule.note.ifBlank { "${rule.categoryName} (Recurring)" },
                            paymentMethod = rule.paymentMethod,
                            isSampleData = false,
                            recurringSourceId = rule.id,
                            recurringPeriodKey = periodKey
                        )
                        val newId = dao.insertTransaction(tx)
                        generated.add(tx.copy(id = newId))
                    }
                    lastProcessed = cursorMillis
                    cursorMillis = FinanceFormatters.computeNextDueDate(cursorMillis, freq)
                }

                if (cursorMillis != rule.nextDueDateMillis || lastProcessed != rule.lastProcessedDateMillis) {
                    dao.updateRecurringTransaction(
                        rule.copy(
                            nextDueDateMillis = cursorMillis,
                            lastProcessedDateMillis = lastProcessed
                        )
                    )
                }
            }
            generated
        }

    suspend fun recordRecurringOccurrenceNow(
        rule: RecurringTransactionEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        val currentRule = dao.getAllRecurringTransactionsOnce().firstOrNull { it.id == rule.id } ?: rule
        val freq = runCatching { RecurringFrequency.valueOf(currentRule.frequency) }
            .getOrDefault(RecurringFrequency.MONTHLY)
        val occurrenceDate = minOf(currentRule.nextDueDateMillis, nowMillis).let {
            if (currentRule.nextDueDateMillis > nowMillis) nowMillis else currentRule.nextDueDateMillis
        }
        val periodKey = "${currentRule.frequency}_${FinanceFormatters.toIsoDate(currentRule.nextDueDateMillis)}"
        val alreadyExists = dao.countRecurringOccurrence(currentRule.id, periodKey) > 0
        val insertedTx = if (!alreadyExists) {
            val tx = TransactionEntity(
                amount = currentRule.amount,
                type = currentRule.type,
                categoryName = currentRule.categoryName,
                categoryIcon = currentRule.categoryIcon,
                categoryColorHex = currentRule.categoryColorHex,
                dateMillis = occurrenceDate,
                yearMonth = FinanceFormatters.toYearMonth(occurrenceDate),
                note = currentRule.note.ifBlank { "${currentRule.categoryName} (Recurring)" },
                paymentMethod = currentRule.paymentMethod,
                isSampleData = false,
                recurringSourceId = currentRule.id,
                recurringPeriodKey = periodKey
            )
            val newId = dao.insertTransaction(tx)
            tx.copy(id = newId)
        } else {
            null
        }
        val nextDue = FinanceFormatters.computeNextDueDate(currentRule.nextDueDateMillis, freq)
        dao.updateRecurringTransaction(
            currentRule.copy(
                nextDueDateMillis = nextDue,
                lastProcessedDateMillis = occurrenceDate
            )
        )
        insertedTx
    }

    suspend fun runAutomatedRecurringCheck(
        notificationHelper: MoneyFlowNotificationHelper?,
        nowMillis: Long = System.currentTimeMillis()
    ): AutomatedRecurringCheckResult = withContext(Dispatchers.IO) {
        val generated = processDueRecurringTransactions(nowMillis)
        val settings = dao.getUserSettingsOnce() ?: UserSettingsEntity()

        for (tx in generated) {
            val isIncome = tx.type == TransactionType.INCOME.name
            val formattedAmount = FinanceFormatters.formatCurrency(tx.amount, settings.currencyCode)
            notificationHelper?.notifyRecurringProcessed(
                uniqueKey = "tx_${tx.recurringSourceId ?: tx.id}_${tx.recurringPeriodKey ?: tx.id}",
                title = if (isIncome) "Recurring Income Recorded" else "Recurring Bill Recorded",
                message = "${tx.note} ($formattedAmount • ${tx.categoryName}) was automatically recorded.",
                enabledInSettings = settings.recurringAlertsEnabled
            )
        }

        val allRules = dao.getAllRecurringTransactionsOnce()
        val upcomingReminders = RecurringReminderEngine.findUpcomingReminders(allRules, nowMillis)
        for (reminder in upcomingReminders) {
            val (title, message) = RecurringReminderEngine.buildReminderNotificationContent(
                reminder = reminder,
                currencyCode = settings.currencyCode
            )
            notificationHelper?.notifyUpcomingRecurringReminder(
                uniqueKey = reminder.dueCycleKey,
                title = title,
                message = message,
                enabledInSettings = settings.recurringAlertsEnabled
            )
        }

        AutomatedRecurringCheckResult(
            recordedTransactions = generated,
            upcomingReminders = upcomingReminders
        )
    }

    suspend fun saveTransaction(
        editingId: Long?,
        amount: Double,
        type: TransactionType,
        category: CategoryEntity,
        dateMillis: Long,
        note: String,
        paymentMethod: String
    ) = withContext(Dispatchers.IO) {
        val yearMonth = FinanceFormatters.toYearMonth(dateMillis)
        val cleanNote = note.trim().ifEmpty { category.name }
        if (editingId != null && editingId > 0L) {
            val updated = TransactionEntity(
                id = editingId,
                amount = amount,
                type = type.name,
                categoryName = category.name,
                categoryIcon = category.iconKey,
                categoryColorHex = category.colorHex,
                dateMillis = dateMillis,
                yearMonth = yearMonth,
                note = cleanNote,
                paymentMethod = paymentMethod,
                isSampleData = false
            )
            dao.updateTransaction(updated)
        } else {
            val entity = TransactionEntity(
                amount = amount,
                type = type.name,
                categoryName = category.name,
                categoryIcon = category.iconKey,
                categoryColorHex = category.colorHex,
                dateMillis = dateMillis,
                yearMonth = yearMonth,
                note = cleanNote,
                paymentMethod = paymentMethod,
                isSampleData = false
            )
            dao.insertTransaction(entity)
        }
    }

    suspend fun deleteTransaction(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteTransactionById(id)
    }

    suspend fun saveRecurringTransaction(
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
        autoRecordEnabled: Boolean = true
    ): List<TransactionEntity> = withContext(Dispatchers.IO) {
        val cleanNote = note.trim().ifEmpty { "${category.name} (${frequency.label})" }
        val sanitizedReminderDays = reminderDaysBefore.coerceIn(-1, 30)
        if (editingId != null && editingId > 0L) {
            val existing = dao.getAllRecurringTransactionsOnce().firstOrNull { it.id == editingId }
            val nextDue = if (existing != null && existing.startDateMillis == startDateMillis && existing.frequency == frequency.name) {
                existing.nextDueDateMillis
            } else {
                startDateMillis
            }
            dao.updateRecurringTransaction(
                RecurringTransactionEntity(
                    id = editingId,
                    amount = amount,
                    type = type.name,
                    categoryName = category.name,
                    categoryIcon = category.iconKey,
                    categoryColorHex = category.colorHex,
                    paymentMethod = paymentMethod,
                    note = cleanNote,
                    frequency = frequency.name,
                    startDateMillis = startDateMillis,
                    nextDueDateMillis = nextDue,
                    lastProcessedDateMillis = existing?.lastProcessedDateMillis,
                    isEnabled = isEnabled,
                    reminderDaysBefore = sanitizedReminderDays,
                    autoRecordEnabled = autoRecordEnabled
                )
            )
        } else {
            dao.insertRecurringTransaction(
                RecurringTransactionEntity(
                    amount = amount,
                    type = type.name,
                    categoryName = category.name,
                    categoryIcon = category.iconKey,
                    categoryColorHex = category.colorHex,
                    paymentMethod = paymentMethod,
                    note = cleanNote,
                    frequency = frequency.name,
                    startDateMillis = startDateMillis,
                    nextDueDateMillis = startDateMillis,
                    isEnabled = isEnabled,
                    reminderDaysBefore = sanitizedReminderDays,
                    autoRecordEnabled = autoRecordEnabled
                )
            )
        }
        processDueRecurringTransactions(System.currentTimeMillis())
    }

    suspend fun toggleRecurringEnabled(item: RecurringTransactionEntity, enabled: Boolean): List<TransactionEntity> =
        withContext(Dispatchers.IO) {
            dao.updateRecurringTransaction(item.copy(isEnabled = enabled))
            if (enabled) {
                processDueRecurringTransactions(System.currentTimeMillis())
            } else {
                emptyList()
            }
        }

    suspend fun deleteRecurringTransaction(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteRecurringTransactionById(id)
    }

    suspend fun saveFinancialGoal(
        editingId: Long?,
        name: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        iconKey: String,
        colorHex: Long,
        note: String
    ): FinancialGoalEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (editingId != null && editingId > 0L) {
            val updated = FinancialGoalEntity(
                id = editingId,
                name = cleanName,
                targetAmount = targetAmount,
                savedAmount = savedAmount.coerceAtLeast(0.0),
                targetDateMillis = targetDateMillis,
                iconKey = iconKey,
                colorHex = colorHex,
                note = note.trim()
            )
            dao.updateGoal(updated)
            updated
        } else {
            val entity = FinancialGoalEntity(
                name = cleanName,
                targetAmount = targetAmount,
                savedAmount = savedAmount.coerceAtLeast(0.0),
                targetDateMillis = targetDateMillis,
                iconKey = iconKey,
                colorHex = colorHex,
                note = note.trim()
            )
            val newId = dao.insertGoal(entity)
            entity.copy(id = newId)
        }
    }

    suspend fun adjustGoalSavedAmount(goalId: Long, deltaAmount: Double): FinancialGoalEntity? =
        withContext(Dispatchers.IO) {
            val current = dao.getGoalById(goalId) ?: return@withContext null
            val newSaved = (current.savedAmount + deltaAmount).coerceAtLeast(0.0)
            val updated = current.copy(savedAmount = newSaved)
            dao.updateGoal(updated)
            updated
        }

    suspend fun deleteFinancialGoal(goalId: Long) = withContext(Dispatchers.IO) {
        dao.deleteGoalById(goalId)
    }

    suspend fun addCustomCategory(
        name: String,
        type: TransactionType,
        iconKey: String,
        colorHex: Long
    ): CategoryEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val entity = CategoryEntity(
            name = cleanName,
            type = type.name,
            iconKey = iconKey,
            colorHex = colorHex,
            isDefault = false
        )
        val newId = dao.insertCategory(entity)
        entity.copy(id = newId)
    }

    suspend fun deleteCustomCategory(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteCustomCategoryById(id)
    }

    suspend fun saveBudget(
        yearMonth: String,
        categoryName: String,
        limitAmount: Double,
        warningThresholdPercent: Int = 80
    ) = withContext(Dispatchers.IO) {
        val existing = dao.findBudget(yearMonth, categoryName)
        if (existing != null) {
            dao.updateBudget(
                existing.copy(
                    limitAmount = limitAmount,
                    warningThresholdPercent = warningThresholdPercent
                )
            )
        } else {
            dao.insertBudget(
                BudgetEntity(
                    yearMonth = yearMonth,
                    categoryName = categoryName,
                    limitAmount = limitAmount,
                    warningThresholdPercent = warningThresholdPercent
                )
            )
        }
    }

    suspend fun deleteBudget(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteBudgetById(id)
    }

    suspend fun updateSettings(transform: (UserSettingsEntity) -> UserSettingsEntity) =
        withContext(Dispatchers.IO) {
            settingsMutex.withLock {
                val current = dao.getUserSettingsOnce() ?: UserSettingsEntity()
                dao.upsertUserSettings(transform(current))
            }
        }

    suspend fun generateTransactionsCsv(): String = withContext(Dispatchers.IO) {
        val txs = dao.getAllTransactionsOnce()
        DataExportBackupManager.buildTransactionsCsv(txs)
    }

    suspend fun generateBudgetSummariesCsv(): String = withContext(Dispatchers.IO) {
        val settings = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val budgets = dao.getAllBudgetsOnce()
        val txs = dao.getAllTransactionsOnce()
        DataExportBackupManager.buildBudgetSummariesCsv(
            budgets = budgets,
            transactions = txs,
            currencyCode = settings.currencyCode
        )
    }

    suspend fun generateFullFinancialReportCsv(): String = withContext(Dispatchers.IO) {
        val settings = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val txs = dao.getAllTransactionsOnce()
        val budgets = dao.getAllBudgetsOnce()
        DataExportBackupManager.buildFinancialReportCsv(
            transactions = txs,
            budgets = budgets,
            currencyCode = settings.currencyCode
        )
    }

    suspend fun generateProAuditReport(): String = withContext(Dispatchers.IO) {
        val settings = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val txs = dao.getAllTransactionsOnce()
        val budgets = dao.getAllBudgetsOnce()
        val recurring = dao.getAllRecurringTransactionsOnce()
        val goals = dao.getAllGoalsOnce()
        DataExportBackupManager.buildProFinancialAuditReport(
            profileName = settings.profileName,
            currencyCode = settings.currencyCode,
            transactions = txs,
            budgets = budgets,
            recurringTransactions = recurring,
            goals = goals
        )
    }

    suspend fun generateBackupJson(): String = withContext(Dispatchers.IO) {
        val settings = dao.getUserSettingsOnce() ?: UserSettingsEntity()
        val customCats = dao.getAllCategoriesOnce().filter { !it.isDefault }
        val txs = dao.getAllTransactionsOnce()
        val budgets = dao.getAllBudgetsOnce()
        val recurring = dao.getAllRecurringTransactionsOnce()
        val goals = dao.getAllGoalsOnce()

        val payload = BackupPayload(
            schemaVersion = 2,
            exportedAtMillis = System.currentTimeMillis(),
            settings = settings,
            customCategories = customCats,
            transactions = txs,
            budgets = budgets,
            recurringTransactions = recurring,
            goals = goals
        )
        DataExportBackupManager.serializeBackupJson(payload)
    }

    suspend fun restoreBackupPayload(payload: BackupPayload, replaceExisting: Boolean) =
        withContext(Dispatchers.IO) {
            if (replaceExisting) {
                dao.deleteAllTransactions()
                dao.deleteAllBudgets()
                dao.deleteAllRecurringTransactions()
                dao.deleteAllGoals()
                dao.deleteAllCustomCategories()
                ensureDefaultsInitialized()
            }

            val currentSettings = dao.getUserSettingsOnce() ?: UserSettingsEntity()
            val resolvedProfileName = payload.settings.profileName.trim().ifBlank {
                currentSettings.profileName.trim()
            }
            val resolvedCurrency = if (SupportedCurrencies.isSupported(payload.settings.currencyCode)) {
                SupportedCurrencies.optionFor(payload.settings.currencyCode).code
            } else {
                currentSettings.currencyCode
            }
            val resolvedCompleted = OnboardingValidator.canCompleteOnboarding(resolvedProfileName, resolvedCurrency)
            dao.upsertUserSettings(
                payload.settings.copy(
                    id = 1,
                    profileName = resolvedProfileName,
                    currencyCode = resolvedCurrency,
                    onboardingCompleted = resolvedCompleted
                )
            )

            val existingCats = dao.getAllCategoriesOnce()
            val newCats = payload.customCategories.filter { incoming ->
                existingCats.none {
                    it.name.equals(incoming.name, ignoreCase = true) && it.type == incoming.type
                }
            }.map { it.copy(id = 0) }
            if (newCats.isNotEmpty()) {
                dao.insertCategories(newCats)
            }

            if (replaceExisting) {
                dao.insertTransactions(payload.transactions.map { it.copy(id = 0) })
            } else {
                val existingTxs = dao.getAllTransactionsOnce()
                val toInsert = payload.transactions.filter { incoming ->
                    existingTxs.none {
                        it.dateMillis == incoming.dateMillis &&
                            it.amount == incoming.amount &&
                            it.categoryName == incoming.categoryName &&
                            it.note == incoming.note
                    }
                }.map { it.copy(id = 0) }
                if (toInsert.isNotEmpty()) {
                    dao.insertTransactions(toInsert)
                }
            }

            for (b in payload.budgets) {
                saveBudget(b.yearMonth, b.categoryName, b.limitAmount, b.warningThresholdPercent)
            }

            if (replaceExisting) {
                dao.insertRecurringTransactions(payload.recurringTransactions.map { it.copy(id = 0) })
            } else {
                val existingRec = dao.getAllRecurringTransactionsOnce()
                val toInsertRec = payload.recurringTransactions.filter { inc ->
                    existingRec.none {
                        it.note == inc.note && it.amount == inc.amount && it.frequency == inc.frequency
                    }
                }.map { it.copy(id = 0) }
                if (toInsertRec.isNotEmpty()) {
                    dao.insertRecurringTransactions(toInsertRec)
                }
            }

            if (replaceExisting) {
                dao.insertGoals(payload.goals.map { it.copy(id = 0) })
            } else {
                val existingGoals = dao.getAllGoalsOnce()
                val toInsertGoals = payload.goals.filter { inc ->
                    existingGoals.none { it.name.equals(inc.name, ignoreCase = true) }
                }.map { it.copy(id = 0) }
                if (toInsertGoals.isNotEmpty()) {
                    dao.insertGoals(toInsertGoals)
                }
            }
        }

    suspend fun clearAllUserData() = withContext(Dispatchers.IO) {
        dao.deleteAllTransactions()
        dao.deleteAllBudgets()
        dao.deleteAllRecurringTransactions()
        dao.deleteAllGoals()
        dao.deleteAllCustomCategories()
        ensureDefaultsInitialized()
    }
}
