package com.pushkar.moneyflow.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.pushkar.moneyflow.data.BudgetEntity
import com.pushkar.moneyflow.data.CategoryEntity
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.FinancialGoalEntity
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.UserSettingsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val settings: UserSettingsEntity,
    val customCategories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val recurringTransactions: List<RecurringTransactionEntity>,
    val goals: List<FinancialGoalEntity>
)

sealed class BackupValidationResult {
    data class Valid(val payload: BackupPayload) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

object DataExportBackupManager {

    private const val APP_IDENTIFIER = "MoneyFlow"
    private const val CURRENT_SCHEMA_VERSION = 2

    fun buildTransactionsCsv(transactions: List<TransactionEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount,Category,Payment Method,Note")
        val sorted = transactions.sortedByDescending { it.dateMillis }
        for (tx in sorted) {
            val dateStr = FinanceFormatters.toIsoDate(tx.dateMillis)
            val typeStr = escapeCsv(tx.type)
            val amountStr = String.format(java.util.Locale.US, "%.2f", tx.amount)
            val catStr = escapeCsv(tx.categoryName)
            val methodStr = escapeCsv(tx.paymentMethod)
            val noteStr = escapeCsv(tx.note)
            sb.appendLine("$dateStr,$typeStr,$amountStr,$catStr,$methodStr,$noteStr")
        }
        return sb.toString()
    }

    fun buildBudgetSummariesCsv(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        currencyCode: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Year-Month,Category,Currency,Budget Limit,Spent Amount,Remaining Amount,Usage Percent,Warning Threshold Percent,Status"
        )
        appendBudgetSummaryRows(sb, budgets, transactions, currencyCode)
        return sb.toString()
    }

    fun buildFinancialReportCsv(
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        currencyCode: String
    ): String {
        val sb = StringBuilder()
        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpenses = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val netSavings = totalIncome - totalExpenses

        sb.appendLine("SECTION,FINANCIAL OVERVIEW SUMMARY")
        sb.appendLine("Currency,Total Transactions,Total Income,Total Expenses,Net Savings,Total Budgets")
        sb.appendLine(
            listOf(
                escapeCsv(currencyCode),
                transactions.size.toString(),
                String.format(java.util.Locale.US, "%.2f", totalIncome),
                String.format(java.util.Locale.US, "%.2f", totalExpenses),
                String.format(java.util.Locale.US, "%.2f", netSavings),
                budgets.size.toString()
            ).joinToString(",")
        )
        sb.appendLine()

        sb.appendLine("SECTION,BUDGET SUMMARIES")
        sb.appendLine(
            "Year-Month,Category,Currency,Budget Limit,Spent Amount,Remaining Amount,Usage Percent,Warning Threshold Percent,Status"
        )
        appendBudgetSummaryRows(sb, budgets, transactions, currencyCode)
        sb.appendLine()

        sb.appendLine("SECTION,TRANSACTION HISTORY")
        sb.appendLine("Date,Type,Amount,Currency,Category,Payment Method,Note")
        val sortedTxs = transactions.sortedByDescending { it.dateMillis }
        for (tx in sortedTxs) {
            val dateStr = FinanceFormatters.toIsoDate(tx.dateMillis)
            val typeStr = escapeCsv(tx.type)
            val amountStr = String.format(java.util.Locale.US, "%.2f", tx.amount)
            val currStr = escapeCsv(currencyCode)
            val catStr = escapeCsv(tx.categoryName)
            val methodStr = escapeCsv(tx.paymentMethod)
            val noteStr = escapeCsv(tx.note)
            sb.appendLine("$dateStr,$typeStr,$amountStr,$currStr,$catStr,$methodStr,$noteStr")
        }
        return sb.toString()
    }

    private fun appendBudgetSummaryRows(
        sb: StringBuilder,
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        currencyCode: String
    ) {
        val expenseTxs = transactions.filter { it.type == "EXPENSE" }
        val sortedBudgets = budgets.sortedWith(
            compareByDescending<BudgetEntity> { it.yearMonth }
                .thenBy { if (it.categoryName == "OVERALL") 0 else 1 }
                .thenBy { it.categoryName.lowercase() }
        )

        for (budget in sortedBudgets) {
            val monthExpenses = expenseTxs.filter { it.yearMonth == budget.yearMonth }
            val spent = if (budget.categoryName == "OVERALL") {
                monthExpenses.sumOf { it.amount }
            } else {
                monthExpenses
                    .filter { it.categoryName.equals(budget.categoryName, ignoreCase = true) }
                    .sumOf { it.amount }
            }
            val remaining = budget.limitAmount - spent
            val usagePercent = if (budget.limitAmount > 0.0) (spent / budget.limitAmount) * 100.0 else 0.0
            val status = when {
                budget.limitAmount > 0.0 && spent > budget.limitAmount -> "EXCEEDED"
                budget.limitAmount > 0.0 && usagePercent >= budget.warningThresholdPercent -> "NEAR_LIMIT"
                else -> "ON_TRACK"
            }

            sb.appendLine(
                listOf(
                    escapeCsv(budget.yearMonth),
                    escapeCsv(budget.categoryName),
                    escapeCsv(currencyCode),
                    String.format(java.util.Locale.US, "%.2f", budget.limitAmount),
                    String.format(java.util.Locale.US, "%.2f", spent),
                    String.format(java.util.Locale.US, "%.2f", remaining),
                    String.format(java.util.Locale.US, "%.1f", usagePercent),
                    budget.warningThresholdPercent.toString(),
                    status
                ).joinToString(",")
            )
        }
    }

    fun buildProFinancialAuditReport(
        profileName: String,
        currencyCode: String,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        recurringTransactions: List<RecurringTransactionEntity>,
        goals: List<FinancialGoalEntity>
    ): String {
        val sb = StringBuilder()
        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpenses = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val netSavings = totalIncome - totalExpenses

        sb.appendLine("====================================================")
        sb.appendLine("MONEYFLOW PRO — EXECUTIVE FINANCIAL AUDIT REPORT")
        sb.appendLine("====================================================")
        sb.appendLine("Account Holder: ${profileName.ifBlank { "MoneyFlow User" }}")
        sb.appendLine("Currency: $currencyCode")
        sb.appendLine("Generated At: ${FinanceFormatters.formatDateTimeDisplay(System.currentTimeMillis())}")
        sb.appendLine()
        sb.appendLine("--- 1. EXECUTIVE CASHFLOW SUMMARY ---")
        sb.appendLine("Total Recorded Income:   ${FinanceFormatters.formatCurrency(totalIncome, currencyCode)}")
        sb.appendLine("Total Recorded Expenses: ${FinanceFormatters.formatCurrency(totalExpenses, currencyCode)}")
        sb.appendLine("Net Cumulative Savings:  ${FinanceFormatters.formatCurrency(netSavings, currencyCode, showSign = true)}")
        sb.appendLine("Total Transactions:      ${transactions.size}")
        sb.appendLine()
        sb.appendLine("--- 2. EXPENSE BREAKDOWN BY CATEGORY ---")
        val byCat = transactions.filter { it.type == "EXPENSE" }
            .groupBy { it.categoryName }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { it.amount } }
        if (byCat.isEmpty()) {
            sb.appendLine("No expenses recorded.")
        } else {
            for ((cat, list) in byCat) {
                val sum = list.sumOf { it.amount }
                val pct = if (totalExpenses > 0.0) (sum / totalExpenses) * 100.0 else 0.0
                sb.appendLine(
                    String.format(
                        java.util.Locale.US,
                        "• %-16s : %s (%.1f%% across %d tx)",
                        cat,
                        FinanceFormatters.formatCurrency(sum, currencyCode),
                        pct,
                        list.size
                    )
                )
            }
        }
        sb.appendLine()
        sb.appendLine("--- 3. SAVINGS GOALS STATUS (${goals.size}) ---")
        if (goals.isEmpty()) {
            sb.appendLine("No savings goals configured.")
        } else {
            for (g in goals) {
                sb.appendLine(
                    "• ${g.name}: ${FinanceFormatters.formatCurrency(g.savedAmount, currencyCode)} / " +
                        "${FinanceFormatters.formatCurrency(g.targetAmount, currencyCode)} " +
                        "(${String.format(java.util.Locale.US, "%.1f", g.progressPercent)}%)"
                )
            }
        }
        sb.appendLine()
        sb.appendLine("--- 4. ACTIVE RECURRING SCHEDULES (${recurringTransactions.count { it.isEnabled }}) ---")
        val activeRec = recurringTransactions.filter { it.isEnabled }
        if (activeRec.isEmpty()) {
            sb.appendLine("No active recurring schedules.")
        } else {
            for (r in activeRec) {
                sb.appendLine(
                    "• [${r.frequency}] ${r.note.ifBlank { r.categoryName }} (${r.type}): " +
                        FinanceFormatters.formatCurrency(r.amount, currencyCode)
                )
            }
        }
        sb.appendLine()
        sb.appendLine("--- 5. CONFIGURED BUDGETS (${budgets.size}) ---")
        if (budgets.isEmpty()) {
            sb.appendLine("No budgets configured.")
        } else {
            for (b in budgets) {
                sb.appendLine(
                    "• ${b.yearMonth} | ${b.categoryName}: Limit ${FinanceFormatters.formatCurrency(b.limitAmount, currencyCode)}"
                )
            }
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    fun serializeBackupJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("appIdentifier", APP_IDENTIFIER)
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAtMillis", payload.exportedAtMillis)

        val settingsObj = JSONObject().apply {
            put("profileName", payload.settings.profileName)
            put("currencyCode", payload.settings.currencyCode)
            put("themeMode", payload.settings.themeMode)
            put("dynamicColorEnabled", payload.settings.dynamicColorEnabled)
            put("budgetAlertsEnabled", payload.settings.budgetAlertsEnabled)
            put("dailyReminderEnabled", payload.settings.dailyReminderEnabled)
            put("recurringAlertsEnabled", payload.settings.recurringAlertsEnabled)
            put("goalRemindersEnabled", payload.settings.goalRemindersEnabled)
            put("rewardedAdsWatchedCount", payload.settings.rewardedAdsWatchedCount)
            put("temporaryProExpiresAtMillis", payload.settings.temporaryProExpiresAtMillis)
            put("onboardingCompleted", payload.settings.onboardingCompleted)
        }
        root.put("settings", settingsObj)

        val catArray = JSONArray()
        for (cat in payload.customCategories) {
            catArray.put(
                JSONObject().apply {
                    put("name", cat.name)
                    put("type", cat.type)
                    put("iconKey", cat.iconKey)
                    put("colorHex", cat.colorHex)
                    put("isDefault", cat.isDefault)
                }
            )
        }
        root.put("customCategories", catArray)

        val txArray = JSONArray()
        for (tx in payload.transactions) {
            txArray.put(
                JSONObject().apply {
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("categoryName", tx.categoryName)
                    put("categoryIcon", tx.categoryIcon)
                    put("categoryColorHex", tx.categoryColorHex)
                    put("dateMillis", tx.dateMillis)
                    put("yearMonth", tx.yearMonth)
                    put("note", tx.note)
                    put("paymentMethod", tx.paymentMethod)
                    put("isSampleData", tx.isSampleData)
                    if (tx.recurringSourceId != null) put("recurringSourceId", tx.recurringSourceId)
                    if (tx.recurringPeriodKey != null) put("recurringPeriodKey", tx.recurringPeriodKey)
                    put("createdAt", tx.createdAt)
                }
            )
        }
        root.put("transactions", txArray)

        val budgetArray = JSONArray()
        for (b in payload.budgets) {
            budgetArray.put(
                JSONObject().apply {
                    put("yearMonth", b.yearMonth)
                    put("categoryName", b.categoryName)
                    put("limitAmount", b.limitAmount)
                    put("warningThresholdPercent", b.warningThresholdPercent)
                }
            )
        }
        root.put("budgets", budgetArray)

        val recArray = JSONArray()
        for (r in payload.recurringTransactions) {
            recArray.put(
                JSONObject().apply {
                    put("amount", r.amount)
                    put("type", r.type)
                    put("categoryName", r.categoryName)
                    put("categoryIcon", r.categoryIcon)
                    put("categoryColorHex", r.categoryColorHex)
                    put("paymentMethod", r.paymentMethod)
                    put("note", r.note)
                    put("frequency", r.frequency)
                    put("startDateMillis", r.startDateMillis)
                    put("nextDueDateMillis", r.nextDueDateMillis)
                    if (r.lastProcessedDateMillis != null) put("lastProcessedDateMillis", r.lastProcessedDateMillis)
                    put("isEnabled", r.isEnabled)
                    put("reminderDaysBefore", r.reminderDaysBefore)
                    put("autoRecordEnabled", r.autoRecordEnabled)
                    put("createdAt", r.createdAt)
                }
            )
        }
        root.put("recurringTransactions", recArray)

        val goalArray = JSONArray()
        for (g in payload.goals) {
            goalArray.put(
                JSONObject().apply {
                    put("name", g.name)
                    put("targetAmount", g.targetAmount)
                    put("savedAmount", g.savedAmount)
                    put("targetDateMillis", g.targetDateMillis)
                    put("iconKey", g.iconKey)
                    put("colorHex", g.colorHex)
                    put("note", g.note)
                    put("createdAt", g.createdAt)
                }
            )
        }
        root.put("goals", goalArray)

        return root.toString(2)
    }

    fun validateAndParseBackupJson(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("The selected backup file is empty.")
        }
        return try {
            val root = JSONObject(rawJson)
            val appId = root.optString("appIdentifier", "")
            if (appId != APP_IDENTIFIER) {
                return BackupValidationResult.Invalid("Invalid backup file: Not a MoneyFlow backup archive.")
            }
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion < 1 || schemaVersion > CURRENT_SCHEMA_VERSION) {
                return BackupValidationResult.Invalid("Unsupported backup schema version ($schemaVersion).")
            }

            val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

            val settingsObj = root.optJSONObject("settings")
            val settings = if (settingsObj != null) {
                val restoredName = settingsObj.optString("profileName", "").trim().let {
                    if (it == "Alex Rivera") "" else it
                }
                val restoredCurrency = settingsObj.optString("currencyCode", "INR").ifBlank { "INR" }
                UserSettingsEntity(
                    id = 1,
                    profileName = restoredName,
                    currencyCode = restoredCurrency,
                    themeMode = settingsObj.optString("themeMode", "SYSTEM").ifBlank { "SYSTEM" },
                    dynamicColorEnabled = settingsObj.optBoolean("dynamicColorEnabled", false),
                    budgetAlertsEnabled = settingsObj.optBoolean("budgetAlertsEnabled", true),
                    dailyReminderEnabled = settingsObj.optBoolean("dailyReminderEnabled", false),
                    recurringAlertsEnabled = settingsObj.optBoolean("recurringAlertsEnabled", true),
                    goalRemindersEnabled = settingsObj.optBoolean("goalRemindersEnabled", true),
                    rewardedAdsWatchedCount = settingsObj.optInt("rewardedAdsWatchedCount", 0).coerceIn(0, 3),
                    temporaryProExpiresAtMillis = settingsObj.optLong("temporaryProExpiresAtMillis", 0L).coerceAtLeast(0L),
                    onboardingCompleted = settingsObj.optBoolean("onboardingCompleted", restoredName.length >= 2)
                )
            } else {
                UserSettingsEntity()
            }

            val customCats = mutableListOf<CategoryEntity>()
            val catArray = root.optJSONArray("customCategories") ?: JSONArray()
            for (i in 0 until catArray.length()) {
                val obj = catArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                val type = obj.optString("type", "EXPENSE").trim()
                if (name.isEmpty() || (type != "EXPENSE" && type != "INCOME")) continue
                customCats.add(
                    CategoryEntity(
                        name = name,
                        type = type,
                        iconKey = obj.optString("iconKey", "other"),
                        colorHex = obj.optLong("colorHex", 0xFF64748B),
                        isDefault = obj.optBoolean("isDefault", false)
                    )
                )
            }

            val transactions = mutableListOf<TransactionEntity>()
            val txArray = root.optJSONArray("transactions")
                ?: return BackupValidationResult.Invalid("Backup file is missing the 'transactions' array.")

            for (i in 0 until txArray.length()) {
                val obj = txArray.optJSONObject(i)
                    ?: return BackupValidationResult.Invalid("Corrupted transaction entry at index $i.")
                val amount = obj.optDouble("amount", -1.0)
                val type = obj.optString("type", "")
                val categoryName = obj.optString("categoryName", "").trim()
                val dateMillis = obj.optLong("dateMillis", -1L)
                if (amount <= 0.0 || amount.isNaN() || (type != "EXPENSE" && type != "INCOME") || categoryName.isEmpty() || dateMillis <= 0L) {
                    return BackupValidationResult.Invalid("Invalid transaction data at record #${i + 1}.")
                }
                val yearMonth = obj.optString("yearMonth", "").ifBlank {
                    FinanceFormatters.toYearMonth(dateMillis)
                }
                transactions.add(
                    TransactionEntity(
                        amount = amount,
                        type = type,
                        categoryName = categoryName,
                        categoryIcon = obj.optString("categoryIcon", "other"),
                        categoryColorHex = obj.optLong("categoryColorHex", 0xFF64748B),
                        dateMillis = dateMillis,
                        yearMonth = yearMonth,
                        note = obj.optString("note", categoryName),
                        paymentMethod = obj.optString("paymentMethod", "Card"),
                        isSampleData = obj.optBoolean("isSampleData", false),
                        recurringSourceId = if (obj.has("recurringSourceId")) obj.optLong("recurringSourceId") else null,
                        recurringPeriodKey = if (obj.has("recurringPeriodKey")) obj.optString("recurringPeriodKey") else null,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val budgets = mutableListOf<BudgetEntity>()
            val budgetArray = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budgetArray.length()) {
                val obj = budgetArray.optJSONObject(i) ?: continue
                val ym = obj.optString("yearMonth", "").trim()
                val catName = obj.optString("categoryName", "").trim()
                val limit = obj.optDouble("limitAmount", -1.0)
                if (ym.isEmpty() || catName.isEmpty() || limit <= 0.0) continue
                budgets.add(
                    BudgetEntity(
                        yearMonth = ym,
                        categoryName = catName,
                        limitAmount = limit,
                        warningThresholdPercent = obj.optInt("warningThresholdPercent", 80).coerceIn(50, 100)
                    )
                )
            }

            val recurringList = mutableListOf<RecurringTransactionEntity>()
            val recArray = root.optJSONArray("recurringTransactions") ?: JSONArray()
            for (i in 0 until recArray.length()) {
                val obj = recArray.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", -1.0)
                val type = obj.optString("type", "")
                val catName = obj.optString("categoryName", "").trim()
                if (amount <= 0.0 || (type != "EXPENSE" && type != "INCOME") || catName.isEmpty()) continue
                val startMillis = obj.optLong("startDateMillis", System.currentTimeMillis())
                recurringList.add(
                    RecurringTransactionEntity(
                        amount = amount,
                        type = type,
                        categoryName = catName,
                        categoryIcon = obj.optString("categoryIcon", "other"),
                        categoryColorHex = obj.optLong("categoryColorHex", 0xFF64748B),
                        paymentMethod = obj.optString("paymentMethod", "Card"),
                        note = obj.optString("note", catName),
                        frequency = obj.optString("frequency", "MONTHLY"),
                        startDateMillis = startMillis,
                        nextDueDateMillis = obj.optLong("nextDueDateMillis", startMillis),
                        lastProcessedDateMillis = if (obj.has("lastProcessedDateMillis")) obj.optLong("lastProcessedDateMillis") else null,
                        isEnabled = obj.optBoolean("isEnabled", true),
                        reminderDaysBefore = obj.optInt("reminderDaysBefore", 1).coerceIn(-1, 30),
                        autoRecordEnabled = obj.optBoolean("autoRecordEnabled", true),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val goals = mutableListOf<FinancialGoalEntity>()
            val goalArray = root.optJSONArray("goals") ?: JSONArray()
            for (i in 0 until goalArray.length()) {
                val obj = goalArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                val target = obj.optDouble("targetAmount", -1.0)
                val saved = obj.optDouble("savedAmount", 0.0)
                if (name.isEmpty() || target <= 0.0 || saved < 0.0) continue
                goals.add(
                    FinancialGoalEntity(
                        name = name,
                        targetAmount = target,
                        savedAmount = saved,
                        targetDateMillis = obj.optLong("targetDateMillis", System.currentTimeMillis()),
                        iconKey = obj.optString("iconKey", "wallet"),
                        colorHex = obj.optLong("colorHex", 0xFF10B981),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            BackupValidationResult.Valid(
                BackupPayload(
                    schemaVersion = schemaVersion,
                    exportedAtMillis = exportedAt,
                    settings = settings,
                    customCategories = customCats,
                    transactions = transactions,
                    budgets = budgets,
                    recurringTransactions = recurringList,
                    goals = goals
                )
            )
        } catch (e: Exception) {
            BackupValidationResult.Invalid("Malformed or corrupted backup file: ${e.localizedMessage ?: "Invalid JSON format"}")
        }
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Unable to open output stream for selected file.")
            }
        }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("Unable to read from selected file.")
            }
        }

    suspend fun shareFileContent(
        context: Context,
        fileName: String,
        mimeType: String,
        chooserTitle: String,
        content: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            val file = File(exportDir, fileName)
            file.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            withContext(Dispatchers.Main) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
    }
}
