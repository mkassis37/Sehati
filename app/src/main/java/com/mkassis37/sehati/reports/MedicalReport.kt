package com.mkassis37.sehati.reports

import java.time.LocalDate
import java.time.LocalDateTime

internal enum class ReportSection {
    PROFILE, ALLERGIES, LAB, MEDICATIONS, VISITS, PROCEDURES, HISTORY, FILES;

    fun label(english: Boolean): String = when (this) {
        PROFILE -> if (english) "Health Profile" else "الملف الصحي"
        ALLERGIES -> if (english) "Allergies" else "الحساسية"
        LAB -> if (english) "Laboratory Tests" else "الفحوصات"
        MEDICATIONS -> if (english) "Medications" else "الأدوية"
        VISITS -> if (english) "Visits" else "الزيارات"
        PROCEDURES -> if (english) "Procedures" else "العمليات والإجراءات"
        HISTORY -> if (english) "Medical History" else "التاريخ الطبي"
        FILES -> if (english) "Documents" else "الوثائق"
    }
}

internal enum class ReportType(val sections: Set<ReportSection>) {
    COMPLETE(ReportSection.entries.toSet()),
    ALLERGIES(setOf(ReportSection.ALLERGIES)),
    LAB(setOf(ReportSection.LAB)),
    COMPARISON(setOf(ReportSection.LAB)),
    MEDICATIONS(setOf(ReportSection.MEDICATIONS)),
    VISITS(setOf(ReportSection.VISITS)),
    TIMELINE(ReportSection.entries.toSet() - ReportSection.PROFILE);

    fun label(english: Boolean): String = when (this) {
        COMPLETE -> if (english) "Complete Medical Record" else "الملف الطبي الشامل"
        ALLERGIES -> if (english) "Allergies" else "الحساسية"
        LAB -> if (english) "Lab Results" else "الفحوصات"
        COMPARISON -> if (english) "Results Comparison" else "مقارنة النتائج"
        MEDICATIONS -> if (english) "Medications" else "الأدوية"
        VISITS -> if (english) "Medical Visits" else "الزيارات الطبية"
        TIMELINE -> if (english) "Timeline" else "التسلسل الزمني"
    }
}

internal data class ReportRecord(
    val section: ReportSection,
    val date: String,
    val description: String,
    val test: String? = null,
    val unit: String = "",
    val value: Double? = null
)

internal data class ReportDraft(
    val person: String,
    val type: ReportType,
    val from: String,
    val until: String,
    val createdAt: LocalDateTime,
    val lines: List<ReportLine>,
    val english: Boolean = false
)

internal data class ReportLine(val text: String, val heading: Boolean = false)

internal fun prepareReport(
    person: String, type: ReportType, from: String, until: String,
    included: Set<ReportSection>, records: List<ReportRecord>, english: Boolean = false
): ReportDraft {
    require(from.isEmpty() || until.isEmpty() || from <= until)
    val eligible = records.filter { record ->
        record.section in type.sections && record.section in included &&
            (record.date.isBlank() || (from.isEmpty() || record.date >= from) &&
                (until.isEmpty() || record.date <= until))
    }
    val noUnit = if (english) "No unit" else "بدون وحدة"
    val noRecordsInPeriod = if (english) "No records in this period." else "لا توجد سجلات ضمن الفترة."
    val noMatchingRecords = if (english) "No matching records." else "لا توجد سجلات مطابقة."
    val lines = when (type) {
        ReportType.COMPARISON -> eligible.filter { it.test != null && it.value != null && it.value.isFinite() }
            .groupBy { it.test to it.unit }.values.filter { it.size >= 2 }.flatMap { measurements ->
                val ordered = measurements.sortedBy { it.date }
                val first = ordered.first()
                val last = ordered.last()
                listOf(
                    ReportLine("${last.test} · ${last.unit.ifBlank { noUnit }}", heading = true),
                    ReportLine("${first.date} · ${first.value} ${if (english) "to" else "إلى"} ${last.date} · ${last.value}")
                )
            }
        ReportType.TIMELINE -> eligible.filter { it.date.isNotBlank() }.sortedByDescending { it.date }
            .map { ReportLine("${it.date} · ${it.section.label(english)} · ${it.description}") }
        else -> ReportSection.entries.filter { it in included && it in type.sections }.flatMap { section ->
            val rows = eligible.filter { it.section == section }.sortedByDescending { it.date }
            listOf(ReportLine(section.label(english), heading = true)) + rows.map {
                ReportLine(if (it.date.isBlank()) it.description else "${it.date} · ${it.description}")
            }.ifEmpty { listOf(ReportLine(noRecordsInPeriod)) }
        }
    }.ifEmpty { listOf(ReportLine(noMatchingRecords)) }
    return ReportDraft(person, type, from, until, LocalDateTime.now(), lines, english)
}

internal fun ReportDraft.header(): List<ReportLine> = listOf(
    ReportLine(if (english) "Sehati · ${type.label(true)}" else "صحتي · ${type.label(false)}", heading = true),
    ReportLine(if (english) "Member: $person" else "الفرد: $person"),
    ReportLine(
        if (english) "Created: ${createdAt.toLocalDate()} · ${createdAt.toLocalTime().withSecond(0).withNano(0)}"
        else "تاريخ الإنشاء: ${createdAt.toLocalDate()} · ${createdAt.toLocalTime().withSecond(0).withNano(0)}"
    ),
    ReportLine(
        if (english) "Period: ${from.ifEmpty { "From the Beginning" }} — ${until.ifEmpty { "Until Now" }}"
        else "الفترة: ${from.ifEmpty { "من البداية" }} — ${until.ifEmpty { "حتى الآن" }}"
    )
)

internal fun reportDate(timestamp: Long): String =
    java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
