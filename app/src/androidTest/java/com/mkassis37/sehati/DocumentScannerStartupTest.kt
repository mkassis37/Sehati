package com.mkassis37.sehati

import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentScannerStartupTest {

    @Test
    fun scannerInitializesNativeImageEngineAndKeepsMedicalPreviewProtected() {
        ActivityScenario.launch(DocumentScannerActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                // DocumentScannerActivity finishes with an error when the bundled
                // OpenCV native runtime cannot be loaded (including linker/page-size
                // incompatibilities). Reaching this point proves startup succeeded.
                assertFalse("Scanner unexpectedly finished during native startup", activity.isFinishing)
                assertFalse("Scanner was destroyed during startup", activity.isDestroyed)

                // Medical pages must remain protected in the task switcher and screenshots.
                val secureFlag = activity.window.attributes.flags and
                    WindowManager.LayoutParams.FLAG_SECURE
                assertTrue("Scanner window must keep FLAG_SECURE", secureFlag != 0)
            }
        }
    }
}
