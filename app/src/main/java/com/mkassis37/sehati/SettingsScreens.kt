package com.mkassis37.sehati

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.EncryptedBackup
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.drive.DriveAuthorization
import com.mkassis37.sehati.drive.DriveSettings
import com.mkassis37.sehati.reminders.MedicalReminders
import com.mkassis37.sehati.reminders.ReminderSettings
import com.mkassis37.sehati.ui.theme.AppearanceSettings
import com.mkassis37.sehati.ui.theme.SehatiPalette
import com.mkassis37.sehati.ui.theme.ThemeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class SettingsSection(val titleRes: Int, val subtitleRes: Int) {
    MEMBERS(R.string.settings_members, R.string.settings_members_desc),
    APPEARANCE(R.string.settings_appearance, R.string.settings_appearance_desc),
    LANGUAGE(R.string.settings_language, R.string.settings_language_desc),
    SECURITY(R.string.settings_security, R.string.settings_security_desc),
    BACKUP(R.string.settings_backup, R.string.settings_backup_desc),
    DRIVE(R.string.settings_drive, R.string.settings_drive_desc),
    NOTIFICATIONS(R.string.settings_notifications, R.string.settings_notifications_desc),
    MEDICATIONS(R.string.settings_medications, R.string.settings_medications_desc),
    UPDATES(R.string.settings_updates, R.string.settings_updates_desc),
    ABOUT(R.string.settings_about, R.string.settings_about_desc),
    SUPPORT(R.string.settings_support, R.string.settings_support_desc),
    DIAGNOSTICS(R.string.settings_diagnostics, R.string.settings_diagnostics_desc)
}

@Composable
internal fun SettingsHomeScreen(onOpen: (SettingsSection) -> Unit, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 2.dp)) {
                Text(stringResource(R.string.settings_home_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.settings_home_prompt), style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(SettingsSection.entries.size) { index ->
            val section = SettingsSection.entries[index]
            SettingsNavigationCard(section, onClick = { onOpen(section) })
        }
    }
}

@Composable
private fun SettingsNavigationCard(section: SettingsSection, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().heightIn(min = 142.dp).clickable(onClick = onClick)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    section.icon(),
                    contentDescription = stringResource(section.titleRes),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(stringResource(section.titleRes), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(section.subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun SettingsSection.icon(): ImageVector = when (this) {
    SettingsSection.MEMBERS -> Icons.Outlined.People
    SettingsSection.APPEARANCE -> Icons.Outlined.Palette
    SettingsSection.LANGUAGE -> Icons.Outlined.Language
    SettingsSection.SECURITY -> Icons.Outlined.Security
    SettingsSection.BACKUP -> Icons.Outlined.Backup
    SettingsSection.DRIVE -> Icons.Outlined.CloudOff
    SettingsSection.NOTIFICATIONS -> Icons.Outlined.Notifications
    SettingsSection.MEDICATIONS -> Icons.Outlined.Medication
    SettingsSection.UPDATES -> Icons.Outlined.SystemUpdateAlt
    SettingsSection.ABOUT -> Icons.Outlined.Info
    SettingsSection.SUPPORT -> Icons.Outlined.Info
    SettingsSection.DIAGNOSTICS -> Icons.Outlined.BugReport
}

@Composable
internal fun SettingsSectionScreen(
    section: SettingsSection,
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    refreshToken: Int,
    appearance: AppearanceSettings,
    reminders: MedicalReminders,
    backup: EncryptedBackup,
    driveAuthorization: DriveAuthorization,
    onDrivePreview: (EncryptedBackup.BackupPreview) -> Unit,
    onPaletteSelected: (SehatiPalette) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onResetAppearance: () -> Unit,
    lockEnabled: Boolean,
    allowScreenshots: Boolean,
    onAllowScreenshots: (Boolean) -> Unit,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onLockNow: () -> Unit,
    timeoutMinutes: Int,
    hasPin: Boolean,
    onSetPin: () -> Unit,
    onLockEnabled: (Boolean) -> Unit,
    onBiometric: (Boolean) -> Unit,
    onTimeout: (Int) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    backupLastSuccessAt: Long?,
    backupLastSizeBytes: Long?,
    backupMessage: String,
    updateStatus: String,
    updateBusy: Boolean,
    onCheckUpdates: () -> Unit,
    selectedMemberName: String?,
    members: List<FamilyMember>,
    selectedMemberId: Long?,
    onSelectMember: (Long) -> Unit,
    onManageMembers: () -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    onOpenMedications: () -> Unit,
    onChooseMember: () -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val refresh = refreshToken
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (section) {
            SettingsSection.MEMBERS -> MembersSettingsSection(members, selectedMemberId, onSelectMember, onManageMembers, onDeleteMember)
            SettingsSection.APPEARANCE -> AppearanceSettingsSection(
                settings = appearance,
                onPaletteSelected = onPaletteSelected,
                onModeSelected = onThemeModeSelected,
                onReset = onResetAppearance
            )
            SettingsSection.LANGUAGE -> LanguageRegionSection(currentLanguage, onLanguageSelected)
            SettingsSection.SECURITY -> SecuritySection(
                lockEnabled, allowScreenshots, onAllowScreenshots, biometricEnabled, biometricAvailable,
                onLockNow, timeoutMinutes, hasPin, onSetPin, onLockEnabled, onBiometric, onTimeout
            )
            SettingsSection.BACKUP -> BackupSection(
                backupLastSuccessAt, backupLastSizeBytes, backupMessage, onExport, onImport
            )
            SettingsSection.DRIVE -> DriveSettings(backup, driveAuthorization, onDrivePreview)
            SettingsSection.NOTIFICATIONS -> ReminderSettings(reminders)
            SettingsSection.MEDICATIONS -> MedicationSettingsSection(selectedMemberName, onOpenMedications, onChooseMember)
            SettingsSection.UPDATES -> UpdatesSection(updateStatus, updateBusy, onCheckUpdates)
            SettingsSection.ABOUT -> AboutSection()
            SettingsSection.SUPPORT -> SupportSection()
            SettingsSection.DIAGNOSTICS -> DiagnosticsSection(backupLastSuccessAt)
        }
    }
}

@Composable
private fun MembersSettingsSection(
    members: List<FamilyMember>,
    selectedMemberId: Long?,
    onSelectMember: (Long) -> Unit,
    onManageMembers: () -> Unit,
    onDeleteMember: (FamilyMember) -> Unit
) {
    var memberPendingDelete by remember { mutableStateOf<FamilyMember?>(null) }
    InfoCard(stringResource(R.string.settings_members)) {
        Text(stringResource(R.string.settings_members_description), style = MaterialTheme.typography.bodySmall)
        if (members.isEmpty()) {
            Text(stringResource(R.string.settings_members_empty), style = MaterialTheme.typography.bodyMedium)
        } else {
            members.forEach { member ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelectMember(member.id) }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                        if (member.id == selectedMemberId) {
                            Text(stringResource(R.string.settings_member_current), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (member.id == selectedMemberId) {
                        Text(stringResource(R.string.settings_member_selected), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    } else {
                        TextButton(onClick = { onSelectMember(member.id) }) { Text(stringResource(R.string.settings_member_switch)) }
                    }
                    TextButton(onClick = { memberPendingDelete = member }) {
                        Text(stringResource(R.string.settings_member_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                HorizontalDivider()
            }
        }
        OutlinedButton(onClick = onManageMembers, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_manage_members))
        }
    }
    memberPendingDelete?.let { member ->
        AlertDialog(
            onDismissRequest = { memberPendingDelete = null },
            title = { Text(stringResource(R.string.main_confirm_delete_profile)) },
            text = { Text(stringResource(R.string.main_delete_profile_warning, member.fullName)) },
            confirmButton = {
                TextButton(onClick = {
                    memberPendingDelete = null
                    onDeleteMember(member)
                }) { Text(stringResource(R.string.settings_member_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun LanguageRegionSection(currentLanguage: String, onLanguageSelected: (String) -> Unit) {
    InfoCard(stringResource(R.string.language_region_title)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = currentLanguage == "ar",
                onClick = { onLanguageSelected("ar") },
                label = { Text(stringResource(R.string.language_arabic)) }
            )
            FilterChip(
                selected = currentLanguage == "en",
                onClick = { onLanguageSelected("en") },
                label = { Text(stringResource(R.string.language_english)) }
            )
        }
        Text(stringResource(R.string.language_selection_note), style = MaterialTheme.typography.bodySmall)
        InfoRow(stringResource(R.string.language_date_format), if (currentLanguage == "en") "MM/DD/YYYY" else stringResource(R.string.settings_date_format_ar))
        InfoRow(stringResource(R.string.language_time_zone), ZoneId.systemDefault().id)
        InfoRow(stringResource(R.string.language_device), Locale.getDefault().toLanguageTag())
    }
}

@Composable
private fun SecuritySection(
    lockEnabled: Boolean,
    allowScreenshots: Boolean,
    onAllowScreenshots: (Boolean) -> Unit,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onLockNow: () -> Unit,
    timeoutMinutes: Int,
    hasPin: Boolean,
    onSetPin: () -> Unit,
    onLockEnabled: (Boolean) -> Unit,
    onBiometric: (Boolean) -> Unit,
    onTimeout: (Int) -> Unit
) {
    InfoCard(stringResource(R.string.sec_app_lock)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sec_app_lock), style = MaterialTheme.typography.titleSmall)
                Text(if (hasPin) stringResource(R.string.sec_pin_saved) else stringResource(R.string.sec_pin_required), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = lockEnabled, enabled = hasPin || !lockEnabled, onCheckedChange = onLockEnabled)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (hasPin) stringResource(R.string.sec_change_pin) else stringResource(R.string.sec_setup_pin), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.sec_six_digits), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onSetPin) { Text(if (hasPin) stringResource(R.string.common_change) else stringResource(R.string.common_setup)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sec_biometric), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (biometricAvailable) stringResource(R.string.sec_bio_available) else stringResource(R.string.sec_bio_unavailable),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = biometricEnabled && biometricAvailable, enabled = biometricAvailable, onCheckedChange = onBiometric)
        }
        Text(stringResource(R.string.sec_lock_timeout, timeoutMinutes))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 5, 10, 30).forEach { minutes ->
                FilterChip(selected = timeoutMinutes == minutes, onClick = { onTimeout(minutes) }, label = { Text(stringResource(R.string.common_minutes_short, minutes)) })
            }
        }
    }
    if (lockEnabled) OutlinedButton(onClick = onLockNow) { Text(stringResource(R.string.sec_lock_now)) }
    InfoCard(stringResource(R.string.sec_screenshot_title)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sec_allow_screenshots), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (allowScreenshots) stringResource(R.string.sec_screenshots_allowed)
                    else stringResource(R.string.sec_screenshots_blocked),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = allowScreenshots, onCheckedChange = onAllowScreenshots)
        }
        Text(
            stringResource(R.string.sec_screenshot_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    InfoCard(stringResource(R.string.sec_encryption_status)) {
        InfoRow(stringResource(R.string.sec_database), stringResource(R.string.sec_sqlcipher))
        InfoRow(stringResource(R.string.sec_database_key), stringResource(R.string.sec_keystore))
        InfoRow(stringResource(R.string.sec_medical_attachments), stringResource(R.string.sec_aes_gcm))
        Text(stringResource(R.string.sec_encryption_note), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BackupSection(
    lastSuccessAt: Long?,
    lastSizeBytes: Long?,
    message: String,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    val context = LocalContext.current
    InfoCard(stringResource(R.string.backup_local_title)) {
        Text(stringResource(R.string.backup_local_note))
        HorizontalDivider()
        Text(
            lastSuccessAt?.let { stringResource(R.string.backup_last_success, formatTimestamp(it)) } ?: stringResource(R.string.backup_never_success),
            style = MaterialTheme.typography.titleSmall
        )
        lastSizeBytes?.let { Text(stringResource(R.string.backup_last_size, formatSize(context, it)), style = MaterialTheme.typography.bodySmall) }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onExport) { Text(stringResource(R.string.backup_create)) }
            OutlinedButton(onClick = onImport) { Text(stringResource(R.string.backup_restore)) }
        }
    }
}

@Composable
private fun MedicationSettingsSection(selectedMemberName: String?, onOpen: () -> Unit, onSelectMember: () -> Unit) {
    InfoCard(stringResource(R.string.settings_medications)) {
        if (selectedMemberName == null) {
            Text(stringResource(R.string.med_choose_member_first))
            Button(onClick = onSelectMember) { Text(stringResource(R.string.common_choose_member)) }
        } else {
            Text(stringResource(R.string.med_selected_member, selectedMemberName.orEmpty()))
            Text(stringResource(R.string.med_settings_note), style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOpen) { Icon(Icons.Outlined.Medication, contentDescription = null); Spacer(Modifier.size(8.dp)); Text(stringResource(R.string.med_open_record)) }
        }
    }
}

@Composable
private fun UpdatesSection(status: String, busy: Boolean, onCheck: () -> Unit) {
    InfoCard(stringResource(R.string.update_section_title)) {
        InfoRow(stringResource(R.string.app_name_label), stringResource(R.string.app_name_value))
        InfoRow(stringResource(R.string.version_label), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        InfoRow(stringResource(R.string.channel_label), if (BuildConfig.DEBUG) stringResource(R.string.debug_channel) else stringResource(R.string.release_channel))
        InfoRow("Commit", BuildConfig.SOURCE_COMMIT.ifBlank { stringResource(R.string.not_available_build) })
        Text(status, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = !busy, onClick = onCheck) { Text(if (busy) stringResource(R.string.checking) else stringResource(R.string.check_updates)) }
        Text(stringResource(R.string.update_integrity_note), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SupportSection() {
    val context = LocalContext.current
    InfoCard(stringResource(R.string.support_title)) {
        Text(stringResource(R.string.support_paragraph))
        Text("PayPal", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Button(
            onClick = {
                val paymentUri = Uri.parse("https://www.paypal.me/mkkwork")
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, paymentUri))
                }.onFailure {
                    Toast.makeText(context, context.getString(R.string.paypal_open_error), Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.support_paypal))
        }
        Text(
            stringResource(R.string.support_paypal_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AboutSection() {
    InfoCard(stringResource(R.string.about_title)) {
        InfoRow(stringResource(R.string.about_app), stringResource(R.string.about_description))
        InfoRow(stringResource(R.string.settings_version_label), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        InfoRow(stringResource(R.string.privacy_policy), stringResource(R.string.not_published))
        InfoRow(stringResource(R.string.support_label), stringResource(R.string.no_support_channel))
        Text(stringResource(R.string.about_local_data), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun DiagnosticsSection(lastBackupAt: Long?) {
    InfoCard(stringResource(R.string.diagnostics_status)) {
        InfoRow(stringResource(R.string.diagnostics_database), stringResource(R.string.diagnostics_database_on))
        InfoRow(stringResource(R.string.diagnostics_attachments), stringResource(R.string.diagnostics_attachments_on))
        InfoRow(stringResource(R.string.diagnostics_android_backup), stringResource(R.string.diagnostics_android_backup_off))
        InfoRow(stringResource(R.string.diagnostics_last_backup), lastBackupAt?.let { formatTimestamp(it) } ?: stringResource(R.string.diagnostics_no_backup))
        InfoRow(stringResource(R.string.settings_drive), if (BuildConfig.GOOGLE_DRIVE_ENABLED) stringResource(R.string.diagnostics_drive) else stringResource(R.string.diagnostics_oauth))
        InfoRow(stringResource(R.string.diagnostics_reminders_visits), stringResource(R.string.diagnostics_reminder_status))
        InfoRow(stringResource(R.string.diagnostics_pdf), stringResource(R.string.diagnostics_pdf_available))
        Text(stringResource(R.string.diagnostics_privacy_note), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(label, modifier = Modifier.weight(0.9f), style = MaterialTheme.typography.bodyMedium)
        Text(value, modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatTimestamp(timestampMillis: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestampMillis))

private fun formatSize(context: Context, bytes: Long): String = when {
    bytes < 1024L -> context.getString(R.string.bytes_value, bytes)
    else -> String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024.0))
}
