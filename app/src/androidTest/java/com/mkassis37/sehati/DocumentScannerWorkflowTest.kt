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
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.scan_take_photo)).assertIsDisplayed()
            captureCurrentCameraPage(context)

            // Assert the actual crop-screen controls; there is no separate title in this UI.
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_group_scan)).assertIsDisplayed()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_apply_crop)).assertIsDisplayed()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_full_page)).assertIsDisplayed()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_group_appearance)).assertIsDisplayed().performClick()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_filter_bw)).assertIsDisplayed().performClick()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_group_paper)).assertIsDisplayed().performClick()
            composeRule.onNodeWithText("A5").assertIsDisplayed().performClick()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_group_scan)).assertIsDisplayed().performClick()
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_rotate)).assertIsDisplayed().performClick()
            composeRule.waitUntil(timeoutMillis = 60_000) {
                runCatching { composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_apply_crop)).assertIsEnabled() }.isSuccess
            }
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_apply_crop)).assertIsDisplayed().performClick()
            waitForPageCount(1)

            // Both bottom actions must be visible and tappable after a page is added.
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_create_pdf)).assertIsDisplayed()
            captureCurrentCameraPage(context)
            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_full_page)).assertIsDisplayed().performClick()
            waitForPageCount(2)

            composeRule.onNodeWithText(composeRule.activity.getString(R.string.scan_create_pdf)).assertIsDisplayed().performClick()
            var exportedPdf: File? = null
            composeRule.waitUntil(timeoutMillis = 60_000) {
                exportedPdf = outputDirectory.listFiles().orEmpty().firstOrNull {
                    it.name !in existingFiles && it.name.startsWith("sehati-scan-") &&
                        it.extension.equals("pdf", ignoreCase = true) && it.length() > 0L
                }
                exportedPdf != null
            }

            val pdf = requireNotNull(exportedPdf) { "The scanner did not produce a PDF file." }

            // The file becomes visible as soon as it is created, before PdfDocument.writeTo()
            // has necessarily finished. Wait until the activity finishes; the app calls finish()
            // only after the output stream and PdfDocument have both been closed.
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.activity.isFinishing
            }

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

    private fun captureCurrentCameraPage(context: Context) {
        // CameraX binds asynchronously; the shutter remains disabled until ImageCapture is ready.
        composeRule.waitUntil(timeoutMillis = 60_000) {
            runCatching {
                composeRule.onNodeWithContentDescription(context.getString(R.string.scan_take_photo)).assertIsEnabled()
            }.isSuccess
        }
        composeRule.onNodeWithContentDescription(context.getString(R.string.scan_take_photo)).performClick()
        waitForCropReview(context)
    }

    private fun waitForCropReview(context: Context) {
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithText(context.getString(R.string.scan_apply_crop)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(context.getString(R.string.scan_apply_crop)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.scan_full_page)).assertIsDisplayed()
    }

    private fun waitForPageCount(count: Int) {
        composeRule.waitUntil(timeoutMillis = 60_000) {
            composeRule.onAllNodesWithText("$count / 20").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
