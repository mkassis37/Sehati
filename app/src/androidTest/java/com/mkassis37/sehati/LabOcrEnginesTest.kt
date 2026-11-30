package com.mkassis37.sehati

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class LabOcrEnginesTest {

    @Test
    fun latinRecognizerExtractsSyntheticLaboratoryText() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
            assertNotNull("Arabic Tesseract OCR returned no result object", tesseract.uTF8Text)
        } finally {
            tesseract.recycle()
            bitmap.recycle()
        }
    }

    private fun syntheticLabBitmap(text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1500, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 112f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(text, 36f, 210f, paint)
        return bitmap
    }
}
