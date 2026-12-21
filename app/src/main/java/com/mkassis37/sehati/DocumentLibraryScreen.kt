package com.mkassis37.sehati

import androidx.compose.foundation.horizontalScroll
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
import com.mkassis37.sehati.data.FamilyMember
import com.mkassis37.sehati.data.MedicalDocument
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class DocumentCategory(val labelRes: Int) {
    LAB(R.string.doc_category_lab), IMAGING(R.string.doc_category_imaging), PRESCRIPTION(R.string.doc_category_prescription),
    REPORT(R.string.doc_category_report), PROCEDURE(R.string.doc_category_procedure), OTHER(R.string.doc_category_other)
}

internal data class DocumentLink(val kind: String, val id: Long, val label: String)

@Composable
internal fun DocumentLibraryScreen(
    member: FamilyMember,
    documents: List<MedicalDocument>,
    links: List<DocumentLink>,
    actions: DocumentLibraryActions,
    modifier: Modifier = Modifier,
    focused: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var query by rememberSaveable(member.id) { mutableStateOf("") }
    var category by rememberSaveable(member.id) { mutableStateOf<DocumentCategory?>(null) }
    var date by rememberSaveable(member.id) { mutableStateOf("") }
    var delete by remember(member.id) { mutableStateOf<MedicalDocument?>(null) }
    var deleting by remember(member.id) { mutableStateOf(false) }
    var error by remember(member.id) { mutableStateOf("") }
    val zone = ZoneId.systemDefault()
    fun documentDay(document: MedicalDocument): String =
        document.documentDate.ifBlank {
            Instant.ofEpochMilli(document.addedAt).atZone(zone).toLocalDate().toString()
        }
    val hasFilters = query.isNotBlank() || category != null || date.isNotBlank()
    val visible = (if (focused) documents else documents.filter { document ->
        document.displayName.contains(query.trim(), ignoreCase = true) &&
            (category == null || document.category == category?.name) &&
            (date.isBlank() || date == documentDay(document))
    }).sortedByDescending(::documentDay)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(stringResource(R.string.doc_title, member.fullName), style = MaterialTheme.typography.titleLarge)
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (focused) stringResource(R.string.doc_linked) else stringResource(R.string.doc_member_files))
                        Text(
                            if (focused) stringResource(R.string.doc_count, visible.size) else stringResource(R.string.doc_count_total, visible.size, documents.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("${documents.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (!focused) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { actions.pick(member.id) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.doc_pick_file)) }
                    OutlinedButton(
                        onClick = { actions.capture(member.id) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.doc_capture_photo)) }
                }
                OutlinedButton(
                    onClick = { actions.scan(member.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.doc_scan_pdf))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.doc_search_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(category == null, { category = null }, label = { Text(stringResource(R.string.doc_all_types)) })
                    DocumentCategory.entries.forEach { option ->
                        FilterChip(category == option, { category = option }, label = { Text(stringResource(option.labelRes)) })
                    }
                }
                DatePickerField(stringResource(R.string.doc_filter_date), date, { date = it }, Modifier.fillMaxWidth())
                if (hasFilters) {
                    TextButton(onClick = {
                        query = ""
                        category = null
                        date = ""
                    }) { Text(stringResource(R.string.doc_clear_filters)) }
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
        if (documents.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.doc_none_saved), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.doc_add_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (visible.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.doc_no_match), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.doc_change_filters), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            query = ""
                            category = null
                            date = ""
                        }) { Text(stringResource(R.string.doc_show_all)) }
                    }
                }
            }
        }
        items(visible, key = { it.id }) { document ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(document.displayName, style = MaterialTheme.typography.titleMedium)
                    val label = DocumentCategory.entries.firstOrNull { it.name == document.category }?.labelRes?.let { stringResource(it) } ?: stringResource(R.string.doc_category_other)
                    Text("$label · ${documentDay(document).toDisplayDate()}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${documentMimeLabel(document.mimeType)} · ${formatDocumentSize(document.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val linkLabel = links.firstOrNull { link ->
                        when (link.kind) {
                            "appointment" -> link.id == document.relatedAppointmentId
                            "lab" -> link.id == document.relatedLabResultId
                            "procedure" -> link.id == document.relatedProcedureId
                            else -> false
                        }
                    }?.label
                    Text(
                        linkLabel ?: stringResource(R.string.doc_unlinked),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (linkLabel == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            enabled = actions.openingDocumentId == null,
                            onClick = { actions.open(document) }
                        ) {
                            if (actions.openingDocumentId == document.id) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(stringResource(R.string.doc_preparing))
                                }
                            } else {
                                Text(stringResource(R.string.doc_preview))
                            }
                        }
                        TextButton(onClick = { delete = document }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    actions.pending?.takeIf { it.memberId == member.id }?.let {
        DocumentImportDialog(
            it.uri.toString(),
            links,
            actions.cancel,
            actions.save
        )
    }
    delete?.let { document ->
        AlertDialog(
            onDismissRequest = { if (!deleting) delete = null },
            title = { Text(stringResource(R.string.doc_delete_title)) },
            text = { Text(document.displayName) },
            confirmButton = {
                TextButton(enabled = !deleting, onClick = {
                    deleting = true
                    scope.launch {
                        try {
                            actions.delete(document)
                            error = ""
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = context.getString(R.string.doc_delete_failed)
                        } finally {
                            deleting = false
                            delete = null
                        }
                    }
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(enabled = !deleting, onClick = { delete = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
}

@Composable
private fun documentMimeLabel(mimeType: String): String = when (mimeType.lowercase()) {
    "application/pdf" -> "PDF"
    "image/jpeg" -> stringResource(R.string.doc_mime_jpeg)
    "image/png" -> stringResource(R.string.doc_mime_png)
    "image/webp" -> stringResource(R.string.doc_mime_webp)
    else -> stringResource(R.string.doc_mime_other)
}

@Composable
private fun formatDocumentSize(bytes: Long): String {
    if (bytes < 0L) return stringResource(R.string.doc_size_unknown)
    return when {
        bytes < 1024L -> stringResource(R.string.doc_size_bytes, bytes)
        bytes < 1024L * 1024L -> stringResource(R.string.doc_size_kb, String.format(java.util.Locale.US, "%.1f", bytes / 1024.0))
        else -> stringResource(R.string.doc_size_mb, String.format(java.util.Locale.US, "%.1f", bytes / (1024.0 * 1024.0)))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentImportDialog(
    importKey: String,
    links: List<DocumentLink>,
    onCancel: () -> Unit,
    onSave: suspend (DocumentCategory, String, DocumentLink?, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val defaultDocumentName = stringResource(R.string.doc_default_name)
    var category by rememberSaveable(importKey) { mutableStateOf(DocumentCategory.OTHER) }
    var date by rememberSaveable(importKey) { mutableStateOf(LocalDate.now().toString()) }
    var documentName by rememberSaveable(importKey) { mutableStateOf(defaultDocumentName) }
    var activeLink by rememberSaveable(importKey) { mutableStateOf<String?>(null) }
    var showLinks by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val selected = links.firstOrNull { "${it.kind}/${it.id}" == activeLink }
    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        title = { Text(stringResource(R.string.doc_save_encrypted)) },
        text = {
            Column(Modifier.heightIn(max = 490.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DocumentCategory.entries.chunked(2).forEach { row ->
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        row.forEach { item ->
                            FilterChip(category == item, { category = item }, label = { Text(stringResource(item.labelRes)) })
                        }
                    }
                }
                OutlinedTextField(
                    value = documentName,
                    onValueChange = { documentName = it },
                    label = { Text(stringResource(R.string.doc_file_name)) },
                    placeholder = { Text(stringResource(R.string.doc_file_example)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                DatePickerField(stringResource(R.string.doc_file_date), date, { date = it }, Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = showLinks, onExpandedChange = { showLinks = it }) {
                    OutlinedTextField(selected?.label ?: stringResource(R.string.doc_no_link), {}, readOnly = true,
                        label = { Text(stringResource(R.string.doc_link_record)) }, modifier = Modifier.fillMaxWidth().menuAnchor())
                    ExposedDropdownMenu(expanded = showLinks, onDismissRequest = { showLinks = false }, modifier = Modifier.heightIn(max = 240.dp)) {
                        DropdownMenuItem({ Text(stringResource(R.string.doc_no_link)) }, { activeLink = null; showLinks = false })
                        links.forEach { link ->
                            DropdownMenuItem({ Text(link.label) }, { activeLink = "${link.kind}/${link.id}"; showLinks = false })
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        onSave(category, date, selected, documentName)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        error = context.getString(R.string.doc_save_error)
                    } finally {
                        busy = false
                    }
                }
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } }
    )
}
