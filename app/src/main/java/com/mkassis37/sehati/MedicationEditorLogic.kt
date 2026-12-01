package com.mkassis37.sehati

import com.mkassis37.sehati.data.MedicationRecord
import java.time.LocalTime

internal val medicationFormOptions = listOf(
    "حبوب / أقراص",
    "كبسولات",
    "شراب",
    "معلق فموي",
    "قطرات",
    "حقن",
    "مرهم",
    "كريم",
    "جل",
    "بخاخ",
    "بخاخ أنفي",
    "تحاميل",
    "لصقات",
    "أخرى"
)

internal fun medicationDoseOptions(form: String): List<String> = when (form) {
    "حبوب / أقراص" -> listOf("¼ حبة", "½ حبة", "حبة واحدة", "حبتان", "3 حبات", "4 حبات", "مخصص")
    "كبسولات" -> listOf("كبسولة واحدة", "كبسولتان", "3 كبسولات", "4 كبسولات", "مخصص")
    "شراب", "معلق فموي" -> listOf("2.5 مل", "5 مل", "7.5 مل", "10 مل", "15 مل", "20 مل", "مخصص")
    "قطرات" -> listOf("قطرة واحدة", "قطرتان", "3 قطرات", "4 قطرات", "5 قطرات", "مخصص")
    "حقن" -> listOf("0.5 مل", "1 مل", "2 مل", "أمبولة واحدة", "مخصص")
    "مرهم", "كريم", "جل" -> listOf("طبقة رقيقة", "كمية صغيرة", "مخصص")
    "بخاخ", "بخاخ أنفي" -> listOf("بخة واحدة", "بختان", "3 بخات", "مخصص")
    "تحاميل" -> listOf("تحميلة واحدة", "تحميلتان", "مخصص")
    "لصقات" -> listOf("لصقة واحدة", "مخصص")
    else -> listOf("مخصص")
}

internal fun doseSelectionAfterFormChange(previousDose: String, nextForm: String): Pair<String, String> =
    if (previousDose in medicationDoseOptions(nextForm)) previousDose to ""
    else "مخصص" to previousDose

internal fun resolveMedicationForm(selectedForm: String, customForm: String): String = when (selectedForm) {
    "اختر الشكل" -> ""
    "أخرى" -> customForm.trim()
    else -> selectedForm
}

internal fun resolveMedicationDose(selectedDose: String, customDose: String): String =
    if (selectedDose == "مخصص") customDose.trim() else selectedDose

internal data class DoseTimeUpdate(
    val times: List<String>,
    val error: String = ""
)

internal fun updateDoseTime(existing: List<String>, index: Int?, picked: String): DoseTimeUpdate {
    if (runCatching { LocalTime.parse(picked) }.isFailure) {
        return DoseTimeUpdate(existing, "تعذر قراءة الوقت المحدد. اختر وقتاً صحيحاً.")
    }
    if (index != null && index !in existing.indices) {
        return DoseTimeUpdate(existing, "لم يعد وقت الجرعة المحدد متاحاً للتعديل.")
    }
    if (existing.withIndex().any { (itemIndex, value) -> value == picked && itemIndex != index }) {
        return DoseTimeUpdate(existing, "هذا الوقت مضاف بالفعل. اختر وقتاً آخر.")
    }
    if (index == null && existing.size >= 24) {
        return DoseTimeUpdate(existing, "يمكن إضافة 24 وقتاً كحد أقصى في اليوم.")
    }

    val updated = existing.toMutableList()
    if (index == null) updated.add(picked) else updated[index] = picked
    return DoseTimeUpdate(updated.distinct().sorted())
}

internal fun removeDoseTime(existing: List<String>, index: Int): List<String> =
    if (index in existing.indices) existing.filterIndexed { itemIndex, _ -> itemIndex != index } else existing

internal fun serializeDoseTimes(times: List<String>): String =
    times.mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }
        .distinct()
        .sorted()
        .joinToString(", ") { it.toString() }

internal fun buildMedicationRecord(
    memberId: Long,
    initial: MedicationRecord?,
    name: String,
    strength: String,
    dosage: String,
    form: String,
    frequency: String,
    scheduledTimes: String,
    startDate: String,
    endDate: String,
    prescribingDoctor: String,
    instructions: String,
    notes: String,
    updatedAt: Long = System.currentTimeMillis()
): MedicationRecord {
    val base = initial ?: MedicationRecord(
        memberId = memberId,
        name = name.trim(),
        startDate = startDate
    )
    return base.copy(
        memberId = memberId,
        name = name.trim(),
        strength = strength.trim(),
        dosage = dosage,
        form = form,
        frequency = frequency.trim(),
        scheduledTimes = scheduledTimes,
        startDate = startDate,
        endDate = endDate,
        prescribingDoctor = prescribingDoctor.trim(),
        instructions = instructions.trim(),
        notes = notes.trim(),
        updatedAt = updatedAt
    )
}
