package com.pushkar.moneyflow.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pushkar.moneyflow.MainActivity
import com.pushkar.moneyflow.R

class MoneyFlowNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_BUDGET = "moneyflow_budget_alerts"
        const val CHANNEL_RECURRING = "moneyflow_recurring_alerts"
        const val CHANNEL_GOALS = "moneyflow_goal_alerts"
        private const val PREFS_NAME = "moneyflow_notification_history"
        private const val KEY_DISPATCHED = "dispatched_keys"
        private const val MAX_STORED_KEYS = 250

        private val dispatchedKeys = mutableSetOf<String>()
    }

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    init {
        ensureChannelsCreated()
        loadPersistedKeys()
    }

    private fun loadPersistedKeys() {
        synchronized(dispatchedKeys) {
            if (dispatchedKeys.isEmpty()) {
                runCatching {
                    val saved = prefs.getStringSet(KEY_DISPATCHED, emptySet()).orEmpty()
                    dispatchedKeys.addAll(saved)
                }
            }
        }
    }

    private fun markKeyDispatchedIfNew(fullKey: String): Boolean {
        synchronized(dispatchedKeys) {
            if (!dispatchedKeys.add(fullKey)) return false
            val trimmed = if (dispatchedKeys.size > MAX_STORED_KEYS) {
                dispatchedKeys.toList().takeLast(MAX_STORED_KEYS).toMutableSet().also {
                    dispatchedKeys.clear()
                    dispatchedKeys.addAll(it)
                }
            } else {
                dispatchedKeys.toSet()
            }
            runCatching {
                prefs.edit().putStringSet(KEY_DISPATCHED, trimmed).apply()
            }
            return true
        }
    }

    private fun ensureChannelsCreated() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Warnings when monthly or category budgets approach or exceed limits"
            }

            val recurringChannel = NotificationChannel(
                CHANNEL_RECURRING,
                "Recurring Bills & Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Automated reminders and confirmations for recurring bills, subscriptions, and income"
            }

            val goalsChannel = NotificationChannel(
                CHANNEL_GOALS,
                "Savings Goals",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Milestones and reminders for financial savings goals"
            }

            manager.createNotificationChannels(
                listOf(budgetChannel, recurringChannel, goalsChannel)
            )
        }
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyBudgetWarningIfNeeded(
        uniqueKey: String,
        title: String,
        message: String,
        enabledInSettings: Boolean
    ) {
        if (!enabledInSettings || !canPostNotifications()) return
        val fullKey = "budget_$uniqueKey"
        if (!markKeyDispatchedIfNew(fullKey)) return
        postNotification(
            channelId = CHANNEL_BUDGET,
            notificationId = fullKey.hashCode(),
            title = title,
            message = message
        )
    }

    fun notifyRecurringProcessed(
        uniqueKey: String,
        title: String,
        message: String,
        enabledInSettings: Boolean
    ) {
        if (!enabledInSettings || !canPostNotifications()) return
        val fullKey = "rec_$uniqueKey"
        if (!markKeyDispatchedIfNew(fullKey)) return
        postNotification(
            channelId = CHANNEL_RECURRING,
            notificationId = fullKey.hashCode(),
            title = title,
            message = message
        )
    }

    fun notifyUpcomingRecurringReminder(
        uniqueKey: String,
        title: String,
        message: String,
        enabledInSettings: Boolean
    ) {
        if (!enabledInSettings || !canPostNotifications()) return
        val fullKey = "rec_reminder_$uniqueKey"
        if (!markKeyDispatchedIfNew(fullKey)) return
        postNotification(
            channelId = CHANNEL_RECURRING,
            notificationId = fullKey.hashCode(),
            title = title,
            message = message
        )
    }

    fun notifyGoalMilestone(
        uniqueKey: String,
        title: String,
        message: String,
        enabledInSettings: Boolean
    ) {
        if (!enabledInSettings || !canPostNotifications()) return
        val fullKey = "goal_$uniqueKey"
        if (!markKeyDispatchedIfNew(fullKey)) return
        postNotification(
            channelId = CHANNEL_GOALS,
            notificationId = fullKey.hashCode(),
            title = title,
            message = message
        )
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        message: String
    ) {
        try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(contentIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission not granted; ignore gracefully
        } catch (_: Exception) {
            // Ignore in headless test environments
        }
    }
}
