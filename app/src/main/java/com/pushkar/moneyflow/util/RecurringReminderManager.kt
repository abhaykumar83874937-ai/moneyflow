package com.pushkar.moneyflow.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.MoneyFlowDatabase
import com.pushkar.moneyflow.data.MoneyFlowRepository
import com.pushkar.moneyflow.data.PaymentMethod
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

data class UpcomingRecurringReminder(
    val rule: RecurringTransactionEntity,
    val daysUntilDue: Int,
    val dueCycleKey: String,
    val isDueToday: Boolean,
    val isOverdue: Boolean
)

data class RecurringCashflowSummary(
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val netMonthlyRecurring: Double = 0.0,
    val dueWithin7DaysCount: Int = 0,
    val overdueCount: Int = 0
)

data class RecurringTemplate(
    val title: String,
    val type: TransactionType,
    val suggestedCategoryName: String,
    val frequency: RecurringFrequency,
    val paymentMethod: String,
    val defaultReminderDaysBefore: Int,
    val defaultAutoRecord: Boolean
)

object RecurringReminderEngine {

    private const val ONE_DAY_MS = 24 * 60 * 60 * 1000L

    val reminderDayOptions: List<Pair<Int, String>> = listOf(
        -1 to "Off",
        0 to "On due date",
        1 to "1 day before",
        3 to "3 days before",
        7 to "7 days before"
    )

    val quickTemplates: List<RecurringTemplate> = listOf(
        RecurringTemplate(
            title = "Monthly Rent",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Bills",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.BANK_TRANSFER.label,
            defaultReminderDaysBefore = 3,
            defaultAutoRecord = false
        ),
        RecurringTemplate(
            title = "Electricity Bill",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Bills",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.DIGITAL_WALLET.label,
            defaultReminderDaysBefore = 3,
            defaultAutoRecord = false
        ),
        RecurringTemplate(
            title = "Internet / Wi-Fi",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Bills",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.CARD.label,
            defaultReminderDaysBefore = 1,
            defaultAutoRecord = true
        ),
        RecurringTemplate(
            title = "Streaming Subscription",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Entertainment",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.CARD.label,
            defaultReminderDaysBefore = 1,
            defaultAutoRecord = true
        ),
        RecurringTemplate(
            title = "Phone & Data Plan",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Bills",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.DIGITAL_WALLET.label,
            defaultReminderDaysBefore = 1,
            defaultAutoRecord = true
        ),
        RecurringTemplate(
            title = "Gym Membership",
            type = TransactionType.EXPENSE,
            suggestedCategoryName = "Health",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.CARD.label,
            defaultReminderDaysBefore = 1,
            defaultAutoRecord = true
        ),
        RecurringTemplate(
            title = "Monthly Salary",
            type = TransactionType.INCOME,
            suggestedCategoryName = "Salary",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.BANK_TRANSFER.label,
            defaultReminderDaysBefore = 0,
            defaultAutoRecord = true
        ),
        RecurringTemplate(
            title = "Freelance Retainer",
            type = TransactionType.INCOME,
            suggestedCategoryName = "Business",
            frequency = RecurringFrequency.MONTHLY,
            paymentMethod = PaymentMethod.BANK_TRANSFER.label,
            defaultReminderDaysBefore = 1,
            defaultAutoRecord = false
        )
    )

    fun localStartOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun daysUntilDue(nextDueDateMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val todayStart = localStartOfDay(nowMillis)
        val dueStart = localStartOfDay(nextDueDateMillis)
        return ((dueStart - todayStart) / ONE_DAY_MS).toInt()
    }

    fun findUpcomingReminders(
        rules: List<RecurringTransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<UpcomingRecurringReminder> {
        val todayIso = FinanceFormatters.toIsoDate(nowMillis)
        return rules.mapNotNull { rule ->
            if (!rule.isEnabled || rule.reminderDaysBefore < 0) return@mapNotNull null
            val daysLeft = daysUntilDue(rule.nextDueDateMillis, nowMillis)
            val isOverdue = !rule.autoRecordEnabled && daysLeft < 0
            val isWithinLeadWindow = daysLeft in 0..rule.reminderDaysBefore

            if (!isOverdue && !isWithinLeadWindow) return@mapNotNull null

            val dueIso = FinanceFormatters.toIsoDate(rule.nextDueDateMillis)
            val cycleKey = if (isOverdue) {
                "${rule.id}_overdue_${dueIso}_$todayIso"
            } else {
                "${rule.id}_due_${dueIso}_lead${rule.reminderDaysBefore}"
            }

            UpcomingRecurringReminder(
                rule = rule,
                daysUntilDue = daysLeft,
                dueCycleKey = cycleKey,
                isDueToday = daysLeft == 0,
                isOverdue = isOverdue
            )
        }.sortedWith(compareBy<UpcomingRecurringReminder> { it.daysUntilDue }.thenBy { it.rule.nextDueDateMillis })
    }

    fun findDueSoonForDisplay(
        rules: List<RecurringTransactionEntity>,
        windowDays: Int = 7,
        nowMillis: Long = System.currentTimeMillis()
    ): List<UpcomingRecurringReminder> {
        return rules.mapNotNull { rule ->
            if (!rule.isEnabled) return@mapNotNull null
            val daysLeft = daysUntilDue(rule.nextDueDateMillis, nowMillis)
            val isOverdue = daysLeft < 0
            if (daysLeft > windowDays) return@mapNotNull null
            val dueIso = FinanceFormatters.toIsoDate(rule.nextDueDateMillis)
            UpcomingRecurringReminder(
                rule = rule,
                daysUntilDue = daysLeft,
                dueCycleKey = "${rule.id}_$dueIso",
                isDueToday = daysLeft == 0,
                isOverdue = isOverdue
            )
        }.sortedBy { it.daysUntilDue }
    }

    fun computeCashflowSummary(
        rules: List<RecurringTransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): RecurringCashflowSummary {
        var monthlyIncome = 0.0
        var monthlyExpense = 0.0
        var dueSoonCount = 0
        var overdueCount = 0

        val activeRules = rules.filter { it.isEnabled }
        for (rule in activeRules) {
            val freq = runCatching { RecurringFrequency.valueOf(rule.frequency) }
                .getOrDefault(RecurringFrequency.MONTHLY)
            val multiplier = when (freq) {
                RecurringFrequency.DAILY -> 30.0
                RecurringFrequency.WEEKLY -> 4.3333333333
                RecurringFrequency.MONTHLY -> 1.0
                RecurringFrequency.YEARLY -> 1.0 / 12.0
            }
            val monthlyEq = rule.amount * multiplier
            if (rule.type == TransactionType.INCOME.name) {
                monthlyIncome += monthlyEq
            } else {
                monthlyExpense += monthlyEq
            }

            val daysLeft = daysUntilDue(rule.nextDueDateMillis, nowMillis)
            if (daysLeft < 0 && !rule.autoRecordEnabled) {
                overdueCount++
            }
            if (daysLeft <= 7) {
                dueSoonCount++
            }
        }

        return RecurringCashflowSummary(
            activeCount = activeRules.size,
            pausedCount = rules.size - activeRules.size,
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            netMonthlyRecurring = monthlyIncome - monthlyExpense,
            dueWithin7DaysCount = dueSoonCount,
            overdueCount = overdueCount
        )
    }

    fun formatReminderTimingLabel(reminderDaysBefore: Int): String {
        return when {
            reminderDaysBefore < 0 -> "Reminder Off"
            reminderDaysBefore == 0 -> "Remind on due date"
            reminderDaysBefore == 1 -> "Remind 1 day before"
            else -> "Remind $reminderDaysBefore days before"
        }
    }

    fun formatDueBadgeText(
        item: RecurringTransactionEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (!item.isEnabled) return "Paused"
        val daysLeft = daysUntilDue(item.nextDueDateMillis, nowMillis)
        return when {
            daysLeft < -1 -> "Overdue by ${-daysLeft}d"
            daysLeft == -1 -> "Due yesterday"
            daysLeft == 0 -> "Due today"
            daysLeft == 1 -> "Due tomorrow"
            daysLeft <= 7 -> "Due in ${daysLeft}d"
            else -> "Next: ${FinanceFormatters.formatDateDisplay(item.nextDueDateMillis)}"
        }
    }

    fun buildReminderNotificationContent(
        reminder: UpcomingRecurringReminder,
        currencyCode: String
    ): Pair<String, String> {
        val rule = reminder.rule
        val name = rule.note.ifBlank { rule.categoryName }
        val amountText = FinanceFormatters.formatCurrency(rule.amount, currencyCode)
        val isIncome = rule.type == TransactionType.INCOME.name

        val title = when {
            reminder.isOverdue -> "Overdue Bill: $name"
            reminder.isDueToday && isIncome -> "Recurring Income Due Today"
            reminder.isDueToday -> "Bill Due Today: $name"
            reminder.daysUntilDue == 1 && isIncome -> "Upcoming Income Tomorrow"
            reminder.daysUntilDue == 1 -> "Upcoming Bill Tomorrow: $name"
            isIncome -> "Upcoming Income in ${reminder.daysUntilDue} Days"
            else -> "Upcoming Bill in ${reminder.daysUntilDue} Days: $name"
        }

        val actionHint = if (rule.autoRecordEnabled) {
            "Scheduled to auto-record on ${FinanceFormatters.formatDateDisplay(rule.nextDueDateMillis)}."
        } else {
            "Due ${FinanceFormatters.formatDateDisplay(rule.nextDueDateMillis)}. Open MoneyFlow to mark as paid."
        }
        val message = "$name ($amountText • ${rule.categoryName}) — $actionHint"
        return title to message
    }
}

object RecurringReminderScheduler {
    const val ACTION_CHECK_RECURRING_REMINDERS = "com.pushkar.moneyflow.ACTION_CHECK_RECURRING_REMINDERS"
    private const val REQUEST_CODE_DAILY_CHECK = 4107

    fun computeNextDailyTriggerMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun scheduleDailyCheck(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        runCatching {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildPendingIntent(appContext)
            val firstTriggerAt = computeNextDailyTriggerMillis(nowMillis)
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                firstTriggerAt,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        }
    }

    fun cancelDailyCheck(context: Context) {
        runCatching {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(buildPendingIntent(appContext))
        }
    }

    fun syncSchedule(context: Context, enabled: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        if (enabled) {
            scheduleDailyCheck(context, nowMillis)
        } else {
            cancelDailyCheck(context)
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, RecurringReminderReceiver::class.java).apply {
            action = ACTION_CHECK_RECURRING_REMINDERS
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_CHECK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class RecurringReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != null &&
            action != RecurringReminderScheduler.ACTION_CHECK_RECURRING_REMINDERS &&
            action != Intent.ACTION_BOOT_COMPLETED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val db = MoneyFlowDatabase.getInstance(appContext)
                val repository = MoneyFlowRepository(db.moneyFlowDao())
                val notificationHelper = MoneyFlowNotificationHelper(appContext)
                val settings = db.moneyFlowDao().getUserSettingsOnce()
                if (settings?.recurringAlertsEnabled != false) {
                    RecurringReminderScheduler.scheduleDailyCheck(appContext)
                }
                repository.runAutomatedRecurringCheck(
                    notificationHelper = notificationHelper,
                    nowMillis = System.currentTimeMillis()
                )
            } catch (_: Exception) {
                // Keep receiver resilient on background wakeups
            } finally {
                pendingResult.finish()
            }
        }
    }
}
