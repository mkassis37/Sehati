package com.mkassis37.sehati

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.LabResult
import com.mkassis37.sehati.data.MedicalDocument
import com.mkassis37.sehati.data.displayValue
import com.mkassis37.sehati.data.hasSameReferenceRange
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LabResultsScreen(member: FamilyMember, records: List<LabResult>, documents: List<MedicalDocument>, saveResult: suspend (LabResult, Uri?) -> Boolean, deleteResult: suspend (Long) -> Unit, saveDocument: suspend (Uri) -> Unit, openDocument: (MedicalDocument) -> Unit, deleteDocument: (MedicalDocument) -> Unit, modifier: Modifier = Modifier, initiallyAdd: Boolean = false, focused: Boolean = false) {
    val scope = rememberCoroutineScope()
    var showAdd by rememberSaveable(member.id) { mutableStateOf(initiallyAdd) }
    var editingId by rememberSaveable(member.id) { mutableStateOf<Long?>(null) }
    val editing = records.firstOrNull { it.id == editingId }
    var sourceUri by rememberSaveable(member.id) { mutableStateOf<Uri?>(null) }
    var reviewCandidate by remember(member.id) { mutableStateOf<LabReportCandidate?>(null) }
    var selectedTest by rememberSaveable(member.id) { mutableStateOf("") }
    var selectedUnit by rememberSaveable(member.id) { mutableStateOf<String?>(null) }
    var years by rememberSaveable(member.id) { mutableIntStateOf(0) }
    val tests = records.map { it.testName }.distinct().sorted()
    val units = records.filter { it.testName == selectedTest }.map { it.unit }.distinct().sorted()
    val latestUnit = records.filter { it.testName == selectedTest }.maxByOrNull { it.performedAt }?.unit.orEmpty()
    val activeUnit = selectedUnit ?: latestUnit
    val filtered = if (focused) records else records.filter { selectedTest.isBlank() || (it.testName == selectedTest && it.unit == activeUnit) }
        .filter { row -> years == 0 || runCatching { LocalDate.parse(row.performedAt).isAfter(LocalDate.now().minusYears(years.toLong()).minusDays(1)) }.getOrDefault(false) }
    val chronological = filtered.sortedBy { it.performedAt }
    val latest = chronological.lastOrNull()
    val previous = chronological.dropLast(1).lastOrNull()
    val numericHistory = chronological.filter { row ->
        row.value?.isFinite() == true && latest != null && row.hasSameReferenceRange(latest) &&
            runCatching { LocalDate.parse(row.performedAt) }.isSuccess
    }
    val latestValue = latest?.value
    val previousValue = previous?.value
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.lab_member_tests, member.fullName), style = MaterialTheme.typography.titleLarge)
        if (!focused) {
            Text(stringResource(R.string.lab_keep_results_note), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { editingId = null; reviewCandidate = null; sourceUri = null; showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.lab_add_result)) }
            LabPdfReader(
                onExtractedText = { /* تتم المعاينة محليًا فقط؛ لا يُحفظ النص الخام */ },
                onCandidateSelected = { candidate, uri -> editingId = null; reviewCandidate = candidate; sourceUri = uri; showAdd = true },
                onSavePdf = saveDocument
            )
            Text(stringResource(R.string.lab_saved_reports, member.fullName), style = MaterialTheme.typography.titleMedium)
            if (documents.isEmpty()) {
                Text(stringResource(R.string.lab_no_documents), style = MaterialTheme.typography.bodySmall)
            } else {
                documents.forEach { document ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(document.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(String.format(Locale.getDefault(), "%.1f KB", document.sizeBytes / 1024.0), style = MaterialTheme.typography.bodySmall)
                                Text(document.addedAt.toString(), style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { openDocument(document) }) { Text(stringResource(R.string.common_open)) }
                            TextButton(onClick = { deleteDocument(document) }) { Text(stringResource(R.string.common_delete)) }
                        }
                    }
                }
            }
            Text(stringResource(R.string.lab_enter_manually), style = MaterialTheme.typography.titleSmall)
            if (tests.isNotEmpty()) {
                Text(stringResource(R.string.lab_test))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedTest.isBlank(), onClick = { selectedTest = ""; selectedUnit = null }, label = { Text(stringResource(R.string.common_all)) })
                    tests.forEach { name -> FilterChip(selected = selectedTest == name, onClick = { selectedTest = name; selectedUnit = null }, label = { Text(name) }) }
                }
                if (selectedTest.isNotBlank() && units.size > 1) {
                    Text(stringResource(R.string.lab_unit))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        units.forEach { unit -> FilterChip(selected = activeUnit == unit, onClick = { selectedUnit = unit }, label = { Text(unit.ifBlank { "بدون وحدة" }) }) }
                    }
                    Text(stringResource(R.string.lab_unit_comparison_note), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.lab_period))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 3, 5).forEach { count -> FilterChip(selected = years == count, onClick = { years = count }, label = { Text(if (count == 0) stringResource(R.string.lab_all_years) else stringResource(R.string.lab_years, count)) }) }
                }
            }
            if (latest != null && selectedTest.isNotBlank()) {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(R.string.lab_latest_result, latest.testName), style = MaterialTheme.typography.titleMedium)
                    Text(latest.displayValue, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.common_date, latest.performedAt.toDisplayDate()))
                    when {
                        previous == null -> Text(stringResource(R.string.lab_no_previous))
                        latestValue != null && previousValue != null && !latest.hasSameReferenceRange(previous) ->
                            Text(stringResource(R.string.lab_reference_changed))
                        latestValue != null && previousValue != null ->
                            Text(stringResource(R.string.lab_compare_previous, (latestValue - previousValue).toString(), latest.unit, previous.performedAt.toDisplayDate()))
                        else -> Text(stringResource(R.string.lab_textual_result))
                    }
                    val low = latest.referenceLow; val high = latest.referenceHigh
                    if (latestValue != null && (low != null || high != null)) {
                        val belowRange = low != null && latestValue < low
                        val aboveRange = high != null && latestValue > high
                        val statusResource = when {
                            belowRange -> R.string.lab_below_range
                            aboveRange -> R.string.lab_above_range
                            else -> R.string.lab_within_range
                        }
                        Text(
                            stringResource(statusResource),
                            color = if (!belowRange && !aboveRange) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Text(stringResource(R.string.lab_reference_range, low?.toString() ?: "—", high?.toString() ?: "—", latest.unit))
                    }
                } }
                if (numericHistory.size >= 2) {
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.lab_trend_chart), style = MaterialTheme.typography.titleMedium)
                        val chartLineColor = MaterialTheme.colorScheme.primary
                        val chartPointColor = MaterialTheme.colorScheme.tertiary
                        val dates = numericHistory.map { LocalDate.parse(it.performedAt).toEpochDay() }
                        val firstDay = dates.first()
                        val duration = dates.last() - firstDay
                        var selectedPoint by remember(numericHistory) { mutableIntStateOf(numericHistory.lastIndex) }
                        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                            val values = numericHistory.mapNotNull { it.value }; val min = values.minOrNull() ?: 0.0; val max = values.maxOrNull() ?: 1.0; val range = (max - min).takeIf { it > 0.0 } ?: 1.0
                            val points = values.mapIndexed { index, value -> androidx.compose.ui.geometry.Offset(if (duration == 0L) size.width / 2 else size.width * ((dates[index] - firstDay).toDouble() / duration).toFloat(), size.height - ((value - min) / range).toFloat() * (size.height - 16.dp.toPx()) - 8.dp.toPx()) }
                            points.zipWithNext().forEach { pair -> drawLine(chartLineColor, pair.first, pair.second, strokeWidth = 4f) }
                            points.forEachIndexed { index, point -> drawCircle(chartPointColor, if (index == selectedPoint) 8f else 5f, point) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            numericHistory.forEachIndexed { index, point ->
                                FilterChip(selected = selectedPoint == index, onClick = { selectedPoint = index },
                                    label = { Text(point.performedAt.toDisplayDate()) })
                            }
                        }
                        val point = numericHistory[selectedPoint]
                        Text(point.displayValue + " · " + point.performedAt.toDisplayDate(), style = MaterialTheme.typography.titleSmall)
                        if (point.referenceLow != null || point.referenceHigh != null) {
                            Text(
                                stringResource(R.string.lab_reference_range_chart, point.referenceLow?.toString() ?: "—", point.referenceHigh?.toString() ?: "—", point.unit),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } }
                }
            }
            if (selectedTest.isBlank() && tests.isNotEmpty()) Text(stringResource(R.string.lab_choose_test_for_chart))
        }
        Text(stringResource(R.string.lab_results_count, filtered.size), style = MaterialTheme.typography.titleMedium)
        if (filtered.isEmpty()) Text(stringResource(R.string.lab_no_results))
        filtered.forEach { row -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(row.testName, style = MaterialTheme.typography.titleSmall)
                Text(row.displayValue)
                Text(row.performedAt.toDisplayDate() + " • " + row.laboratory.ifBlank { stringResource(R.string.lab_laboratory_unknown) },
                    style = MaterialTheme.typography.bodySmall)
                if (row.value != null) {
                    Text(stringResource(R.string.lab_reference_label, row.referenceLow?.toString() ?: "—", row.referenceHigh?.toString() ?: "—"),
                        style = MaterialTheme.typography.bodySmall)
                }
                if (row.notes.isNotBlank()) Text(row.notes, style = MaterialTheme.typography.bodySmall)
                documents.filter { it.relatedLabResultId == row.id }.forEach { document ->
                    TextButton(onClick = { openDocument(document) }) { Text(document.displayName) }
                }
            }
            Column {
                TextButton(onClick = { editingId = row.id; showAdd = true }) { Text(stringResource(R.string.common_edit)) }
                TextButton(onClick = { scope.launch { deleteResult(row.id) } }) { Text(stringResource(R.string.common_delete)) }
            }
        } } }
    }
    if (showAdd && (editingId == null || editing != null)) {
        LabResultEditor(member.id, editing, reviewCandidate, onDismiss = {
            showAdd = false
            editingId = null
            reviewCandidate = null
            sourceUri = null
        }, source = sourceUri, onSave = saveResult)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LabResultEditor(
    memberId: Long,
    existing: LabResult?,
    candidate: LabReportCandidate?,
    onDismiss: () -> Unit,
    source: Uri?,
    onSave: suspend (LabResult, Uri?) -> Boolean
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val englishMode = LocalConfiguration.current.locales[0]?.language == "en"
    val testSuggestions = remember(englishMode) {
        LAB_TEST_CATALOG.map { if (englishMode) it.englishName else it.arabicName }
    }
    val noUnitLabel = stringResource(R.string.lab_no_unit)
    val customUnitLabel = stringResource(R.string.lab_custom_unit)
    var name by rememberSaveable(existing?.id, candidate?.testName) {
        mutableStateOf(existing?.testName ?: candidate?.testName.orEmpty())
    }
    var result by rememberSaveable(existing?.id, candidate?.sourceLine) {
        mutableStateOf((existing?.qualitativeValue ?: existing?.value?.toString()
            ?: candidate?.qualitativeValue ?: candidate?.value?.toString()).orEmpty())
    }
    val initialUnit = existing?.unit ?: candidate?.unit.orEmpty()
    var unit by rememberSaveable(existing?.id, initialUnit) { mutableStateOf(initialUnit) }
    var low by rememberSaveable(existing?.id, candidate?.referenceLow) {
        mutableStateOf((existing?.referenceLow ?: candidate?.referenceLow)?.toString().orEmpty())
    }
    var high by rememberSaveable(existing?.id, candidate?.referenceHigh) {
        mutableStateOf((existing?.referenceHigh ?: candidate?.referenceHigh)?.toString().orEmpty())
    }
    var date by rememberSaveable(existing?.id, candidate?.performedAt) {
        mutableStateOf(existing?.performedAt ?: candidate?.performedAt ?: LocalDate.now().toString())
    }
    var lab by rememberSaveable(existing?.id) { mutableStateOf(existing?.laboratory.orEmpty()) }
    var notes by rememberSaveable(existing?.id, candidate?.sourceLine) {
        mutableStateOf(existing?.notes ?: candidate?.let {
            "اقتراح مستخرج من تقرير المختبر. راجع النتيجة والوحدة والمجال والتاريخ مقابل التقرير الأصلي." +
                if (it.flag.isNotBlank()) " علامة المختبر: " + it.flag else ""
        }.orEmpty())
    }
    var error by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var qualitative by rememberSaveable(existing?.id, candidate?.sourceLine) {
        mutableStateOf(existing?.qualitativeValue != null || candidate?.qualitativeValue != null)
    }
    var unitMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var testNameMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var customUnit by rememberSaveable(existing?.id, initialUnit) {
        mutableStateOf(initialUnit.isNotBlank() && initialUnit !in LAB_RESULT_UNITS)
    }
    AlertDialog(onDismissRequest = { if (!saving) onDismiss() }, title = { Text(if (existing == null) stringResource(R.string.lab_add_result) else stringResource(R.string.lab_edit_result)) }, text = { Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExposedDropdownMenuBox(expanded = testNameMenuExpanded, onExpandedChange = { testNameMenuExpanded = it }) {
            OutlinedTextField(value = name, onValueChange = { name = it; testNameMenuExpanded = true },
                label = { Text(stringResource(R.string.lab_test_name)) }, placeholder = { Text(stringResource(R.string.lab_test_hint)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = testNameMenuExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
            val matchingTests = testSuggestions.filter { it.contains(name.trim(), ignoreCase = true) }
            ExposedDropdownMenu(expanded = testNameMenuExpanded, onDismissRequest = { testNameMenuExpanded = false }) {
                (if (name.isBlank()) testSuggestions else matchingTests).forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { name = option; testNameMenuExpanded = false })
                }
                if (name.isNotBlank() && matchingTests.none { it.equals(name.trim(), ignoreCase = true) }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.lab_use_entered_name, name.trim())) }, onClick = { testNameMenuExpanded = false })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !qualitative, onClick = { qualitative = false }, label = { Text(stringResource(R.string.lab_numeric)) })
            FilterChip(selected = qualitative, onClick = { qualitative = true }, label = { Text(stringResource(R.string.lab_qualitative)) })
        }
        OutlinedTextField(result, { result = it }, label = { Text(if (qualitative) stringResource(R.string.lab_qualitative_result) else stringResource(R.string.lab_numeric_result)) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (qualitative) KeyboardType.Text else KeyboardType.Decimal))
        ExposedDropdownMenuBox(expanded = unitMenuExpanded, onExpandedChange = { unitMenuExpanded = it }) {
            OutlinedTextField(value = if (customUnit) customUnitLabel else if (unit.isBlank()) noUnitLabel else unit, onValueChange = {}, readOnly = true,
                label = { Text(stringResource(R.string.lab_result_unit_optional)) }, placeholder = { Text(stringResource(R.string.lab_select_unit)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(), singleLine = true)
            ExposedDropdownMenu(expanded = unitMenuExpanded, onDismissRequest = { unitMenuExpanded = false }) {
                (LAB_RESULT_UNITS + customUnitLabel).forEach { choice ->
                    DropdownMenuItem(text = { Text(if (choice.isBlank()) noUnitLabel else choice) }, onClick = {
                        val wasCustom = customUnit
                        customUnit = choice == customUnitLabel
                        if (customUnit && !wasCustom) unit = ""
                        if (!customUnit) unit = choice
                        unitMenuExpanded = false
                    })
                }
            }
        }
        if (customUnit) OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(stringResource(R.string.lab_enter_custom_unit)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (!qualitative) OutlinedTextField(low, { low = it }, label = { Text(stringResource(R.string.lab_reference_low_optional)) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        if (!qualitative) OutlinedTextField(high, { high = it }, label = { Text(stringResource(R.string.lab_reference_high_optional)) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        DatePickerField(stringResource(R.string.lab_test_date), date, { date = it }, Modifier.fillMaxWidth())
        OutlinedTextField(lab, { lab = it }, label = { Text(stringResource(R.string.lab_name_optional)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.common_notes)) }, modifier = Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    } }, confirmButton = {
        TextButton(enabled = !saving, onClick = {
            if (saving) return@TextButton
            fun String.parseNumber() = trim().replace('٫', '.').replace(',', '.').map {
                it.digitToIntOrNull()?.digitToChar() ?: it
            }.joinToString("").toDoubleOrNull()?.takeIf { it.isFinite() }
            val number = if (qualitative) null else result.parseNumber()
            val lower = if (qualitative) null else low.parseNumber()
            val upper = if (qualitative) null else high.parseNumber()
            val validValue = if (qualitative) result.isNotBlank() else number != null
            val validRange = qualitative || ((low.isBlank() || lower != null) &&
                (high.isBlank() || upper != null) && (lower == null || upper == null || lower <= upper))
            if (name.isBlank() || !validValue || !validRange || runCatching { LocalDate.parse(date) }.isFailure) {
                error = context.getString(R.string.lab_validate_fields)
            } else {
                val record = LabResult(
                    id = existing?.id ?: 0,
                    memberId = memberId, testName = name.trim(), value = number,
                    qualitativeValue = result.trim().takeIf { qualitative }, unit = unit.trim(),
                    referenceLow = lower, referenceHigh = upper, performedAt = date,
                    laboratory = lab.trim(), source = existing?.source ?: if (source != null) "report_review" else "manual",
                    notes = notes.trim(), createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
                saving = true
                scope.launch {
                    try {
                        if (onSave(record, source)) onDismiss() else error = context.getString(R.string.lab_not_found)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = context.getString(R.string.lab_save_failed)
                    } finally {
                        saving = false
                    }
                }
            }
        }) { Text(if (saving) stringResource(R.string.common_saving) else if (source != null) stringResource(R.string.lab_save_attach) else stringResource(R.string.lab_save_result)) }
    }, dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

