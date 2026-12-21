package com.mkassis37.sehati.reports

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mkassis37.sehati.data.medicalShareDirectory
import com.mkassis37.sehati.DatePickerField
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MedicalReportActions(
    val save: (ReportDraft) -> Unit, val share: (ReportDraft) -> Unit, val print: (ReportDraft) -> Unit
)

@Composable
internal fun rememberMedicalReportActions(): MedicalReportActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<ReportDraft?>(null) }
    fun notice(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val draft = pending
        pending = null
        if (uri != null && draft != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                    stream.use { writeMedicalReportPdf(draft, it) }
                }
                notice(context.getString(R.string.report_pdf_saved))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice(context.getString(R.string.report_pdf_save_failed))
            }
        }
    }
    return MedicalReportActions(
        save = { draft ->
            if (pending == null) {
                pending = draft
                save.launch("sehati-report-${draft.createdAt.toLocalDate()}.pdf")
            }
        },
        share = { draft ->
            scope.launch {
                var unsharedFile: File? = null
                try {
                    val file = withContext(NonCancellable) { withContext(Dispatchers.IO) {
                        val target = File.createTempFile("sehati-report-", ".pdf", medicalShareDirectory(context))
                        try {
                            target.outputStream().use { writeMedicalReportPdf(draft, it) }
                            target
                        } catch (error: Exception) {
                            target.delete()
                            throw error
                        }
                    } }
                    unsharedFile = file
                    currentCoroutineContext().ensureActive()
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(context.contentResolver, context.getString(R.string.report_pdf_title), uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.report_pdf_share)))
                    unsharedFile = null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    notice(context.getString(R.string.report_pdf_share_failed))
                } finally {
                    unsharedFile?.delete()
                }
            }
        },
        print = { draft ->
            try {
                context.getSystemService(PrintManager::class.java)
                    .print(context.getString(R.string.report_print_title, draft.type.label(draft.english)), ReportPrinter(draft, context.getString(R.string.report_print_setup_failed), context.getString(R.string.report_write_failed)), PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
            } catch (_: Exception) {
                notice(context.getString(R.string.report_print_unavailable))
            }
        }
    )
}

private class ReportPrinter(private val draft: ReportDraft, private val setupError: String, private val writeError: String) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
        signal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?
    ) {
        if (signal?.isCanceled == true) callback.onLayoutCancelled() else callback.onLayoutFinished(
            PrintDocumentInfo.Builder("sehati-report.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),
            oldAttributes != newAttributes
        )
    }

    override fun onWrite(pages: Array<out PageRange>?, destination: ParcelFileDescriptor?, signal: CancellationSignal?, callback: WriteResultCallback) {
        if (destination == null) {
            callback.onWriteFailed(setupError)
            return
        }
        Thread {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(destination).use {
                    if (signal?.isCanceled != true) writeMedicalReportPdf(draft, it)
                }
                if (signal?.isCanceled == true) callback.onWriteCancelled()
                else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (_: Exception) {
                if (signal?.isCanceled == true) callback.onWriteCancelled() else callback.onWriteFailed(writeError)
            }
        }.also(Thread::start)
    }

}

@Composable
internal fun MedicalReportScreen(
    person: String, records: List<ReportRecord>, actions: MedicalReportActions,
    modifier: Modifier = Modifier
) {
    val english = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language == "en"
    var type by rememberSaveable { mutableStateOf(ReportType.COMPLETE) }
    var omitted by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var from by rememberSaveable { mutableStateOf("") }
    var until by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<ReportDraft?>(null) }
    val english = LocalConfiguration.current.locales[0]?.language == "en"
    val draft = preview
    val validDates = from.isEmpty() || until.isEmpty() || from <= until
    val includedSections = type.sections.filter { it.name !in omitted }.toSet()
    val canCreateReport = validDates && includedSections.isNotEmpty()
    fun createDraft() = prepareReport(person, type, from, until, includedSections, records, english)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (draft == null) {
            item {
                Text(stringResource(R.string.report_title, person), style = MaterialTheme.typography.titleLarge)
                ReportType.entries.chunked(2).forEach { options ->
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        options.forEach { option ->
                            FilterChip(type == option, { type = option; omitted = arrayListOf() }, label = { Text(option.label(english)) })
                        }
                    }
                }
                DatePickerField(stringResource(R.string.report_from), from, { from = it }, Modifier.fillMaxWidth())
                DatePickerField(stringResource(R.string.report_until), until, { until = it }, Modifier.fillMaxWidth())
                if (from.isNotBlank() || until.isNotBlank()) TextButton(onClick = { from = ""; until = "" }) { Text(stringResource(R.string.report_all_periods)) }
                if (!validDates) Text(stringResource(R.string.report_date_validation), color = MaterialTheme.colorScheme.error)
                if (type.sections.size > 1) type.sections.forEach { section ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(section.label(english))
                        Switch(section.name !in omitted, { selected ->
                            omitted = ArrayList(if (selected) omitted - section.name else omitted + section.name)
                        })
                    }
                }
                Text(
                    stringResource(R.string.report_pdf_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    enabled = canCreateReport,
                    onClick = { actions.share(createDraft()) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.report_create_share)) }
                OutlinedButton(
                    enabled = canCreateReport,
                    onClick = { actions.save(createDraft()) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.report_create_save)) }
                TextButton(
                    enabled = canCreateReport,
                    onClick = { preview = createDraft() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.report_preview)) }
            }
        } else {
            item {
                TextButton(onClick = { preview = null }) { Text(stringResource(R.string.report_edit_options)) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { actions.save(draft) }) { Text(stringResource(R.string.report_save_pdf)) }
                    OutlinedButton(onClick = { actions.share(draft) }) { Text(stringResource(R.string.common_share)) }
                    OutlinedButton(onClick = { actions.print(draft) }) { Text(stringResource(R.string.common_print)) }
                }
            }
            items(draft.header() + draft.lines) { line ->
                Text(line.text, style = if (line.heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
