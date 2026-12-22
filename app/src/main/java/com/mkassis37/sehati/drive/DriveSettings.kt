package com.mkassis37.sehati.drive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.BuildConfig
import com.mkassis37.sehati.R
import com.mkassis37.sehati.data.EncryptedBackup
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DriveSettings(
    backup: EncryptedBackup,
    authorization: DriveAuthorization,
    onPreview: (EncryptedBackup.BackupPreview) -> Unit
) {
    if (!BuildConfig.GOOGLE_DRIVE_ENABLED) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.drive_unavailable_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.drive_oauth_required))
                Text(stringResource(R.string.drive_manual_backup_note))
            }
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { DrivePreferences(context) }
    val drive = remember(context, backup) { DriveBackupClient(context, backup) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(prefs.status) }
    var refresh by remember { mutableIntStateOf(0) }
    var passwordMode by remember { mutableStateOf<DrivePasswordMode?>(null) }
    var showTime by remember { mutableStateOf(false) }
    var backups by remember { mutableStateOf<List<DriveFile>?>(null) }
    var restoreFile by remember { mutableStateOf<DriveFile?>(null) }
    val state = remember(refresh) {
        Triple(prefs.account, prefs.automatic, prefs.time)
    }

    fun work(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DriveNeedsConsent) {
                status = context.getString(R.string.drive_error_consent)
            } catch (_: Exception) {
                status = context.getString(R.string.drive_error_general)
            } finally {
                busy = false
                refresh++
            }
        }
    }
    LaunchedEffect(prefs) {
        while (true) {
            kotlinx.coroutines.delay(3000)
            refresh++
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(stringResource(R.string.drive_title), style = MaterialTheme.typography.titleMedium)
            Text(state.first ?: stringResource(R.string.drive_no_account))
            OutlinedButton(enabled = !busy && !authorization.busy, onClick = { authorization.request(state.first) }) {
                Text(if (state.first == null) stringResource(R.string.drive_link_account) else stringResource(R.string.drive_renew_consent))
            }
            if (authorization.status.isNotBlank() && state.first == null) Text(authorization.status)

            if (state.first != null) {
                OutlinedButton(enabled = !busy, onClick = {
                    work {
                        withContext(Dispatchers.IO) { prefs.disconnect() }
                        cancelDriveBackup(context)
                        status = context.getString(R.string.drive_disconnected)
                    }
                }) { Text(stringResource(R.string.drive_disconnect)) }
                OutlinedButton(enabled = !busy, onClick = { passwordMode = DrivePasswordMode.SCHEDULE }) {
                    Text(if (prefs.hasPassword) stringResource(R.string.drive_change_password) else stringResource(R.string.drive_set_password))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.drive_daily_backup), Modifier.weight(1f))
                    Switch(checked = state.second, enabled = !busy && prefs.hasPassword, onCheckedChange = { enabled ->
                        work {
                            withContext(Dispatchers.IO) { prefs.updateAutomatic(enabled, state.third) }
                            if (enabled) scheduleDriveBackup(context, prefs) else cancelDriveBackup(context)
                        }
                    })
                }
                OutlinedButton(enabled = !busy, onClick = { showTime = true }) { Text(stringResource(R.string.drive_backup_time, state.third)) }
                OutlinedButton(enabled = !busy, onClick = { passwordMode = DrivePasswordMode.UPLOAD }) {
                    Text(stringResource(R.string.drive_upload_now))
                }
                OutlinedButton(enabled = !busy, onClick = {
                    work { backups = drive.list(drive.grant(state.first)) }
                }) { Text(stringResource(R.string.drive_list_backups)) }
            }
            Text(stringResource(R.string.drive_last_attempt, driveTime(context, prefs.lastAttempt)))
            Text(stringResource(R.string.drive_last_success, driveTime(context, prefs.lastSuccess)))
            if (prefs.status.isNotBlank() && prefs.status != status) Text(prefs.status)
            if (status.isNotBlank()) Text(status)
            if (busy || authorization.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    backups?.let { list ->
        AlertDialog(
            onDismissRequest = { backups = null },
            title = { Text(stringResource(R.string.drive_backups_title)) },
            text = {
                Column {
                    if (list.isEmpty()) Text(stringResource(R.string.drive_no_backups))
                    list.take(12).forEach { file ->
                        TextButton(onClick = {
                            restoreFile = file
                            backups = null
                            passwordMode = DrivePasswordMode.RESTORE
                        }) { Text(file.created.ifBlank { file.name }) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { backups = null }) { Text(stringResource(R.string.drive_close)) } }
        )
    }
    passwordMode?.let { mode ->
        var password by remember(mode) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordMode = null },
            title = { Text(stringResource(R.string.drive_password_title)) },
            text = {
                Column {
                    Text(if (mode == DrivePasswordMode.RESTORE) stringResource(R.string.drive_restore_password)
                        else stringResource(R.string.drive_new_password))
                    OutlinedTextField(password, { password = it }, visualTransformation = PasswordVisualTransformation(),
                        label = { Text(stringResource(R.string.drive_password_label)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = password.length >= if (mode == DrivePasswordMode.RESTORE) 1 else 10, onClick = {
                    val pass = password.toCharArray()
                    password = ""
                    passwordMode = null
                    work {
                        try {
                            when (mode) {
                                DrivePasswordMode.SCHEDULE -> withContext(Dispatchers.IO) { prefs.updatePassword(pass) }
                                DrivePasswordMode.UPLOAD -> {
                                    prefs.recordAttempt()
                                    try {
                                        val uploaded = drive.upload(drive.grant(state.first), pass, driveBackupName())
                                        prefs.recordStatus(
                                            context.getString(R.string.drive_upload_status, uploaded.size),
                                            success = true
                                        )
                                        status = prefs.status
                                    } catch (error: Exception) {
                                        prefs.recordStatus(context.getString(R.string.drive_upload_failed))
                                        throw error
                                    }
                                }
                                DrivePasswordMode.RESTORE -> {
                                    val file = checkNotNull(restoreFile)
                                    onPreview(drive.preview(drive.grant(state.first), file, pass))
                                    restoreFile = null
                                }
                            }
                        } finally {
                            pass.fill('\u0000')
                        }
                    }
                }) { Text(stringResource(R.string.drive_continue)) }
            },
            dismissButton = { TextButton(onClick = { passwordMode = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showTime) {
        val time = rememberTimePickerState(state.third.hour, state.third.minute, true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text(stringResource(R.string.drive_local_time_title)) },
            text = { TimeInput(time) },
            confirmButton = {
                TextButton(onClick = {
                    showTime = false
                    work {
                        withContext(Dispatchers.IO) { prefs.updateAutomatic(state.second, LocalTime.of(time.hour, time.minute)) }
                        if (state.second) scheduleDriveBackup(context, prefs)
                    }
                }) { Text(stringResource(R.string.drive_save)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
}

private enum class DrivePasswordMode { SCHEDULE, UPLOAD, RESTORE }

private fun driveTime(context: android.content.Context, epoch: Long): String = if (epoch <= 0) context.getString(R.string.drive_not_recorded)
    else DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epoch))
