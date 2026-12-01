package com.mkassis37.sehati

import android.os.ParcelFileDescriptor
import android.graphics.pdf.PdfRenderer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabPdfImportSmokeTest {

    @Test
    fun readsSyntheticTextLayerAndRendersPdfPage() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        PDFBoxResourceLoader.init(context)
        val target = File.createTempFile("synthetic-lab-import", ".pdf", context.cacheDir)

        try {
            PDDocument().use { document ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(48f, 760f)
                    listOf(
                        "Test Name", "Result", "Ref. Range", "Unit",
                        "Hemoglobin", "11.5 L", "13.2 - 16.6", "g/dL"
                    ).forEachIndexed { index, line ->
                        if (index > 0) stream.newLineAtOffset(0f, -24f)
                        stream.showText(line)
                    }
                    stream.endText()
                }
                document.save(target)
            }

            val extractedText = PDDocument.load(target).use { document ->
                LabColumnAwareTextStripper().getText(document)
            }
            val candidate = LabReportParser.parse(extractedText).single()
            assertEquals("Hemoglobin", candidate.testName)
            assertEquals(11.5, candidate.value!!, 0.0001)
            assertEquals("g/dL", candidate.unit)
            assertEquals(13.2, candidate.referenceLow!!, 0.0001)
            assertEquals(16.6, candidate.referenceHigh!!, 0.0001)

            ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    assertTrue("Synthetic laboratory PDF should contain one renderable page",
                        renderer.pageCount == 1)
                    renderer.openPage(0).use { page ->
                        assertTrue("PDF page has invalid dimensions", page.width > 0 && page.height > 0)
                    }
                }
            }
        } finally {
            target.delete()
        }
    }
}
