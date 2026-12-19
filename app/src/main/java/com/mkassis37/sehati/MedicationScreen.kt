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
        Text(sehatiText("أدوية وعلاجات ${member.fullName}"), style = MaterialTheme.typography.titleLarge)
        Text(sehatiText("كل سجل مرتبط بهذا الفرد فقط. أدخل تفاصيل العلاج كما وصفها الطبيب أو الصيدلي."), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(sehatiText(sehatiText(sehatiText("العلاجات الحالية: ${active.size}"))))
            TextButton(onClick = { showInactive = !showInactive }) { Text(sehatiText(if (showInactive) "إخفاء العلاجات السابقة" else "عرض العلاجات السابقة")) }
        }
        Button(onClick = { editingId = null; showForm = true }, modifier = Modifier.fillMaxWidth()) { Text(sehatiText(sehatiText(sehatiText("إضافة دواء أو علاج")))) }
        if (visible.isEmpty()) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(sehatiText(if (showInactive) "لا توجد أدوية مسجلة." else "لا توجد علاجات حالية."))
                Text(sehatiText("أضف اسم الدواء والجرعة ومواعيد الاستخدام لتكوين سجل واضح."), style = MaterialTheme.typography.bodySmall)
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
                                val treatmentStatus = when {
                                    record.completed || (record.endDate.isNotBlank() && runCatching { LocalDate.parse(record.endDate).isBefore(today) }.getOrDefault(false)) -> "مكتمل"
                                    record.isCurrentlyActiveOn(today) -> "نشط"
                                    record.isActive && record.startDate.isNotBlank() && runCatching { LocalDate.parse(record.startDate).isAfter(today) }.getOrDefault(false) -> "لم يبدأ بعد"
                                    else -> "متوقف أو تاريخ غير صالح"
                                }
                                Text(treatmentStatus, style = MaterialTheme.typography.labelMedium)
                            }
                            DetailRow("كمية الجرعة", record.dosage.ifBlank { "غير محددة" })
                            DetailRow("شكل الدواء", record.form.ifBlank { "غير محدد" })
                            DetailRow("التكرار", record.frequency.ifBlank { "غير محدد" })
                            if (record.scheduledTimes.isNotBlank()) DetailRow("أوقات الجرعات", record.scheduledTimes)
                            DetailRow("الفترة", record.startDate + if (record.endDate.isBlank()) " – مستمر" else " إلى ${record.endDate}")
                            if (record.prescribingDoctor.isNotBlank()) DetailRow("الطبيب", record.prescribingDoctor)
                            if (record.instructions.isNotBlank()) DetailRow("طريقة الاستخدام", record.instructions)
                            if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { selectedDoseMedicationId = record.id }) { Text(sehatiText(sehatiText(sehatiText("سجل الجرعات")))) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!record.completed) {
                                    TextButton(onClick = {
                                        scope.launch { updateMedication(record.copy(isActive = !record.isActive, updatedAt = System.currentTimeMillis())) }
                                    }) { Text(sehatiText(if (record.isActive) "إيقاف" else "استئناف")) }
                                    TextButton(onClick = {
                                        scope.launch { updateMedication(record.copy(isActive = false, completed = true, updatedAt = System.currentTimeMillis())) }
                                    }) { Text(sehatiText(sehatiText(sehatiText("إكمال العلاج")))) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { editingId = record.id; showForm = true }) { Text(sehatiText(sehatiText(sehatiText("تعديل")))) }
                                TextButton(onClick = { scope.launch { deleteMedication(record) } }) { Text(sehatiText("حذف"), color = MaterialTheme.colorScheme.error) }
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
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(sehatiText("$label:"), style = MaterialTheme.typography.labelMedium)
        Text(sehatiText(value), style = MaterialTheme.typography.bodyMedium)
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
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(sehatiText(label)) },
            trailingIcon = { Text(sehatiText(sehatiText(sehatiText("⌄")))) },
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
                    text = { Text(sehatiText(option)) },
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
        title = { Text(sehatiText(if (initial == null) "إضافة دواء أو علاج" else "تعديل العلاج")) },
        text = {
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text(sehatiText(sehatiText(sehatiText("اسم الدواء أو العلاج *")))) }, singleLine = true)
                OutlinedTextField(strength, { strength = it }, label = { Text(sehatiText(sehatiText(sehatiText("التركيز (مثال: 500 mg)")))) }, singleLine = true)

                MedicationDropdown(
                    label = "شكل الدواء",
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
                        label = { Text(sehatiText(sehatiText(sehatiText("اكتب شكل الدواء")))) },
                        singleLine = true
                    )
                }

                MedicationDropdown(
                    label = "كمية الجرعة",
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
                        label = { Text(sehatiText(sehatiText(sehatiText("اكتب الكمية والوحدة كما في الوصفة")))) },
                        placeholder = { Text(sehatiText(sehatiText(sehatiText("مثال: 5 مل أو نصف حبة")))) },
                        singleLine = true
                    )
                }
                Text(sehatiText("القائمة تساعد على إدخال الجرعة فقط؛ اختر الكمية حسب وصف الطبيب أو الصيدلي."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    frequency,
                    { frequency = it },
                    label = { Text(sehatiText(sehatiText(sehatiText("معلومة عن التكرار (اختياري)")))) },
                    placeholder = { Text(sehatiText(sehatiText(sehatiText("مثال: يومياً أو عند الحاجة")))) },
                    singleLine = true
                )

                Text(sehatiText("أوقات الجرعات"), style = MaterialTheme.typography.titleSmall)
                if (doseTimes.isEmpty()) {
                    Text(sehatiText("لم تتم إضافة أوقات بعد."), style = MaterialTheme.typography.bodySmall)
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
                                Text(sehatiText(sehatiText(sehatiText("الجرعة ${index + 1}  •  $time"))))
                            }
                            TextButton(onClick = {
                                doseTimes = removeDoseTime(doseTimes, index)
                                error = ""

                            }) {
                                Text(sehatiText("حذف"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (doseTimes.size < 24) showDoseTimePicker(null)
                        else error = "يمكن إضافة 24 وقتاً كحد أقصى في اليوم."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(sehatiText(sehatiText(sehatiText("+ إضافة وقت جرعة"))))
                }
                if (doseTimes.isNotEmpty()) {
                    Text(sehatiText("عدد الأوقات المضافة: ${doseTimes.size}"),
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                DatePickerField(sehatiText("تاريخ بداية العلاج"), start, { start = it }, Modifier.fillMaxWidth())
                DatePickerField(sehatiText("تاريخ انتهاء العلاج"), end, { end = it }, Modifier.fillMaxWidth())
                if (end.isNotBlank()) TextButton(onClick = { end = "" }) { Text(sehatiText(sehatiText(sehatiText("بدون تاريخ انتهاء")))) }
                OutlinedTextField(doctor, { doctor = it }, label = { Text(sehatiText(sehatiText(sehatiText("الطبيب أو الصيدلي")))) }, singleLine = true)
                OutlinedTextField(instructions, { instructions = it }, label = { Text(sehatiText(sehatiText(sehatiText("تعليمات الاستخدام")))) })
                OutlinedTextField(notes, { notes = it }, label = { Text(sehatiText(sehatiText(sehatiText("ملاحظات")))) })
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                Text(sehatiText("يمكن إضافة أكثر من موعد يومياً. سيستخدم التطبيق الأوقات المسجلة لتذكيرات الجرعات عند تفعيلها."),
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
                if (name.isBlank()) error = "أدخل اسم الدواء أو العلاج."
                else if (!validStart || !validEnd) error = "استخدم صيغة التاريخ YYYY-MM-DD."
                else if (end.isNotBlank() && end < start) error = "تاريخ الانتهاء يجب ألا يسبق البداية."
                else if (selectedForm == "أخرى" && customForm.isBlank()) error = "اكتب شكل الدواء."
                else if (doseTimes.distinct().size != doseTimes.size || doseTimes.any {
                    runCatching { LocalTime.parse(it) }.isFailure
                }) error = "راجع أوقات الجرعات المدخلة."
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
            }) { Text(sehatiText(sehatiText(sehatiText("حفظ")))) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(sehatiText(sehatiText(sehatiText("إلغاء")))) } }
    )
}
