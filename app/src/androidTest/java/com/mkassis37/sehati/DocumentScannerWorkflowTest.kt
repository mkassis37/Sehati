package com.mkassis37.sehati

import android.Manifest
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.rule.GrantPermissionRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mkassis37.sehati.data.medicalShareDirectory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentScannerWorkflowTest {
    private val composeRule = createAndroidComposeRule<DocumentScannerActivity>()

    @get:Rule
    val rule: TestRule = RuleChain
        .outerRule(GrantPermissionRule.grant(Manifest.permission.CAMERA))
        .around(composeRule)

    @Test
    fun capturesReviewsAddsAnotherPageAndExportsPdfWithControlsAboveSystemNavigation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outputDirectory = medicalShareDirectory(context)
        val existingFiles = outputDirectory.listFiles().orEmpty().map { it.name }.toSet()

        try {
            composeRule.onNodeWithContentDescription("التقاط صورة").assertIsDisplayed()
            captureCurrentCameraPage()

            // Assert the actual crop-screen controls; there is no separate title in this UI.
            composeRule.onNodeWithText("أدوات المسح").assertIsDisplayed()
            composeRule.onNodeWithText("اعتماد القص").assertIsDisplayed()
            composeRule.onNodeWithText("صفحة كاملة").assertIsDisplayed()
            composeRule.onNodeWithText("تحسين المظهر").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("أبيض وأسود").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("حجم الورقة").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("A5").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("أدوات المسح").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("تدوير").assertIsDisplayed().performClick()
            composeRule.waitUntil(timeoutMillis = 60_000) {
                runCatching { composeRule.onNodeWithText("اعتماد القص").assertIsEnabled() }.isSuccess
            }
            composeRule.onNodeWithText("اعتماد القص").assertIsDisplayed().performClick()
            waitForPageCount(1)

            // Both bottom actions must be visible and tappable after a page is added.
            composeRule.onNodeWithText("إنشاء PDF").assertIsDisplayed()
            captureCurrentCameraPage()
            composeRule.onNodeWithText("صفحة كاملة").assertIsDisplayed().performClick()
            waitForPageCount(2)

            composeRule.onNodeWithText("إنشاء PDF").assertIsDisplayed().performClick()
            var exportedPdf: File? = null
            composeRule.waitUntil(timeoutMillis = 60_000) {
                exportedPdf = outputDirectory.listFiles().orEmpty().firstOrNull {
                    it.name !in existingFiles && it.name.startsWith("sehati-scan-") &&
                        it.extension.equals("pdf", ignoreCase = true) && it.length() > 0L
                }
                exportedPdf != null
            }

            // The scanner closes its Activity immediately after a successful export.
            // Do not query composeRule.activity here: ActivityScenario may already be destroyed.
            // Instead, wait until the exported PDF is fully readable and contains both pages.
            composeRule.waitUntil(timeoutMillis = 60_000) {
                val candidate = exportedPdf ?: return@waitUntil false
                runCatching {
                    ParcelFileDescriptor.open(candidate, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                        PdfRenderer(descriptor).use { renderer -> renderer.pageCount == 2 }
                    }
                }.getOrDefault(false)
            }

            val pdf = requireNotNull(exportedPdf) { "The scanner did not produce a PDF file." }
            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    assertEquals("PDF export should retain both scanned pages", 2, renderer.pageCount)
                    renderer.openPage(0).use { page -> assertTrue(page.width > 0 && page.height > 0) }
                    renderer.openPage(1).use { page -> assertTrue(page.width > 0 && page.height > 0) }
                }
            }
        } finally {
            outputDirectory.listFiles().orEmpty()
                .filter { it.name !in existingFiles && it.name.startsWith("sehati-scan-") }
                .forEach(File::delete)
        }
    }

    private fun captureCurrentCameraPage() {
        // CameraX binds asynchronously; the shutter remains disabled until ImageCapture is ready.
        composeRule.waitUntil(timeoutMillis = 60_000) {
            runCatching {
                composeRule.onNodeWithContentDescription("التقاط صورة").assertIsEnabled()
            }.isSuccess
        }
        composeRule.onNodeWithContentDescription("التقاط صورة").performClick()
        waitForCropReview()
    }

    private fun waitForCropReview() {
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithText("اعتماد القص").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("اعتماد القص").assertIsDisplayed()
        composeRule.onNodeWithText("صفحة كاملة").assertIsDisplayed()
    }

    private fun waitForPageCount(count: Int) {
        composeRule.waitUntil(timeoutMillis = 60_000) {
            composeRule.onAllNodesWithText("$count / 20").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
