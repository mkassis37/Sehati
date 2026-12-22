package com.mkassis37.sehati

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.AllergyRecord
import com.mkassis37.sehati.data.isLifeThreateningAllergySeverity
import com.mkassis37.sehati.data.isSevereAllergySeverity
import com.mkassis37.sehati.data.BodyMeasurement
import com.mkassis37.sehati.data.ChronicCondition
import com.mkassis37.sehati.data.FamilyDiseaseHistory
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.MedicalAppointment
import com.mkassis37.sehati.data.MedicalDocument
import com.mkassis37.sehati.data.displayValue
import com.mkassis37.sehati.data.MedicalHistoryEvent
import com.mkassis37.sehati.data.MedicalProcedure
import com.mkassis37.sehati.data.MedicationRecord
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId


private fun medicalChoiceLabel(value: String, context: android.content.Context): String = when (value) {
    "نشط" -> context.getString(R.string.mh_status_active)
    "متوقف" -> context.getString(R.string.mh_status_stopped)
    "تحت المتابعة" -> context.getString(R.string.mh_status_followup)
    "مرض سابق" -> context.getString(R.string.mh_previous_illness)
    "إصابة مهمة" -> context.getString(R.string.mh_important_injury)
    "دخول مستشفى" -> context.getString(R.string.mh_hospitalization)
    "إجراء طبي سابق" -> context.getString(R.string.mh_previous_procedure)
    "الأب" -> context.getString(R.string.mh_father)
    "الأم" -> context.getString(R.string.mh_mother)
    "الأخ" -> context.getString(R.string.mh_brother)
    "الأخت" -> context.getString(R.string.mh_sister)
    "الأخ غير الشقيق" -> context.getString(R.string.mh_half_brother)
    "الأخت غير الشقيقة" -> context.getString(R.string.mh_half_sister)
    "الجد من جهة الأب" -> context.getString(R.string.mh_paternal_grandfather)
    "الجدة من جهة الأب" -> context.getString(R.string.mh_paternal_grandmother)
    "الجد من جهة الأم" -> context.getString(R.string.mh_maternal_grandfather)
    "الجدة من جهة الأم" -> context.getString(R.string.mh_maternal_grandmother)
    "العم" -> context.getString(R.string.mh_uncle_paternal)
    "العمة" -> context.getString(R.string.mh_aunt_paternal)
    "الخال" -> context.getString(R.string.mh_uncle_maternal)
    "الخالة" -> context.getString(R.string.mh_aunt_maternal)
    "ابن العم" -> context.getString(R.string.mh_cousin_paternal_male)
    "ابنة العم" -> context.getString(R.string.mh_cousin_paternal_female)
    "ابن الخال" -> context.getString(R.string.mh_cousin_maternal_male)
    "ابنة الخال" -> context.getString(R.string.mh_cousin_maternal_female)
    "الابن" -> context.getString(R.string.mh_son)
    "الابنة" -> context.getString(R.string.mh_daughter)
    "الحفيد" -> context.getString(R.string.mh_grandson)
    "الحفيدة" -> context.getString(R.string.mh_granddaughter)
    "قريب آخر" -> context.getString(R.string.mh_other_relative)
    else -> value
}

private fun medicalHistoryCategoryLabel(value: String, context: android.content.Context): String =
    medicalChoiceLabel(value, context)

private data class MedicalTimelineItem(val date: String, val title: String, val summary: String, val kind: String, val recordId: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicalHealthScreen(
    member: FamilyMember,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    allergies: List<AllergyRecord>, medications: List<MedicationRecord>, labResults: List<com.mkassis37.sehati.data.LabResult>, documents: List<MedicalDocument>,
    conditions: List<ChronicCondition>, procedures: List<MedicalProcedure>, history: List<MedicalHistoryEvent>,
    familyHistory: List<FamilyDiseaseHistory>, measurements: List<BodyMeasurement>,
    appointments: List<MedicalAppointment>,
    onSaveMember: suspend (FamilyMember) -> Unit,
    onAddCondition: suspend (ChronicCondition) -> Unit, onUpdateCondition: suspend (ChronicCondition) -> Unit,
    onDeleteCondition: suspend (Long) -> Unit,
    onAddProcedure: suspend (MedicalProcedure) -> Unit, onUpdateProcedure: suspend (MedicalProcedure) -> Unit,
    onDeleteProcedure: suspend (Long) -> Unit, onAttachProcedure: suspend (Long, Uri) -> Unit,
    onAddHistory: suspend (MedicalHistoryEvent) -> Unit, onUpdateHistory: suspend (MedicalHistoryEvent) -> Unit,
    onDeleteHistory: suspend (Long) -> Unit,
    onAddFamilyHistory: suspend (FamilyDiseaseHistory) -> Unit, onUpdateFamilyHistory: suspend (FamilyDiseaseHistory) -> Unit,
    onDeleteFamilyHistory: suspend (Long) -> Unit,
    onAddMeasurement: suspend (BodyMeasurement) -> Unit, onUpdateMeasurement: suspend (BodyMeasurement) -> Unit,
    onDeleteMeasurement: suspend (Long) -> Unit,
    onOpenDocument: (MedicalDocument) -> Unit,
    onDeleteDocument: (MedicalDocument) -> Unit,
    onOpenTimelineRecord: (String, Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tab by rememberSaveable(member.id, initialTab) { mutableIntStateOf(initialTab) }
    var editor by rememberSaveable(member.id, stateSaver = editorStateSaver) { mutableStateOf<EditorState?>(null) }
    var emergencyEditor by rememberSaveable(member.id) { mutableStateOf(false) }
    var attachProcedureId by rememberSaveable(member.id) { mutableStateOf<Long?>(null) }
    var error by remember(member.id) { mutableStateOf("") }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val procedureId = attachProcedureId
        if (uri != null && procedureId != null) scope.launch {
            runCatching { onAttachProcedure(procedureId, uri) }
                .onFailure { error = context.getString(R.string.mh_attach_failed) }
        }
        attachProcedureId = null
    }
    val tabs = listOf(stringResource(R.string.mh_tab_summary), stringResource(R.string.mh_tab_conditions), stringResource(R.string.mh_tab_procedures), stringResource(R.string.mh_tab_history), stringResource(R.string.mh_tab_family), stringResource(R.string.mh_tab_measurements), stringResource(R.string.mh_tab_emergency), stringResource(R.string.mh_tab_timeline))
    Column(modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, label -> Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) }) }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        when (tab) {
            0 -> SummaryPanel(member, conditions, allergies, measurements, onEditEmergency = { emergencyEditor = true }, onGo = { tab = it })
            1 -> RecordListPanel(stringResource(R.string.mh_conditions_title), stringResource(R.string.mh_conditions_empty), conditions,
                titleOf = { it.name }, detailOf = { "${medicalChoiceLabel(it.status, context)} • ${it.diagnosedOn.toDisplayDate().ifBlank { context.getString(R.string.mh_date_unspecified) }}\n${context.getString(R.string.mh_treatment_label, it.treatment.ifBlank { context.getString(R.string.common_not_registered) })}\n${context.getString(R.string.mh_doctor_label, it.diagnosingDoctor.ifBlank { context.getString(R.string.common_not_registered) })}\n${it.notes}" },
                add = { editor = EditorState("condition", null) }, edit = { editor = EditorState("condition", it.id) }, delete = { row -> scope.launch { onDeleteCondition(row.id) } })
            2 -> ProcedurePanel(procedures, documents, onAdd = { editor = EditorState("procedure", null) },
                onEdit = { editor = EditorState("procedure", it.id) }, onDelete = { row -> scope.launch { onDeleteProcedure(row.id) } },
                onAttach = { attachProcedureId = it; attachmentPicker.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) },
                onOpenDocument = onOpenDocument, onDeleteDocument = onDeleteDocument)
            3 -> RecordListPanel(stringResource(R.string.mh_history_title), stringResource(R.string.mh_history_empty), history,
                titleOf = { "${medicalHistoryCategoryLabel(it.category, context)}: ${it.title}" }, detailOf = { "${it.eventDate.toDisplayDate().ifBlank { context.getString(R.string.mh_date_unspecified) }}\n${it.notes}" },
                add = { editor = EditorState("history", null) }, edit = { editor = EditorState("history", it.id) }, delete = { row -> scope.launch { onDeleteHistory(row.id) } })
            4 -> {
                Column(Modifier.fillMaxSize()) {
                    Text(stringResource(R.string.mh_family_note), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    RecordListPanel(stringResource(R.string.mh_family_title), stringResource(R.string.mh_family_empty), familyHistory,
                        titleOf = { "${it.disease} — ${it.relative}" }, detailOf = { it.notes },
                        add = { editor = EditorState("family", null) }, edit = { editor = EditorState("family", it.id) }, delete = { row -> scope.launch { onDeleteFamilyHistory(row.id) } })
                }
            }
            5 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.mh_measurements_trend), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
                MeasurementTrendChart(stringResource(R.string.mh_weight), measurements.mapNotNull { row -> row.weightKg?.let { row.measuredOn to it } }, "kg")
                MeasurementTrendChart(stringResource(R.string.mh_height), measurements.mapNotNull { row -> row.heightCm?.let { row.measuredOn to it } }, "cm")
                RecordListPanel(stringResource(R.string.mh_height_weight), stringResource(R.string.mh_measurements_note), measurements,
                    titleOf = { "${it.measuredOn.toDisplayDate()} • ${it.heightCm?.let { v -> context.getString(R.string.mh_height_value, v.toString()) } ?: "${context.getString(R.string.mh_height)} —"} • ${it.weightKg?.let { v -> context.getString(R.string.mh_weight_value, v.toString()) } ?: "${context.getString(R.string.mh_weight)} —"}" },
                    detailOf = { it.notes }, add = { editor = EditorState("measurement", null) }, edit = { editor = EditorState("measurement", it.id) },
                    delete = { row -> scope.launch { onDeleteMeasurement(row.id) } }, modifier = Modifier.weight(1f))
            }
            6 -> EmergencyPanel(member, allergies, medications, conditions, onEdit = { emergencyEditor = true })
            else -> TimelinePanel(buildTimeline(conditions, procedures, history, familyHistory, allergies, medications, labResults, documents, measurements, appointments, context), onOpen = onOpenTimelineRecord)
        }
    }
    editor?.takeIf { request ->
        val id = request.id
        id == null || when (request.kind) {
            "condition" -> conditions.any { it.id == id }
            "procedure" -> procedures.any { it.id == id }
            "history" -> history.any { it.id == id }
            "family" -> familyHistory.any { it.id == id }
            "measurement" -> measurements.any { it.id == id }
            else -> false
        }
    }?.let { request ->
        val initial = editorFields(request, conditions, procedures, history, familyHistory, measurements, member.id, context)
        MedicalRecordDialog(request.kind, initial.first, initial.second, initial.third,
            onDismiss = { editor = null }, onSave = { values ->
                    try {
                        when (request.kind) {
                            "condition" -> {
                                val old = conditions.firstOrNull { it.id == request.id }
                                val row = ChronicCondition(id = old?.id ?: 0, memberId = member.id, name = values[0].trim(), diagnosedOn = values[1],
                                    diagnosingDoctor = values[2].trim(), status = values[3], treatment = values[4].trim(), notes = values[5].trim(), createdAt = old?.createdAt ?: System.currentTimeMillis())
                                if (old == null) onAddCondition(row) else onUpdateCondition(row)
                            }
                            "procedure" -> {
                                val old = procedures.firstOrNull { it.id == request.id }
                                val row = MedicalProcedure(id = old?.id ?: 0, memberId = member.id, name = values[0].trim(), performedOn = values[1],
                                    facility = values[2].trim(), doctor = values[3].trim(), reason = values[4].trim(), complications = values[5].trim(), notes = values[6].trim(), createdAt = old?.createdAt ?: System.currentTimeMillis())
                                if (old == null) onAddProcedure(row) else onUpdateProcedure(row)
                            }
                            "history" -> {
                                val old = history.firstOrNull { it.id == request.id }
                                val row = MedicalHistoryEvent(id = old?.id ?: 0, memberId = member.id, category = values[0], title = values[1].trim(), eventDate = values[2], notes = values[3].trim(), createdAt = old?.createdAt ?: System.currentTimeMillis())
                                if (old == null) onAddHistory(row) else onUpdateHistory(row)
                            }
                            "family" -> {
                                val old = familyHistory.firstOrNull { it.id == request.id }
                                val row = FamilyDiseaseHistory(id = old?.id ?: 0, memberId = member.id, relative = values[0], disease = values[1].trim(), notes = values[2].trim(), createdAt = old?.createdAt ?: System.currentTimeMillis())
                                if (old == null) onAddFamilyHistory(row) else onUpdateFamilyHistory(row)
                            }
                            "measurement" -> {
                                val old = measurements.firstOrNull { it.id == request.id }
                                val height = values[1].trim().takeIf(String::isNotEmpty)?.replace(',', '.')?.toDoubleOrNull()
                                val weight = values[2].trim().takeIf(String::isNotEmpty)?.replace(',', '.')?.toDoubleOrNull()
                                require(height != null || weight != null) { context.getString(R.string.mh_measurement_required) }
                                require(height == null || height in 20.0..260.0) { context.getString(R.string.mh_height_invalid) }
                                require(weight == null || weight in 1.0..500.0) { context.getString(R.string.mh_weight_invalid) }
                                val row = BodyMeasurement(id = old?.id ?: 0, memberId = member.id, measuredOn = values[0], heightCm = height, weightKg = weight, notes = values[3].trim(), createdAt = old?.createdAt ?: System.currentTimeMillis())
                                if (old == null) onAddMeasurement(row) else onUpdateMeasurement(row)
                            }
                        }
                        editor = null
                        error = ""
                    } catch (e: Exception) { error = e.message ?: context.getString(R.string.mh_save_record_failed); throw e }
            })
    }
    if (emergencyEditor) EmergencyEditor(member, onDismiss = { emergencyEditor = false }, onSave = { updated ->
        scope.launch {
            runCatching { onSaveMember(updated.copy(updatedAt = System.currentTimeMillis())) }
                .onSuccess { emergencyEditor = false; error = "" }
                .onFailure { error = context.getString(R.string.mh_save_emergency_failed) }
        }
    })
}

private fun healthAllergyCategoryLabel(value: String, context: android.content.Context): String = when (value) {
    "دواء" -> context.getString(R.string.main_allergy_medicine)
    "طعام" -> context.getString(R.string.main_allergy_food)
    "حساسية أخرى" -> context.getString(R.string.main_allergy_other)
    "مسبب آخر" -> context.getString(R.string.main_allergy_trigger)
    "مادة بيئية" -> context.getString(R.string.main_allergy_environment)
    "لسعة أو لدغة حشرة" -> context.getString(R.string.main_allergy_bite)
    else -> value
}

private fun healthAllergySeverityLabel(value: String, context: android.content.Context): String = when (value) {
    "مهددة للحياة" -> context.getString(R.string.main_severity_life)
    "شديدة" -> context.getString(R.string.main_severity_severe)
    "متوسطة" -> context.getString(R.string.main_severity_moderate)
    "خفيفة" -> context.getString(R.string.main_severity_mild)
    "غير معروفة", "غير محددة" -> context.getString(R.string.main_severity_unknown)
    else -> value
}
@Composable
private fun ProfileInfoLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SummaryPanel(member: FamilyMember, conditions: List<ChronicCondition>, allergies: List<AllergyRecord>, measurements: List<BodyMeasurement>, onEditEmergency: () -> Unit, onGo: (Int) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.mh_profile_title, member.fullName), style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.mh_basic_info), style = MaterialTheme.typography.titleMedium)
                ProfileInfoLine(stringResource(R.string.mh_birth_date), member.dateOfBirth.toDisplayDate().ifBlank { stringResource(R.string.common_not_registered) })
                ProfileInfoLine(stringResource(R.string.mh_sex), when (member.sex.trim()) { "M", "ذكر", "Male" -> stringResource(R.string.main_sex_male); "F", "أنثى", "Female" -> stringResource(R.string.main_sex_female); else -> member.sex.ifBlank { stringResource(R.string.common_not_registered) } })
                ProfileInfoLine(stringResource(R.string.mh_blood_group), member.bloodGroup.ifBlank { stringResource(R.string.main_blood_group_unregistered) })
                ProfileInfoLine(stringResource(R.string.mh_contact), member.phone.ifBlank { stringResource(R.string.common_not_registered) })
                measurements.firstOrNull()?.let { measurement ->
                    ProfileInfoLine(
                        stringResource(R.string.mh_last_measurement, measurement.measuredOn.toDisplayDate()),
                        "${measurement.heightCm?.let { value -> stringResource(R.string.mh_height_value, value.toString()) } ?: stringResource(R.string.common_not_registered)} • ${measurement.weightKg?.let { value -> stringResource(R.string.mh_weight_value, value.toString()) } ?: stringResource(R.string.common_not_registered)}"
                    )
                }
                if (member.additionalInfo.isNotBlank()) ProfileInfoLine(stringResource(R.string.mh_additional_info), member.additionalInfo)
                if (member.medicalNotes.isNotBlank()) ProfileInfoLine(stringResource(R.string.mh_medical_notes), member.medicalNotes)
            }
        }
        val lifeThreatening = allergies.filter { it.severity.isLifeThreateningAllergySeverity() }
        val severe = allergies.filter { it.severity.isSevereAllergySeverity() && !it.severity.isLifeThreateningAllergySeverity() }
        if (lifeThreatening.isNotEmpty()) Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.mh_life_threatening_alert, lifeThreatening.size), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                lifeThreatening.forEach { allergy ->
                    Text(allergy.substance.ifBlank { allergy.commercialName.ifBlank { allergy.activeIngredient.ifBlank { stringResource(R.string.mh_allergy_no_name) } } }, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.mh_active_ingredient, allergy.activeIngredient.ifBlank { stringResource(R.string.common_not_registered) }))
                    Text(stringResource(R.string.mh_reaction, allergy.reaction.ifBlank { stringResource(R.string.common_not_registered) }))
                    Text(stringResource(R.string.mh_category_severity, healthAllergyCategoryLabel(allergy.category, context), healthAllergySeverityLabel(allergy.severity, context)))
                    if (allergy.notes.isNotBlank()) Text(stringResource(R.string.mh_notes, allergy.notes))
                }
                Text(stringResource(R.string.mh_tell_clinician), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (severe.isNotEmpty()) Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.mh_severe_allergies), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
            severe.forEach { Text("${it.substance.ifBlank { it.commercialName }} — ${it.reaction}") }
        } }
        val activeConditions = conditions.filter { it.status != "متوقف" }
        if (activeConditions.isNotEmpty()) Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.mh_important_conditions), style = MaterialTheme.typography.titleMedium)
            activeConditions.forEach { Text("${it.name} — ${medicalChoiceLabel(it.status, context)}") }
        } }
        Button(onClick = onEditEmergency, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.mh_open_emergency)) }
        listOf(stringResource(R.string.mh_tab_conditions) to 1, stringResource(R.string.mh_tab_procedures) to 2, stringResource(R.string.mh_tab_history) to 3, stringResource(R.string.mh_tab_family) to 4, stringResource(R.string.mh_tab_measurements) to 5, stringResource(R.string.mh_tab_timeline) to 7).forEach { (title, index) ->
            OutlinedButton(onClick = { onGo(index) }, modifier = Modifier.fillMaxWidth()) { Text(title) }
        }
    }
}

@Composable
private fun <T> RecordListPanel(title: String, empty: String, rows: List<T>, titleOf: (T) -> String, detailOf: (T) -> String, add: () -> Unit, edit: (T) -> Unit, delete: (T) -> Unit, modifier: Modifier = Modifier) {
    var pendingDelete by remember(rows) { mutableStateOf<T?>(null) }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Button(onClick = add) { Text(stringResource(R.string.common_add)) }
        }
        if (rows.isEmpty()) Text(empty, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows) { row ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(titleOf(row), style = MaterialTheme.typography.titleMedium)
                    val detail = detailOf(row)
                    if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { edit(row) }) { Text(stringResource(R.string.common_edit)) }
                        TextButton(onClick = { pendingDelete = row }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
                    }
                } }
            }
        }
    }
    pendingDelete?.let { row -> AlertDialog(
        onDismissRequest = { pendingDelete = null }, title = { Text(stringResource(R.string.mh_confirm_delete)) },
        text = { Text(stringResource(R.string.mh_delete_record_warning)) },
        confirmButton = { TextButton(onClick = { delete(row); pendingDelete = null }) { Text(stringResource(R.string.common_delete)) } },
        dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.common_cancel)) } }
    ) }
}

@Composable
private fun ProcedurePanel(rows: List<MedicalProcedure>, documents: List<MedicalDocument>, onAdd: () -> Unit, onEdit: (MedicalProcedure) -> Unit, onDelete: (MedicalProcedure) -> Unit, onAttach: (Long) -> Unit, onOpenDocument: (MedicalDocument) -> Unit, onDeleteDocument: (MedicalDocument) -> Unit) {
    val context = LocalContext.current
    var pendingDelete by remember(rows) { mutableStateOf<MedicalProcedure?>(null) }
    var pendingDocumentDelete by remember(documents) { mutableStateOf<MedicalDocument?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.mh_procedures_title), style = MaterialTheme.typography.titleLarge)
            Button(onClick = onAdd) { Text(stringResource(R.string.common_add)) }
        }
        if (rows.isEmpty()) Text(stringResource(R.string.mh_procedures_empty), modifier = Modifier.padding(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows) { procedure ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(procedure.name, style = MaterialTheme.typography.titleMedium)
                    Text("${procedure.performedOn.toDisplayDate().ifBlank { context.getString(R.string.mh_date_unspecified) }} • ${procedure.facility.ifBlank { context.getString(R.string.mh_center_unregistered) }}\n${context.getString(R.string.mh_doctor_label, procedure.doctor.ifBlank { context.getString(R.string.common_not_registered) })}\n${context.getString(R.string.mh_cause, procedure.reason.ifBlank { context.getString(R.string.common_not_registered) })}\n${context.getString(R.string.mh_complications, procedure.complications.ifBlank { context.getString(R.string.mh_no_notes) })}\n${procedure.notes}")
                    documents.filter { it.relatedProcedureId == procedure.id }.forEach { doc ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onOpenDocument(doc) }) { Text(stringResource(R.string.mh_open_attachment, doc.displayName)) }
                            TextButton(onClick = { pendingDocumentDelete = doc }) { Text(stringResource(R.string.mh_delete_attachment), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                    Row { TextButton(onClick = { onAttach(procedure.id) }) { Text(stringResource(R.string.mh_attach_pdf_image)) }; TextButton(onClick = { onEdit(procedure) }) { Text(stringResource(R.string.common_edit)) }; TextButton(onClick = { pendingDelete = procedure }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) } }
                } }
            }
        }
    }
    pendingDelete?.let { procedure -> AlertDialog(
        onDismissRequest = { pendingDelete = null }, title = { Text(stringResource(R.string.mh_delete_procedure)) },
        text = { Text(context.getString(R.string.mh_delete_procedure_text, procedure.name)) },
        confirmButton = { TextButton(onClick = { onDelete(procedure); pendingDelete = null }) { Text(stringResource(R.string.mh_delete_record)) } },
        dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.common_cancel)) } }
    ) }
    pendingDocumentDelete?.let { document -> AlertDialog(
        onDismissRequest = { pendingDocumentDelete = null }, title = { Text(stringResource(R.string.mh_delete_attachment_title)) },
        text = { Text(stringResource(R.string.mh_delete_attachment_text, document.displayName)) },
        confirmButton = { TextButton(onClick = { onDeleteDocument(document); pendingDocumentDelete = null }) { Text(stringResource(R.string.common_delete_permanent)) } },
        dismissButton = { TextButton(onClick = { pendingDocumentDelete = null }) { Text(stringResource(R.string.common_cancel)) } }
    ) }
}

@Composable
private fun EmergencyPanel(member: FamilyMember, allergies: List<AllergyRecord>, medications: List<MedicationRecord>, conditions: List<ChronicCondition>, onEdit: () -> Unit) {
    val context = LocalContext.current
    val lifeThreatening = allergies.filter { it.severity.isLifeThreateningAllergySeverity() }
    val displayedAllergies = (if (member.emergencyShowAllergies) allergies else lifeThreatening).sortedWith(
        compareBy<AllergyRecord> { when { it.severity.isLifeThreateningAllergySeverity() -> 0; it.severity.isSevereAllergySeverity() -> 1; else -> 2 } }.thenByDescending { it.createdAt }
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.mh_emergency_card), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.mh_emergency_private_note), style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(member.fullName, style = MaterialTheme.typography.titleLarge)
            Text("${context.getString(R.string.mh_birth_value, member.dateOfBirth.toDisplayDate().ifBlank { context.getString(R.string.common_not_registered) })} • ${context.getString(R.string.mh_blood_value, member.bloodGroup.ifBlank { context.getString(R.string.main_blood_group_unregistered) })}")
            if (member.emergencyShowAllergies || lifeThreatening.isNotEmpty()) {
                Text(stringResource(R.string.mh_allergies), style = MaterialTheme.typography.titleMedium)
                if (!member.emergencyShowAllergies && lifeThreatening.isNotEmpty()) Text(stringResource(R.string.mh_hidden_allergies_note), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                displayedAllergies.forEach { allergy ->
                    val critical = allergy.severity.isLifeThreateningAllergySeverity()
                    Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = if (critical) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (critical) Text(stringResource(R.string.mh_life_warning), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
                            Text(allergy.substance.ifBlank { allergy.commercialName.ifBlank { allergy.activeIngredient.ifBlank { context.getString(R.string.mh_allergy_no_name) } } }, style = MaterialTheme.typography.titleMedium)
                            if (allergy.commercialName.isNotBlank()) Text(stringResource(R.string.mh_brand_name, allergy.commercialName))
                            if (allergy.activeIngredient.isNotBlank()) Text(stringResource(R.string.mh_active_ingredient, allergy.activeIngredient))
                            Text(stringResource(R.string.mh_cause, allergy.substance.ifBlank { context.getString(R.string.common_not_registered) }))
                            Text(stringResource(R.string.main_allergy_category, healthAllergyCategoryLabel(allergy.category, context)))
                            Text(stringResource(R.string.mh_reaction, allergy.reaction.ifBlank { context.getString(R.string.common_not_registered) }))
                            Text(stringResource(R.string.mh_severity, healthAllergySeverityLabel(allergy.severity.ifBlank { "غير محددة" }, context)))
                            if (allergy.notes.isNotBlank()) Text(stringResource(R.string.mh_notes, allergy.notes))
                        }
                    }
                }
            }
            if (member.emergencyShowMedications) { Text(stringResource(R.string.mh_active_medications), style = MaterialTheme.typography.titleMedium); Text(medications.filter { it.isActive }.joinToString("\n") { "${it.name} ${it.strength} — ${it.dosage}" }.ifBlank { context.getString(R.string.mh_no_active_meds) }) }
            if (member.emergencyShowConditions) { Text(stringResource(R.string.mh_health_conditions), style = MaterialTheme.typography.titleMedium); Text(conditions.filter { it.status != "متوقف" }.joinToString("\n") { "${it.name} — ${it.status}" }.ifBlank { context.getString(R.string.mh_no_conditions) }) }
            if (member.emergencyShowNotes && member.medicalNotes.isNotBlank()) Text(stringResource(R.string.mh_important_notes, member.medicalNotes))
            Text(stringResource(R.string.mh_emergency_contact), style = MaterialTheme.typography.titleMedium)
            Text("${member.emergencyContactName.ifBlank { context.getString(R.string.common_not_registered) }} • ${member.emergencyContactPhone.ifBlank { context.getString(R.string.mh_no_phone) }} • ${medicalChoiceLabel(member.emergencyContactRelation.ifBlank { context.getString(R.string.mh_relation_unspecified) }, context)}")
        } }
        Button(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.mh_edit_emergency)) }
    }
}

@Composable
private fun MeasurementTrendChart(title: String, points: List<Pair<String, Double>>, unit: String) {
    val ordered = points.mapNotNull { (date, value) ->
        runCatching { LocalDate.parse(date) }.getOrNull()?.let { it to value }
    }.sortedBy { it.first }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (ordered.isEmpty()) {
                Text(stringResource(R.string.mh_chart_add_two), style = MaterialTheme.typography.bodySmall)
            } else {
                val lineColor = MaterialTheme.colorScheme.primary
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 150.dp)) {
                    val left = 12f
                    val right = size.width - 12f
                    val top = 12f
                    val bottom = size.height - 12f
                    repeat(3) { index ->
                        val y = top + (bottom - top) * index / 2f
                        drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1f)
                    }
                    if (ordered.size >= 2) {
                        val values = ordered.map { it.second }
                        val minValue = values.minOrNull() ?: 0.0
                        val maxValue = values.maxOrNull() ?: 1.0
                        val range = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0
                        val path = Path()
                        ordered.forEachIndexed { index, item ->
                            val x = left + (right - left) * index / (ordered.size - 1).toFloat()
                            val y = bottom - ((item.second - minValue) / range).toFloat() * (bottom - top)
                            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(lineColor, radius = 4f, center = Offset(x, y))
                        }
                        drawPath(path, lineColor, style = Stroke(width = 3f))
                    } else {
                        drawCircle(lineColor, radius = 5f, center = Offset((left + right) / 2f, (top + bottom) / 2f))
                    }
                }
                val first = ordered.first()
                val last = ordered.last()
                Text(stringResource(R.string.mh_chart_oldest, first.second.toString(), unit, first.first.toString()), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.mh_chart_latest, last.second.toString(), unit, last.first.toString()), style = MaterialTheme.typography.bodySmall)
                if (ordered.size == 1) Text(stringResource(R.string.mh_chart_need_more), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TimelinePanel(items: List<MedicalTimelineItem>, onOpen: (String, Long) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.mh_timeline_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.mh_timeline_original), style = MaterialTheme.typography.bodySmall)
        if (items.isEmpty()) Text(stringResource(R.string.mh_timeline_empty), modifier = Modifier.padding(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item -> Card(Modifier.fillMaxWidth().clickable { onOpen(item.kind, item.recordId) }) {
                Column(Modifier.padding(14.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(item.date.toDisplayDate().ifBlank { stringResource(R.string.mh_date_unspecified) })
                    if (item.summary.isNotBlank()) Text(item.summary)
                    Text(stringResource(R.string.mh_open_section), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            } }
        }
    }
}

private fun buildTimeline(conditions: List<ChronicCondition>, procedures: List<MedicalProcedure>, history: List<MedicalHistoryEvent>, familyHistory: List<FamilyDiseaseHistory>, allergies: List<AllergyRecord>, medications: List<MedicationRecord>, labResults: List<com.mkassis37.sehati.data.LabResult>, documents: List<MedicalDocument>, measurements: List<BodyMeasurement>, appointments: List<MedicalAppointment>, context: android.content.Context) = buildList {
    conditions.forEach { add(MedicalTimelineItem(it.diagnosedOn, context.getString(R.string.mh_timeline_condition, it.name), medicalChoiceLabel(it.status, context), "CONDITION", it.id)) }
    procedures.forEach { add(MedicalTimelineItem(it.performedOn, context.getString(R.string.mh_timeline_procedure, it.name), it.facility, "PROCEDURE", it.id)) }
    history.forEach { add(MedicalTimelineItem(it.eventDate, "${medicalHistoryCategoryLabel(it.category, context)}: ${it.title}", it.notes, "HISTORY", it.id)) }
    familyHistory.forEach { add(MedicalTimelineItem("", context.getString(R.string.mh_timeline_family, it.disease), "${medicalChoiceLabel(it.relative, context)} • ${it.notes}", "FAMILY_HISTORY", it.id)) }
    allergies.forEach { add(MedicalTimelineItem(Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString(), context.getString(R.string.mh_timeline_allergy, it.substance.ifBlank { it.commercialName }), healthAllergySeverityLabel(it.severity, context), "ALLERGY", it.id)) }
    medications.forEach { add(MedicalTimelineItem(it.startDate, context.getString(R.string.mh_timeline_medication, it.name), context.getString(if (it.isActive) R.string.mh_status_active else R.string.mh_status_stopped), "MEDICATION", it.id)) }
    medications.filter { !it.isActive && it.endDate.isNotBlank() }.forEach { add(MedicalTimelineItem(it.endDate, context.getString(R.string.mh_timeline_stop_med, it.name), it.endDate, "MEDICATION", it.id)) }
    labResults.forEach { add(MedicalTimelineItem(it.performedAt, context.getString(R.string.mh_timeline_lab, it.testName), it.displayValue, "LAB", it.id)) }
    documents.forEach { add(MedicalTimelineItem(Instant.ofEpochMilli(it.addedAt).atZone(ZoneId.systemDefault()).toLocalDate().toString(), context.getString(R.string.mh_timeline_attachment, it.displayName), context.getString(R.string.mh_documents_labs), "DOCUMENT", it.id)) }
    appointments.forEach { add(MedicalTimelineItem(it.date, context.getString(R.string.mh_timeline_visit, it.doctor), listOf(it.time, it.facility, it.reason).filter(String::isNotBlank).joinToString(" • "), "VISIT", it.id)) }
    measurements.forEach { add(MedicalTimelineItem(it.measuredOn, context.getString(R.string.mh_timeline_measurement), listOfNotNull(it.heightCm?.let { h -> context.getString(R.string.mh_height_value, h.toString()) }, it.weightKg?.let { w -> context.getString(R.string.mh_weight_value, w.toString()) }).joinToString(" • "), "MEASUREMENT", it.id)) }
}.sortedByDescending { it.date }

private data class EditorState(val kind: String, val id: Long?)

private val editorStateSaver = listSaver<EditorState?, Any>(
    save = { state -> if (state == null) emptyList() else listOf(state.kind, state.id ?: 0L) },
    restore = { values -> if (values.isEmpty()) null else EditorState(values[0] as String, (values[1] as Long).takeIf { it != 0L }) }
)

private fun editorFields(
    request: EditorState,
    conditions: List<ChronicCondition>,
    procedures: List<MedicalProcedure>,
    history: List<MedicalHistoryEvent>,
    family: List<FamilyDiseaseHistory>,
    measurements: List<BodyMeasurement>,
    memberId: Long,
    context: android.content.Context
): Triple<String, List<String>, List<String>> = when (request.kind) {
    "condition" -> conditions.firstOrNull { it.id == request.id }?.let {
        Triple(
            context.getString(R.string.mh_condition_type),
            listOf(context.getString(R.string.mh_field_condition_name), context.getString(R.string.mh_diagnosis_date), context.getString(R.string.mh_diagnosing_doctor), context.getString(R.string.mh_status_label), context.getString(R.string.mh_treatment), context.getString(R.string.common_notes)),
            listOf(it.name, it.diagnosedOn, it.diagnosingDoctor, it.status, it.treatment, it.notes)
        )
    } ?: Triple(
        context.getString(R.string.mh_condition_type),
        listOf(context.getString(R.string.mh_field_condition_name), context.getString(R.string.mh_diagnosis_date), context.getString(R.string.mh_diagnosing_doctor), context.getString(R.string.mh_status_label), context.getString(R.string.mh_treatment), context.getString(R.string.common_notes)),
        listOf("", "", "", "نشط", "", "")
    )
    "procedure" -> procedures.firstOrNull { it.id == request.id }?.let {
        Triple(
            context.getString(R.string.mh_procedure_type),
            listOf(context.getString(R.string.mh_procedure_name), context.getString(R.string.mh_procedure_date), context.getString(R.string.mh_hospital), context.getString(R.string.mh_doctor), context.getString(R.string.mh_reason), context.getString(R.string.mh_complications), context.getString(R.string.common_notes)),
            listOf(it.name, it.performedOn, it.facility, it.doctor, it.reason, it.complications, it.notes)
        )
    } ?: Triple(
        context.getString(R.string.mh_procedure_type),
        listOf(context.getString(R.string.mh_procedure_name), context.getString(R.string.mh_procedure_date), context.getString(R.string.mh_hospital), context.getString(R.string.mh_doctor), context.getString(R.string.mh_reason), context.getString(R.string.mh_complications), context.getString(R.string.common_notes)),
        List(7) { "" }
    )
    "history" -> history.firstOrNull { it.id == request.id }?.let {
        Triple(
            context.getString(R.string.mh_previous_event),
            listOf(context.getString(R.string.mh_event_type), context.getString(R.string.mh_event_name), context.getString(R.string.mh_date), context.getString(R.string.common_notes)),
            listOf(it.category, it.title, it.eventDate, it.notes)
        )
    } ?: Triple(
        context.getString(R.string.mh_previous_event),
        listOf(context.getString(R.string.mh_event_type), context.getString(R.string.mh_event_name), context.getString(R.string.mh_date), context.getString(R.string.common_notes)),
        listOf("مرض سابق", "", "", "")
    )
    "family" -> family.firstOrNull { it.id == request.id }?.let {
        Triple(
            context.getString(R.string.mh_family_condition),
            listOf(context.getString(R.string.mh_relationship), context.getString(R.string.mh_condition_type), context.getString(R.string.common_notes)),
            listOf(it.relative, it.disease, it.notes)
        )
    } ?: Triple(
        context.getString(R.string.mh_family_condition),
        listOf(context.getString(R.string.mh_relationship), context.getString(R.string.mh_condition_type), context.getString(R.string.common_notes)),
        listOf("الأب", "", "")
    )
    else -> measurements.firstOrNull { it.id == request.id }?.let {
        Triple(
            context.getString(R.string.mh_height_weight),
            listOf(context.getString(R.string.mh_date), context.getString(R.string.mh_height), context.getString(R.string.mh_weight), context.getString(R.string.common_notes)),
            listOf(it.measuredOn, it.heightCm?.toString().orEmpty(), it.weightKg?.toString().orEmpty(), it.notes)
        )
    } ?: Triple(
        context.getString(R.string.mh_height_weight),
        listOf(context.getString(R.string.mh_date), context.getString(R.string.mh_height), context.getString(R.string.mh_weight), context.getString(R.string.common_notes)),
        listOf(LocalDate.now().toString(), "", "", "")
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MedicalRecordDialog(kind: String, title: String, labels: List<String>, initial: List<String>, onDismiss: () -> Unit, onSave: suspend (List<String>) -> Unit) {
    val context = LocalContext.current
    var values by rememberSaveable(kind, initial) { mutableStateOf(ArrayList(initial)) }
    fun updateValue(index: Int, value: String) {
        values = ArrayList(values).apply { this[index] = value }
    }
    val dateIndices = when (kind) { "condition" -> setOf(1); "procedure" -> setOf(1); "history" -> setOf(2); "measurement" -> setOf(0); else -> emptySet() }
    var validation by remember(kind, initial) { mutableStateOf("") }
    var saveError by remember(kind, initial) { mutableStateOf("") }
    var expandedIndex by remember(kind, initial) { mutableIntStateOf(-1) }
    var saving by remember(kind, initial) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val choices: Map<Int, List<String>> = when (kind) {
        "condition" -> mapOf(3 to listOf("نشط", "متوقف", "تحت المتابعة"))
        "family" -> mapOf(0 to listOf(
            "الأب", "الأم", "الأخ", "الأخت", "الأخ غير الشقيق", "الأخت غير الشقيقة",
            "الجد من جهة الأب", "الجدة من جهة الأب", "الجد من جهة الأم", "الجدة من جهة الأم",
            "العم", "العمة", "الخال", "الخالة", "ابن العم", "ابنة العم", "ابن الخال", "ابنة الخال",
            "الابن", "الابنة", "الحفيد", "الحفيدة", "قريب آخر"
        ))
        "history" -> mapOf(0 to listOf("مرض سابق", "إصابة مهمة", "دخول مستشفى", "إجراء طبي سابق"))
        else -> emptyMap()
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                if (dateIndices.contains(index)) DatePickerField(label, values[index], { updateValue(index, it) }, Modifier.fillMaxWidth())
                else if (choices[index] != null) {
                    ExposedDropdownMenuBox(expanded = expandedIndex == index, onExpandedChange = { expandedIndex = if (it) index else -1 }) {
                        OutlinedTextField(value = medicalChoiceLabel(values[index], context), onValueChange = {}, readOnly = true, label = { Text(label) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedIndex == index) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
                        ExposedDropdownMenu(expanded = expandedIndex == index, onDismissRequest = { expandedIndex = -1 }) {
                            choices.getValue(index).forEach { option -> DropdownMenuItem(text = { Text(medicalChoiceLabel(option, context)) }, onClick = { updateValue(index, option); expandedIndex = -1 }) }
                        }
                    }
                } else OutlinedTextField(value = values[index], onValueChange = { updateValue(index, it) }, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = label != context.getString(R.string.common_notes))
            }
            if (validation.isNotBlank()) Text(validation, color = MaterialTheme.colorScheme.error)
            if (saveError.isNotBlank()) {
                Text(saveError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.mh_retry_save), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        } },
        confirmButton = { TextButton(enabled = !saving, onClick = {
            val requiredIndex = if (kind == "history") 1 else if (kind == "family") 1 else 0
            if (values[requiredIndex].isBlank()) validation = context.getString(R.string.mh_required)
            else if (kind == "condition" && values[3] !in listOf("نشط", "متوقف", "تحت المتابعة")) validation = context.getString(R.string.mh_choose_status)
            else scope.launch {
                saving = true
                saveError = ""
                try {
                    onSave(values.toList())
                } catch (e: Exception) {
                    saveError = e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.mh_save_unknown)
                } finally {
                    saving = false
                }
            }
        }) { Text(if (saving) stringResource(R.string.common_saving) else stringResource(R.string.common_save)) } }, dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
private fun EmergencyEditor(member: FamilyMember, onDismiss: () -> Unit, onSave: (FamilyMember) -> Unit) {
    var name by rememberSaveable(member.id) { mutableStateOf(member.emergencyContactName) }
    var phone by rememberSaveable(member.id) { mutableStateOf(member.emergencyContactPhone) }
    var relation by rememberSaveable(member.id) { mutableStateOf(member.emergencyContactRelation) }
    var showAllergies by rememberSaveable(member.id) { mutableStateOf(member.emergencyShowAllergies) }
    var showMeds by rememberSaveable(member.id) { mutableStateOf(member.emergencyShowMedications) }
    var showConditions by rememberSaveable(member.id) { mutableStateOf(member.emergencyShowConditions) }
    var showNotes by rememberSaveable(member.id) { mutableStateOf(member.emergencyShowNotes) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.mh_emergency_setup)) }, text = {
        Column(Modifier.fillMaxWidth().heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.mh_contact_name)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.mh_phone)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(relation, { relation = it }, label = { Text(stringResource(R.string.mh_relationship)) }, modifier = Modifier.fillMaxWidth())
            PreferenceRow(stringResource(R.string.mh_show_allergies), showAllergies) { showAllergies = it }
            PreferenceRow(stringResource(R.string.mh_show_medications), showMeds) { showMeds = it }
            PreferenceRow(stringResource(R.string.mh_show_conditions), showConditions) { showConditions = it }
            PreferenceRow(stringResource(R.string.mh_show_notes), showNotes) { showNotes = it }
            Text(stringResource(R.string.mh_emergency_privacy_note), style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = { onSave(member.copy(emergencyContactName = name.trim(), emergencyContactPhone = phone.trim(), emergencyContactRelation = relation.trim(), emergencyShowAllergies = showAllergies, emergencyShowMedications = showMeds, emergencyShowConditions = showConditions, emergencyShowNotes = showNotes)) }) { Text(stringResource(R.string.common_save)) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
private fun PreferenceRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}
