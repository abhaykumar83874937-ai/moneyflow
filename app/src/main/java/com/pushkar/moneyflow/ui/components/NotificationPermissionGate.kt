package com.pushkar.moneyflow.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

@Stable
class NotificationPermissionGate(
    private val context: Context,
    private val launchSystemPrompt: () -> Unit,
    private val onShowRationaleDialog: (Boolean) -> Unit,
    initialGranted: Boolean
) {
    var hasPermission by mutableStateOf(initialGranted)
        internal set

    internal var pendingAction: (() -> Unit)? = null
    internal var openedSettingsForPendingAction: Boolean = false

    fun refreshPermissionState(): Boolean {
        val granted = hasNotificationPermission(context)
        hasPermission = granted
        if (granted && openedSettingsForPendingAction) {
            openedSettingsForPendingAction = false
            val action = pendingAction
            pendingAction = null
            action?.invoke()
        }
        return granted
    }

    /**
     * Requests POST_NOTIFICATIONS immediately if missing.
     * The [onGranted] callback is strictly executed ONLY after permission is granted.
     */
    fun runWithPermission(onGranted: () -> Unit) {
        if (hasNotificationPermission(context)) {
            hasPermission = true
            pendingAction = null
            onGranted()
            return
        }
        pendingAction = onGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launchSystemPrompt()
        } else {
            hasPermission = true
            pendingAction = null
            onGranted()
        }
    }

    fun requestNow() {
        if (!hasNotificationPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launchSystemPrompt()
        } else {
            refreshPermissionState()
        }
    }

    internal fun onSystemPermissionResult(granted: Boolean) {
        hasPermission = granted || hasNotificationPermission(context)
        if (hasPermission) {
            onShowRationaleDialog(false)
            openedSettingsForPendingAction = false
            val action = pendingAction
            pendingAction = null
            action?.invoke()
        } else {
            onShowRationaleDialog(true)
        }
    }
}

@Composable
fun rememberNotificationPermissionGate(
    reasonDescription: String = "Allow notifications so MoneyFlow can send timely bill reminders, budget limit alerts, and savings milestones.",
    onPermissionStatusChanged: (Boolean) -> Unit = {}
): NotificationPermissionGate {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var showDialog by remember { mutableStateOf(false) }
    var gateRef by remember { mutableStateOf<NotificationPermissionGate?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        gateRef?.onSystemPermissionResult(granted)
        onPermissionStatusChanged(granted || hasNotificationPermission(context))
    }

    val gate = remember(context) {
        NotificationPermissionGate(
            context = context,
            launchSystemPrompt = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onShowRationaleDialog = { visible ->
                showDialog = visible
            },
            initialGranted = hasNotificationPermission(context)
        )
    }
    gateRef = gate

    DisposableEffect(lifecycleOwner, gate) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = gate.refreshPermissionState()
                onPermissionStatusChanged(granted)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showDialog) {
        val canPromptInDialog = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )

        AlertDialog(
            onDismissRequest = {
                showDialog = false
                gate.pendingAction = null
                gate.openedSettingsForPendingAction = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "Notification permission required",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Allow Notifications to Save",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = reasonDescription,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (canPromptInDialog) {
                            "Tap 'Allow Now' to grant permission in one click and save your changes."
                        } else {
                            "Notification permission is currently turned off in Android settings. Tap 'Allow in Settings' to enable it in one step."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDialog = false
                        if (canPromptInDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            gate.openedSettingsForPendingAction = true
                            openAppNotificationSettings(context)
                        }
                    },
                    modifier = Modifier.testTag("permission_gate_allow_button")
                ) {
                    Text(if (canPromptInDialog) "Allow Now" else "Allow in Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDialog = false
                        gate.pendingAction = null
                        gate.openedSettingsForPendingAction = false
                    },
                    modifier = Modifier.testTag("permission_gate_cancel_button")
                ) {
                    Text("Not Now")
                }
            }
        )
    }

    return gate
}
