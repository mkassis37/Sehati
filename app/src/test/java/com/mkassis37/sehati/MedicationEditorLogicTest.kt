package com.mkassis37.sehati

import com.mkassis37.sehati.data.MedicationRecord
import com.mkassis37.sehati.reminders.parseDoseTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicationEditorLogicTest {

    @Test
    fun doseChoicesFollowTheSelectedMedicationForm() {
        assertTrue(medicationDoseOptions("شراب").contains("5 مل"))
        assertFalse(medicationDoseOptions("شراب").contains("حبة واحدة"))
        assertTrue(medicationDoseOptions("حبوب / أقراص").contains("½ حبة"))
        assertTrue(medicationDoseOptions("أخرى").contains("مخصص"))
    }

    @Test
    fun customFormAndDoseAreResolvedWithoutLosingUserText() {
        assertEquals("مرهم عشبي", resolveMedicationForm("أخرى", " مرهم عشبي "))
        assertEquals("", resolveMedicationForm("اختر الشكل", "ignored"))
        assertEquals("7.5 مل", resolveMedicationDose("مخصص", " 7.5 مل "))
        assertEquals("حبة واحدة", resolveMedicationDose("حبة واحدة", "ignored"))
    }

    @Test
    fun changingFormKeepsAnIncompatibleDoseAsCustom() {
        assertEquals("مخصص" to "5 مل", doseSelectionAfterFormChange("5 مل", "حبوب / أقراص"))
        assertEquals("حبتان" to "", doseSelectionAfterFormChange("حبتان", "حبوب / أقراص"))
    }

    @Test
    fun addEditAndRemoveDoseTimesRoundTripWithReminderParser() {
        val afterFirst = updateDoseTime(emptyList(), null, "08:00")
        val afterSecond = updateDoseTime(afterFirst.times, null, "20:30")
        assertEquals(listOf("08:00", "20:30"), afterSecond.times)

        val edited = updateDoseTime(afterSecond.times, 0, "09:15")
        assertEquals(listOf("09:15", "20:30"), edited.times)
        assertEquals("09:15, 20:30", serializeDoseTimes(edited.times))
        assertEquals(edited.times.map { java.time.LocalTime.parse(it) }, parseDoseTimes(serializeDoseTimes(edited.times)))

        assertEquals(listOf("20:30"), removeDoseTime(edited.times, 0))
        assertEquals(edited.times, removeDoseTime(edited.times, 9))
    }

    @Test
    fun duplicateDoseTimeIsRejectedWithVisibleMessage() {
        val existing = listOf("08:00", "20:00")
        val duplicate = updateDoseTime(existing, null, "20:00")
        assertEquals(existing, duplicate.times)
        assertTrue(duplicate.error.contains("مضاف بالفعل"))

        val duplicateWhileEditing = updateDoseTime(existing, 0, "20:00")
        assertEquals(existing, duplicateWhileEditing.times)
        assertTrue(duplicateWhileEditing.error.contains("مضاف بالفعل"))

        assertEquals("", updateDoseTime(existing, 0, "08:00").error)
    }

    @Test
    fun legacyTimesWithArabicDigitsAndSeparatorsRemainReadable() {
        assertEquals(
            listOf("07:15", "08:00", "20:30"),
            parseDoseTimes("08:00، ٢٠:٣٠; 07:15؛ legacy text")
                .map { it.toString() }
        )
    }

    @Test
    fun creatingMedicationStoresAllEnteredFields() {
        val created = buildMedicationRecord(
            memberId = 7,
            initial = null,
            name = "  Paracetamol ",
            strength = " 500 mg ",
            dosage = "حبة واحدة",
            form = "حبوب / أقراص",
            frequency = "كل 8 ساعات",
            scheduledTimes = "08:00, 16:00",
            startDate = "2026-12-01",
            endDate = "",
            prescribingDoctor = " د. أحمد ",
            instructions = "بعد الطعام",
            notes = "لا تتجاوز الجرعة",
            updatedAt = 200L
        )

        assertEquals(0L, created.id)
        assertEquals(7L, created.memberId)
        assertEquals("Paracetamol", created.name)
        assertEquals("500 mg", created.strength)
        assertEquals("حبة واحدة", created.dosage)
        assertEquals("حبوب / أقراص", created.form)
        assertEquals("08:00, 16:00", created.scheduledTimes)
        assertEquals("د. أحمد", created.prescribingDoctor)
        assertEquals(200L, created.updatedAt)
    }

    @Test
    fun editingMedicationPreservesIdentityAndLifecycleFields() {
        val original = MedicationRecord(
            id = 42,
            memberId = 7,
            name = "Old name",
            dosage = "5 مل",
            form = "شراب",
            scheduledTimes = "08:00، 20:00",
            startDate = "2026-11-01",
            endDate = "2026-12-01",
            prescribingDoctor = "د. سارة",
            instructions = "بعد الطعام",
            notes = "ملاحظة محفوظة",
            isActive = false,
            createdAt = 100L,
            updatedAt = 150L,
            completed = true
        )

        val edited = buildMedicationRecord(
            memberId = 7,
            initial = original,
            name = "New name",
            strength = "250 mg",
            dosage = "ملعقة واحدة",
            form = "شراب",
            frequency = "مرتين يومياً",
            scheduledTimes = "09:00, 21:00",
            startDate = "2026-11-01",
            endDate = "2026-12-01",
            prescribingDoctor = "د. سارة",
            instructions = "بعد الطعام",
            notes = "ملاحظة محفوظة",
            updatedAt = 300L
        )

        assertEquals(42L, edited.id)
        assertEquals(7L, edited.memberId)
        assertEquals(100L, edited.createdAt)
        assertFalse(edited.isActive)
        assertTrue(edited.completed)
        assertEquals(300L, edited.updatedAt)
        assertEquals("New name", edited.name)
        assertEquals("09:00, 21:00", edited.scheduledTimes)
        assertEquals("ملاحظة محفوظة", edited.notes)
    }
}
