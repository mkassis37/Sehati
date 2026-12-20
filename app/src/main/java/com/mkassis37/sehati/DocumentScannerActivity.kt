package com.mkassis37.sehati

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.exifinterface.media.ExifInterface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.mkassis37.sehati.data.medicalShareDirectory
import com.mkassis37.sehati.data.AppLanguage
import com.mkassis37.sehati.data.LanguageSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Scalar
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class DocumentScanFilter(val label: String) {
    COLOR("ملون"),
    GRAYSCALE("رمادي"),
    BLACK_WHITE("أبيض وأسود")
}

internal enum class ScanPaperSize(val label: String, val widthPoints: Int, val heightPoints: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    A5("A5", 420, 595)
}

private enum class CropToolGroup(val label: String) {
    SCAN("أدوات المسح"),
    APPEARANCE("تحسين المظهر"),
    PAPER("حجم الورقة")
}

internal class DocumentScannerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_RESULT_FILE_NAME = "sehati_scanned_pdf_file_name"
        private const val MAX_PAGES = 20
        private const val MAX_OUTPUT_BYTES = 25L * 1024L * 1024L
        private const val MAX_IMAGE_DIMENSION = 1700
    }

    private var cameraPermissionGranted by mutableStateOf(false)
    private var cameraPermissionDenied by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var errorMessage by mutableStateOf("")
    private var selectedFilter by mutableStateOf(DocumentScanFilter.COLOR)
    private var selectedPaperSize by mutableStateOf(ScanPaperSize.A4)
    private var imageCapture by mutableStateOf<ImageCapture?>(null)
    private val pages = mutableStateListOf<ScannedPage>()
    private var draftSourceFile by mutableStateOf<File?>(null)
    private var draftBitmap by mutableStateOf<Bitmap?>(null)
    private var draftCorners by mutableStateOf(fullPageCorners())
    private var draftMessage by mutableStateOf("")
    private var editingPageIndex by mutableStateOf<Int?>(null)
    private var draftOwnsSourceFile by mutableStateOf(false)
    private var cameraInitializationError by mutableStateOf("")

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraPermissionGranted = granted
        cameraPermissionDenied = !granted
    }
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(::importImageFromDevice) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)

        if (!OpenCVLoader.initLocal()) {
            finishWithError("تعذر تشغيل محرك معالجة الصور المدمج.")
            return
        }

        cameraPermissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        setContent {
            val languageStore = remember { LanguageSettingsStore(applicationContext) }
            val selectedLanguage by languageStore.language.collectAsState(initial = AppLanguage.ARABIC)
            CompositionLocalProvider(
                LocalSehatiLanguage provides selectedLanguage,
                LocalLayoutDirection provides if (selectedLanguage == AppLanguage.ENGLISH) LayoutDirection.Ltr else LayoutDirection.Rtl
            ) {
                MaterialTheme {
                    DocumentScannerUi(
                    permissionGranted = cameraPermissionGranted,
                    permissionDenied = cameraPermissionDenied,
                    cameraReady = imageCapture != null,
                    pageCount = pages.size,
                    pageThumbnails = pages.map { it.thumbnail },
                    draftBitmap = draftBitmap,
                    draftCorners = draftCorners,
                    draftMessage = draftMessage,
                    busy = busy,
                    errorMessage = errorMessage.ifBlank { cameraInitializationError },
                    selectedFilter = selectedFilter,
                    selectedPaperSize = selectedPaperSize,
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onFilterSelected = { selectedFilter = it },
                    onPaperSizeSelected = { selectedPaperSize = it },
                    onCaptureReady = { imageCapture = it },
                    onCameraError = { cameraInitializationError = it },
                    onCapture = ::capturePage,
                    onPickImage = ::pickImageFromDevice,
                    onEditPage = ::editPage,
                    onMovePage = ::movePage,
                    onRemovePage = { index ->
                        if (index in pages.indices && !busy) {
                            val removed = pages.removeAt(index)
                            removed.file.delete()
                            removed.sourceFile.delete()
                            // Compose may still be drawing this thumbnail for the current frame.
                            // Drop our reference and let the Bitmap be reclaimed after the UI releases it.
                        }
                    },
                    onCornersChanged = { draftCorners = it },
                    onResetCrop = {
                        draftCorners = fullPageCorners()
                        draftMessage = "تمت إعادة حدود القص إلى كامل الصورة. اسحبي الزوايا لتحديد الجزء المطلوب."
                    },
                    onAutoDetect = ::autoDetectDraft,
                    onRotateDraft = ::rotateDraft,
                    onApplyCrop = { applyDraft(useCrop = true) },
                    onUseFullPage = { applyDraft(useCrop = false) },
                    onCancelDraft = ::cancelDraft,
                    onFinish = ::createPdfAndFinish,
                    onCancel = { setResult(RESULT_CANCELED); finish() }
                    )
                }
            }
        }
    }

    private fun capturePage() {
        val capture = imageCapture ?: run {
            errorMessage = "الكاميرا ليست جاهزة بعد."
            return
        }
        if (busy || pages.size >= MAX_PAGES || draftBitmap != null) return

        busy = true
        errorMessage = ""
        val rawFile = File.createTempFile("sehati-capture-", ".jpg", medicalShareDirectory(this))
        val output = ImageCapture.OutputFileOptions.Builder(rawFile).build()
        capture.takePicture(
            output,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    openDraft(rawFile, editingIndex = null, ownsSource = true)
                }

                override fun onError(exception: ImageCaptureException) {
                    rawFile.delete()
                    busy = false
                    errorMessage = "تعذر التقاط الصورة. حاول مرة أخرى."
                }
            }
        )
    }

    private fun pickImageFromDevice() {
        if (busy || draftBitmap != null || pages.size >= MAX_PAGES) return
        runCatching { imagePickerLauncher.launch("image/*") }
            .onFailure { errorMessage = "تعذر فتح معرض الصور." }
    }

    private fun importImageFromDevice(uri: Uri) {
        if (busy || draftBitmap != null || pages.size >= MAX_PAGES) return
        busy = true
        errorMessage = ""
        lifecycleScope.launch {
            var staged: File? = null
            try {
                staged = withContext(Dispatchers.IO) {
                    val target = File.createTempFile(
                        "sehati-gallery-", ".img", medicalShareDirectory(this@DocumentScannerActivity)
                    )
                    try {
                        contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(target).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    require(total <= 25L * 1024L * 1024L) { "حجم الصورة أكبر من 25 MB." }
                                    output.write(buffer, 0, count)
                                }
                                require(total > 0) { "الصورة المحددة فارغة." }
                            }
                        } ?: throw IllegalArgumentException("تعذر فتح الصورة المحددة.")
                        target
                    } catch (error: Exception) {
                        target.delete()
                        throw error
                    }
                }
                val source = staged ?: return@launch
                staged = null
                busy = false
                openDraft(source, editingIndex = null, ownsSource = true)
            } catch (error: Exception) {
                staged?.delete()
                busy = false
                errorMessage = error.message?.takeIf { it.contains("25 MB") }
                    ?: "تعذر تحميل الصورة من الجهاز. اختاري صورة بصيغة مدعومة."
            }
        }
    }

    private fun openDraft(
        file: File,
        editingIndex: Int?,
        ownsSource: Boolean,
        initialCorners: List<Offset>? = null
    ) {
        busy = true
        errorMessage = ""
        lifecycleScope.launch {
            var normalizedFile: File? = null
            var preparedBitmap: Bitmap? = null
            try {
                val prepared = withContext(Dispatchers.Default) {
                    val decoded = decodeOrientedBitmap(file)
                    val bitmap = resizeBitmap(decoded, MAX_IMAGE_DIMENSION)
                    if (bitmap !== decoded) decoded.recycle()
                    var stableFile = file
                    if (ownsSource) {
                        stableFile = File.createTempFile(
                            "sehati-source-", ".jpg", medicalShareDirectory(this@DocumentScannerActivity)
                        )
                        try {
                            FileOutputStream(stableFile).use { output ->
                                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                                    "تعذر تجهيز الصورة للمراجعة."
                                }
                            }
                        } catch (error: Exception) {
                            stableFile.delete()
                            bitmap.recycle()
                            throw error
                        }
                    }
                    val detected = initialCorners ?: detectDocumentCorners(bitmap)?.map { point ->
                        Offset(
                            (point.x / bitmap.width).toFloat().coerceIn(0f, 1f),
                            (point.y / bitmap.height).toFloat().coerceIn(0f, 1f)
                        )
                    }
                    Triple(stableFile, bitmap, detected ?: fullPageCorners())
                }
                normalizedFile = prepared.first
                preparedBitmap = prepared.second
                if (ownsSource && prepared.first != file) file.delete()
                draftSourceFile = prepared.first
                draftBitmap = prepared.second
                draftCorners = prepared.third
                draftOwnsSourceFile = ownsSource
                editingPageIndex = editingIndex
                draftMessage = if (initialCorners != null) {
                    "حرّكي الزوايا لتعديل القص، أو اختاري اكتشاف الحدود من جديد."
                } else if (prepared.third != fullPageCorners()) {
                    "اكتشفنا حدودًا مقترحة للورقة. راجعي الزوايا وعدّليها قبل الاعتماد."
                } else {
                    "لم تُكتشف الحدود تلقائيًا؛ اسحبي الدوائر الأربع حول الورقة يدويًا."
                }
                normalizedFile = null
                preparedBitmap = null
            } catch (_: Exception) {
                if (ownsSource) file.delete()
                normalizedFile?.delete()
                preparedBitmap?.recycle()
                errorMessage = "تعذر تجهيز الصورة للمراجعة. جرّبي تصويرها مرة أخرى."
            } finally {
                busy = false
            }
        }
    }

    private fun editPage(index: Int) {
        if (busy || draftBitmap != null || index !in pages.indices) return
        val page = pages[index]
        selectedFilter = page.filter
        openDraft(page.sourceFile, editingIndex = index, ownsSource = false, initialCorners = page.corners)
    }

    private fun movePage(from: Int, to: Int) {
        if (busy || from !in pages.indices || to !in pages.indices || from == to) return
        val page = pages.removeAt(from)
        pages.add(to, page)
    }

    private fun autoDetectDraft() {
        val bitmap = draftBitmap ?: return
        if (busy) return
        busy = true
        lifecycleScope.launch {
            try {
                val detected = withContext(Dispatchers.Default) { detectDocumentCorners(bitmap) }
                draftCorners = detected?.map { point ->
                    Offset(
                        (point.x / bitmap.width).toFloat().coerceIn(0f, 1f),
                        (point.y / bitmap.height).toFloat().coerceIn(0f, 1f)
                    )
                } ?: fullPageCorners()
                draftMessage = if (detected == null) {
                    "لم أجد حدودًا مؤكدة. حدّدي الزوايا الأربع بنفسك، أو استخدمي الصورة كاملة."
                } else {
                    "تم تحديث حدود القص تلقائيًا. افحصيها قبل الحفظ."
                }
            } catch (_: Exception) {
                draftMessage = "تعذر اكتشاف الحدود. يمكنك تحديدها يدويًا."
            } finally {
                busy = false
            }
        }
    }

    private fun rotateDraft() {
        val bitmap = draftBitmap ?: return
        if (busy) return
        busy = true
        lifecycleScope.launch {
            var rotatedFile: File? = null
            try {
                val rotated = withContext(Dispatchers.Default) {
                    val matrix = Matrix().apply { postRotate(90f) }
                    val outputBitmap = Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                    )
                    val target = File.createTempFile(
                        "sehati-rotated-", ".jpg", medicalShareDirectory(this@DocumentScannerActivity)
                    )
                    try {
                        FileOutputStream(target).use { output ->
                            check(outputBitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                                "تعذر تدوير الصورة."
                            }
                        }
                        target to outputBitmap
                    } catch (error: Exception) {
                        target.delete()
                        outputBitmap.recycle()
                        throw error
                    }
                }
                rotatedFile = rotated.first
                if (draftOwnsSourceFile) draftSourceFile?.delete()
                draftSourceFile = rotated.first
                draftOwnsSourceFile = true
                // The previous draft is displayed by Compose and may still be in a draw layer.
                // Do not recycle UI-owned bitmaps while Compose can retain a painter reference.
                draftBitmap = rotated.second
                draftCorners = fullPageCorners()
                draftMessage = "دُوّرت الصورة. حدّدي زوايا الورقة من جديد."
                rotatedFile = null
            } catch (_: Exception) {
                draftMessage = "تعذر تدوير الصورة."
            } finally {
                rotatedFile?.delete()
                busy = false
            }
        }
    }

    private fun applyDraft(useCrop: Boolean) {
        val sourceFile = draftSourceFile ?: return
        val bitmap = draftBitmap ?: return
        if (busy || pages.size >= MAX_PAGES && editingPageIndex == null) return
        val chosenCorners = if (useCrop) draftCorners.toList() else null
        val savedCorners = if (useCrop) draftCorners.toList() else fullPageCorners()
        val filter = selectedFilter
        val targetIndex = editingPageIndex
        busy = true
        errorMessage = ""
        lifecycleScope.launch {
            var createdFile: File? = null
            var thumbnail: Bitmap? = null
            try {
                val created = withContext(Dispatchers.Default) {
                    val processed = processDocumentImage(sourceFile, filter, chosenCorners)
                    try {
                        val target = File.createTempFile(
                            "sehati-page-", ".jpg", medicalShareDirectory(this@DocumentScannerActivity)
                        )
                        try {
                            FileOutputStream(target).use { output ->
                                check(processed.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                                    "تعذر ضغط الصفحة."
                                }
                            }
                            target
                        } catch (error: Exception) {
                            target.delete()
                            throw error
                        }
                    } finally {
                        processed.recycle()
                    }
                }
                createdFile = created
                val thumb = withContext(Dispatchers.Default) { decodeThumbnail(created) }
                thumbnail = thumb
                val replacement = ScannedPage(sourceFile, created, thumb, savedCorners, filter)
                if (targetIndex == null) {
                    pages.add(replacement)
                } else {
                    val old = pages.getOrNull(targetIndex)
                        ?: throw IllegalStateException("الصفحة التي نعدّلها لم تعد موجودة.")
                    pages[targetIndex] = replacement
                    old.file.delete()
                    // The old thumbnail may still be referenced by a Compose draw layer.
                    // Its native memory is reclaimed after all UI references are released.
                    if (old.sourceFile != sourceFile) old.sourceFile.delete()
                }
                draftOwnsSourceFile = false
                clearDraft(deleteOwnedSource = false)
                createdFile = null
                thumbnail = null
                errorMessage = if (pages.size >= MAX_PAGES) "وصلت إلى الحد الأقصى: $MAX_PAGES صفحة." else ""
            } catch (_: Exception) {
                errorMessage = "تعذر تجهيز الصفحة. عدّلي القص أو اختاري الصورة كاملة ثم حاولي مجددًا."
            } finally {
                createdFile?.delete()
                thumbnail?.recycle()
                busy = false
            }
        }
    }

    private fun cancelDraft() {
        if (busy) return
        clearDraft(deleteOwnedSource = true)
    }

    private fun clearDraft(deleteOwnedSource: Boolean) {
        val source = draftSourceFile
        if (deleteOwnedSource && draftOwnsSourceFile) source?.delete()
        // Do not recycle a bitmap that was exposed to Compose; its painter can outlive
        // this state update until the current frame and draw layer have been disposed.
        draftBitmap = null
        draftSourceFile = null
        draftCorners = fullPageCorners()
        draftMessage = ""
        editingPageIndex = null
        draftOwnsSourceFile = false
    }

    private fun createPdfAndFinish() {
        if (busy || pages.isEmpty()) return
        busy = true
        errorMessage = ""
        lifecycleScope.launch {
            try {
                val pdf = withContext(Dispatchers.IO) {
                    val target = File.createTempFile(
                        "sehati-scan-${UUID.randomUUID()}-",
                        ".pdf",
                        medicalShareDirectory(this@DocumentScannerActivity)
                    )
                    try {
                        val document = PdfDocument()
                        try {
                            pages.forEachIndexed { index, page ->
                                val bitmap = BitmapFactory.decodeFile(page.file.absolutePath)
                                    ?: throw IllegalStateException("تعذر قراءة صفحة ممسوحة.")
                                try {
                                    val landscape = bitmap.width > bitmap.height
                                    val baseWidth = selectedPaperSize.widthPoints
                                    val baseHeight = selectedPaperSize.heightPoints
                                    val pageWidth = if (landscape) baseHeight else baseWidth
                                    val pageHeight = if (landscape) baseWidth else baseHeight
                                    val info = PdfDocument.PageInfo.Builder(
                                        pageWidth,
                                        pageHeight,
                                        index + 1
                                    ).create()
                                    val pdfPage = document.startPage(info)
                                    try {
                                        val scale = min(
                                            pageWidth.toFloat() / bitmap.width,
                                            pageHeight.toFloat() / bitmap.height
                                        )
                                        val drawWidth = bitmap.width * scale
                                        val drawHeight = bitmap.height * scale
                                        val left = (pageWidth - drawWidth) / 2f
                                        val top = (pageHeight - drawHeight) / 2f
                                        pdfPage.canvas.drawBitmap(
                                            bitmap,
                                            null,
                                            RectF(left, top, left + drawWidth, top + drawHeight),
                                            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                                        )
                                    } finally {
                                        document.finishPage(pdfPage)
                                    }
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                            FileOutputStream(target).use { output -> document.writeTo(output) }
                        } finally {
                            document.close()
                        }
                        require(target.length() in 1..MAX_OUTPUT_BYTES) {
                            "حجم ملف PDF الناتج أكبر من 25 MB."
                        }
                        target
                    } catch (error: Exception) {
                        target.delete()
                        throw error
                    }
                }
                setResult(
                    RESULT_OK,
                    Intent().putExtra(EXTRA_RESULT_FILE_NAME, pdf.name)
                )
                finish()
            } catch (_: Exception) {
                errorMessage = "تعذر إنشاء PDF. جرّب تقليل عدد الصفحات أو تصويرها بجودة أوضح."
                busy = false
            }
        }
    }

    override fun onDestroy() {
        clearDraft(deleteOwnedSource = true)
        pages.forEach { page ->
            page.file.delete()
            page.sourceFile.delete()
            // Page thumbnails were exposed to Compose. Let their final UI references
            // disappear before Android reclaims the bitmap allocations.
        }
        pages.clear()
        // The PDF is intentionally retained only after a successful result. The caller
        // immediately imports it into SecureMedicalDocumentStore and removes this cache copy.
        super.onDestroy()
    }

    private fun finishWithError(message: String) {
        lifecycleScope.launch {
            val language = LanguageSettingsStore(applicationContext).language.first()
            Toast.makeText(
                this@DocumentScannerActivity,
                sehatiTextForLanguage(message, language),
                Toast.LENGTH_LONG
            ).show()
            setResult(RESULT_CANCELED)
            finish()
        }
    }

    private data class ScannedPage(
        val sourceFile: File,
        val file: File,
        val thumbnail: Bitmap,
        val corners: List<Offset>,
        val filter: DocumentScanFilter
    )

    private fun decodeThumbnail(file: File): Bitmap {
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        return BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw IllegalStateException("تعذر إنشاء معاينة الصفحة.")
    }

    private fun processDocumentImage(
        file: File,
        filter: DocumentScanFilter,
        cropCorners: List<Offset>? = null
    ): Bitmap {
        val decoded = decodeOrientedBitmap(file)
        val sourceBitmap = resizeBitmap(decoded, MAX_IMAGE_DIMENSION)
        if (sourceBitmap !== decoded) decoded.recycle()

        val source = Mat()
        val gray = Mat()
        val warped = Mat()
        val filtered = Mat()
        try {
            Utils.bitmapToMat(sourceBitmap, source)
            Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
            val corners = cropCorners?.map { point ->
                Point(
                    point.x.toDouble() * (source.cols() - 1),
                    point.y.toDouble() * (source.rows() - 1)
                )
            }?.toTypedArray()
            if (corners != null) perspectiveCrop(source, warped, orderCorners(corners))
            else source.copyTo(warped)

            applyFilter(warped, filtered, filter)
            val output = Bitmap.createBitmap(
                filtered.cols(),
                filtered.rows(),
                Bitmap.Config.ARGB_8888
            )
            Utils.matToBitmap(filtered, output)
            return output
        } finally {
            sourceBitmap.recycle()
            source.release()
            gray.release()
            warped.release()
            filtered.release()
        }
    }

    private fun detectDocumentCorners(bitmap: Bitmap): Array<Point>? {
        val source = Mat()
        val gray = Mat()
        try {
            Utils.bitmapToMat(bitmap, source)
            Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
            return detectDocumentCorners(source, gray)
        } finally {
            source.release()
            gray.release()
        }
    }

    private fun detectDocumentCorners(source: Mat, gray: Mat): Array<Point>? {
        val blurred = Mat()
        val edges = Mat()
        val edgeHierarchy = Mat()
        val edgeContours = ArrayList<MatOfPoint>()
        val brightPaper = Mat()
        val paperKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(25.0, 25.0))
        val paperHierarchy = Mat()
        val paperContours = ArrayList<MatOfPoint>()
        var transferred = false
        try {
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.Canny(blurred, edges, 55.0, 165.0)
            val edgeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
            try {
                Imgproc.morphologyEx(edges, edges, Imgproc.MORPH_CLOSE, edgeKernel)
            } finally {
                edgeKernel.release()
            }
            Imgproc.findContours(
                edges, edgeContours, edgeHierarchy,
                Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE
            )
            Imgproc.threshold(
                gray, brightPaper, 0.0, 255.0,
                Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU
            )
            Imgproc.morphologyEx(brightPaper, brightPaper, Imgproc.MORPH_CLOSE, paperKernel)
            Imgproc.findContours(
                brightPaper, paperContours, paperHierarchy,
                Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE
            )
            val combined = ArrayList<MatOfPoint>(edgeContours.size + paperContours.size)
            combined.addAll(edgeContours)
            combined.addAll(paperContours)
            transferred = true
            return findDocumentCorners(combined, gray)
        } finally {
            if (!transferred) {
                edgeContours.forEach { it.release() }
                paperContours.forEach { it.release() }
            }
            blurred.release()
            edges.release()
            edgeHierarchy.release()
            brightPaper.release()
            paperKernel.release()
            paperHierarchy.release()
        }
    }

    private fun decodeOrientedBitmap(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "ملف الصورة غير صالح." }
        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_IMAGE_DIMENSION * 2) {
            sampleSize *= 2
        }
        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: throw IllegalArgumentException("ملف الصورة غير صالح.")
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotation == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    }

    private fun resizeBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
            (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private fun findDocumentCorners(
        contours: List<MatOfPoint>,
        gray: Mat
    ): Array<Point>? {
        val imageWidth = gray.cols()
        val imageHeight = gray.rows()
        val imageArea = imageWidth.toDouble() * imageHeight
        var bestCorners: Array<Point>? = null
        var bestScore = Double.NEGATIVE_INFINITY

        try {
            contours.sortedByDescending { Imgproc.contourArea(it) }.take(35).forEach { contour ->
                val area = Imgproc.contourArea(contour)
                val areaRatio = area / imageArea
                if (areaRatio !in 0.10..0.96) return@forEach

                val curve = MatOfPoint2f(*contour.toArray())
                val approximation = MatOfPoint2f()
                try {
                    val perimeter = Imgproc.arcLength(curve, true)
                    Imgproc.approxPolyDP(curve, approximation, perimeter * 0.025, true)
                    if (approximation.total() != 4L) return@forEach

                    val points = approximation.toArray()
                    val polygon = MatOfPoint(*points)
                    try {
                        if (!Imgproc.isContourConvex(polygon)) return@forEach
                        val ordered = orderCorners(points)

                        // Reject the camera frame/table outline: paper edges must have
                        // a visible margin from all four image boundaries.
                        val marginX = imageWidth * 0.012
                        val marginY = imageHeight * 0.012
                        if (ordered.any {
                            it.x <= marginX || it.x >= imageWidth - marginX ||
                                it.y <= marginY || it.y >= imageHeight - marginY
                        }) return@forEach

                        val width = (distance(ordered[0], ordered[1]) +
                            distance(ordered[3], ordered[2])) / 2.0
                        val height = (distance(ordered[0], ordered[3]) +
                            distance(ordered[1], ordered[2])) / 2.0
                        if (width <= 0.0 || height <= 0.0) return@forEach

                        // Common paper proportions: A-series and letter-like sheets,
                        // in portrait or landscape orientation.
                        val ratio = min(width / height, height / width)
                        if (ratio !in 0.38..1.02) return@forEach
                        val aspectScore = (1.0 - kotlin.math.abs(ratio - 0.707) / 0.45)
                            .coerceIn(0.0, 1.0)

                        val insideMask = Mat.zeros(imageHeight, imageWidth, CvType.CV_8UC1)
                        val expandedMask = Mat()
                        val outsideMask = Mat()
                        val ringKernel = Imgproc.getStructuringElement(
                            Imgproc.MORPH_RECT,
                            Size(25.0, 25.0)
                        )
                        try {
                            Imgproc.fillConvexPoly(insideMask, polygon, Scalar(255.0))
                            Imgproc.dilate(insideMask, expandedMask, ringKernel)
                            Core.subtract(expandedMask, insideMask, outsideMask)
                            val paperBrightness = Core.mean(gray, insideMask).`val`[0]
                            val backgroundBrightness = Core.mean(gray, outsideMask).`val`[0]
                            val contrast = paperBrightness - backgroundBrightness

                            // A true sheet should be brighter than the narrow band
                            // immediately outside it; a table/grid contour usually is not.
                            if (contrast < -8.0) return@forEach
                            val contrastScore = ((contrast + 8.0) / 55.0).coerceIn(0.0, 1.0)
                            val areaScore = ((areaRatio - 0.10) / 0.48).coerceIn(0.0, 1.0)
                            val oversizedPenalty = ((areaRatio - 0.72) / 0.18).coerceIn(0.0, 1.0) * 0.55
                            val score = aspectScore * 0.24 + areaScore * 0.20 +
                                contrastScore * 0.56 - oversizedPenalty

                            if (score > bestScore) {
                                bestScore = score
                                bestCorners = ordered
                            }
                        } finally {
                            insideMask.release()
                            expandedMask.release()
                            outsideMask.release()
                            ringKernel.release()
                        }
                    } finally {
                        polygon.release()
                    }
                } finally {
                    curve.release()
                    approximation.release()
                }
            }
        } finally {
            contours.forEach { it.release() }
        }

        return bestCorners
    }

    private fun orderCorners(points: Array<Point>): Array<Point> {
        val topLeft = points.minBy { it.x + it.y }
        val bottomRight = points.maxBy { it.x + it.y }
        val topRight = points.minBy { it.y - it.x }
        val bottomLeft = points.maxBy { it.y - it.x }
        return arrayOf(topLeft, topRight, bottomRight, bottomLeft)
    }

    private fun perspectiveCrop(source: Mat, output: Mat, corners: Array<Point>) {
        val topWidth = distance(corners[0], corners[1])
        val bottomWidth = distance(corners[3], corners[2])
        val leftHeight = distance(corners[0], corners[3])
        val rightHeight = distance(corners[1], corners[2])
        val width = max(topWidth, bottomWidth).roundToInt().coerceIn(400, 2600)
        val height = max(leftHeight, rightHeight).roundToInt().coerceIn(400, 3600)
        val inputPoints = MatOfPoint2f(*corners)
        val outputPoints = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(width - 1.0, 0.0),
            Point(width - 1.0, height - 1.0),
            Point(0.0, height - 1.0)
        )
        val transform = Imgproc.getPerspectiveTransform(inputPoints, outputPoints)
        try {
            Imgproc.warpPerspective(
                source,
                output,
                transform,
                Size(width.toDouble(), height.toDouble()),
                Imgproc.INTER_CUBIC
            )
        } finally {
            inputPoints.release()
            outputPoints.release()
            transform.release()
        }
    }

    private fun distance(a: Point, b: Point): Double =
        hypot(a.x - b.x, a.y - b.y)

    private fun applyFilter(source: Mat, output: Mat, filter: DocumentScanFilter) {
        when (filter) {
            DocumentScanFilter.COLOR -> source.copyTo(output)
            DocumentScanFilter.GRAYSCALE -> {
                val gray = Mat()
                try {
                    Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
                    Imgproc.cvtColor(gray, output, Imgproc.COLOR_GRAY2RGBA)
                } finally {
                    gray.release()
                }
            }
            DocumentScanFilter.BLACK_WHITE -> {
                val gray = Mat()
                val clean = Mat()
                try {
                    Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
                    Imgproc.adaptiveThreshold(
                        gray,
                        clean,
                        255.0,
                        Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                        Imgproc.THRESH_BINARY,
                        31,
                        12.0
                    )
                    Imgproc.cvtColor(clean, output, Imgproc.COLOR_GRAY2RGBA)
                } finally {
                    gray.release()
                    clean.release()
                }
            }
        }
    }
}

@Composable
private fun DocumentScannerUi(
    permissionGranted: Boolean,
    permissionDenied: Boolean,
    cameraReady: Boolean,
    pageCount: Int,
    pageThumbnails: List<Bitmap>,
    draftBitmap: Bitmap?,
    draftCorners: List<Offset>,
    draftMessage: String,
    busy: Boolean,
    errorMessage: String,
    selectedFilter: DocumentScanFilter,
    selectedPaperSize: ScanPaperSize,
    onRequestPermission: () -> Unit,
    onFilterSelected: (DocumentScanFilter) -> Unit,
    onPaperSizeSelected: (ScanPaperSize) -> Unit,
    onCaptureReady: (ImageCapture?) -> Unit,
    onCameraError: (String) -> Unit,
    onCapture: () -> Unit,
    onPickImage: () -> Unit,
    onEditPage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onRemovePage: (Int) -> Unit,
    onCornersChanged: (List<Offset>) -> Unit,
    onResetCrop: () -> Unit,
    onAutoDetect: () -> Unit,
    onRotateDraft: () -> Unit,
    onApplyCrop: () -> Unit,
    onUseFullPage: () -> Unit,
    onCancelDraft: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0B1118)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1118))
                // Keep every control inside the safe display area, above Android's
                // gesture/three-button navigation region and below the status bar.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(
                    onClick = onCancel,
                    enabled = !busy && draftBitmap == null,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.Filled.Close,
                        contentDescription = sehatiText(sehatiText("إغلاق الماسح")),
                        tint = Color.White
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(sehatiText("مسح مستند طبي"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(sehatiText("صوّري الورقة ثم راجعي حدودها"),
                        color = Color(0xFF9EAFBF),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Surface(
                    color = Color(0xFF1B2B37),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.Description,
                            contentDescription = null,
                            tint = Color(0xFF83DCCF),
                            modifier = Modifier.size(17.dp)
                        )
                        Text(sehatiText("$pageCount / 20"),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                    .background(Color(0xFF18232E))
            ) {
                if (permissionGranted) {
                    CameraXPreview(
                        modifier = Modifier.fillMaxSize(),
                        onCaptureReady = onCaptureReady,
                        onError = onCameraError
                    )

                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                        color = Color(0xCC111A23),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF83DCCF),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(sehatiText("الكاميرا الخلفية"),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        color = Color(0xCC111A23),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                    ) {
                        Text(sehatiText("ضعي الورقة داخل الإطار واجعلي الإضاءة واضحة"),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = Color(0xFF83DCCF),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            sehatiText(
                                if (permissionDenied) {
                                    "يلزم السماح باستخدام الكاميرا لمسح المستندات."
                                } else {
                                    "نحتاج إلى إذن الكاميرا لبدء المسح."
                                }
                            ),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onRequestPermission) {
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(sehatiText(sehatiText(sehatiText("السماح بالكاميرا"))))
                        }
                    }
                }

                if (busy) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0x66000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color(0xEE17232E),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(21.dp),
                                    color = Color(0xFF83DCCF),
                                    strokeWidth = 2.dp
                                )
                                Text(sehatiText(sehatiText("جارٍ تجهيز الصفحة...")), color = Color.White)
                            }
                        }
                    }
                }
            }

            if (errorMessage.isNotBlank()) {
                Surface(
                    color = Color(0xFF3A2025),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Text(sehatiText(errorMessage),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        color = Color(0xFFFFC7C7),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (pageThumbnails.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(sehatiText("الصفحات المضافة"),
                        color = Color(0xFFEAF2F8),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(sehatiText("اضغطي على الصورة لتعديلها"),
                        color = Color(0xFF9EAFBF),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth().height(88.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(pageThumbnails) { index, bitmap ->
                        Column(
                            modifier = Modifier
                                .width(88.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .background(Color(0xFF1B2935))
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                                    .clickable(enabled = !busy) { onEditPage(index) }
                            ) {
                                Image(
                                    bitmap.asImageBitmap(),
                                    contentDescription = sehatiText(sehatiText("تعديل الصفحة ${index + 1}")),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                                    color = Color(0xDD101820),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(7.dp)
                                ) {
                                    Text(sehatiText("${index + 1}"),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().height(28.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.IconButton(
                                    onClick = { onMovePage(index, index - 1) },
                                    enabled = !busy && index > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        androidx.compose.material.icons.Icons.Filled.KeyboardArrowUp,
                                        contentDescription = sehatiText(sehatiText("تحريك الصفحة للأعلى")),
                                        tint = if (index > 0) Color(0xFFB8C8D5) else Color(0xFF56636F),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                androidx.compose.material3.IconButton(
                                    onClick = { onMovePage(index, index + 1) },
                                    enabled = !busy && index < pageThumbnails.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                                        contentDescription = sehatiText(sehatiText("تحريك الصفحة للأسفل")),
                                        tint = if (index < pageThumbnails.lastIndex) Color(0xFFB8C8D5) else Color(0xFF56636F),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                androidx.compose.material3.IconButton(
                                    onClick = { onRemovePage(index) },
                                    enabled = !busy,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        androidx.compose.material.icons.Icons.Filled.DeleteOutline,
                                        contentDescription = sehatiText(sehatiText("حذف الصفحة")),
                                        tint = Color(0xFFFF9D9D),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Camera-style fixed action bar. The shutter stays central and
            // the device import + PDF actions remain directly accessible.
            Row(
                modifier = Modifier.fillMaxWidth().height(82.dp).padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickImage,
                    enabled = !busy && draftBitmap == null && pageCount < 20,
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.Description,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(sehatiText(sehatiText("من الجهاز")), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(
                                if (permissionGranted && cameraReady && !busy && draftBitmap == null && pageCount < 20)
                                    Color.White else Color(0xFF7C858D)
                            )
                            .clickable(
                                enabled = permissionGranted && cameraReady && !busy && draftBitmap == null && pageCount < 20
                            ) { onCapture() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.CameraAlt,
                            contentDescription = sehatiText(sehatiText("التقاط صورة")),
                            tint = Color(0xFF111820),
                            modifier = Modifier.size(29.dp)
                        )
                    }
                }

                Button(
                    onClick = onFinish,
                    enabled = pageCount > 0 && !busy && draftBitmap == null,
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF167F82),
                        disabledContainerColor = Color(0xFF343B42),
                        contentColor = Color.White,
                        disabledContentColor = Color(0xFF89939B)
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(sehatiText(sehatiText("إنشاء PDF")), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }

    if (draftBitmap != null) {
        CropEditorDialog(
            bitmap = draftBitmap,
            corners = draftCorners,
            message = draftMessage,
            selectedFilter = selectedFilter,
            selectedPaperSize = selectedPaperSize,
            busy = busy,
            onCornersChanged = onCornersChanged,
            onResetCrop = onResetCrop,
            onAutoDetect = onAutoDetect,
            onRotate = onRotateDraft,
            onFilterSelected = onFilterSelected,
            onPaperSizeSelected = onPaperSizeSelected,
            onApplyCrop = onApplyCrop,
            onUseFullPage = onUseFullPage,
            onCancel = onCancelDraft
        )
    }
}

@Composable
private fun CropEditorDialog(
    bitmap: Bitmap,
    corners: List<Offset>,
    message: String,
    selectedFilter: DocumentScanFilter,
    selectedPaperSize: ScanPaperSize,
    busy: Boolean,
    onCornersChanged: (List<Offset>) -> Unit,
    onResetCrop: () -> Unit,
    onAutoDetect: () -> Unit,
    onRotate: () -> Unit,
    onFilterSelected: (DocumentScanFilter) -> Unit,
    onPaperSizeSelected: (ScanPaperSize) -> Unit,
    onApplyCrop: () -> Unit,
    onUseFullPage: () -> Unit,
    onCancel: () -> Unit
) {
    var selectedToolGroup by remember(bitmap) { mutableStateOf(CropToolGroup.SCAN) }
    val currentCorners by rememberUpdatedState(corners)
    val updateCorners by rememberUpdatedState(onCornersChanged)
    val previewColorFilter = when (selectedFilter) {
        DocumentScanFilter.COLOR -> null
        DocumentScanFilter.GRAYSCALE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        DocumentScanFilter.BLACK_WHITE -> ColorFilter.colorMatrix(
            ColorMatrix(floatArrayOf(
                2.2f, 0f, 0f, 0f, -150f,
                2.2f, 0f, 0f, 0f, -150f,
                2.2f, 0f, 0f, 0f, -150f,
                0f, 0f, 0f, 1f, 0f
            ))
        )
    }

    Dialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF111A24)) {
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Approval and return actions stay at the top, never behind
                // Android's three-button or gesture navigation area.
                Row(
                    Modifier.fillMaxWidth().height(50.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancel,
                        enabled = !busy,
                        modifier = Modifier.weight(0.72f)
                    ) {
                        Text(sehatiText(sehatiText("رجوع")), color = Color.White, maxLines = 1,
                            style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onUseFullPage,
                        enabled = !busy,
                        modifier = Modifier.weight(0.92f).fillMaxHeight(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp)
                    ) {
                        Text(sehatiText(sehatiText("صفحة كاملة")), maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = onApplyCrop,
                        enabled = !busy,
                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF147E83),
                            disabledContainerColor = Color(0xFF39444D)
                        )
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(sehatiText(sehatiText("اعتماد القص")), maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Smaller document preview gives the complete editing toolbar
                // enough room on short phones.
                Box(
                    Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 225.dp)
                        .background(Color(0xFF202B38), MaterialTheme.shapes.large),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = sehatiText(sehatiText("معاينة المستند")),
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        contentScale = ContentScale.Fit,
                        colorFilter = previewColorFilter
                    )
                    Canvas(
                        Modifier.fillMaxSize().pointerInput(bitmap.width, bitmap.height) {
                            var activeCorner = -1
                            detectDragGestures(
                                onDragStart = { position ->
                                    val rect = scannerImageRect(
                                        size.width.toFloat(), size.height.toFloat(),
                                        bitmap.width, bitmap.height
                                    )
                                    val handles = currentCorners.map { point ->
                                        Offset(rect.left + point.x * rect.width(), rect.top + point.y * rect.height())
                                    }
                                    val nearest = handles.indices.minByOrNull { index ->
                                        val dx = handles[index].x - position.x
                                        val dy = handles[index].y - position.y
                                        dx * dx + dy * dy
                                    } ?: -1
                                    activeCorner = if (nearest >= 0) {
                                        val dx = handles[nearest].x - position.x
                                        val dy = handles[nearest].y - position.y
                                        if (dx * dx + dy * dy <= 88f * 88f) nearest else -1
                                    } else -1
                                },
                                onDrag = { change, _ ->
                                    if (activeCorner >= 0) {
                                        val rect = scannerImageRect(
                                            size.width.toFloat(), size.height.toFloat(),
                                            bitmap.width, bitmap.height
                                        )
                                        if (rect.width() > 0f && rect.height() > 0f) {
                                            val point = Offset(
                                                ((change.position.x - rect.left) / rect.width()).coerceIn(0f, 1f),
                                                ((change.position.y - rect.top) / rect.height()).coerceIn(0f, 1f)
                                            )
                                            updateCorners(moveCropCorner(currentCorners, activeCorner, point))
                                        }
                                    }
                                    change.consume()
                                },
                                onDragEnd = { activeCorner = -1 },
                                onDragCancel = { activeCorner = -1 }
                            )
                        }
                    ) {
                        val rect = scannerImageRect(
                            size.width.toFloat(), size.height.toFloat(),
                            bitmap.width, bitmap.height
                        )
                        val points = corners.map { point ->
                            Offset(rect.left + point.x * rect.width(), rect.top + point.y * rect.height())
                        }
                        if (points.size == 4) {
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(points[0].x, points[0].y)
                                lineTo(points[1].x, points[1].y)
                                lineTo(points[2].x, points[2].y)
                                lineTo(points[3].x, points[3].y)
                                close()
                            }
                            drawPath(
                                path, Color(0xFF35D6C4),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                            )
                            points.forEach { point ->
                                drawCircle(Color.Black, radius = 18.dp.toPx(), center = point)
                                drawCircle(Color(0xFF35D6C4), radius = 12.dp.toPx(), center = point)
                                drawCircle(Color.White, radius = 5.dp.toPx(), center = point)
                            }
                        }
                    }
                    if (busy) {
                        Box(Modifier.fillMaxSize().background(Color(0x55000000)), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color(0xFF35D6C4))
                        }
                    }
                }

                // Keep the three tool groups compact and directly accessible.
                Row(
                    Modifier.fillMaxWidth().height(40.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CropToolGroup.values().forEach { group ->
                        val selected = selectedToolGroup == group
                        if (selected) {
                            Button(
                                onClick = { selectedToolGroup = group },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp)
                            ) {
                                Text(sehatiText(group.label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { selectedToolGroup = group },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp)
                            ) {
                                Text(sehatiText(group.label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().height(54.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (selectedToolGroup) {
                        CropToolGroup.SCAN -> {
                            CropToolButton(sehatiText(sehatiText("تلقائي")), !busy, Modifier.weight(1f), onAutoDetect) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            CropToolButton(sehatiText(sehatiText("كامل الصورة")), !busy, Modifier.weight(1f), onResetCrop) {
                                Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            CropToolButton(sehatiText(sehatiText("تدوير")), !busy, Modifier.weight(1f), onRotate) {
                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                        CropToolGroup.APPEARANCE -> {
                            DocumentScanFilter.values().forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { onFilterSelected(filter) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    label = { Text(sehatiText(filter.label), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                )
                            }
                        }
                        CropToolGroup.PAPER -> {
                            ScanPaperSize.values().forEach { paper ->
                                FilterChip(
                                    selected = selectedPaperSize == paper,
                                    onClick = { onPaperSizeSelected(paper) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    label = { Text(sehatiText(paper.label), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
                // Intentionally no crop-boundary explanation or status paragraph:
                // it consumed vertical space and pushed the controls off-screen.
            }
        }
    }
}

@Composable
private fun CropToolButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(56.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            contentColor = Color(0xFF8FE7DC),
            disabledContentColor = Color(0xFF647482)
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (enabled) Color(0xFF426C78) else Color(0xFF34424E)
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            icon()
            Text(
                label,
                color = if (enabled) Color(0xFFE5F3F5) else Color(0xFF647482),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}
private fun scannerImageRect(viewWidth: Float, viewHeight: Float, imageWidth: Int, imageHeight: Int): RectF {
    val scale = min(viewWidth / imageWidth.toFloat(), viewHeight / imageHeight.toFloat())
    val width = imageWidth * scale
    val height = imageHeight * scale
    val left = (viewWidth - width) / 2f
    val top = (viewHeight - height) / 2f
    return RectF(left, top, left + width, top + height)
}

private fun moveCropCorner(corners: List<Offset>, index: Int, point: Offset): List<Offset> {
    if (corners.size != 4 || index !in 0..3) return corners
    val result = corners.toMutableList()
    val gap = 0.025f
    val next = when (index) {
        0 -> Offset(
            point.x.coerceIn(0f, (corners[1].x - gap).coerceAtLeast(gap)),
            point.y.coerceIn(0f, (corners[3].y - gap).coerceAtLeast(gap))
        )
        1 -> Offset(
            point.x.coerceIn((corners[0].x + gap).coerceAtMost(1f - gap), 1f),
            point.y.coerceIn(0f, (corners[2].y - gap).coerceAtLeast(gap))
        )
        2 -> Offset(
            point.x.coerceIn((corners[3].x + gap).coerceAtMost(1f - gap), 1f),
            point.y.coerceIn((corners[1].y + gap).coerceAtMost(1f - gap), 1f)
        )
        else -> Offset(
            point.x.coerceIn(0f, (corners[2].x - gap).coerceAtLeast(gap)),
            point.y.coerceIn((corners[0].y + gap).coerceAtMost(1f - gap), 1f)
        )
    }
    result[index] = next
    return result
}

private fun fullPageCorners(): List<Offset> = listOf(
    Offset(0.015f, 0.015f), Offset(0.985f, 0.015f),
    Offset(0.985f, 0.985f), Offset(0.015f, 0.985f)
)

@Composable
private fun CameraXPreview(
    modifier: Modifier = Modifier,
    onCaptureReady: (ImageCapture?) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // TextureView keeps the preview clipped to its Compose box on Android 16.
            // SurfaceView can draw above sibling controls on edge-to-edge windows.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        var provider: ProcessCameraProvider? = null
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (!disposed) {
                try {
                    provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .setTargetRotation(targetRotation)
                        .build()
                    provider?.unbindAll()
                    provider?.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                    onCaptureReady(imageCapture)
                } catch (_: Exception) {
                    onError("تعذر تهيئة الكاميرا على هذا الجهاز.")
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            provider?.unbindAll()
            onCaptureReady(null)
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
