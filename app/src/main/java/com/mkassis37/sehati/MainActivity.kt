package com.mkassis37.sehati

import android.content.Context
import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import android.net.Uri
import com.mkassis37.sehati.security.AppLockStore
import com.mkassis37.sehati.reminders.MedicalReminders
import com.mkassis37.sehati.reminders.ReminderSettings
import com.mkassis37.sehati.reports.MedicalReportScreen
import com.mkassis37.sehati.reports.rememberMedicalReportActions
import com.mkassis37.sehati.reports.reportRecords
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.mkassis37.sehati.data.EncryptedBackup
import com.mkassis37.sehati.data.BackupSizeLimitException
import com.mkassis37.sehati.data.BackupStatusStore
import com.mkassis37.sehati.drive.rememberDriveAuthorization
import com.mkassis37.sehati.drive.scheduleDriveBackup
import com.mkassis37.sehati.data.AppearanceSettingsStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.room.invalidationTrackerFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.AllergyRecord
import com.mkassis37.sehati.data.isLifeThreateningAllergySeverity
import com.mkassis37.sehati.data.isSevereAllergySeverity
import com.mkassis37.sehati.data.AppointmentStatus
import com.mkassis37.sehati.data.displayValue
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.MedicalDocument
import com.mkassis37.sehati.data.MedicationRecord
import com.mkassis37.sehati.data.SecureMedicalDocumentStore
import com.mkassis37.sehati.data.SehatiDatabase
import com.mkassis37.sehati.ui.theme.SehatiTheme
import com.mkassis37.sehati.ui.theme.AppearanceSettings
import com.mkassis37.sehati.ui.theme.SehatiPalette
import com.mkassis37.sehati.ui.theme.ThemeMode
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.mkassis37.sehati.update.ReleaseUpdater
import com.mkassis37.sehati.update.SehatiRelease

class MainActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(SehatiLocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appLayoutDirection = if (SehatiLocaleManager.isEnglish(this)) LayoutDirection.Ltr else LayoutDirection.Rtl
        val db = runCatching { SehatiDatabase.getInstance(applicationContext) }.getOrNull()
        if (db == null) {
            setContent {
                SehatiTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                        Column(Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center) {
                            Text(stringResource(R.string.main_db_error_title), style = MaterialTheme.typography.headlineSmall)
                            Text(stringResource(R.string.main_db_error_body))
                        }
                    }
                }
            }
            return
        }
        val screenshotPreferences = getSharedPreferences("sehati_privacy", MODE_PRIVATE)
        val screenshotsInitiallyAllowed = screenshotPreferences.getBoolean("allow_screenshots", false)
        if (screenshotsInitiallyAllowed) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState == null) window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        setContent {
            val appearanceStore = remember { AppearanceSettingsStore(applicationContext) }
            val appearance by appearanceStore.settings.collectAsState(initial = AppearanceSettings())
            var allowScreenshots by rememberSaveable { mutableStateOf(screenshotsInitiallyAllowed) }
            val appearanceScope = rememberCoroutineScope()
            var showSplash by remember { mutableStateOf(savedInstanceState == null) }
            SehatiTheme(appearance = appearance) {
                CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                    if (showSplash) {
                        SehatiSplashScreen()
                        LaunchedEffect(Unit) {
                            delay(1800)
                            showSplash = false
                            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                        }
                    } else {
                        SehatiApp(
                            db = db,
                            appearance = appearance,
                            allowScreenshots = allowScreenshots,
                            onAllowScreenshots = { enabled ->
                                screenshotPreferences.edit().putBoolean("allow_screenshots", enabled).apply()
                                allowScreenshots = enabled
                                if (enabled) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            },
                            onPaletteSelected = { palette -> appearanceScope.launch { appearanceStore.updatePalette(palette) } },
                            onThemeModeSelected = { mode -> appearanceScope.launch { appearanceStore.updateMode(mode) } },
                            onResetAppearance = { appearanceScope.launch { appearanceStore.reset() } }
                        )
                    }
                }
            }
        }
    }
}

private enum class Screen { MEMBERS, DETAILS, FORM, HEALTH_RECORDS, ALLERGIES, LAB_RESULTS, SETTINGS, SEARCH, MEDICATIONS, APPOINTMENTS, DOCUMENTS, REPORTS, REMINDERS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SehatiApp(
    db: SehatiDatabase,
    appearance: AppearanceSettings,
    allowScreenshots: Boolean,
    onAllowScreenshots: (Boolean) -> Unit,
    onPaletteSelected: (SehatiPalette) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onResetAppearance: () -> Unit
) {
    val dao = db.medicalDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pinNegativeButtonText = stringResource(R.string.main_use_pin)
    val english = SehatiLocaleManager.isEnglish(context)
    val reminders = remember(context, db) { MedicalReminders(context, db) }
    LaunchedEffect(reminders) {
        db.invalidationTrackerFlow("medication_records", "medical_appointments", "dose_logs").collect {
            try {
                reminders.updateAlarms()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The notification settings provide a retry and status.
            }
        }
    }
    val activity = context as? FragmentActivity
    val authenticators = if (Build.VERSION.SDK_INT >= 30) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        BiometricManager.Authenticators.BIOMETRIC_STRONG
    }
    val biometricAvailable = activity != null &&
        BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    val lockStore = remember { AppLockStore(context.applicationContext) }
    val documentStore = remember { SecureMedicalDocumentStore(context.applicationContext) }
    val backup = remember { EncryptedBackup(db, documentStore) }
    val backupStatusStore = remember { BackupStatusStore(context.applicationContext) }
    val releaseUpdater = remember { ReleaseUpdater(context.applicationContext) }
    var availableRelease by remember { mutableStateOf<SehatiRelease?>(null) }
    var updateStatus by remember { mutableStateOf(context.getString(R.string.main_update_not_checked)) }
    var updateBusy by remember { mutableStateOf(false) }
    var appInForeground by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(lockStore.isEnabled()) }
    var lastBackgroundAt by remember { mutableLongStateOf(0L) }
    var lastInteractionAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var settingsRefresh by remember { mutableIntStateOf(0) }
    var screen by rememberSaveable { mutableStateOf(Screen.MEMBERS) }
    var settingsSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var medicationOpenedFromSettings by rememberSaveable { mutableStateOf(false) }
    var lastBackupAt by remember { mutableStateOf(backupStatusStore.lastSuccessAt) }
    var lastBackupSizeBytes by remember { mutableStateOf(backupStatusStore.lastSizeBytes) }
    var showPinSetup by remember { mutableStateOf(false) }
    var showBackupPassword by remember { mutableStateOf(false) }
    var backupMode by remember { mutableStateOf("export") }
    var backupPassword by remember { mutableStateOf("") }
    var backupUri by remember { mutableStateOf<Uri?>(null) }
    var backupPreview by remember { mutableStateOf<EncryptedBackup.BackupPreview?>(null) }
    var restoringBackup by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf("") }
    fun discardCurrentBackupPreview() {
        backupPreview?.let(backup::discardPreview)
        backupPreview = null
    }
    val driveAuthorization = rememberDriveAuthorization(backup) {
        settingsSection = SettingsSection.DRIVE
        screen = Screen.SETTINGS
    }
    LaunchedEffect(context) {
        if (BuildConfig.GOOGLE_DRIVE_ENABLED) scheduleDriveBackup(context)
    }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { backupUri = uri; backupMode = "export"; showBackupPassword = true }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { backupUri = uri; backupMode = "preview"; showBackupPassword = true }
    }
    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    appInForeground = true
                    lastInteractionAt = System.currentTimeMillis()
                    if (lockStore.isEnabled() && lastBackgroundAt > 0L &&
                        System.currentTimeMillis() - lastBackgroundAt >= lockStore.timeoutMinutes() * 60_000L) locked = true
                }
                Lifecycle.Event.ON_STOP -> {
                    appInForeground = false
                    lastBackgroundAt = System.currentTimeMillis()
                }
                else -> Unit
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
        onDispose { ProcessLifecycleOwner.get().lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        documentStore.clearTemporaryPdfs()
        backup.clearStalePreviewFiles()
        runCatching {
            documentStore.cleanupOrphanedDocuments(
                dao.getAllDocuments().map { it.relativePath }.toSet()
            )
        }
    }
    LaunchedEffect(locked) {
        if (locked) discardCurrentBackupPreview()
    }
    LaunchedEffect(Unit) {
        if (!BuildConfig.DEBUG) {
            updateStatus = context.getString(R.string.main_update_checking)
            try {
                availableRelease = releaseUpdater.checkForUpdate(BuildConfig.VERSION_CODE)
                updateStatus = if (availableRelease == null) context.getString(R.string.main_update_latest) else context.getString(R.string.main_update_available, availableRelease?.versionName.orEmpty())
            } catch (_: Exception) { updateStatus = context.getString(R.string.main_update_failed) }
        }
    }
    val members by dao.observeMembers().collectAsState(initial = emptyList())
    val memberSelectionPreferences = remember {
        context.getSharedPreferences("sehati_member_selection", Context.MODE_PRIVATE)
    }
    var searchText by rememberSaveable { mutableStateOf("") }
    var searchMemberId by rememberSaveable { mutableStateOf<Long?>(null) }
    var focusedRecordId by rememberSaveable { mutableStateOf<Long?>(null) }
    var focusFromTimeline by rememberSaveable { mutableStateOf(false) }
    var focusedRecordKind by rememberSaveable { mutableStateOf<String?>(null) }
    var quickAddLab by rememberSaveable { mutableStateOf(false) }
    var quickDoseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(members) {
        if (selectedId == null && members.isNotEmpty()) {
            val savedMemberId = memberSelectionPreferences.getLong("last_opened_member_id", -1L)
            if (savedMemberId != -1L) {
                if (members.any { it.id == savedMemberId }) {
                    selectedId = savedMemberId
                    screen = Screen.DETAILS
                } else {
                    memberSelectionPreferences.edit().remove("last_opened_member_id").apply()
                }
            }
        }
    }
    LaunchedEffect(selectedId) {
        selectedId?.let { memberSelectionPreferences.edit().putLong("last_opened_member_id", it).apply() }
    }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var healthInitialTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(lockStore.isEnabled(), lockStore.timeoutMinutes(), appInForeground, locked) {
        while (lockStore.isEnabled() && appInForeground && !locked) {
            delay(1_000)
            if (System.currentTimeMillis() - lastInteractionAt >= lockStore.timeoutMinutes() * 60_000L) {
                // Keep the current member and destination behind the lock screen.
                // After authentication, return to the same medical section.
                locked = true
                break
            }
        }
    }
    // Keep the current medical section and selected family member when the app
    // temporarily leaves the foreground (for example, to open a PDF picker).
    // FLAG_SECURE remains enabled, and the configured app lock still covers the UI
    // after its timeout; unlocking restores this same destination.
    val selected = members.firstOrNull { it.id == selectedId }
    val allergyFlow = remember(selectedId) {
        selectedId?.let { dao.observeAllergies(it) } ?: flowOf(emptyList())
    }
    val allergies by key(selectedId) { allergyFlow.collectAsState(initial = emptyList()) }
    val labFlow = remember(selectedId) { selectedId?.let { dao.observeLabResults(it) } ?: flowOf(emptyList()) }
    val labResults by key(selectedId) { labFlow.collectAsState(initial = emptyList()) }
    val documentFlow = remember(selectedId) { selectedId?.let { dao.observeDocuments(it) } ?: flowOf(emptyList()) }
    val medicalDocuments by key(selectedId) { documentFlow.collectAsState(initial = emptyList()) }
    val appointmentFlow = remember(selectedId) {
        selectedId?.let { dao.observeAppointments(it) } ?: flowOf(emptyList())
    }
    val appointments by key(selectedId) { appointmentFlow.collectAsState(initial = emptyList()) }
    val medicationFlow = remember(selectedId) { selectedId?.let { dao.observeMedications(it) } ?: flowOf(emptyList()) }
    val doseLogFlow = remember(selectedId) { selectedId?.let { dao.observeDoseLogs(it) } ?: flowOf(emptyList()) }
    val doseLogs by key(selectedId) { doseLogFlow.collectAsState(initial = emptyList()) }
    val medications by key(selectedId) { medicationFlow.collectAsState(initial = emptyList()) }
    val conditionFlow = remember(selectedId) { selectedId?.let { dao.observeConditions(it) } ?: flowOf(emptyList()) }
    val conditions by key(selectedId) { conditionFlow.collectAsState(initial = emptyList()) }
    val procedureFlow = remember(selectedId) { selectedId?.let { dao.observeProcedures(it) } ?: flowOf(emptyList()) }
    val procedures by key(selectedId) { procedureFlow.collectAsState(initial = emptyList()) }
    val historyFlow = remember(selectedId) { selectedId?.let { dao.observeHistoryEvents(it) } ?: flowOf(emptyList()) }
    val historyEvents by key(selectedId) { historyFlow.collectAsState(initial = emptyList()) }
    val familyHistoryFlow = remember(selectedId) { selectedId?.let { dao.observeFamilyDiseaseHistory(it) } ?: flowOf(emptyList()) }
    val familyHistory by key(selectedId) { familyHistoryFlow.collectAsState(initial = emptyList()) }
    val measurementFlow = remember(selectedId) { selectedId?.let { dao.observeBodyMeasurements(it) } ?: flowOf(emptyList()) }
    val measurements by key(selectedId) { measurementFlow.collectAsState(initial = emptyList()) }

    val appointmentAttachments = rememberAppointmentAttachments(db, documentStore) { memberId ->
        if (selectedId == null || selectedId == memberId) {
            selectedId = memberId
            screen = Screen.APPOINTMENTS
        }
    }

    val documentLibrary = rememberDocumentLibrary(db, documentStore) { memberId ->
        if (selectedId == null || selectedId == memberId) {
            selectedId = memberId
            screen = Screen.DOCUMENTS
        }
    }

    fun documentName(uri: Uri, fallbackName: String): String =
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: fallbackName

    suspend fun saveMemberDocument(
        uri: Uri, memberId: Long, fallbackName: String, category: DocumentCategory,
        procedureId: Long? = null
    ) {
        withContext(Dispatchers.IO + NonCancellable) {
            val name = documentName(uri, fallbackName)
            val document = documentStore.save(uri, memberId, name)
            try {
                db.addLinkedDocument(document.copy(category = category.name, relatedProcedureId = procedureId))
            } catch (error: Exception) {
                documentStore.delete(document)
                throw error
            }
        }
    }

    fun deleteMemberDocument(document: MedicalDocument) {
        scope.launch {
            try {
                documentLibrary.delete(document)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, context.getString(R.string.main_attachment_delete_failed), android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    val reportActions = rememberMedicalReportActions()

    fun <T> matchingRecords(kind: String, records: List<T>, recordId: (T) -> Long): List<T> {
        val wanted = focusedRecordId
        return if (wanted == null || focusedRecordKind != kind) records else records.filter { recordId(it) == wanted }
    }

    fun openRecord(kind: String, id: Long, fromTimeline: Boolean) {
        focusedRecordId = id
        focusedRecordKind = kind
        focusFromTimeline = fromTimeline
        screen = when (kind) {
            "ALLERGY" -> Screen.ALLERGIES
            "LAB" -> Screen.LAB_RESULTS
            "MEDICATION" -> Screen.MEDICATIONS
            "VISIT" -> Screen.APPOINTMENTS
            "DOCUMENT" -> Screen.DOCUMENTS
            "CONDITION", "PROCEDURE", "HISTORY", "FAMILY_HISTORY", "MEASUREMENT" -> {
                healthInitialTab = when (kind) {
                    "CONDITION" -> 1
                    "PROCEDURE" -> 2
                    "HISTORY" -> 3
                    "FAMILY_HISTORY" -> 4
                    else -> 5
                }
                Screen.HEALTH_RECORDS
            }
            else -> Screen.DETAILS
        }
    }

    val title = when (screen) {
        Screen.MEMBERS -> stringResource(R.string.main_screen_members)
        Screen.DETAILS -> selected?.fullName ?: stringResource(R.string.main_screen_profile)
        Screen.FORM -> if (editingId == null) stringResource(R.string.main_screen_add_member) else stringResource(R.string.main_screen_edit_member)
        Screen.HEALTH_RECORDS -> stringResource(R.string.main_screen_health)
        Screen.ALLERGIES -> stringResource(R.string.main_screen_allergies)
        Screen.LAB_RESULTS -> stringResource(R.string.main_screen_labs)
        Screen.SETTINGS -> settingsSection?.let { stringResource(it.titleRes) } ?: stringResource(R.string.settings_title)
        Screen.SEARCH -> stringResource(R.string.main_screen_search)
        Screen.MEDICATIONS -> stringResource(R.string.main_screen_medications)
        Screen.APPOINTMENTS -> stringResource(R.string.main_screen_appointments)
        Screen.DOCUMENTS -> stringResource(R.string.main_screen_documents)
        Screen.REPORTS -> stringResource(R.string.main_screen_reports)
        Screen.REMINDERS -> stringResource(R.string.main_screen_reminders)
    }

    // Keep Android system-back inside the app instead of finishing the Activity.
    // Details returns to the family list so another member can be selected.
    val navigateBack: () -> Unit = {
        quickAddLab = false
        quickDoseId = null
        if (focusedRecordId != null) {
            focusedRecordId = null
            focusedRecordKind = null
            if (focusFromTimeline) {
                healthInitialTab = 7
                screen = Screen.HEALTH_RECORDS
            } else screen = Screen.SEARCH
            focusFromTimeline = false
        } else screen = when (screen) {
            Screen.FORM -> if (editingId == null) Screen.MEMBERS else Screen.DETAILS
            Screen.DETAILS -> Screen.MEMBERS
            Screen.ALLERGIES, Screen.LAB_RESULTS, Screen.HEALTH_RECORDS -> Screen.DETAILS
            Screen.MEDICATIONS -> if (medicationOpenedFromSettings) {
                medicationOpenedFromSettings = false
                Screen.SETTINGS
            } else Screen.DETAILS
            Screen.SETTINGS -> if (settingsSection != null) {
                settingsSection = null
                Screen.SETTINGS
            } else Screen.MEMBERS
            Screen.APPOINTMENTS -> if (selectedId != null) Screen.DETAILS else Screen.MEMBERS
            Screen.DOCUMENTS -> if (selectedId != null) Screen.DETAILS else Screen.MEMBERS
            Screen.REPORTS -> if (selectedId != null) Screen.DETAILS else Screen.MEMBERS
            Screen.REMINDERS, Screen.SEARCH -> Screen.MEMBERS
            Screen.MEMBERS -> Screen.MEMBERS
        }
    }
    BackHandler(enabled = screen != Screen.MEMBERS) { navigateBack() }

    if (locked && lockStore.isEnabled()) {
        LockScreen(
            store = lockStore,
            onUnlocked = { lastInteractionAt = System.currentTimeMillis(); locked = false },
            biometricAvailable = biometricAvailable && lockStore.isBiometricEnabled(),
            onBiometric = {
                val host = activity
                if (host != null && biometricAvailable && lockStore.isBiometricEnabled()) {
                    val prompt = BiometricPrompt(host, ContextCompat.getMainExecutor(host),
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                lastInteractionAt = System.currentTimeMillis()
                                locked = false
                            }
                        })
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle(context.getString(R.string.main_open_app))
                        .setSubtitle(context.getString(R.string.main_verify_identity))
                        .setAllowedAuthenticators(authenticators)
                    if (Build.VERSION.SDK_INT < 30) promptInfo.setNegativeButtonText(pinNegativeButtonText)
                    prompt.authenticate(promptInfo.build())
                }
            }
        )
        return
    }

    Scaffold(modifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent()
                lastInteractionAt = System.currentTimeMillis()
            }
        }
    }, topBar = {
        TopAppBar(
            title = {
                Column {
                    Text(title)
                    if (screen == Screen.MEMBERS) Text(stringResource(R.string.main_independent_member_file), style = MaterialTheme.typography.labelSmall)
                }
            },
            actions = {
                if (focusedRecordId != null) {
                    TextButton(onClick = { focusedRecordId = null; focusedRecordKind = null }) { Text(stringResource(R.string.main_show_all)) }
                }
                if (screen == Screen.MEMBERS) {
                    IconButton(onClick = { screen = Screen.SEARCH }) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.main_screen_search))
                    }
                    IconButton(onClick = { screen = Screen.SETTINGS }) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.main_settings))
                    }
                }
            },
            navigationIcon = {
                if (screen != Screen.MEMBERS) {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.main_back))
                    }
                }
            }
        )
    }) { padding ->
        when (screen) {
            Screen.MEMBERS -> MembersScreen(members, {
                editingId = null
                screen = Screen.FORM
            }, {
                selectedId = it
                screen = Screen.DETAILS
            }, Modifier.padding(padding))

            Screen.SEARCH -> MedicalSearchScreen(
                members = members,
                text = searchText,
                onTextChange = { searchText = it },
                chosenMember = searchMemberId,
                onChooseMember = { searchMemberId = it },
                search = dao::searchMedicalRecords,
                open = { result ->
                    selectedId = result.memberId
                    openRecord(result.kind, result.recordId, fromTimeline = false)
                },
                modifier = Modifier.padding(padding)
            )

            Screen.DETAILS -> if (selected != null) {
                MemberDetailsScreen(selected, { editingId = selected.id; screen = Screen.FORM },
                    { healthInitialTab = 0; screen = Screen.HEALTH_RECORDS },
                    { healthInitialTab = 6; screen = Screen.HEALTH_RECORDS },
                    { screen = Screen.ALLERGIES }, allergies.size,
                    { screen = Screen.LAB_RESULTS }, labResults.size,
                    { screen = Screen.MEDICATIONS }, medications.size,
                    onAppointments = { screen = Screen.APPOINTMENTS },
                    upcomingAppointment = appointments.firstOrNull {
                        it.status == AppointmentStatus.UPCOMING.name &&
                            (it.date + "T" + it.time) >= java.time.LocalDateTime.now().toString().take(16)
                    }?.let { "${it.doctor} · ${it.date.toDisplayDate()} · ${it.time}" },
                    activeMedications = medications.filter {
                        it.isActive && !it.completed && (it.startDate.isBlank() || it.startDate <= LocalDate.now().toString()) &&
                            (it.endDate.isBlank() || it.endDate >= LocalDate.now().toString())
                    },
                    latestLab = labResults.firstOrNull()?.let { "${it.testName} · ${it.displayValue}" },
                    onAddLab = { quickAddLab = true; screen = Screen.LAB_RESULTS },
                    onRecordDose = { quickDoseId = it; screen = Screen.MEDICATIONS },
                    appointmentCount = appointments.size,
                    onDocuments = { screen = Screen.DOCUMENTS },
                    onReports = { screen = Screen.REPORTS },
                    onDelete = {
                        scope.launch {
                            try {
                                val removedDocuments = db.deleteMemberAndRecords(selected.id)
                                memberSelectionPreferences.edit().remove("last_opened_member_id").apply()
                                selectedId = null
                                screen = Screen.MEMBERS
                                val cleanupFailed = removedDocuments.map { document ->
                                    runCatching {
                                        documentStore.clearTemporaryPdf(document.id)
                                        documentStore.delete(document)
                                    }.isFailure
                                }.any { it }
                                val message = if (cleanupFailed) context.getString(R.string.main_member_deleted_cleanup_warning) else context.getString(R.string.main_member_deleted)
                                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, context.getString(R.string.main_member_delete_failed), android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    }, modifier = Modifier.padding(padding))
            } else {
                MembersScreen(members, { editingId = null; screen = Screen.FORM },
                    { selectedId = it; screen = Screen.DETAILS }, Modifier.padding(padding))
            }

            Screen.HEALTH_RECORDS -> if (selected != null) {
                MedicalHealthScreen(
                    member = selected, initialTab = healthInitialTab, allergies = allergies, medications = medications, labResults = labResults, documents = medicalDocuments,
                    conditions = matchingRecords("CONDITION", conditions) { it.id },
                    procedures = matchingRecords("PROCEDURE", procedures) { it.id },
                    history = matchingRecords("HISTORY", historyEvents) { it.id },
                    appointments = appointments,
                    familyHistory = matchingRecords("FAMILY_HISTORY", familyHistory) { it.id },
                    measurements = matchingRecords("MEASUREMENT", measurements) { it.id },
                    onSaveMember = { dao.updateMember(it) },
                    onAddCondition = { dao.addCondition(it); Unit }, onUpdateCondition = { dao.updateCondition(it) },
                    onDeleteCondition = { dao.deleteCondition(it, selected.id) },
                    onAddProcedure = { dao.addProcedure(it); Unit }, onUpdateProcedure = { dao.updateProcedure(it) },
                    onDeleteProcedure = { db.deleteProcedureAndUnlinkAttachments(it, selected.id) },
                    onAttachProcedure = { procedureId, uri ->
                        saveMemberDocument(uri, selected.id, context.getString(R.string.main_procedure_attachment), DocumentCategory.PROCEDURE, procedureId)
                    },
                    onAddHistory = { dao.addHistoryEvent(it); Unit }, onUpdateHistory = { dao.updateHistoryEvent(it) },
                    onDeleteHistory = { dao.deleteHistoryEvent(it, selected.id) },
                    onAddFamilyHistory = { dao.addFamilyDiseaseHistory(it); Unit }, onUpdateFamilyHistory = { dao.updateFamilyDiseaseHistory(it) },
                    onDeleteFamilyHistory = { dao.deleteFamilyDiseaseHistory(it, selected.id) },
                    onAddMeasurement = { dao.addBodyMeasurement(it); Unit }, onUpdateMeasurement = { dao.updateBodyMeasurement(it) },
                    onDeleteMeasurement = { dao.deleteBodyMeasurement(it, selected.id) },
                    onOpenDocument = documentLibrary.open,
                    onDeleteDocument = ::deleteMemberDocument,
                    onOpenTimelineRecord = { kind, id -> openRecord(kind, id, fromTimeline = true) },
                    modifier = Modifier.padding(padding)
                )
            }

            Screen.FORM -> {
                val editing = members.firstOrNull { it.id == editingId }
                if (editingId != null && editing == null) {
                    Text(stringResource(R.string.main_member_unavailable), Modifier.padding(padding).padding(16.dp))
                } else {
                    MemberFormScreen(editing,
                        onCancel = { screen = if (editingId == null) Screen.MEMBERS else Screen.DETAILS },
                        onSave = { name, dob, blood, notes, sex, phone, additionalInfo ->
                            if (editing == null) {
                                selectedId = dao.addMember(FamilyMember(
                                    fullName = name, dateOfBirth = dob, bloodGroup = blood,
                                    medicalNotes = notes, sex = sex, phone = phone, additionalInfo = additionalInfo,
                                    updatedAt = System.currentTimeMillis()
                                ))
                            } else {
                                dao.updateMember(editing.copy(
                                    fullName = name, dateOfBirth = dob, bloodGroup = blood,
                                    medicalNotes = notes, sex = sex, phone = phone, additionalInfo = additionalInfo,
                                    updatedAt = System.currentTimeMillis()
                                ))
                                selectedId = editing.id
                            }
                            screen = Screen.DETAILS
                        }, Modifier.padding(padding))
                }
            }

            Screen.LAB_RESULTS -> if (selected != null) {
                LabResultsScreen(
                    selected, matchingRecords("LAB", labResults) { it.id },
                    if (focusedRecordKind == "LAB") medicalDocuments.filter { it.relatedLabResultId == focusedRecordId } else medicalDocuments,
                    initiallyAdd = quickAddLab,
                    focused = focusedRecordKind == "LAB",
                    saveResult = { record, source ->
                        when {
                            record.id != 0L -> db.updateMemberLabResult(record, selected.id)
                            source == null -> dao.addLabResult(record) > 0
                            else -> withContext(Dispatchers.IO + NonCancellable) {
                                val document = documentStore.save(source, selected.id, documentName(source, context.getString(R.string.main_lab_report)))
                                try {
                                    db.addLabResultWithSource(record, document.copy(
                                        category = DocumentCategory.LAB.name,
                                        documentDate = record.performedAt
                                    )) > 0
                                } catch (error: Exception) {
                                    documentStore.delete(document)
                                    throw error
                                }
                            }
                        }
                    },
                    deleteResult = { db.deleteLabResultAndUnlinkAttachments(it, selected.id) },
                    saveDocument = { uri -> saveMemberDocument(uri, selected.id, context.getString(R.string.main_medical_report_pdf), DocumentCategory.LAB) },
                    openDocument = documentLibrary.open,
                    deleteDocument = ::deleteMemberDocument,
                    modifier = Modifier.padding(padding)
                )
            }
            Screen.ALLERGIES -> if (selected != null) {
                AllergyScreen(selected, matchingRecords("ALLERGY", allergies) { it.id },
                    addAllergy = { dao.addAllergy(it) },
                    updateAllergy = { record -> dao.updateAllergy(record.id, selected.id, record.category, record.substance, record.commercialName, record.activeIngredient, record.reaction, record.severity, record.notes) },
                    deleteAllergy = { dao.deleteAllergy(it, selected.id) },
                    modifier = Modifier.padding(padding))
            }
            Screen.MEDICATIONS -> if (selected != null) {
                MedicationScreen(
                    member = selected,
                    records = matchingRecords("MEDICATION", medications) { it.id },
                    doseLogs = doseLogs,
                    initiallyShowInactive = focusedRecordKind == "MEDICATION",
                    initialDoseId = quickDoseId,
                    onRecordDose = { db.recordDose(it, selected.id) },
                    addMedication = { dao.addMedication(it); Unit },
                    updateMedication = { dao.updateMedication(it) },
                    deleteMedication = { dao.deleteMedication(it.id, selected.id) },
                    modifier = Modifier.padding(padding)
                )
            } else {
                Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.main_choose_member_medications))
                    Button(onClick = { screen = Screen.MEMBERS }) { Text(stringResource(R.string.common_choose_member)) }
                }
            }
            Screen.SETTINGS -> if (settingsSection == null) {
                SettingsHomeScreen(onOpen = { settingsSection = it }, modifier = Modifier.padding(padding))
            } else {
                SettingsSectionScreen(
                    section = settingsSection!!,
                    currentLanguage = SehatiLocaleManager.currentLanguage(context),
                    onLanguageSelected = { language ->
                        if (language != SehatiLocaleManager.currentLanguage(context)) {
                            SehatiLocaleManager.setLanguage(context, language)
                            activity?.recreate()
                        }
                    },
                    refreshToken = settingsRefresh,
                    appearance = appearance,
                    reminders = reminders,
                    backup = backup,
                    driveAuthorization = driveAuthorization,
                    onDrivePreview = {
                        discardCurrentBackupPreview()
                        backupPreview = it
                    },
                    onPaletteSelected = onPaletteSelected,
                    onThemeModeSelected = onThemeModeSelected,
                    onResetAppearance = onResetAppearance,
                    lockEnabled = lockStore.isEnabled(),
                    allowScreenshots = allowScreenshots,
                    onAllowScreenshots = onAllowScreenshots,
                    biometricEnabled = lockStore.isBiometricEnabled(),
                    biometricAvailable = biometricAvailable,
                    onLockNow = {
                        discardCurrentBackupPreview()
                        backupPassword = ""
                        showBackupPassword = false
                        locked = true
                    },
                    timeoutMinutes = lockStore.timeoutMinutes(),
                    hasPin = lockStore.hasPin(),
                    onSetPin = { showPinSetup = true },
                    onLockEnabled = { enabled ->
                        if (enabled && !lockStore.hasPin()) showPinSetup = true
                        else { lockStore.setEnabled(enabled); locked = false; settingsRefresh++ }
                    },
                    onBiometric = { enabled -> lockStore.setBiometricEnabled(enabled); settingsRefresh++ },
                    onTimeout = { lockStore.setTimeoutMinutes(it); settingsRefresh++ },
                    onExport = { createBackup.launch("sehati-backup.shtb") },
                    onImport = { openBackup.launch(arrayOf("*/*")) },
                    backupLastSuccessAt = lastBackupAt,
                    backupLastSizeBytes = lastBackupSizeBytes,
                    backupMessage = backupMessage,
                    updateStatus = updateStatus,
                    updateBusy = updateBusy,
                    onCheckUpdates = {
                        if (BuildConfig.DEBUG) {
                            updateStatus = context.getString(R.string.main_update_release_only)
                        } else {
                            scope.launch {
                                updateBusy = true
                                updateStatus = context.getString(R.string.main_update_checking)
                                try {
                                    availableRelease = releaseUpdater.checkForUpdate(BuildConfig.VERSION_CODE)
                                    updateStatus = if (availableRelease == null) context.getString(R.string.main_update_latest) else context.getString(R.string.main_update_available, availableRelease?.versionName.orEmpty())
                                } catch (_: Exception) { updateStatus = context.getString(R.string.main_update_failed_retry) }
                                finally { updateBusy = false }
                            }
                        }
                    },
                    selectedMemberName = selected?.fullName,
                    members = members,
                    selectedMemberId = selectedId,
                    onSelectMember = { memberId ->
                        selectedId = memberId
                        settingsSection = null
                        focusedRecordId = null
                        focusedRecordKind = null
                        screen = Screen.DETAILS
                    },
                    onManageMembers = {
                        settingsSection = null
                        screen = Screen.MEMBERS
                    },
                    onOpenMedications = {
                        if (selected != null) {
                            medicationOpenedFromSettings = true
                            settingsSection = null
                            screen = Screen.MEDICATIONS
                        }
                    },
                    onChooseMember = { settingsSection = null; screen = Screen.MEMBERS },
                    modifier = Modifier.padding(padding)
                )
            }
            Screen.APPOINTMENTS -> if (selected != null) AppointmentScreen(
                member = selected,
                appointments = matchingRecords("VISIT", appointments) { it.id },
                focusedId = focusedRecordId.takeIf { focusedRecordKind == "VISIT" },
                documents = medicalDocuments,
                onAttach = appointmentAttachments.attach,
                onOpenDocument = documentLibrary.open,
                onSave = { db.saveAppointment(it, selected.id) },
                onDelete = { db.deleteAppointment(it.id, selected.id) },
                modifier = Modifier.padding(padding)
            )
            Screen.DOCUMENTS -> if (selected != null) DocumentLibraryScreen(
                member = selected,
                documents = matchingRecords("DOCUMENT", medicalDocuments) { it.id },
                focused = focusedRecordKind == "DOCUMENT",
                links = buildList {
                    appointments.forEach { add(DocumentLink("appointment", it.id, context.getString(R.string.main_attachment_appointment, it.doctor, it.date.toDisplayDate()))) }
                    labResults.forEach { add(DocumentLink("lab", it.id, context.getString(R.string.main_attachment_lab, it.testName, it.performedAt.toDisplayDate()))) }
                    procedures.forEach { add(DocumentLink("procedure", it.id, context.getString(R.string.main_attachment_procedure, it.name, it.performedOn.toDisplayDate()))) }
                },
                actions = documentLibrary,
                modifier = Modifier.padding(padding)
            )
            Screen.REPORTS -> if (selected != null) key(selected.id) {
                MedicalReportScreen(
                    person = selected.fullName,
                    records = reportRecords(selected, allergies, labResults, medications, appointments,
                        medicalDocuments, conditions, procedures, historyEvents, familyHistory, measurements,
                        english = english),
                    actions = reportActions,
                    modifier = Modifier.padding(padding)
                )
            }
            Screen.REMINDERS -> Column(Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) { ReminderSettings(reminders) }
        }
    }

    availableRelease?.let { release ->
        AlertDialog(
            onDismissRequest = { availableRelease = null },
            title = { Text(stringResource(R.string.main_update_new_title)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(release.title, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.main_update_version, release.versionName, release.versionCode))
                Text(release.notes.take(2500))
                Text(stringResource(R.string.main_update_integrity), style = MaterialTheme.typography.bodySmall)
                Text(updateStatus, style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = { TextButton(enabled = !updateBusy, onClick = {
                scope.launch {
                    updateBusy = true
                    updateStatus = context.getString(R.string.main_update_downloading)
                    try { updateStatus = releaseUpdater.downloadVerifyAndInstall(release) }
                    catch (_: Exception) { updateStatus = context.getString(R.string.main_update_download_failed) }
                    finally { updateBusy = false }
                }
            }) { Text(if (updateBusy) stringResource(R.string.main_working) else stringResource(R.string.main_download_install)) } },
            dismissButton = { TextButton(onClick = { availableRelease = null }) { Text(stringResource(R.string.main_later)) } }
        )
    }

    if (showPinSetup) PinSetupDialog(
        onDismiss = { showPinSetup = false },
        onSave = { pin ->
            val entered = pin.toCharArray()
            try {
                lockStore.setPin(entered)
                locked = false
                showPinSetup = false
                settingsRefresh++
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, context.getString(R.string.main_pin_save_failed), android.widget.Toast.LENGTH_LONG).show()
            } finally {
                entered.fill('\u0000')
            }
        }
    )

    if (showBackupPassword) BackupPasswordDialog(
        mode = backupMode,
        value = backupPassword,
        onValue = { backupPassword = it },
        message = backupMessage,
        onDismiss = { showBackupPassword = false; backupPassword = "" },
        onSubmit = {
            val uri = backupUri
            val pass = backupPassword.toCharArray()
            showBackupPassword = false
            backupPassword = ""
            if (uri != null) {
                scope.launch {
                    try {
                        if (backupMode == "export") {
                            backup.write(context.contentResolver, uri, pass)
                            backupMessage = context.getString(R.string.main_backup_created)
                            val savedAt = System.currentTimeMillis()
                            val savedSize = runCatching {
                                context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                                    descriptor.statSize.takeIf { it >= 0L }
                                }
                            }.getOrNull()
                            backupStatusStore.recordSuccess(savedAt, savedSize)
                            lastBackupAt = savedAt
                            lastBackupSizeBytes = savedSize
                        } else {
                            discardCurrentBackupPreview()
                            backupPreview = backup.preview(context.contentResolver, uri, pass)
                            backupMessage = ""
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: BackupSizeLimitException) {
                        backupMessage = context.getString(R.string.main_backup_too_large)
                    } catch (_: Exception) {
                        backupMessage = context.getString(R.string.main_backup_failed)
                    } finally {
                        pass.fill('\u0000')
                    }
                }
            }
        }
    )

    backupPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { if (!restoringBackup) discardCurrentBackupPreview() },
            title = { Text(stringResource(R.string.main_backup_preview)) },
            text = { Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.main_backup_members_count, preview.memberNames.size))
                preview.memberNames.forEach { Text("• $it") }
                Text(stringResource(R.string.main_backup_allergies_count, preview.allergyCount))
                Text(stringResource(R.string.main_backup_labs_count, preview.labResultCount))
                Text(stringResource(R.string.main_backup_meds_count, preview.medicationCount))
                Text(stringResource(R.string.main_backup_appointments_count, preview.appointmentCount))
                Text(stringResource(R.string.main_backup_doses_count, preview.doseLogCount))
                Text(stringResource(R.string.main_backup_conditions_count, preview.conditionCount))
                Text(stringResource(R.string.main_backup_procedures_count, preview.procedureCount))
                Text(stringResource(R.string.main_backup_history_count, preview.historyEventCount))
                Text(stringResource(R.string.main_backup_family_history_count, preview.familyHistoryCount))
                Text(stringResource(R.string.main_backup_measurements_count, preview.measurementCount))
                Text(stringResource(R.string.main_backup_documents_count, preview.documentCount))
                preview.documentNames.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Text(stringResource(R.string.main_backup_replace_warning))
            } },
            confirmButton = { TextButton(enabled = !restoringBackup, onClick = {
                if (!restoringBackup) {
                    restoringBackup = true
                    scope.launch {
                        try {
                            backup.restore(preview)
                            selectedId = null
                            editingId = null
                            backupMessage = context.getString(R.string.main_backup_restored)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            backupMessage = context.getString(R.string.main_backup_restore_failed)
                        } finally {
                            backup.discardPreview(preview)
                            if (backupPreview === preview) backupPreview = null
                            restoringBackup = false
                        }
                    }
                }
            }) { Text(if (restoringBackup) stringResource(R.string.main_backup_restoring) else stringResource(R.string.main_backup_restore_replace)) } },
            dismissButton = { TextButton(enabled = !restoringBackup, onClick = { discardCurrentBackupPreview() }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    if (backupMessage.isNotBlank()) AlertDialog(
        onDismissRequest = { backupMessage = "" }, title = { Text(stringResource(R.string.settings_backup)) },
        text = { Text(backupMessage) }, confirmButton = { TextButton(onClick = { backupMessage = "" }) { Text(stringResource(R.string.common_ok)) } }
    )
}

@Composable
private fun MembersScreen(
    members: List<FamilyMember>,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(stringResource(R.string.main_medical_library), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.main_member_count, members.size), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onAdd) { Icon(Icons.Outlined.Add, null); Text(stringResource(R.string.main_screen_add_member)) }
        }
        if (members.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.main_no_members), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.main_first_member_prompt))
                    Button(onClick = onAdd) { Text(stringResource(R.string.main_create_first_member)) }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(members, key = { it.id }) { member ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(member.id) }) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.Person, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                                val subtitle = listOfNotNull(
                                    member.dateOfBirth.takeIf { it.isNotBlank() }?.let { stringResource(R.string.main_birth_date, it.toDisplayDate()) },
                                    member.dateOfBirth.ageOnDate()?.let { stringResource(R.string.main_age_years, it) },
                                    member.bloodGroup.takeIf { it.isNotBlank() }?.let { stringResource(R.string.main_blood_group_value, it) }
                                ).joinToString(" • ")
                                Text(subtitle.ifBlank { stringResource(R.string.main_open_profile_hint) }, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(stringResource(R.string.common_view))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberDetailsScreen(
    member: FamilyMember,
    onEdit: () -> Unit,
    onHealthRecords: () -> Unit,
    onEmergency: () -> Unit,
    onAllergies: () -> Unit,
    allergyCount: Int,
    onLabResults: () -> Unit,
    labCount: Int,
    onMedications: () -> Unit,
    medicationCount: Int,
    onAppointments: () -> Unit,
    upcomingAppointment: String?,
    activeMedications: List<MedicationRecord>,
    latestLab: String?,
    onAddLab: () -> Unit,
    onRecordDose: (Long) -> Unit,
    appointmentCount: Int,
    onDocuments: () -> Unit,
    onReports: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirmation by rememberSaveable(member.id) { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.main_personal_details), style = MaterialTheme.typography.titleLarge)
                DetailLine(stringResource(R.string.main_full_name), member.fullName.ifBlank { stringResource(R.string.common_not_registered) })
                DetailLine(stringResource(R.string.main_birth), member.dateOfBirth.toDisplayDate().ifBlank { stringResource(R.string.common_not_registered) })
                DetailLine(stringResource(R.string.main_age), member.dateOfBirth.ageOnDate()?.let { stringResource(R.string.main_years, it) } ?: stringResource(R.string.common_unspecified))
                DetailLine(stringResource(R.string.main_gender), when (member.sex.trim()) { "ذكر", "Male", "M" -> stringResource(R.string.main_sex_male); "أنثى", "Female", "F" -> stringResource(R.string.main_sex_female); else -> member.sex.ifBlank { stringResource(R.string.main_sex_unspecified) } })
                DetailLine(stringResource(R.string.main_blood_group), member.bloodGroup.ifBlank { stringResource(R.string.main_blood_group_unregistered) })
                DetailLine(stringResource(R.string.main_contact_number), member.phone.ifBlank { stringResource(R.string.common_not_registered) })
                DetailLine(stringResource(R.string.main_additional_info), member.additionalInfo.ifBlank { stringResource(R.string.main_no_additional_info) })
                DetailLine(stringResource(R.string.main_medical_history_notes), member.medicalNotes.ifBlank { stringResource(R.string.main_no_medical_notes) })
                Button(onClick = onEdit, Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Edit, null)
                    Text(stringResource(R.string.main_edit_member_details))
                }
            }
        }
        Card(Modifier.fillMaxWidth().clickable(onClick = onHealthRecords)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.main_full_health_record), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.main_health_record_description), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.main_open_health_record), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
        OutlinedButton(onClick = onAppointments, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_visits_count, appointmentCount)) }
        OutlinedButton(onClick = onDocuments, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_medical_library)) }
        OutlinedButton(onClick = onReports, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_medical_reports_pdf)) }
        OutlinedButton(onClick = onEmergency, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_emergency_card)) }
        Card(Modifier.fillMaxWidth().clickable(onClick = onAllergies)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(stringResource(R.string.main_section_allergies), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.main_section_member_allergies), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("$allergyCount")
            }
        }
        Card(Modifier.fillMaxWidth().clickable(onClick = onMedications)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.main_section_medications), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.main_section_member_meds), style = MaterialTheme.typography.bodySmall)
                }
                Text(medicationCount.toString())
            }
        }
        Card(Modifier.fillMaxWidth().clickable(onClick = onLabResults)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.main_section_labs), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.main_section_lab_compare), style = MaterialTheme.typography.bodySmall)
                }
                Text(labCount.toString())
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.main_section_summary), style = MaterialTheme.typography.titleLarge)
                DetailLine(stringResource(R.string.main_next_visit), upcomingAppointment ?: stringResource(R.string.main_no_upcoming_visit))
                DetailLine(
                    stringResource(R.string.main_meds_current),
                    if (activeMedications.isEmpty()) stringResource(R.string.main_meds_none)
                    else activeMedications.take(3).joinToString(stringResource(R.string.common_separator)) { it.name } +
                        if (activeMedications.size > 3) " (+${activeMedications.size - 3})" else ""
                )
                DetailLine(stringResource(R.string.main_latest_lab), latestLab ?: stringResource(R.string.main_lab_none))
                Button(onClick = onAddLab, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_add_test)) }
                if (activeMedications.isNotEmpty()) {
                    val onlyMedication = activeMedications.singleOrNull()
                    OutlinedButton(
                        onClick = { if (onlyMedication == null) onMedications() else onRecordDose(onlyMedication.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (onlyMedication == null) stringResource(R.string.main_open_dose_history) else stringResource(R.string.main_log_dose, onlyMedication.name))
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { showDeleteConfirmation = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) { Text(stringResource(R.string.main_delete_profile)) }
    }
    if (showDeleteConfirmation) AlertDialog(
        onDismissRequest = { showDeleteConfirmation = false },
        title = { Text(stringResource(R.string.main_confirm_delete_profile)) },
        text = { Text(stringResource(R.string.main_delete_profile_warning, member.fullName)) },
        confirmButton = { TextButton(onClick = { showDeleteConfirmation = false; onDelete() }) { Text(stringResource(R.string.common_delete_permanently)) } },
        dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }) { Text(stringResource(R.string.common_cancel)) } }
    )
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberFormScreen(
    member: FamilyMember?,
    onCancel: () -> Unit,
    onSave: suspend (String, String, String, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val unknownBloodGroup = stringResource(R.string.main_unknown_blood_group)
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(member?.id) { mutableStateOf(member?.fullName.orEmpty()) }
    var dob by rememberSaveable(member?.id) { mutableStateOf(member?.dateOfBirth.orEmpty()) }
    var blood by rememberSaveable(member?.id) { mutableStateOf(member?.bloodGroup.orEmpty()) }
    var notes by rememberSaveable(member?.id) { mutableStateOf(member?.medicalNotes.orEmpty()) }
    val maleLabel = stringResource(R.string.main_sex_male)
    val femaleLabel = stringResource(R.string.main_sex_female)
    val initialSex = when (member?.sex?.trim()) { "M", "ذكر", "Male" -> maleLabel; "F", "أنثى", "Female" -> femaleLabel; else -> member?.sex.orEmpty() }
    var sex by rememberSaveable(member?.id) { mutableStateOf(initialSex) }
    var phone by rememberSaveable(member?.id) { mutableStateOf(member?.phone.orEmpty()) }
    var additionalInfo by rememberSaveable(member?.id) { mutableStateOf(member?.additionalInfo.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by rememberSaveable(member?.id) { mutableStateOf("") }
    var bloodMenuExpanded by remember { mutableStateOf(false) }
    var sexMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (member == null) stringResource(R.string.main_new_member_prompt) else stringResource(R.string.main_update_member_prompt, member.fullName),
            style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it; error = "" }, label = { Text(stringResource(R.string.main_full_name)) },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        DatePickerField(stringResource(R.string.main_birth), dob, { dob = it }, Modifier.fillMaxWidth())
        dob.ageOnDate()?.let { age -> Text(stringResource(R.string.main_age_years, age), style = MaterialTheme.typography.bodyMedium) }
        ExposedDropdownMenuBox(expanded = sexMenuExpanded, onExpandedChange = { sexMenuExpanded = it }) {
            OutlinedTextField(value = sex, onValueChange = {}, readOnly = true,
                label = { Text(stringResource(R.string.main_gender_optional)) }, placeholder = { Text(stringResource(R.string.main_choose_gender)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sexMenuExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
            ExposedDropdownMenu(expanded = sexMenuExpanded, onDismissRequest = { sexMenuExpanded = false }) {
                listOf(stringResource(R.string.main_male), stringResource(R.string.main_female)).forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { sex = option; sexMenuExpanded = false })
                }
            }
        }
        OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.main_contact_optional)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        ExposedDropdownMenuBox(expanded = bloodMenuExpanded, onExpandedChange = { bloodMenuExpanded = it }) {
            OutlinedTextField(
                value = blood,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.main_blood_group)) },
                placeholder = { Text(stringResource(R.string.main_choose_blood_group)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bloodMenuExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
                singleLine = true
            )
            ExposedDropdownMenu(expanded = bloodMenuExpanded, onDismissRequest = { bloodMenuExpanded = false }) {
                (listOf(unknownBloodGroup) + listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")).forEach { group ->
                    DropdownMenuItem(
                        text = { Text(group) },
                        onClick = { blood = if (group == unknownBloodGroup) "" else group; bloodMenuExpanded = false }
                    )
                }
            }
        }
        OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.main_medical_history_notes)) },
            modifier = Modifier.fillMaxWidth(), minLines = 4)
        OutlinedTextField(additionalInfo, { additionalInfo = it }, label = { Text(stringResource(R.string.main_optional_additional_info)) },
            modifier = Modifier.fillMaxWidth(), minLines = 2)
        Button(enabled = !saving && name.isNotBlank(), onClick = {
            scope.launch {
                saving = true
                error = ""
                val storedSex = when (sex) { maleLabel -> "M"; femaleLabel -> "F"; else -> sex.trim() }
                try { onSave(name.trim(), dob, blood.trim(), notes.trim(), storedSex, phone.trim(), additionalInfo.trim()) }
                catch (_: Exception) { error = context.getString(R.string.main_save_data_failed) }
                finally { saving = false }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) stringResource(R.string.common_saving_long) else stringResource(R.string.main_save_profile)) }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.main_local_encrypted_storage), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AllergyScreen(
    member: FamilyMember,
    records: List<AllergyRecord>,
    addAllergy: suspend (AllergyRecord) -> Unit,
    updateAllergy: suspend (AllergyRecord) -> Unit,
    deleteAllergy: suspend (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDialog by rememberSaveable(member.id) { mutableStateOf(false) }
    var editingId by rememberSaveable(member.id) { mutableStateOf<Long?>(null) }
    val recordToEdit = records.firstOrNull { it.id == editingId }
    var pendingDelete by remember(member.id) { mutableStateOf<AllergyRecord?>(null) }
    var saving by rememberSaveable(member.id) { mutableStateOf(false) }
    var operationError by rememberSaveable(member.id) { mutableStateOf("") }
    val orderedRecords = records.sortedWith(compareBy<AllergyRecord> {
        when { it.severity.isLifeThreateningAllergySeverity() -> 0; it.severity.isSevereAllergySeverity() -> 1; else -> 2 }
    }.thenByDescending { it.createdAt })
    val lifeThreateningCount = records.count { it.severity.isLifeThreateningAllergySeverity() }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text(stringResource(R.string.main_allergies_for, member.fullName), style = MaterialTheme.typography.titleLarge); Text(stringResource(R.string.main_this_record_for_member), style = MaterialTheme.typography.bodySmall); Text(stringResource(R.string.main_records_count, records.size), style = MaterialTheme.typography.labelSmall) }
            Button(onClick = { editingId = null; showDialog = true }) { Icon(Icons.Outlined.Add, null); Text(stringResource(R.string.common_add)) }
        }
        Spacer(Modifier.height(12.dp))
        if (lifeThreateningCount > 0) Card(Modifier.fillMaxWidth(), colors = MaterialTheme.colorScheme.errorContainer.let { CardDefaults.cardColors(containerColor = it) }) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.main_life_threatening_alert), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.main_life_threatening_count, lifeThreateningCount), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (orderedRecords.isEmpty()) Card(Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_no_allergies), Modifier.padding(20.dp)) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(orderedRecords, key = { it.id }) { record ->
                val lifeThreatening = record.severity.isLifeThreateningAllergySeverity()
                val severe = record.severity.isSevereAllergySeverity()
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (lifeThreatening) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (lifeThreatening) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error); Text(stringResource(R.string.main_life_threatening), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall) }
                        else if (severe) Text(stringResource(R.string.main_severe_allergy), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                        Text(record.substance.ifBlank { record.commercialName.ifBlank { record.activeIngredient.ifBlank { stringResource(R.string.main_unnamed_allergy) } } }, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.main_cause, record.substance.ifBlank { stringResource(R.string.common_not_registered) }))
                        if (record.commercialName.isNotBlank()) Text(stringResource(R.string.main_commercial_name, record.commercialName))
                        if (record.activeIngredient.isNotBlank()) Text(stringResource(R.string.main_active_ingredient, record.activeIngredient))
                        Text(stringResource(R.string.main_allergy_category, record.category.ifBlank { stringResource(R.string.common_unspecified) }))
                        Text(stringResource(R.string.main_reaction, record.reaction.ifBlank { stringResource(R.string.common_not_registered) }))
                        Text(stringResource(R.string.main_severity, record.severity.ifBlank { stringResource(R.string.main_severity_unknown) }), color = if (severe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        if (record.notes.isNotBlank()) Text(stringResource(R.string.main_notes_value, record.notes))
                        Row { TextButton(onClick = { editingId = record.id; showDialog = true }) { Text(stringResource(R.string.common_edit)) }; TextButton(onClick = { pendingDelete = record }) { Text(stringResource(R.string.common_delete_record), color = MaterialTheme.colorScheme.error) } }
                    }
                }
            }
        }
    }
    if (operationError.isNotBlank()) Text(operationError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { if (!saving) pendingDelete = null },
            title = { Text(if (record.severity.isLifeThreateningAllergySeverity()) stringResource(R.string.main_delete_life_threatening) else stringResource(R.string.main_delete_allergy_title)) },
            text = { Column { Text(stringResource(R.string.main_delete_allergy_body, record.substance.ifBlank { record.commercialName.ifBlank { context.getString(R.string.main_allergy_record) } }, member.fullName)); if (operationError.isNotBlank()) Text(operationError, color = MaterialTheme.colorScheme.error) } },
            confirmButton = { TextButton(enabled = !saving, onClick = {
                scope.launch {
                    saving = true; operationError = ""
                    runCatching { deleteAllergy(record.id) }
                        .onSuccess { pendingDelete = null }
                        .onFailure { operationError = context.getString(R.string.main_delete_allergy_failed) }
                    saving = false
                }
            }) { Text(if (saving) stringResource(R.string.main_deleting) else stringResource(R.string.common_delete_permanently), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(enabled = !saving, onClick = { pendingDelete = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showDialog && (editingId == null || recordToEdit != null)) {
        AllergyDialog(member.id, initial = recordToEdit, saving = saving, error = operationError,
            onDismiss = { if (!saving) showDialog = false },
            onSave = { record ->
                scope.launch {
                    saving = true; operationError = ""
                    runCatching { if (recordToEdit == null) addAllergy(record) else updateAllergy(record) }
                        .onSuccess { showDialog = false; editingId = null }
                        .onFailure { operationError = context.getString(R.string.main_save_allergy_failed) }
                    saving = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllergyDialog(memberId: Long, initial: AllergyRecord?, saving: Boolean = false, error: String = "", onDismiss: () -> Unit, onSave: (AllergyRecord) -> Unit) {
    val context = LocalContext.current
    val categoryOptions = listOf(
        "دواء" to stringResource(R.string.main_allergy_medicine),
        "طعام" to stringResource(R.string.main_allergy_food),
        "حساسية أخرى" to stringResource(R.string.main_allergy_other),
        "مسبب آخر" to stringResource(R.string.main_allergy_trigger),
        "مادة بيئية" to stringResource(R.string.main_allergy_environment),
        "لسعة أو لدغة حشرة" to stringResource(R.string.main_allergy_bite)
    )
    val knownCategories = categoryOptions.map { it.first }
    val severityOptions = listOf(
        "مهددة للحياة" to stringResource(R.string.main_severity_life),
        "شديدة" to stringResource(R.string.main_severity_severe),
        "متوسطة" to stringResource(R.string.main_severity_moderate),
        "خفيفة" to stringResource(R.string.main_severity_mild),
        "غير معروفة" to stringResource(R.string.main_severity_unknown)
    )
    val knownSeverities = severityOptions.map { it.first }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category?.takeIf { it in knownCategories } ?: if (initial == null) "دواء" else "أخرى") }
    var categoryMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var customCategory by rememberSaveable(initial?.id) { mutableStateOf(initial?.category?.takeIf { it !in knownCategories }.orEmpty()) }
    var substance by rememberSaveable(initial?.id) { mutableStateOf(initial?.substance.orEmpty()) }
    var commercialName by rememberSaveable(initial?.id) { mutableStateOf(initial?.commercialName.orEmpty()) }
    var activeIngredient by rememberSaveable(initial?.id) { mutableStateOf(initial?.activeIngredient.orEmpty()) }
    var reaction by rememberSaveable(initial?.id) { mutableStateOf(initial?.reaction.orEmpty()) }
    var severity by rememberSaveable(initial?.id) { mutableStateOf(initial?.severity?.takeIf { it in knownSeverities } ?: if (initial == null) "متوسطة" else "أخرى") }
    var severityMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var customSeverity by rememberSaveable(initial?.id) { mutableStateOf(initial?.severity?.takeIf { it !in knownSeverities }.orEmpty()) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.main_add_allergy) else stringResource(R.string.main_edit_allergy)) },
        text = {
            Column(Modifier.fillMaxWidth().height(420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = categoryMenuExpanded, onExpandedChange = { categoryMenuExpanded = it }) {
                    OutlinedTextField(value = categoryOptions.firstOrNull { it.first == category }?.second ?: customCategory.ifBlank { stringResource(R.string.common_other) }, onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(R.string.main_allergy_type)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
                    ExposedDropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                        categoryOptions.forEach { (storedValue, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                category = storedValue
                                categoryMenuExpanded = false
                            })
                        }
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_other)) }, onClick = {
                            category = "أخرى"
                            categoryMenuExpanded = false
                        })
                    }
                }
                if (category == "أخرى") OutlinedTextField(customCategory, { customCategory = it }, label = { Text(stringResource(R.string.main_enter_category)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(substance, { substance = it }, label = { Text(stringResource(R.string.main_allergy_substance)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (category == "دواء") {
                    OutlinedTextField(commercialName, { commercialName = it },
                        label = { Text(stringResource(R.string.main_drug_brand_name)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(activeIngredient, { activeIngredient = it },
                        label = { Text(stringResource(R.string.main_scientific_name)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text(stringResource(R.string.main_brand_compound_note), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(reaction, { reaction = it }, label = { Text(stringResource(R.string.main_reaction_symptoms)) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                ExposedDropdownMenuBox(expanded = severityMenuExpanded, onExpandedChange = { severityMenuExpanded = it }) {
                    OutlinedTextField(value = severityOptions.firstOrNull { it.first == severity }?.second ?: customSeverity.ifBlank { stringResource(R.string.common_other) }, onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(R.string.main_reaction_severity)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = severityMenuExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
                    ExposedDropdownMenu(expanded = severityMenuExpanded, onDismissRequest = { severityMenuExpanded = false }) {
                        severityOptions.forEach { (storedValue, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                severity = storedValue
                                severityMenuExpanded = false
                            })
                        }
                        DropdownMenuItem(text = { Text(stringResource(R.string.common_other)) }, onClick = {
                            severity = "أخرى"
                            severityMenuExpanded = false
                        })
                    }
                }
                if ((if (severity == "أخرى") customSeverity else severity).isLifeThreateningAllergySeverity()) {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(stringResource(R.string.main_life_threatening_notice), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (severity == "أخرى") OutlinedTextField(customSeverity, { customSeverity = it }, label = { Text(stringResource(R.string.main_enter_severity)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.main_additional_notes)) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = {
            Button(enabled = !saving && (substance.isNotBlank() || commercialName.isNotBlank() || activeIngredient.isNotBlank()), onClick = {
                onSave(AllergyRecord(id = initial?.id ?: 0, memberId = memberId,
                    category = if (category == "أخرى") customCategory.trim().ifBlank { "أخرى" } else category.trim().ifBlank { "غير محدد" }, substance = substance.trim(),
                    commercialName = commercialName.trim(), activeIngredient = activeIngredient.trim(),
                    reaction = reaction.trim(), severity = if (severity == "أخرى") customSeverity.trim().ifBlank { "أخرى" } else severity.trim(), notes = notes.trim(), createdAt = initial?.createdAt ?: System.currentTimeMillis()))
            }) { Text(if (saving) stringResource(R.string.common_saving) else stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerField(label: String, date: String, onDateSelected: (String) -> Unit, modifier: Modifier = Modifier) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(value = date.toDisplayDate(), onValueChange = {}, readOnly = true,
        label = { Text(label) }, placeholder = { Text(stringResource(R.string.main_select_date)) },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = stringResource(R.string.common_date_select))
            }
        }, modifier = modifier)
    if (showPicker) {
        val initialMillis = date.toUtcMillis() ?: System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.common_select)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state, showModeToggle = true) }
    }
}

private fun String.toUtcMillis(): Long? = runCatching {
    LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}.getOrNull()

internal fun String.toDisplayDate(): String {
    if (isBlank()) return ""
    return runCatching {
        val d = LocalDate.parse(this)
        "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
    }.getOrDefault(this)
}

internal fun String.ageOnDate(today: LocalDate = LocalDate.now()): Int? = runCatching {
    val birthday = LocalDate.parse(this)
    Period.between(birthday, today).years.takeIf { birthday <= today && it >= 0 }
}.getOrNull()


@Composable
private fun LockScreen(store: AppLockStore, onUnlocked: () -> Unit, biometricAvailable: Boolean, onBiometric: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var remainingLock by remember { mutableLongStateOf(store.remainingLockMillis()) }
    LaunchedEffect(Unit) { while (true) { remainingLock = store.remainingLockMillis(); delay(1_000) } }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.main_app_brand), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.main_app_locked), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(value = pin, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it.map { digit -> digit.digitToInt().digitToChar() }.joinToString(""); error = "" },
            label = { Text(stringResource(R.string.main_pin_six_digits)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (remainingLock > 0L) Text(stringResource(R.string.main_too_many_attempts, (remainingLock/1000).toInt()), color = MaterialTheme.colorScheme.error)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(enabled = pin.length == 6 && remainingLock <= 0L, onClick = {
            val verified = runCatching { store.verifyPin(pin.toCharArray()) }
            pin = ""
            when {
                verified.getOrDefault(false) -> onUnlocked()
                verified.isFailure -> error = context.getString(R.string.main_pin_key_unavailable)
                else -> error = context.getString(R.string.main_pin_incorrect)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.main_unlock_app)) }
        if (biometricAvailable) TextButton(onClick = onBiometric) { Text(stringResource(R.string.main_biometric_unlock)) }
    }
}

@Composable
private fun PinSetupDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val context = LocalContext.current
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.main_pin_setup)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.main_pin_choose_repeat))
            OutlinedTextField(first, { if (it.length <= 6 && it.all(Char::isDigit)) first = it.map { digit -> digit.digitToInt().digitToChar() }.joinToString("") }, label = { Text(stringResource(R.string.main_pin_new)) }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(second, { if (it.length <= 6 && it.all(Char::isDigit)) second = it.map { digit -> digit.digitToInt().digitToChar() }.joinToString("") }, label = { Text(stringResource(R.string.main_pin_confirm)) }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton(onClick = {
        if (first.length != 6 || first != second) error = context.getString(R.string.main_pin_mismatch)
        else onSave(first)
    }) { Text(stringResource(R.string.common_save)) } }, dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } })
}

@Composable
private fun BackupPasswordDialog(
    mode: String, value: String, onValue: (String) -> Unit, message: String,
    onDismiss: () -> Unit, onSubmit: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (mode == "export") stringResource(R.string.main_backup_encrypt) else stringResource(R.string.main_backup_open)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (mode == "export") stringResource(R.string.main_backup_password_new) else stringResource(R.string.main_backup_password_existing))
            OutlinedTextField(value, onValue, label = { Text(stringResource(R.string.main_backup_password_label)) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(enabled = value.length >= (if (mode == "export") 10 else 1), onClick = onSubmit) { Text(stringResource(R.string.common_continue)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } })
}
