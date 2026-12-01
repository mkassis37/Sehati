package com.mkassis37.sehati

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking

@RunWith(AndroidJUnit4::class)
class LabOcrEnginesTest {

    @Test
    fun latinRecognizerExtractsSyntheticLaboratoryText() {
        val bitmap = syntheticLabBitmap("GLUCOSE 98 mg/dL")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = Tasks.await(
                recognizer.process(InputImage.fromBitmap(bitmap, 0)),
                60,
                TimeUnit.SECONDS
            )
            assertTrue(
                "Latin OCR did not recover the synthetic test name: ${result.text}",
                result.text.contains("GLUCOSE", ignoreCase = true)
            )
            assertTrue(
                "Latin OCR did not recover the synthetic numeric result: ${result.text}",
                result.text.contains("98")
            )
        } finally {
            recognizer.close()
            bitmap.recycle()
        }
    }

    @Test
    fun bundledArabicTesseractModelInitializesAndProcessesAnImage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bitmap = syntheticLabBitmap("اختبار")
        val tesseract = createArabicTesseract(context)
        try {
            tesseract.setImage(bitmap)
            val recognized = tesseract.getUTF8Text().orEmpty()
            assertTrue(
                "Arabic Tesseract OCR did not recover any synthetic Arabic text: $recognized",
                recognized.any { it in '\u0600'..'\u06FF' }
            )
        } finally {
            tesseract.recycle()
            bitmap.recycle()
        }
    }

    @Test
    fun combinedOnDeviceOcrRecognizesSyntheticEnglishAndArabicLabText() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdf = File.createTempFile("synthetic-scanned-lab", ".pdf", context.cacheDir)
        try {
            val document = PdfDocument()
            try {
                val info = PdfDocument.PageInfo.Builder(900, 420, 1).create()
                val page = document.startPage(info)
                page.canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 45f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                page.canvas.drawText("GLUCOSE 98 mg/dL", 24f, 82f, paint)
                // Keep Arabic on its own line with enough vertical separation so
                // the synthetic fixture measures OCR, not overlapping glyphs.
                drawArabicLine(page.canvas, "الهيموجلوبين 13.2 g/dL", 24f, 180f, 850f, paint)
                document.finishPage(page)
                FileOutputStream(pdf).use(document::writeTo)
            } finally {
                document.close()
            }

            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    assertTrue("Synthetic scanned report should have one page", renderer.pageCount == 1)
                    renderer.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(1800, 840, Bitmap.Config.ARGB_8888)
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val text = recognizeLabImage(context, bitmap)
                            assertTrue("Scanned PDF OCR lost the English analyte: $text", text.contains("GLUCOSE", ignoreCase = true))
                            assertTrue("Scanned PDF OCR lost the numeric value: $text", text.contains("98"))
                            assertTrue("Scanned PDF OCR lost the synthetic Arabic analyte: $text", text.any { it in '\u0600'..'\u06FF' })
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        } finally {
            pdf.delete()
        }
    }

    private fun syntheticLabBitmap(text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1800, 560, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 90f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        text.lineSequence().forEachIndexed { index, line ->
            if (line.any { it in '\u0600'..'\u06FF' }) {
                drawArabicLine(canvas, line, 36f, 40f + index * 170f, 1700f, paint)
            } else {
                canvas.drawText(line, 36f, 150f + index * 170f, paint)
            }
        }
        return bitmap
    }

    private fun drawArabicLine(canvas: Canvas, text: String, left: Float, top: Float, width: Float, paint: Paint) {
        val textPaint = TextPaint(paint)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, width.toInt())
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }
}
