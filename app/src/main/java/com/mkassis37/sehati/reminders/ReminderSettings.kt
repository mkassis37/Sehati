package com.mkassis37.sehati.reminders

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ReminderSettings(reminders: MedicalReminders) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    val notificationsAllowed = remember(refresh) { reminders.notificationsAllowed }
    val exactAllowed = remember(refresh) { reminders.exactAlarmsAllowed }
    val enabled = remember(refresh) { ReminderKind.entries.associateWith(reminders::enabled) }

    fun refreshSchedule() {
        refresh++
        scope.launch {
            try {
                reminders.updateAlarms()
                message = ""
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = context.getString(com.mkassis37.sehati.R.string.reminder_error_schedule)
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshSchedule()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshSchedule()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(com.mkassis37.sehati.R.string.reminder_title), style = MaterialTheme.typography.titleMedium)
            Text(if (notificationsAllowed) stringResource(com.mkassis37.sehati.R.string.reminder_allowed) else stringResource(com.mkassis37.sehati.R.string.reminder_permission_needed))
            if (Build.VERSION.SDK_INT >= 33 && !notificationsAllowed) {
                OutlinedButton(onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text(stringResource(com.mkassis37.sehati.R.string.reminder_request_permission))
                }
            }
            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text(stringResource(com.mkassis37.sehati.R.string.reminder_android_settings)) }
            ReminderKind.entries.forEach { kind ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(kind.titleRes), Modifier.weight(1f))
                    Switch(checked = enabled.getValue(kind), onCheckedChange = {
                        reminders.setEnabled(kind, it)
                        refreshSchedule()
                    })
                }
            }
            Text(stringResource(com.mkassis37.sehati.R.string.reminder_schedule_note))
            Text(if (exactAllowed) stringResource(com.mkassis37.sehati.R.string.reminder_exact_available) else stringResource(com.mkassis37.sehati.R.string.reminder_approximate_warning))
            if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) {
                OutlinedButton(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")))
                    } catch (_: android.content.ActivityNotFoundException) {
                        message = context.getString(com.mkassis37.sehati.R.string.reminder_exact_unavailable)
                    }
                }) { Text(stringResource(com.mkassis37.sehati.R.string.reminder_exact_settings)) }
            }
            OutlinedButton(enabled = notificationsAllowed, onClick = reminders::testNotification) {
                Text(stringResource(com.mkassis37.sehati.R.string.reminder_test))
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
}
