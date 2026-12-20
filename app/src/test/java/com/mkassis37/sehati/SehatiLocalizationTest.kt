package com.mkassis37.sehati

import com.mkassis37.sehati.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class SehatiLocalizationTest {
    @Test
    fun documentCameraAndPickerMessagesAreEnglishInEnglishMode() {
        assertEquals(
            "Unable to start the camera. Check camera permission and try again.",
            sehatiTextForLanguage(
                "تعذر تشغيل الكاميرا. تحققي من صلاحية الكاميرا ثم حاولي مجددًا.",
                AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "No installed app can open this file. Install a PDF reader or image viewer.",
            sehatiTextForLanguage(
                "لا يوجد تطبيق مثبت لفتح هذا الملف. يلزم قارئ PDF أو عارض صور مناسب.",
                AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "The built-in image processing engine could not be started.",
            sehatiTextForLanguage(
                "تعذر تشغيل محرك معالجة الصور المدمج.",
                AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "Unable to update the reminder schedule.",
            sehatiTextForLanguage("تعذر تحديث جدول التنبيهات.", AppLanguage.ENGLISH)
        )
        assertEquals(
            "Exact alarm scheduling is not available on this device.",
            sehatiTextForLanguage("إعداد المنبهات الدقيقة غير متاح على هذا الجهاز.", AppLanguage.ENGLISH)
        )
    }

    @Test
    fun arabicModePreservesTheOriginalArabicText() {
        val message = "تعذر معاينة الملف."
        assertEquals(message, sehatiTextForLanguage(message, AppLanguage.ARABIC))
    }
}
