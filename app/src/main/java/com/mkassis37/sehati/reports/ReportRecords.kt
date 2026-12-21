package com.mkassis37.sehati.reports

import com.mkassis37.sehati.data.*
import com.mkassis37.sehati.LAB_TEST_CATALOG

private fun reportValue(value: String, english: Boolean): String {
    if (!english) return value
    return when (value) {
        "ذكر", "M" -> "Male"
        "أنثى", "F" -> "Female"
        "نشط" -> "Active"
        "متوقف" -> "Stopped"
        "تحت المتابعة" -> "Under Observation"
        "دواء" -> "Medication"
        "طعام" -> "Food"
        "حساسية أخرى" -> "Other Allergy"
        "مسبب آخر" -> "Other Trigger"
        "مادة بيئية" -> "Environmental Substance"
        "لسعة أو لدغة حشرة" -> "Insect Sting or Bite"
        "مهددة للحياة" -> "Life-Threatening"
        "شديدة" -> "Severe"
        "متوسطة" -> "Moderate"
        "خفيفة" -> "Mild"
        "غير معروفة" -> "Unknown"
        "مرض سابق" -> "Previous Illness"
        "إصابة مهمة" -> "Significant Injury"
        "دخول مستشفى" -> "Hospitalization"
        "إجراء طبي سابق" -> "Previous Medical Procedure"
        "تاريخ عائلي" -> "Family History"
        else -> value
    }
}

private fun label(value: String, english: Boolean): String {
    if (!english) return value
    return when (value) {
        "الميلاد" -> "Date of Birth"
        "الجنس" -> "Sex"
        "فصيلة الدم" -> "Blood Group"
        "رقم التواصل" -> "Contact Number"
        "ملاحظات طبية" -> "Medical Notes"
        "معلومات إضافية" -> "Additional Information"
        "التصنيف" -> "Category"
        "الشدة" -> "Severity"
        "الأعراض" -> "Symptoms"
        "الملاحظات" -> "Notes"
        "الاسم التجاري" -> "Brand Name"
        "المادة الفعالة" -> "Active Ingredient"
        "النتيجة" -> "Result"
        "المرجع" -> "Reference"
        "المختبر" -> "Laboratory"
        "التركيز" -> "Strength"
        "الشكل" -> "Form"
        "الجرعة" -> "Dosage"
        "التكرار" -> "Frequency"
        "الأوقات" -> "Times"
        "انتهاء العلاج" -> "Treatment End"
        "الطبيب" -> "Doctor"
        "التعليمات" -> "Instructions"
        "التخصص" -> "Specialty"
        "الوقت" -> "Time"
        "المركز" -> "Facility"
        "السبب" -> "Reason"
        "نتيجة الزيارة" -> "Visit Outcome"
        "التشخيص" -> "Diagnosis"
        "التوصيات" -> "Recommendations"
        "المضاعفات" -> "Complications"
        "الفئة" -> "Category"
        "القرابة" -> "Relationship"
        "الحالة في العائلة" -> "Condition in Family"
        "الحالة" -> "Status"
        "العلاج" -> "Treatment"
        "الطول" -> "Height"
        "الوزن" -> "Weight"
        "قياس صحي" -> "Health Measurement"
        "لا توجد تفاصيل إضافية." -> "No additional details."
        "سم" -> "cm"
        "كغ" -> "kg"
        "إلى" -> "to"
        else -> value
    }
}

private fun description(title: String, english: Boolean, vararg fields: Pair<String, String>): String =
    listOf(title, combine(english, *fields)).filter(String::isNotBlank).joinToString(" · ")

private fun combine(english: Boolean, vararg fields: Pair<String, String>): String =
    fields.filter { it.second.isNotBlank() }
        .joinToString(" · ") { (name, value) -> "${label(name, english)}: ${reportValue(value, english)}" }

internal fun reportRecords(
    member: FamilyMember,
    allergies: List<AllergyRecord>,
    labs: List<LabResult>,
    medications: List<MedicationRecord>,
    visits: List<MedicalAppointment>,
    documents: List<MedicalDocument>,
    conditions: List<ChronicCondition>,
    procedures: List<MedicalProcedure>,
    history: List<MedicalHistoryEvent>,
    familyHistory: List<FamilyDiseaseHistory>,
    measurements: List<BodyMeasurement>,
    english: Boolean = false
): List<ReportRecord> {
    val owner = member.id
    return buildList {
        add(ReportRecord(ReportSection.PROFILE, "", combine(english,
            "الميلاد" to member.dateOfBirth,
            "الجنس" to member.sex,
            "فصيلة الدم" to member.bloodGroup,
            "رقم التواصل" to member.phone,
            "ملاحظات طبية" to member.medicalNotes,
            "معلومات إضافية" to member.additionalInfo
        ).ifBlank { label("لا توجد تفاصيل إضافية.", english) }))
        allergies.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.ALLERGIES, reportDate(it.createdAt),
                description(it.substance, english, "التصنيف" to it.category, "الشدة" to it.severity,
                    "الأعراض" to it.reaction, "الملاحظات" to it.notes, "الاسم التجاري" to it.commercialName,
                    "المادة الفعالة" to it.activeIngredient)))
        }
        labs.filter { it.memberId == owner }.forEach {
            val range = if (it.referenceLow != null || it.referenceHigh != null)
                "${it.referenceLow ?: "—"} ${if (english) "to" else "إلى"} ${it.referenceHigh ?: "—"}" else ""
            val visibleName = if (english) LAB_TEST_CATALOG.firstOrNull { option ->
                option.arabicName.equals(it.testName, ignoreCase = true)
            }?.englishName ?: it.testName else it.testName
            add(ReportRecord(ReportSection.LAB, it.performedAt,
                description(visibleName, english, "النتيجة" to it.displayValue, "المرجع" to range,
                    "المختبر" to it.laboratory, "الملاحظات" to it.notes), visibleName, it.unit, it.value))
        }
        medications.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.MEDICATIONS, it.startDate,
                description(it.name, english, "التركيز" to it.strength, "الشكل" to reportValue(it.form, english), "الجرعة" to it.dosage,
                    "التكرار" to it.frequency, "الأوقات" to it.scheduledTimes, "انتهاء العلاج" to it.endDate,
                    "الطبيب" to it.prescribingDoctor, "التعليمات" to it.instructions, "الملاحظات" to it.notes)))
        }
        visits.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.VISITS, it.date,
                description(it.doctor, english, "التخصص" to it.specialty, "الوقت" to it.time, "المركز" to it.facility,
                    "السبب" to it.reason, "نتيجة الزيارة" to it.outcome, "التشخيص" to it.diagnosis,
                    "التوصيات" to it.recommendations, "الملاحظات" to it.notes)))
        }
        procedures.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.PROCEDURES, it.performedOn,
                description(it.name, english, "الطبيب" to it.doctor, "المركز" to it.facility, "السبب" to it.reason,
                    "المضاعفات" to it.complications, "الملاحظات" to it.notes)))
        }
        history.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.HISTORY, it.eventDate,
                description(it.title, english, "الفئة" to it.category, "الملاحظات" to it.notes)))
        }
        familyHistory.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.HISTORY, "",
                description(label("تاريخ عائلي", english), english, "القرابة" to reportValue(it.relative, english), "الحالة في العائلة" to it.disease, "الملاحظات" to it.notes)))
        }
        conditions.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.HISTORY, it.diagnosedOn,
                description(it.name, english, "الحالة" to it.status, "الطبيب" to it.diagnosingDoctor,
                    "العلاج" to it.treatment, "الملاحظات" to it.notes)))
        }
        measurements.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.HISTORY, it.measuredOn,
                description(label("قياس صحي", english), english,
                    "الطول" to (it.heightCm?.let { height -> "$height ${if (english) "cm" else "سم"}" } ?: ""),
                    "الوزن" to (it.weightKg?.let { weight -> "$weight ${if (english) "kg" else "كغ"}" } ?: ""),
                    "الملاحظات" to it.notes)))
        }
        documents.filter { it.memberId == owner }.forEach {
            add(ReportRecord(ReportSection.FILES, it.documentDate.ifBlank { reportDate(it.addedAt) }, it.displayName))
        }
    }
}
