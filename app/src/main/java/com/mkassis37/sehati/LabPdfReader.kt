package com.mkassis37.sehati

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import com.googlecode.tesseract.android.TessBaseAPI
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.withContext

/**
 * Local PDF viewer and OCR reader. Every page is rendered and processed on-device.
 * OCR text is presented for human verification and is never written to the medical record automatically.
 */
@Composable
fun LabPdfReader(onExtractedText: (String) -> Unit, onCandidateSelected: (LabReportCandidate, Uri) -> Unit, onSavePdf: suspend (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var isImage by remember { mutableStateOf(false) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var extractedText by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<LabReportCandidate>>(emptyList()) }
    var status by remember { mutableStateOf(context.getString(R.string.lab_pdf_pick_prompt)) }
    var busy by remember { mutableStateOf(false) }
    var savingPdf by remember { mutableStateOf(false) }
    var pdfSaved by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isImage = context.contentResolver.getType(uri)?.startsWith("image/") == true
            selectedUri = uri
            pageIndex = 0
            pageCount = 0
            pageBitmap?.recycle()
            pageBitmap = null
            extractedText = ""
            candidates = emptyList()
            pdfSaved = false
            status = context.getString(R.string.lab_pdf_selected_processing)
        }
    }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri ?: return@LaunchedEffect
        busy = true
        try {
            val result = withContext(Dispatchers.IO) {
                if (isImage) {
                    val bitmap = readLabImage(context, uri)
                    return@withContext try {
                        1 to recognizeLabImage(context, bitmap)
                    } finally {
                        bitmap.recycle()
                    }
                }
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error(context.getString(R.string.lab_pdf_open_failed))
                descriptor.use { parcel ->
                    require(parcel.statSize in 1..MAX_LAB_PDF_BYTES) {
                        context.getString(R.string.lab_pdf_size_limit)
                    }
                    PdfRenderer(parcel).use { renderer ->
                        val pages = renderer.pageCount
                        require(pages in 1..MAX_LAB_PDF_PAGES) { context.getString(R.string.lab_pdf_page_limit) }
                        PDFBoxResourceLoader.init(context.applicationContext)
                        val pageTexts = context.contentResolver.openInputStream(uri)?.use { input ->
                            runCatching {
                                PDDocument.load(input).use { document ->
                                    val stripper = LabColumnAwareTextStripper()
                                    List(pages) { index ->
                                        ensureActive()
                                        stripper.startPage = index + 1
                                        stripper.endPage = index + 1
                                        stripper.getText(document).take(MAX_LAB_PAGE_TEXT)
                                    }
                                }
                            }.getOrElse {
                                if (it is CancellationException) throw it
                                emptyList()
                            }
                        }.orEmpty()
                        val text = StringBuilder()
                        val recognizer = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
                        val tess = lazy { runCatching { createArabicTesseract(context) }.getOrNull() }
                        try {
                            for (index in 0 until pages) {
                                ensureActive()
                                val pageText = pageTexts.getOrElse(index) { "" }
                                text.append(context.getString(R.string.lab_pdf_page_separator, index + 1)).append(pageText)
                                renderer.openPage(index).use { page ->
                                    val bitmap = page.renderLabPage()
                                    try {
                                        text.append("\n").append(recognizeLabBitmap(
                                            recognizeArabic = {
                                                tess.value?.setImage(bitmap)
                                                val hocr = runCatching { tess.value?.getHOCRText(0).orEmpty() }.getOrDefault("")
                                                val fallback = runCatching { tess.value?.getUTF8Text().orEmpty() }.getOrDefault("")
                                                ArabicHocrResult(hocr, fallback)
                                            },
                                            recognizeLatin = {
                                                recognizer.value.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()
                                            }
                                        ))
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            }
                        } finally {
                            if (tess.isInitialized()) tess.value?.recycle()
                            if (recognizer.isInitialized()) recognizer.value.close()
                        }
                        pages to text.toString().trim()
                    }
                }
            }
            pageCount = result.first
            extractedText = result.second
            candidates = LabReportParser.parse(extractedText)
            onExtractedText(extractedText)
            status = if (extractedText.isBlank())
                context.getString(R.string.lab_pdf_empty_text)
            else context.getString(R.string.lab_pdf_read_complete, pageCount)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            status = context.getString(R.string.lab_pdf_read_error, error.message ?: context.getString(R.string.lab_pdf_unsupported))
        } finally {
            busy = false
        }
    }

    LaunchedEffect(selectedUri, pageIndex, pageCount) {
        val uri = selectedUri ?: return@LaunchedEffect
        if (pageCount == 0) return@LaunchedEffect
        try {
            val bitmap = withContext(Dispatchers.IO) {
                if (isImage) return@withContext readLabImage(context.contentResolver, uri)
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: error(context.getString(R.string.lab_pdf_open_page_failed))
                descriptor.use { parcel ->
                    PdfRenderer(parcel).use { renderer ->
                        renderer.openPage(pageIndex).use { page ->
                            page.renderLabPage()
                        }
                    }
                }
            }
            pageBitmap?.takeIf { it !== bitmap }?.recycle()
            pageBitmap = bitmap
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { status = context.getString(R.string.lab_pdf_render_page_failed, pageIndex + 1) }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 720.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.lab_pdf_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.lab_pdf_privacy),
                style = MaterialTheme.typography.bodySmall
            )
            Button(onClick = { picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) }) { Text(stringResource(R.string.lab_pdf_choose_file)) }
            if (selectedUri != null) {
                Button(enabled = !busy && !savingPdf && !pdfSaved, onClick = {
                    val uri = selectedUri ?: return@Button
                    scope.launch {
                        savingPdf = true
                        try { onSavePdf(uri); pdfSaved = true; status = context.getString(R.string.lab_pdf_saved_encrypted) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { status = context.getString(R.string.lab_pdf_save_error, error.message ?: context.getString(R.string.lab_pdf_unknown_error)) }
                        finally { savingPdf = false }
                    }
                }) { Text(if (pdfSaved) stringResource(R.string.lab_pdf_saved) else if (savingPdf) stringResource(R.string.lab_pdf_saving) else stringResource(R.string.lab_pdf_save_original)) }
            }
            if (selectedUri != null) {
                Button(enabled = !busy && !savingPdf, onClick = {
                    val uri = selectedUri ?: return@Button
                    val mimeType = context.contentResolver.getType(uri)
                        ?: if (isImage) "image/*" else "application/pdf"
                    val send = Intent(Intent.ACTION_SEND).setType(mimeType)
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching {
                        context.startActivity(Intent.createChooser(send, context.getString(R.string.lab_pdf_share_title)))
                    }.onFailure {
                        status = context.getString(R.string.lab_pdf_share_error)
                    }
                }) { Text(stringResource(R.string.lab_pdf_share_original)) }
            }
            Text(status, style = MaterialTheme.typography.bodySmall)
            if (busy) CircularProgressIndicator()
            pageBitmap?.let { bitmap ->
                Text(stringResource(R.string.lab_pdf_page_preview, pageIndex + 1, pageCount), style = MaterialTheme.typography.titleSmall)
                Image(bitmap.asImageBitmap(), contentDescription = stringResource(R.string.lab_pdf_page_content_description), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = pageIndex > 0, onClick = { pageIndex-- }) { Text(stringResource(R.string.lab_pdf_previous_page)) }
                    Button(enabled = pageIndex < pageCount - 1, onClick = { pageIndex++ }) { Text(stringResource(R.string.lab_pdf_next_page)) }
                }
            }
            if (candidates.isNotEmpty()) {
                Text(stringResource(R.string.lab_pdf_candidates, candidates.size), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.lab_pdf_candidates_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                candidates.forEach { candidate ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(candidate.testName, style = MaterialTheme.typography.titleSmall)
                            Text(listOfNotNull(candidate.qualitativeValue ?: candidate.value?.toString(), candidate.unit.takeIf { it.isNotBlank() }).joinToString(" "))
                            Text(stringResource(R.string.lab_pdf_reference_read) + ": " + (candidate.referenceLow?.toString() ?: "—") + " " + stringResource(R.string.report_comparison_separator) + " " + (candidate.referenceHigh?.toString() ?: "—"), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.lab_pdf_original_text) + ": " + candidate.sourceLine, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { selectedUri?.let { onCandidateSelected(candidate, it) } }) { Text(stringResource(R.string.lab_pdf_review_add)) }
                        }
                    }
                }
            }
            if (extractedText.isNotBlank()) {
                Text(stringResource(R.string.lab_pdf_extracted_text), style = MaterialTheme.typography.titleSmall)
                Text(extractedText, style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.lab_pdf_ocr_note),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private fun readLabImage(context: android.content.Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    resolver.openFileDescriptor(uri, "r")?.use {
        require(it.statSize in 1..MAX_LAB_PDF_BYTES) { context.getString(R.string.lab_image_size_limit) }
    } ?: error(context.getString(R.string.lab_image_open_failed))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth > 0 && options.outHeight > 0) { context.getString(R.string.lab_image_dimensions_failed) }
    val edge = maxOf(options.outWidth, options.outHeight)
    options.inSampleSize = 1
    while (edge / options.inSampleSize > 2400) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error(context.getString(R.string.lab_image_decode_failed))
}

internal suspend fun recognizeLabImage(context: android.content.Context, bitmap: Bitmap): String {
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val tess = runCatching { createArabicTesseract(context) }.getOrNull()
    try {
        return recognizeLabBitmap(
            recognizeArabic = {
                tess?.setImage(bitmap)
                val hocr = runCatching { tess?.getHOCRText(0).orEmpty() }.getOrDefault("")
                val fallback = runCatching { tess?.getUTF8Text().orEmpty() }.getOrDefault("")
                ArabicHocrResult(hocr, fallback)
            },
            recognizeLatin = {
                recognizer.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()
            }
        )
    } finally {
        tess?.recycle()
        recognizer.close()
    }
}

private suspend fun recognizeLabBitmap(
    recognizeArabic: () -> ArabicHocrResult?,
    recognizeLatin: suspend () -> Text
): String {
    val arabic = runCatching(recognizeArabic).getOrNull()
    // Keep the bitmap alive until ML Kit has returned its positioned text elements.
    val latin = try { withContext(NonCancellable) { recognizeLatin() } }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { null }
    return combineLabOcr(arabic, latin)
}

internal fun createArabicTesseract(context: android.content.Context): TessBaseAPI {
    val root = File(context.filesDir, "tesseract")
    val data = File(root, "tessdata")
    if (!data.exists()) data.mkdirs()
    val model = File(data, "ara.traineddata")
    if (!model.exists()) {
        context.assets.open("tessdata/ara.traineddata").use { input ->
            model.outputStream().use { output -> input.copyTo(output) }
        }
    }
    return TessBaseAPI().also { api ->
        if (!api.init(root.absolutePath, "ara")) {
            api.recycle()
            throw IllegalStateException(context.getString(R.string.lab_ocr_arabic_model_failed))
        }
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> if (continuation.isActive) continuation.resume(result) }
    addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}

private fun PdfRenderer.Page.renderLabPage(): Bitmap {
    val scale = minOf(2.0, 1800.0 / width, 2400.0 / height)
    val bitmap = Bitmap.createBitmap(
        (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )
    try {
        bitmap.eraseColor(android.graphics.Color.WHITE)
        render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    } catch (error: Exception) {
        bitmap.recycle()
        throw error
    }
}

private const val MAX_LAB_PAGE_TEXT = 24_000
private const val MAX_LAB_PDF_BYTES = 25L * 1024 * 1024
private const val MAX_LAB_PDF_PAGES = 40
