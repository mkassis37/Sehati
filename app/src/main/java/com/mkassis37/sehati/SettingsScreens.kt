package com.mkassis37.sehati

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdateAlt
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.AppLanguage
import com.mkassis37.sehati.data.EncryptedBackup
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

internal enum class SettingsSection(val title: String, val subtitle: String) {
    APPEARANCE("المظهر والتصميم", "الألوان ووضع العرض"),
    LANGUAGE("اللغة والمنطقة", "لغة التطبيق والتاريخ والوقت"),
    SECURITY("الأمان والتشفير", "قفل التطبيق وحماية الملفات"),
    BACKUP("النسخ الاحتياطي والاستعادة", "نسخة مشفرة تحفظها في المكان الذي تختاره"),
    DRIVE("Google Drive", "حالة النسخ السحابي"),
    NOTIFICATIONS("الإشعارات والتنبيهات", "حالة التنبيهات والأذونات"),
    MEDICATIONS("الأدوية والعلاجات", "الانتقال إلى سجل أدوية الفرد"),
    UPDATES("التحديثات والإصدار", "الإصدار الحالي وفحص التحديثات"),
    ABOUT("معلومات التطبيق", "النسخة والدعم والخصوصية"),
    SUPPORT("الدعم المالي", "ساهم اختيارياً في استمرار تطوير صحتي"),
    DIAGNOSTICS("التطوير والتشخيص", "حالة الخدمات التقنية دون بيانات طبية");

    fun title(language: AppLanguage): String = if (language == AppLanguage.ENGLISH) when (this) {
        APPEARANCE -> "Appearance & design"
        LANGUAGE -> "Language & region"
        SECURITY -> "Security & encryption"
        BACKUP -> "Backup & restore"
        DRIVE -> "Google Drive"
        NOTIFICATIONS -> "Notifications & alerts"
        MEDICATIONS -> "Medications & treatments"
        UPDATES -> "Updates & version"
        ABOUT -> "About the app"
        SUPPORT -> "Support development"
        DIAGNOSTICS -> "Diagnostics"
    } else title

    fun subtitle(language: AppLanguage): String = if (language == AppLanguage.ENGLISH) when (this) {
        APPEARANCE -> "Colors and display mode"
        LANGUAGE -> "App language, date and time"
        SECURITY -> "App lock and file protection"
        BACKUP -> "Encrypted backup saved where you choose"
        DRIVE -> "Cloud backup status"
        NOTIFICATIONS -> "Alert settings and permissions"
        MEDICATIONS -> "Open a family member’s medication record"
        UPDATES -> "Current version and update check"
        ABOUT -> "Version, support and privacy"
        SUPPORT -> "Optionally support Sehati development"
        DIAGNOSTICS -> "Technical service status, without medical data"
    } else subtitle
}

@Composable
internal fun SettingsHomeScreen(selectedLanguage: AppLanguage, onOpen: (SettingsSection) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (selectedLanguage == AppLanguage.ENGLISH) "Sehati settings" else "إعدادات صحتي", style = MaterialTheme.typography.headlineSmall)
        Text(if (selectedLanguage == AppLanguage.ENGLISH) "Choose a section to manage its settings." else "اختر قسمًا لإدارة إعداداته.", style = MaterialTheme.typography.bodyMedium)
        SettingsSection.entries.forEach { section ->
            SettingsNavigationCard(section, selectedLanguage, onClick = { onOpen(section) })
        }
    }
}

@Composable
private fun SettingsNavigationCard(section: SettingsSection, language: AppLanguage, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(section.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(section.title(language), style = MaterialTheme.typography.titleSmall)
                Text(section.subtitle(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (language == AppLanguage.ENGLISH) "›" else "‹", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun SettingsSection.icon(): ImageVector = when (this) {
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
    refreshToken: Int,
    appearance: AppearanceSettings,
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    reminders: MedicalReminders,
    backup: EncryptedBackup,
    driveAuthorization: DriveAuthorization,
    onDrivePreview: (EncryptedBackup.BackupPreview) -> Unit,
    onPaletteSelected: (SehatiPalette) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onResetAppearance: () -> Unit,
    onCustomColorsChanged: (AppearanceSettings) -> Unit,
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
    onOpenMedications: () -> Unit,
    onSelectMember: () -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val refresh = refreshToken
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (section) {
            SettingsSection.APPEARANCE -> AppearanceSettingsSection(
                settings = appearance,
                onPaletteSelected = onPaletteSelected,
                onModeSelected = onThemeModeSelected,
                onReset = onResetAppearance,
                onCustomColorsChanged = onCustomColorsChanged
            )
            SettingsSection.LANGUAGE -> LanguageRegionSection(selectedLanguage, onLanguageSelected)
            SettingsSection.SECURITY -> SecuritySection(
                lockEnabled, allowScreenshots, onAllowScreenshots, biometricEnabled, biometricAvailable,
                onLockNow, timeoutMinutes, hasPin, onSetPin, onLockEnabled, onBiometric, onTimeout
            )
            SettingsSection.BACKUP -> BackupSection(
                backupLastSuccessAt, backupLastSizeBytes, backupMessage, onExport, onImport
            )
            SettingsSection.DRIVE -> DriveSettings(backup, driveAuthorization, onDrivePreview)
            SettingsSection.NOTIFICATIONS -> ReminderSettings(reminders)
            SettingsSection.MEDICATIONS -> MedicationSettingsSection(selectedMemberName, onOpenMedications, onSelectMember)
            SettingsSection.UPDATES -> UpdatesSection(updateStatus, updateBusy, onCheckUpdates)
            SettingsSection.ABOUT -> AboutSection()
            SettingsSection.SUPPORT -> SupportSection()
            SettingsSection.DIAGNOSTICS -> DiagnosticsSection(backupLastSuccessAt)
        }
    }
}

@Composable
private fun LanguageRegionSection(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    InfoCard("اللغة والمنطقة") {
        Text(sehatiText("لغة التطبيق"), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { language ->
                FilterChip(
                    selected = selectedLanguage == language,
                    onClick = { onLanguageSelected(language) },
                    label = { Text(language.displayName) }
                )
            }
        }
        InfoRow("اتجاه الواجهة", if (selectedLanguage == AppLanguage.ENGLISH) "Left to Right (LTR)" else "من اليمين إلى اليسار (RTL)")
        InfoRow("تنسيق التاريخ", if (selectedLanguage == AppLanguage.ENGLISH) "Day / Month / Year" else "يوم/شهر/سنة")
        InfoRow("المنطقة الزمنية", ZoneId.systemDefault().id)
        InfoRow("لغة الجهاز", Locale.getDefault().toLanguageTag())
        Text(sehatiText("يُحفظ اختيار اللغة على هذا الجهاز ويُستخدم في جميع أقسام التطبيق."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    InfoCard("قفل التطبيق") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(sehatiText("قفل التطبيق"), style = MaterialTheme.typography.titleSmall)
                Text(sehatiText(if (hasPin) "رمز PIN محفوظ" else "أنشئ PIN قبل تفعيل القفل"), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = lockEnabled, enabled = hasPin || !lockEnabled, onCheckedChange = onLockEnabled)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(sehatiText(if (hasPin) "تغيير PIN" else "إعداد PIN"), style = MaterialTheme.typography.titleSmall)
                Text(sehatiText("رمز من 6 أرقام"), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onSetPin) { Text(sehatiText(if (hasPin) "تغيير" else "إعداد")) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(sehatiText("البصمة أو قفل الجهاز"), style = MaterialTheme.typography.titleSmall)
                Text(
                    sehatiText(if (biometricAvailable) "متاحة على هذا الجهاز" else "المصادقة غير متاحة على الجهاز حاليًا"),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = biometricEnabled && biometricAvailable, enabled = biometricAvailable, onCheckedChange = onBiometric)
        }
        Text(sehatiText("إعادة القفل بعد مغادرة التطبيق: ") + timeoutMinutes + " " + sehatiText(if (timeoutMinutes == 1) "دقيقة" else "دقائق"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 5, 10, 30).forEach { minutes ->
                FilterChip(
                    selected = timeoutMinutes == minutes,
                    onClick = { onTimeout(minutes) },
                    label = { Text(if (LocalSehatiLanguage.current == AppLanguage.ENGLISH) "$minutes min" else "$minutes د") }
                )
            }
        }
    }
    if (lockEnabled) OutlinedButton(onClick = onLockNow) { Text(sehatiText(sehatiText("قفل التطبيق الآن"))) }
    InfoCard("لقطات الشاشة ومشاركة المعلومات") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(sehatiText("السماح بلقطات الشاشة"), style = MaterialTheme.typography.titleSmall)
                Text(
                    sehatiText(if (allowScreenshots) "مسموح حاليًا؛ يمكنك تصوير الشاشة ومشاركة ما يظهر فيها."
                    else "محمي حاليًا؛ فعّل الخيار عند الحاجة لإرسال صورة للطبيب."),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = allowScreenshots, onCheckedChange = onAllowScreenshots)
        }
        Text(sehatiText("تنبيه: عند السماح، قد تظهر المعلومات الطبية في الصور أو تسجيل الشاشة أو معاينة التطبيقات الأخيرة. أوقف الخيار بعد الانتهاء من المشاركة."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    InfoCard("حالة التشفير") {
        InfoRow("قاعدة البيانات", "SQLCipher مشفر")
        InfoRow("مفتاح قاعدة البيانات", "محمي بواسطة Android Keystore")
        InfoRow("المرفقات الطبية", "AES-GCM بمفتاح Android Keystore")
        Text(sehatiText("لا يؤدي إيقاف قفل الواجهة إلى تعطيل تشفير قاعدة البيانات أو المرفقات."), style = MaterialTheme.typography.bodySmall)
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
    InfoCard("النسخ المحلي المشفر") {
        Text(sehatiText(sehatiText("تُنشأ النسخة بكلمة مرور مستقلة وتُحفظ في الموقع الذي تختاره. الاستعادة تعرض محتويات النسخة وتطلب تأكيد الاستبدال.")))
        HorizontalDivider()
        Text(
            lastSuccessAt?.let { sehatiText("آخر نسخة ناجحة: " + formatTimestamp(it)) }
                ?: sehatiText("لم تُسجل نسخة ناجحة من هذا الجهاز بعد."),
            style = MaterialTheme.typography.titleSmall
        )
        lastSizeBytes?.let {
            val english = LocalSehatiLanguage.current == AppLanguage.ENGLISH
            Text(sehatiText("حجم آخر نسخة: ") + formatSize(it, english), style = MaterialTheme.typography.bodySmall)
        }
        if (message.isNotBlank()) Text(sehatiText(message), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onExport, modifier = Modifier.weight(1f)) { Text(sehatiText(sehatiText("إنشاء نسخة مشفرة"))) }
            OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text(sehatiText(sehatiText("استعادة نسخة"))) }
        }
    }
}

@Composable
private fun MedicationSettingsSection(selectedMemberName: String?, onOpen: () -> Unit, onSelectMember: () -> Unit) {
    InfoCard("الأدوية والعلاجات") {
        if (selectedMemberName == null) {
            Text(sehatiText(sehatiText("اختر فردًا من العائلة أولًا لفتح سجل أدويته.")))
            Button(onClick = onSelectMember) { Text(sehatiText(sehatiText("اختيار فرد"))) }
        } else {
            Text(sehatiText(sehatiText("الفرد المحدد: $selectedMemberName")))
            Text(sehatiText("إدارة سجل الدواء متاحة من شاشة الأدوية. تتوفر مفاتيح التذكير في قسم الإشعارات والتنبيهات."), style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOpen) { Icon(Icons.Outlined.Medication, contentDescription = null); Spacer(Modifier.size(8.dp)); Text(sehatiText(sehatiText("فتح سجل الأدوية"))) }
        }
    }
}

@Composable
private fun UpdatesSection(status: String, busy: Boolean, onCheck: () -> Unit) {
    InfoCard("الإصدار والتحديث") {
        InfoRow("اسم التطبيق", "صحتي")
        InfoRow("الإصدار", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        InfoRow("القناة", if (BuildConfig.DEBUG) "تجريبية (Debug)" else "رسمية (Release)")
        InfoRow("معرّف التعديل", BuildConfig.SOURCE_COMMIT.ifBlank { "غير متاح لهذا البناء" })
        Text(sehatiText(status), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = !busy, onClick = onCheck) { Text(sehatiText(if (busy) "جارٍ الفحص…" else "فحص التحديثات")) }
        Text(sehatiText("يتحقق المثبت من SHA-256 قبل فتح ملف التحديث. فحص الإصدارات متاح في بناء Release."), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SupportSection() {
    val context = LocalContext.current
    val paypalErrorMessage = sehatiText("تعذر فتح PayPal. تحقق من اتصال الإنترنت أو وجود متصفح.")
    InfoCard("ادعم تطوير صحتي") {
        Text(sehatiText(sehatiText("إذا كان التطبيق مفيدًا لك ولعائلتك، يمكنك المساهمة اختياريًا في استمرار تطويره وتحسين ميزاته.")))
        Text(sehatiText("PayPal"), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Button(
            onClick = {
                val paymentUri = Uri.parse("https://www.paypal.me/mkkwork")
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, paymentUri))
                }.onFailure {
                    Toast.makeText(context, paypalErrorMessage, Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(sehatiText(sehatiText("ادعمنا عبر PayPal")))
        }
        Text(sehatiText("المساهمة اختيارية وتتم على موقع PayPal. لا يجمع صحتي أي بيانات دفع ولا يخزن معلومات البطاقة أو الحساب."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AboutSection() {
    InfoCard("حول صحتي") {
        InfoRow("التطبيق", "صحتي — إدارة الملفات الصحية العائلية")
        InfoRow("الإصدار", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        InfoRow("سياسة الخصوصية", "لا توجد صفحة منشورة ضمن التطبيق حاليًا")
        InfoRow("الدعم", "لا توجد قناة دعم مدمجة حاليًا")
        Text(sehatiText("يحفظ التطبيق السجلات الطبية محليًا على الجهاز. راجع إعداد النسخ الاحتياطي لحفظ نسخة مشفرة في موقع تختاره."), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun DiagnosticsSection(lastBackupAt: Long?) {
    InfoCard("حالة الخدمات") {
        InfoRow("قاعدة البيانات المشفرة", "مفعلة — Room مع SQLCipher")
        InfoRow("تشفير المرفقات", "مفعّل — AES-GCM وKeystore")
        InfoRow("نسخ Android التلقائي", "معطل لبيانات التطبيق الخاصة")
        InfoRow("آخر نسخة يدوية", lastBackupAt?.let(::formatTimestamp) ?: "لا توجد نسخة مسجلة")
        InfoRow("Google Drive", if (BuildConfig.GOOGLE_DRIVE_ENABLED) "راجع قسم Drive لحالة الحساب" else "يتطلب إعداد OAuth للبناء")
        InfoRow("التنبيهات والزيارات", "تتوفر إعدادات التنبيهات وسجل المواعيد")
        InfoRow("التقارير الطبية PDF", "متاحة من ملف الفرد")
        Text(sehatiText("لا تعرض شاشة التشخيص أي أسماء أو قيم طبية."), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(sehatiText(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(sehatiText(label), modifier = Modifier.weight(0.9f), style = MaterialTheme.typography.bodyMedium)
        Text(sehatiText(value), modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatTimestamp(timestampMillis: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestampMillis))

private fun formatSize(bytes: Long, english: Boolean): String = when {
    bytes < 1024L -> "$bytes ${if (english) "bytes" else "بايت"}"
    else -> String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024.0))
}
