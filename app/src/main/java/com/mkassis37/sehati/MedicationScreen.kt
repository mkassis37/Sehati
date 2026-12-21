package com.mkassis37.sehati

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.DoseLog
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.MedicationRecord
import com.mkassis37.sehati.data.isCurrentlyActiveOn
import com.mkassis37.sehati.reminders.parseDoseTimes
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@Composable
internal fun MedicationScreen(
    member: FamilyMember,
    records: List<MedicationRecord>,
    doseLogs: List<DoseLog>,
    onRecordDose: suspend (DoseLog) -> Boolean,
    addMedication: suspend (MedicationRecord) -> Unit,
    updateMedication: suspend (MedicationRecord) -> Unit,
    deleteMedication: suspend (MedicationRecord) -> Unit,
    modifier: Modifier = Modifier,
    initiallyShowInactive: Boolean = false,
    initialDoseId: Long? = null
) {
    val scope = rememberCoroutineScope()
    var selectedDoseMedicationId by rememberSaveable(member.id) { mutableStateOf(initialDoseId) }
    var editingId by rememberSaveable(member.id) { mutableStateOf<Long?>(null) }
    val editing = records.firstOrNull { it.id == editingId }
    var showForm by rememberSaveable(member.id) { mutableStateOf(false) }
    var showInactive by rememberSaveable(member.id) { mutableStateOf(initiallyShowInactive) }
    val today = LocalDate.now()
    val active = records.filter { it.isCurrentlyActiveOn(today) }
    val visible = if (showInactive) records else active
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.med_title, member.fullName), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.med_member_only_note), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.med_current_count, active.size))
            TextButton(onClick = { showInactive = !showInactive }) { Text(if (showInactive) stringResource(R.string.med_hide_previous) else stringResource(R.string.med_show_previous)) }
        }
        Button(onClick = { editingId = null; showForm = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.med_add)) }
        if (visible.isEmpty()) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (showInactive) stringResource(R.string.med_no_registered) else stringResource(R.string.med_no_current))
                Text(stringResource(R.string.med_empty_note), style = MaterialTheme.typography.bodySmall)
            } }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { record ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(record.name, style = MaterialTheme.typography.titleMedium)
                                    if (record.strength.isNotBlank()) Text(record.strength, style = MaterialTheme.typography.bodySmall)
                                }
                                val treatmentStatusRes = when {
                                    record.completed || (record.endDate.isNotBlank() && runCatching { LocalDate.parse(record.endDate).isBefore(today) }.getOrDefault(false)) -> R.string.med_status_completed
                                    record.isCurrentlyActiveOn(today) -> R.string.med_status_active
                                    record.isActive && record.startDate.isNotBlank() && runCatching { LocalDate.parse(record.startDate).isAfter(today) }.getOrDefault(false) -> R.string.med_status_not_started
                                    else -> R.string.med_status_stopped
                                }
                                Text(stringResource(treatmentStatusRes), style = MaterialTheme.typography.labelMedium)
                            }
                            DetailRow(stringResource(R.string.med_dose_quantity), record.dosage.ifBlank { stringResource(R.string.med_unspecified_dose) }.let { medicationOptionLabel(it) })
                            DetailRow(stringResource(R.string.med_form), record.form.ifBlank { stringResource(R.string.med_unspecified_form) }.let { medicationOptionLabel(it) })
                            DetailRow(stringResource(R.string.med_frequency), record.frequency.ifBlank { stringResource(R.string.common_unspecified) })
                            if (record.scheduledTimes.isNotBlank()) DetailRow(stringResource(R.string.med_dose_times), record.scheduledTimes)
                            DetailRow(stringResource(R.string.med_duration), record.startDate + if (record.endDate.isBlank()) stringResource(R.string.med_continuous) else stringResource(R.string.med_until, record.endDate))
                            if (record.prescribingDoctor.isNotBlank()) DetailRow(stringResource(R.string.med_doctor), record.prescribingDoctor)
                            if (record.instructions.isNotBlank()) DetailRow(stringResource(R.string.med_instructions), record.instructions)
                            if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { selectedDoseMedicationId = record.id }) { Text(stringResource(R.string.med_dose_history)) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!record.completed) {
                                    TextButton(onClick = {
                                        scope.launch { updateMedication(record.copy(isActive = !record.isActive, updatedAt = System.currentTimeMillis())) }
                                    }) { Text(if (record.isActive) stringResource(R.string.med_stop) else stringResource(R.string.med_resume)) }
                                    TextButton(onClick = {
                                        scope.launch { updateMedication(record.copy(isActive = false, completed = true, updatedAt = System.currentTimeMillis())) }
                                    }) { Text(stringResource(R.string.med_complete)) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { editingId = record.id; showForm = true }) { Text(stringResource(R.string.med_edit)) }
                                TextButton(onClick = { scope.launch { deleteMedication(record) } }) { Text(stringResource(R.string.med_delete), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }
    records.firstOrNull { it.id == selectedDoseMedicationId }?.let { medication ->
        DoseHistoryDialog(
            medication, doseLogs.filter { it.medicationId == medication.id },
            onRecordDose, onDismiss = { selectedDoseMedicationId = null }
        )
    }
    if (showForm && (editingId == null || editing != null)) MedicationEditor(member.id, editing, { showForm = false; editingId = null }, { record ->
        scope.launch {
            if (editing == null) addMedication(record) else updateMedication(record)
            showForm = false
            editingId = null
        }
    })
}


@Composable
private fun medicationOptionLabel(value: String): String = when (value) {
    "اختر الشكل" -> stringResource(R.string.med_choose_form)
    "حبوب / أقراص" -> stringResource(R.string.med_dose_tablet)
    "كبسولات" -> stringResource(R.string.med_dose_capsule)
    "شراب" -> stringResource(R.string.med_dose_syrup)
    "معلق فموي" -> stringResource(R.string.med_dose_suspension)
    "قطرات" -> stringResource(R.string.med_dose_drops)
    "حقن" -> stringResource(R.string.med_dose_injection)
    "مرهم" -> stringResource(R.string.med_dose_ointment)
    "كريم" -> stringResource(R.string.med_dose_cream)
    "جل" -> stringResource(R.string.med_dose_gel)
    "بخاخ" -> stringResource(R.string.med_dose_spray)
    "بخاخ أنفي" -> stringResource(R.string.med_dose_nasal_spray)
    "تحاميل" -> stringResource(R.string.med_dose_suppository)
    "لصقات" -> stringResource(R.string.med_dose_patch)
    "أخرى" -> stringResource(R.string.med_other)
    "مخصص" -> stringResource(R.string.med_custom)
    "¼ حبة" -> stringResource(R.string.med_amount_quarter_tablet)
    "½ حبة" -> stringResource(R.string.med_amount_half_tablet)
    "حبة واحدة" -> stringResource(R.string.med_amount_one_tablet)
    "حبتان" -> stringResource(R.string.med_amount_two_tablets)
    "3 حبات" -> stringResource(R.string.med_amount_three_tablets)
    "4 حبات" -> stringResource(R.string.med_amount_four_tablets)
    "كبسولة واحدة" -> stringResource(R.string.med_amount_one_capsule)
    "كبسولتان" -> stringResource(R.string.med_amount_two_capsules)
    "3 كبسولات" -> stringResource(R.string.med_amount_three_capsules)
    "4 كبسولات" -> stringResource(R.string.med_amount_four_capsules)
    "قطرة واحدة" -> stringResource(R.string.med_amount_one_drop)
    "قطرتان" -> stringResource(R.string.med_amount_two_drops)
    "3 قطرات" -> stringResource(R.string.med_amount_three_drops)
    "4 قطرات" -> stringResource(R.string.med_amount_four_drops)
    "5 قطرات" -> stringResource(R.string.med_amount_five_drops)
    "أمبولة واحدة" -> stringResource(R.string.med_amount_one_ampoule)
    "طبقة رقيقة" -> stringResource(R.string.med_amount_thin_layer)
    "كمية صغيرة" -> stringResource(R.string.med_amount_small_amount)
    "بخة واحدة" -> stringResource(R.string.med_amount_one_puff)
    "بختان" -> stringResource(R.string.med_amount_two_puffs)
    "3 بخات" -> stringResource(R.string.med_amount_three_puffs)
    "تحميلة واحدة" -> stringResource(R.string.med_amount_one_suppository)
    "تحميلتان" -> stringResource(R.string.med_amount_two_suppositories)
    "لصقة واحدة" -> stringResource(R.string.med_amount_one_patch)
    "2.5 مل" -> stringResource(R.string.med_amount_2_5_ml)
    "5 مل" -> stringResource(R.string.med_amount_5_ml)
    "7.5 مل" -> stringResource(R.string.med_amount_7_5_ml)
    "10 مل" -> stringResource(R.string.med_amount_10_ml)
    "15 مل" -> stringResource(R.string.med_amount_15_ml)
    "20 مل" -> stringResource(R.string.med_amount_20_ml)
    "0.5 مل" -> stringResource(R.string.med_amount_0_5_ml)
    "1 مل" -> stringResource(R.string.med_amount_1_ml)
    "2 مل" -> stringResource(R.string.med_amount_2_ml)
    else -> value
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label:", style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MedicationDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = medicationOptionLabel(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Text("⌄") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Box(Modifier.matchParentSize().clickable { expanded = true })
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(medicationOptionLabel(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun MedicationEditor(
    memberId: Long,
    initial: MedicationRecord?,
    onDismiss: () -> Unit,
    onSave: (MedicationRecord) -> Unit
) {
    val context = LocalContext.current
    val initialForm = initial?.form.orEmpty()
    val initialDose = initial?.dosage.orEmpty()
    val knownForm = initialForm in medicationFormOptions

    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var strength by rememberSaveable(initial?.id) { mutableStateOf(initial?.strength.orEmpty()) }
    var selectedForm by rememberSaveable(initial?.id) {
        mutableStateOf(if (knownForm) initialForm else if (initialForm.isBlank()) "اختر الشكل" else "أخرى")
    }
    var customForm by rememberSaveable(initial?.id) {
        mutableStateOf(if (knownForm) "" else initialForm)
    }
    var selectedDose by rememberSaveable(initial?.id) {
        mutableStateOf(if (initialDose in medicationDoseOptions(initialForm)) initialDose else "مخصص")
    }
    var customDose by rememberSaveable(initial?.id) {
        mutableStateOf(if (initialDose in medicationDoseOptions(initialForm)) "" else initialDose)
    }
    var frequency by rememberSaveable(initial?.id) { mutableStateOf(initial?.frequency.orEmpty()) }
    var doseTimes by rememberSaveable(initial?.id) {
        mutableStateOf(parseDoseTimes(initial?.scheduledTimes.orEmpty()).map { it.toString() })
    }
    var start by rememberSaveable(initial?.id) { mutableStateOf(initial?.startDate ?: LocalDate.now().toString()) }
    var end by rememberSaveable(initial?.id) { mutableStateOf(initial?.endDate.orEmpty()) }
    var doctor by rememberSaveable(initial?.id) { mutableStateOf(initial?.prescribingDoctor.orEmpty()) }
    var instructions by rememberSaveable(initial?.id) { mutableStateOf(initial?.instructions.orEmpty()) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var error by remember { mutableStateOf("") }

    fun currentDose(): String = if (selectedDose == "مخصص") customDose.trim() else selectedDose

    fun showDoseTimePicker(index: Int?) {
        val current = index?.let { doseTimes.getOrNull(it) }
            ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            ?: LocalTime.now().withSecond(0).withNano(0)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val picked = String.format(Locale.US, "%02d:%02d", hour, minute)
                val update = updateDoseTime(doseTimes, index, picked)
                doseTimes = update.times
                error = update.error
            },
            current.hour,
            current.minute,
            DateFormat.is24HourFormat(context)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.med_add) else stringResource(R.string.med_edit_treatment)) },
        text = {
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.med_name_required)) }, singleLine = true)
                OutlinedTextField(strength, { strength = it }, label = { Text(stringResource(R.string.med_strength_example)) }, singleLine = true)

                MedicationDropdown(
                    label = stringResource(R.string.med_form),
                    selected = selectedForm,
                    options = medicationFormOptions,
                    onSelected = { nextForm ->
                        val previousDose = currentDose()
                        selectedForm = nextForm
                        val (nextDose, nextCustomDose) = doseSelectionAfterFormChange(previousDose, nextForm)
                        selectedDose = nextDose
                        customDose = nextCustomDose

                    }
                )
                if (selectedForm == "أخرى") {
                    OutlinedTextField(
                        customForm,
                        { customForm = it },
                        label = { Text(stringResource(R.string.med_enter_form)) },
                        singleLine = true
                    )
                }

                MedicationDropdown(
                    label = stringResource(R.string.med_dose_quantity),
                    selected = selectedDose,
                    options = medicationDoseOptions(selectedForm),
                    onSelected = {
                        selectedDose = it
                        if (it != "مخصص") customDose = ""
                    }
                )
                if (selectedDose == "مخصص") {
                    OutlinedTextField(
                        customDose,
                        { customDose = it },
                        label = { Text(stringResource(R.string.med_enter_dose_unit)) },
                        placeholder = { Text(stringResource(R.string.med_dose_example)) },
                        singleLine = true
                    )
                }
                Text(
                    stringResource(R.string.med_dose_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    frequency,
                    { frequency = it },
                    label = { Text(stringResource(R.string.med_frequency_optional)) },
                    placeholder = { Text(stringResource(R.string.med_frequency_example)) },
                    singleLine = true
                )

                Text(stringResource(R.string.med_dose_times), style = MaterialTheme.typography.titleSmall)
                if (doseTimes.isEmpty()) {
                    Text(stringResource(R.string.med_no_times), style = MaterialTheme.typography.bodySmall)
                } else {
                    doseTimes.forEachIndexed { index, time ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDoseTimePicker(index) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.med_dose_index_time, index + 1, time))
                            }
                            TextButton(onClick = {
                                doseTimes = removeDoseTime(doseTimes, index)
                                error = ""

                            }) {
                                Text(stringResource(R.string.med_delete), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (doseTimes.size < 24) showDoseTimePicker(null)
                        else error = context.getString(R.string.med_max_times)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.med_add_dose_time))
                }
                if (doseTimes.isNotEmpty()) {
                    Text(
                        stringResource(R.string.med_times_count, doseTimes.size),
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                DatePickerField(stringResource(R.string.med_start_date), start, { start = it }, Modifier.fillMaxWidth())
                DatePickerField(stringResource(R.string.med_end_date), end, { end = it }, Modifier.fillMaxWidth())
                if (end.isNotBlank()) TextButton(onClick = { end = "" }) { Text(stringResource(R.string.med_no_end_date)) }
                OutlinedTextField(doctor, { doctor = it }, label = { Text(stringResource(R.string.med_doctor_pharmacist)) }, singleLine = true)
                OutlinedTextField(instructions, { instructions = it }, label = { Text(stringResource(R.string.med_usage_instructions)) })
                OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.med_notes)) })
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                Text(
                    stringResource(R.string.med_reminder_note),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val validStart = runCatching { LocalDate.parse(start); true }.getOrDefault(false)
                val validEnd = end.isBlank() || runCatching { LocalDate.parse(end); true }.getOrDefault(false)
                val selectedFormValue = resolveMedicationForm(selectedForm, customForm)
                val dosageValue = resolveMedicationDose(selectedDose, customDose)
                if (name.isBlank()) error = context.getString(R.string.med_enter_name_error)
                else if (!validStart || !validEnd) error = context.getString(R.string.med_date_format_error)
                else if (end.isNotBlank() && end < start) error = context.getString(R.string.med_end_before_start_error)
                else if (selectedForm == "أخرى" && customForm.isBlank()) error = context.getString(R.string.med_enter_form_error)
                else if (doseTimes.distinct().size != doseTimes.size || doseTimes.any {
                    runCatching { LocalTime.parse(it) }.isFailure
                }) error = context.getString(R.string.med_times_invalid_error)
                else {
                    val normalizedTimes = serializeDoseTimes(doseTimes)
                    onSave(
                        buildMedicationRecord(
                            memberId = memberId,
                            initial = initial,
                            name = name,
                            strength = strength,
                            dosage = dosageValue,
                            form = selectedFormValue,
                            frequency = frequency,
                            scheduledTimes = normalizedTimes,
                            startDate = start,
                            endDate = end,
                            prescribingDoctor = doctor,
                            instructions = instructions,
                            notes = notes
                        )
                    )
                }
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
