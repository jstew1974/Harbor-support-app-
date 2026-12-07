package com.example.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalScalesAnalytics
import com.example.model.ClinicalScalesSummary
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.StructuredClinicalReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class PdfReportOptions(
    val daysWindow: Int = 30,
    val includeMoodLogs: Boolean = true,
    val includeMedicationAdherence: Boolean = true,
    val includeJournalExcerpts: Boolean = false,
    val patientLabel: String = "",
    val clinicianName: String = ""
)

data class MedicationAdherenceRow(
    val medicationName: String,
    val dosage: String,
    val schedule: String,
    val active: Boolean,
    val takenCount: Int,
    val lateCount: Int,
    val skippedCount: Int,
    val totalLogged: Int
) {
    val adherencePercent: Int?
        get() = if (totalLogged > 0) (((takenCount + lateCount) * 100.0) / totalLogged).roundToInt() else null
}

data class GeneratedPdfReport(
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val moodLogCount: Int,
    val doseLogCount: Int,
    val adherencePercent: Int?
)

object ReportExporter {

    private const val REPORTS_DIR_NAME = "reports"
    private const val STALE_REPORT_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 38f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_H * 2
    private const val FOOTER_RESERVED = 42f

    private val colorPrimary = Color.rgb(31, 78, 70)        // Deep Sanctuary Sage
    private val colorPrimaryLight = Color.rgb(232, 242, 239)
    private val colorAccent = Color.rgb(184, 92, 56)        // Warm Terracotta
    private val colorInk = Color.rgb(27, 36, 33)
    private val colorMuted = Color.rgb(92, 107, 102)
    private val colorDivider = Color.rgb(212, 218, 214)
    private val colorRowAlt = Color.rgb(247, 248, 246)
    private val colorCardBg = Color.rgb(243, 246, 244)
    private val colorSuccess = Color.rgb(46, 125, 91)
    private val colorWarn = Color.rgb(184, 115, 51)
    private val colorDanger = Color.rgb(180, 62, 62)

    private fun dateTimeFormatter(): SimpleDateFormat =
        SimpleDateFormat("MMM dd, yyyy h:mm a", Locale.getDefault())

    private fun shortDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault())

    private fun axisDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("M/d", Locale.getDefault())

    private fun fileDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    fun buildMedicationAdherenceStats(
        medications: List<Medication>,
        filteredLogs: List<DoseLog>
    ): List<MedicationAdherenceRow> {
        val rows = mutableListOf<MedicationAdherenceRow>()
        val matchedLogIds = mutableSetOf<String>()

        medications.forEach { med ->
            val medLogs = filteredLogs.filter { log ->
                (log.medicationId.isNotBlank() && log.medicationId == med.id) ||
                    log.medicationName.equals(med.name, ignoreCase = true)
            }
            medLogs.forEach { matchedLogIds.add(it.id) }
            rows.add(
                MedicationAdherenceRow(
                    medicationName = med.name,
                    dosage = med.dosage,
                    schedule = "${med.frequency} • ${med.formattedReminderTime()}",
                    active = med.active,
                    takenCount = medLogs.count { it.parsedStatus() == DoseStatus.TAKEN },
                    lateCount = medLogs.count { it.parsedStatus() == DoseStatus.LATE },
                    skippedCount = medLogs.count { it.parsedStatus() == DoseStatus.SKIPPED },
                    totalLogged = medLogs.size
                )
            )
        }

        // Include historical dose logs for medications no longer in the active list
        val unmatchedByName = filteredLogs
            .filter { it.id !in matchedLogIds }
            .groupBy { it.medicationName.ifBlank { "Recorded Medication" } }

        unmatchedByName.forEach { (medName, logs) ->
            val dosage = logs.firstOrNull()?.dosage.orEmpty()
            rows.add(
                MedicationAdherenceRow(
                    medicationName = medName,
                    dosage = dosage,
                    schedule = "Historical",
                    active = false,
                    takenCount = logs.count { it.parsedStatus() == DoseStatus.TAKEN },
                    lateCount = logs.count { it.parsedStatus() == DoseStatus.LATE },
                    skippedCount = logs.count { it.parsedStatus() == DoseStatus.SKIPPED },
                    totalLogged = logs.size
                )
            )
        }

        return rows
    }

    fun buildPlainTextSummary(
        daysWindow: Int,
        moods: List<MoodEntry>,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        journalEntries: List<JournalEntry>,
        includeJournalExcerpts: Boolean,
        includeMoodLogs: Boolean = true,
        includeMedicationAdherence: Boolean = true,
        patientLabel: String = "",
        clinicianName: String = "",
        aiSummary: StructuredClinicalReport? = null,
        clinicalAssessments: List<ClinicalAssessment> = emptyList()
    ): String {
        val now = System.currentTimeMillis()
        val cutoffMillis = now - daysWindow * 24L * 60L * 60L * 1000L
        val filteredMoods = moods.filter { (it.createdAt?.toDate()?.time ?: now) >= cutoffMillis }
        val filteredLogs = doseLogs.filter {
            (it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: now) >= cutoffMillis
        }
        val filteredJournal = journalEntries.filter { (it.createdAt?.toDate()?.time ?: now) >= cutoffMillis }
        val scalesSummary = ClinicalScalesAnalytics.summarize(clinicalAssessments, daysWindow = daysWindow, nowMillis = now)
        val dtf = dateTimeFormatter()

        val avgMood = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.moodScore }.average() else 0.0
        val avgEnergy = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.energyLevel }.average() else 0.0
        val avgSleep = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.sleepHours }.average() else 0.0

        val takenCount = filteredLogs.count {
            it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
        }
        val adherencePct = if (filteredLogs.isNotEmpty()) (takenCount * 100.0 / filteredLogs.size) else 0.0
        val medStats = buildMedicationAdherenceStats(medications, filteredLogs)

        val topEmotions = filteredMoods.flatMap { it.emotions }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .joinToString(", ") { "${it.key} (${it.value})" }
            .ifBlank { "None recorded" }

        return buildString {
            appendLine("HARBOR MENTAL WELLNESS — CLINICAL PROGRESS REPORT")
            appendLine("Generated: ${dtf.format(Date(now))}")
            appendLine("Reporting Window: Last $daysWindow Days")
            if (patientLabel.isNotBlank()) appendLine("Patient: ${patientLabel.trim()}")
            if (clinicianName.isNotBlank()) appendLine("Prepared For: ${clinicianName.trim()}")
            appendLine("Disclaimer: Self-reported wellness tracking summary prepared for healthcare consultation.")
            appendLine()

            if (scalesSummary.hasAnyData) {
                appendLine("STANDARDIZED CLINICAL SCALES (PHQ-9 / GAD-7 / WEEKLY PULSE)")
                appendLine(
                    "- PHQ-9 (Depression): ${scalesSummary.phq9Latest?.let { "$it/27 (${scalesSummary.phq9SeverityBand})" } ?: "Not recorded"} | Change: ${ClinicalScalesAnalytics.formatDeltaLabel(scalesSummary.phq9Baseline, scalesSummary.phq9Latest)}"
                )
                appendLine(
                    "- GAD-7 (Anxiety): ${scalesSummary.gad7Latest?.let { "$it/21 (${scalesSummary.gad7SeverityBand})" } ?: "Not recorded"} | Change: ${ClinicalScalesAnalytics.formatDeltaLabel(scalesSummary.gad7Baseline, scalesSummary.gad7Latest)}"
                )
                if (scalesSummary.weeklyScreenings.isNotEmpty()) {
                    val weeklyLine = scalesSummary.weeklyScreenings.joinToString(" | ") {
                        "${it.week}: PHQ-2 ${it.phq2}/6, GAD-2 ${it.gad2}/6"
                    }
                    appendLine("- Weekly PHQ-2 / GAD-2 Trend: $weeklyLine")
                }
                appendLine("- PHQ-9 Item 9 Safety Status: ${scalesSummary.item9StatusLabel()}")
                appendLine()
            }

            if (aiSummary != null) {
                appendLine("EXECUTIVE CLINICAL SYNTHESIS (${aiSummary.reportPeriod})")
                appendLine(aiSummary.executiveSummary)
                appendLine("- Mood Trajectory: ${aiSummary.moodMetrics.moodTrend} (Avg ${String.format(Locale.US, "%.2f", aiSummary.moodMetrics.averageMoodScore)} / 5)")
                if (aiSummary.moodMetrics.highestLoggedFactors.isNotEmpty()) {
                    appendLine("- Stabilizing Factors: ${aiSummary.moodMetrics.highestLoggedFactors.joinToString(", ")}")
                }
                if (aiSummary.moodMetrics.primaryStressorsAndTriggers.isNotEmpty()) {
                    appendLine("- Primary Stressors & Triggers: ${aiSummary.moodMetrics.primaryStressorsAndTriggers.joinToString(", ")}")
                }
                appendLine("- Medication & Routine Adherence: ${String.format(Locale.US, "%.0f", aiSummary.medicationAndRoutineAdherence.adherenceRatePercentage)}% — ${aiSummary.medicationAndRoutineAdherence.adherenceNotes}")
                val copingStrategiesText = if (aiSummary.copingEngagement.mostEffectiveStrategies.isNotEmpty()) {
                    " | Most Effective: ${aiSummary.copingEngagement.mostEffectiveStrategies.joinToString(", ")}"
                } else {
                    ""
                }
                appendLine("- Coping Engagement: ${aiSummary.copingEngagement.totalExercisesCompleted} exercises completed$copingStrategiesText")
                if (aiSummary.suggestedDiscussionPoints.isNotEmpty()) {
                    appendLine("- Suggested Appointment Discussion Points:")
                    aiSummary.suggestedDiscussionPoints.forEachIndexed { idx, point ->
                        appendLine("  ${idx + 1}. $point")
                    }
                }
                appendLine()
            }

            if (includeMoodLogs) {
                appendLine("1. MOOD & SYMPTOM OVERVIEW")
                appendLine("- Check-ins recorded: ${filteredMoods.size}")
                appendLine("- Average Mood (1-5): ${String.format(Locale.US, "%.2f", avgMood)}")
                appendLine("- Average Energy (1-5): ${String.format(Locale.US, "%.2f", avgEnergy)}")
                appendLine("- Average Sleep (hrs): ${String.format(Locale.US, "%.1f", avgSleep)}")
                appendLine("- Frequent Emotions: $topEmotions")
                appendLine()
                if (filteredMoods.isNotEmpty()) {
                    appendLine("Recent Mood Logs:")
                    filteredMoods.take(25).forEach { entry ->
                        val ts = entry.createdAt?.toDate()?.let { dtf.format(it) } ?: "Recent"
                        val emo = if (entry.emotions.isEmpty()) "" else " | Emotions: ${entry.emotions.joinToString(", ")}"
                        val note = if (entry.note.isBlank()) "" else " | Note: ${entry.note}"
                        appendLine("  • [$ts] Mood ${entry.moodScore}/5, Energy ${entry.energyLevel}/5, Sleep ${entry.sleepHours}h$emo$note")
                    }
                    appendLine()
                }
            } else {
                appendLine("1. MOOD & SYMPTOM OVERVIEW")
                appendLine("- Mood logs excluded per user export selection.")
                appendLine()
            }

            if (includeMedicationAdherence) {
                appendLine("2. MEDICATIONS & DOSE ADHERENCE")
                appendLine("- Active Prescriptions Tracked: ${medications.count { it.active }}")
                medStats.forEach { row ->
                    val state = if (row.active) "Active" else "Paused"
                    val pct = row.adherencePercent?.let { "$it% adherence" } ?: "No doses logged"
                    appendLine("  • ${row.medicationName} (${row.dosage}) — ${row.schedule} [$state] | $pct (${row.takenCount} taken, ${row.lateCount} late, ${row.skippedCount} skipped)")
                }
                appendLine("- Total Logged Doses in Window: ${filteredLogs.size} (${String.format(Locale.US, "%.0f", adherencePct)}% taken/on-track)")
                filteredLogs.take(30).forEach { log ->
                    val ts = (log.loggedAt ?: log.createdAt)?.toDate()?.let { dtf.format(it) } ?: "Recent"
                    val note = if (log.notes.isBlank()) "" else " (${log.notes})"
                    appendLine("  • [$ts] ${log.medicationName} ${log.dosage}: ${log.parsedStatus().label}$note")
                }
                appendLine()
            } else {
                appendLine("2. MEDICATIONS & DOSE ADHERENCE")
                appendLine("- Medication adherence excluded per user export selection.")
                appendLine()
            }

            appendLine("3. PRIVATE JOURNAL SUMMARY")
            appendLine("- Journal Entries in Window: ${filteredJournal.size}")
            if (includeJournalExcerpts && filteredJournal.isNotEmpty()) {
                filteredJournal.take(10).forEach { j ->
                    val ts = j.createdAt?.toDate()?.let { dtf.format(it) } ?: "Recent"
                    appendLine("  • [$ts] ${j.title} (Mood: ${j.moodTag.ifBlank { "Unspecified" }})")
                    appendLine("    ${j.body.take(260)}")
                }
            } else {
                appendLine("- Journal text redacted per user privacy selection.")
            }
        }
    }

    /**
     * Backward-compatible convenience overload returning a [Result] of the FileProvider [Uri].
     */
    fun generateClinicalPdf(
        context: Context,
        daysWindow: Int,
        moods: List<MoodEntry>,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        journalEntries: List<JournalEntry>,
        includeJournalExcerpts: Boolean
    ): Result<Uri> {
        return generateClinicalPdfReport(
            context = context,
            options = PdfReportOptions(
                daysWindow = daysWindow,
                includeMoodLogs = true,
                includeMedicationAdherence = true,
                includeJournalExcerpts = includeJournalExcerpts
            ),
            moods = moods,
            medications = medications,
            doseLogs = doseLogs,
            journalEntries = journalEntries
        ).map { it.uri }
    }

    /**
     * Generates a structured, multi-page clinician PDF report containing mood trends,
     * mood logs, medication adherence breakdown, and optional journal excerpts.
     * Saved strictly inside private `cacheDir/reports/` and exposed via a scoped FileProvider URI.
     */
    fun generateClinicalPdfReport(
        context: Context,
        options: PdfReportOptions,
        moods: List<MoodEntry>,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        journalEntries: List<JournalEntry>,
        aiSummary: StructuredClinicalReport? = null,
        clinicalAssessments: List<ClinicalAssessment> = emptyList()
    ): Result<GeneratedPdfReport> {
        val document = PdfDocument()
        return try {
            val now = System.currentTimeMillis()
            val cutoffMillis = now - options.daysWindow * 24L * 60L * 60L * 1000L
            val filteredMoods = moods
                .filter { (it.createdAt?.toDate()?.time ?: now) >= cutoffMillis }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: now }
            val filteredLogs = doseLogs
                .filter { (it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: now) >= cutoffMillis }
                .sortedByDescending { it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: now }
            val filteredJournal = journalEntries
                .filter { (it.createdAt?.toDate()?.time ?: now) >= cutoffMillis }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: now }
            val scalesSummary = ClinicalScalesAnalytics.summarize(
                assessments = clinicalAssessments,
                daysWindow = options.daysWindow,
                nowMillis = now
            )

            val takenOrLate = filteredLogs.count {
                it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
            }
            val adherencePct = if (filteredLogs.isNotEmpty()) {
                ((takenOrLate * 100.0) / filteredLogs.size).roundToInt()
            } else {
                null
            }

            val writer = ClinicalPdfWriter(document = document, nowMillis = now, options = options)
            writer.renderReport(
                filteredMoods = filteredMoods,
                medications = medications,
                filteredLogs = filteredLogs,
                filteredJournal = filteredJournal,
                adherencePct = adherencePct,
                takenOrLateCount = takenOrLate,
                aiSummary = aiSummary,
                scalesSummary = scalesSummary
            )
            val totalPages = writer.finish()

            val reportsDir = File(context.cacheDir, REPORTS_DIR_NAME).apply { mkdirs() }
            pruneStaleReports(reportsDir, now)

            val fileName = "harbor_clinical_report_${options.daysWindow}d_${fileDateFormatter().format(Date(now))}.pdf"
            val pdfFile = File(reportsDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }

            val uri = createScopedReportUri(context, pdfFile)

            Result.success(
                GeneratedPdfReport(
                    uri = uri,
                    fileName = fileName,
                    fileSizeBytes = pdfFile.length(),
                    pageCount = totalPages,
                    moodLogCount = if (options.includeMoodLogs) filteredMoods.size else 0,
                    doseLogCount = if (options.includeMedicationAdherence) filteredLogs.size else 0,
                    adherencePercent = if (options.includeMedicationAdherence) adherencePct else null
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { document.close() }
        }
    }

    internal fun createScopedReportUri(context: Context, pdfFile: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
    }

    /**
     * Builds a hardened Android share intent using a FileProvider URI, ClipData attachment,
     * and temporary read-only URI permission grant (`FLAG_GRANT_READ_URI_PERMISSION`).
     */
    fun buildSharePdfIntent(
        pdfUri: Uri,
        daysWindow: Int = 30,
        clinicianName: String = ""
    ): Intent {
        val recipientPrefix = if (clinicianName.isNotBlank()) "Prepared for ${clinicianName.trim()}. " else ""
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            putExtra(Intent.EXTRA_SUBJECT, "Harbor Clinical Wellness Report (Last $daysWindow Days)")
            putExtra(
                Intent.EXTRA_TEXT,
                "${recipientPrefix}Attached is a self-reported mood and medication adherence progress summary generated from Harbor."
            )
            clipData = ClipData.newRawUri("Harbor Clinical PDF Report", pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildViewPdfIntent(pdfUri: Uri): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(pdfUri, "application/pdf")
            clipData = ClipData.newRawUri("Harbor Clinical PDF Report", pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun sharePdfReport(
        context: Context,
        pdfUri: Uri,
        daysWindow: Int = 30,
        clinicianName: String = ""
    ) {
        val shareIntent = buildSharePdfIntent(pdfUri, daysWindow, clinicianName)
        val chooser = Intent.createChooser(shareIntent, "Share Clinical PDF with Clinician").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun openPdfPreview(context: Context, pdfUri: Uri): Boolean {
        val viewIntent = buildViewPdfIntent(pdfUri)
        return try {
            context.startActivity(Intent.createChooser(viewIntent, "Open Clinical PDF Report"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareTextReport(context: Context, summaryText: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Harbor Clinical Wellness Summary")
            putExtra(Intent.EXTRA_TEXT, summaryText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Wellness Summary"))
    }

    /**
     * Deletes all locally cached PDF reports from private app cache for user privacy.
     */
    fun clearCachedReports(context: Context): Int {
        val reportsDir = File(context.cacheDir, REPORTS_DIR_NAME)
        if (!reportsDir.exists()) return 0
        var deleted = 0
        reportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) deleted++
        }
        return deleted
    }

    private fun pruneStaleReports(reportsDir: File, nowMillis: Long) {
        reportsDir.listFiles()?.forEach { file ->
            if (file.isFile && (nowMillis - file.lastModified()) > STALE_REPORT_MAX_AGE_MS) {
                file.delete()
            }
        }
    }

    private class ClinicalPdfWriter(
        private val document: PdfDocument,
        private val nowMillis: Long,
        private val options: PdfReportOptions
    ) {
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var pageNumber = 0
        private var y = 0f

        private val dtf = dateTimeFormatter()
        private val shortDtf = shortDateFormatter()
        private val axisDtf = axisDateFormatter()

        private val paintBannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary }
        private val paintBannerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintBannerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 9.5f
        }
        private val paintSectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintCardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorCardBg }
        private val paintHeaderTint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimaryLight }
        private val paintRowAlt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorRowAlt }
        private val paintDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDivider
            strokeWidth = 0.8f
        }
        private val paintKpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintKpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintKpiSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8f
        }
        private val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 9f
        }
        private val paintBodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInk
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8.5f
        }
        private val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8f
        }

        fun renderReport(
            filteredMoods: List<MoodEntry>,
            medications: List<Medication>,
            filteredLogs: List<DoseLog>,
            filteredJournal: List<JournalEntry>,
            adherencePct: Int?,
            takenOrLateCount: Int,
            aiSummary: StructuredClinicalReport? = null,
            scalesSummary: ClinicalScalesSummary? = null
        ) {
            startNewPage(isFirstPage = true)
            drawHeaderBanner()
            drawKpiRow(
                filteredMoods = filteredMoods,
                filteredLogs = filteredLogs,
                adherencePct = adherencePct,
                takenOrLateCount = takenOrLateCount
            )

            if (scalesSummary != null && scalesSummary.hasAnyData) {
                drawClinicalScalesSection(scalesSummary)
            }

            if (aiSummary != null) {
                drawAiClinicalSynthesisSection(aiSummary)
            }

            if (options.includeMoodLogs) {
                drawMoodTrendChartSection(filteredMoods)
                drawMoodLogsTable(filteredMoods)
            }

            if (options.includeMedicationAdherence) {
                drawMedicationAdherenceSection(medications, filteredLogs, adherencePct, takenOrLateCount)
            }

            drawJournalSection(filteredJournal)
        }

        private fun drawClinicalScalesSection(scales: ClinicalScalesSummary) {
            drawSectionHeader(
                title = "Standardized Clinical Scales (PHQ-9 & GAD-7)",
                subtitle = "Item 9 Safety Status: ${scales.item9StatusLabel()}"
            )

            val boxH = 54f
            ensureSpace(boxH + 12f)
            val gap = 10f
            val halfW = (CONTENT_WIDTH - gap) / 2f

            val phqRect = RectF(MARGIN_H, y, MARGIN_H + halfW, y + boxH)
            canvas.drawRoundRect(phqRect, 6f, 6f, paintCardBg)
            canvas.drawText("PHQ-9 (DEPRESSION)", MARGIN_H + 10f, y + 15f, paintKpiLabel)
            canvas.drawText(
                scales.phq9Latest?.let { "$it / 27  (${scales.phq9SeverityBand})" } ?: "Not recorded",
                MARGIN_H + 10f,
                y + 33f,
                paintBodyBold
            )
            canvas.drawText(
                ClinicalScalesAnalytics.formatDeltaLabel(scales.phq9Baseline, scales.phq9Latest),
                MARGIN_H + 10f,
                y + 46f,
                paintKpiSub
            )

            val gadLeft = MARGIN_H + halfW + gap
            val gadRect = RectF(gadLeft, y, gadLeft + halfW, y + boxH)
            canvas.drawRoundRect(gadRect, 6f, 6f, paintCardBg)
            canvas.drawText("GAD-7 (ANXIETY)", gadLeft + 10f, y + 15f, paintKpiLabel)
            canvas.drawText(
                scales.gad7Latest?.let { "$it / 21  (${scales.gad7SeverityBand})" } ?: "Not recorded",
                gadLeft + 10f,
                y + 33f,
                paintBodyBold
            )
            canvas.drawText(
                ClinicalScalesAnalytics.formatDeltaLabel(scales.gad7Baseline, scales.gad7Latest),
                gadLeft + 10f,
                y + 46f,
                paintKpiSub
            )
            y += boxH + 10f

            if (scales.weeklyScreenings.isNotEmpty()) {
                val weeklyText = "Weekly PHQ-2 / GAD-2 Trend: " + scales.weeklyScreenings.joinToString("  •  ") {
                    "${it.week}: PHQ-2 ${it.phq2}/6, GAD-2 ${it.gad2}/6"
                }
                val wrapped = wrapText(weeklyText, paintBody, CONTENT_WIDTH, maxLines = 3)
                ensureSpace(wrapped.size * 12f + 10f)
                wrapped.forEach { line ->
                    canvas.drawText(line, MARGIN_H, y + 9f, paintBody)
                    y += 12f
                }
                y += 8f
            }
        }

        private fun drawAiClinicalSynthesisSection(aiSummary: StructuredClinicalReport) {
            drawSectionHeader(
                title = "AI Clinical Progress Synthesis",
                subtitle = "Period: ${aiSummary.reportPeriod}  •  Trend: ${aiSummary.moodMetrics.moodTrend}  •  Coping Exercises: ${aiSummary.copingEngagement.totalExercisesCompleted}"
            )

            val summaryLines = wrapText(aiSummary.executiveSummary, paintBody, CONTENT_WIDTH - 16f, maxLines = 6)
            val summaryBoxH = 20f + summaryLines.size * 12f + 10f
            ensureSpace(summaryBoxH + 8f)
            canvas.drawRoundRect(RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + summaryBoxH), 6f, 6f, paintCardBg)
            canvas.drawText("Executive Summary", MARGIN_H + 8f, y + 14f, paintBodyBold)
            summaryLines.forEachIndexed { idx, line ->
                canvas.drawText(line, MARGIN_H + 8f, y + 28f + idx * 12f, paintBody)
            }
            y += summaryBoxH + 8f

            val details = buildList {
                if (aiSummary.moodMetrics.highestLoggedFactors.isNotEmpty()) {
                    add("Stabilizing Factors: ${aiSummary.moodMetrics.highestLoggedFactors.joinToString(", ")}")
                }
                if (aiSummary.moodMetrics.primaryStressorsAndTriggers.isNotEmpty()) {
                    add("Primary Stressors & Triggers: ${aiSummary.moodMetrics.primaryStressorsAndTriggers.joinToString(", ")}")
                }
                add("Routine & Medication Notes (${String.format(Locale.US, "%.0f", aiSummary.medicationAndRoutineAdherence.adherenceRatePercentage)}%): ${aiSummary.medicationAndRoutineAdherence.adherenceNotes}")
                val strategies = aiSummary.copingEngagement.mostEffectiveStrategies.joinToString(", ").ifBlank { "None logged yet" }
                add("Coping Engagement (${aiSummary.copingEngagement.totalExercisesCompleted} completed): $strategies")
            }

            details.forEach { line ->
                val wrapped = wrapText(line, paintBody, CONTENT_WIDTH, maxLines = 3)
                ensureSpace(wrapped.size * 12f + 4f)
                wrapped.forEach { w ->
                    canvas.drawText(w, MARGIN_H, y + 9f, paintBody)
                    y += 12f
                }
                y += 3f
            }

            if (aiSummary.suggestedDiscussionPoints.isNotEmpty()) {
                ensureSpace(24f)
                y += 4f
                canvas.drawText("Suggested Clinician Discussion Points", MARGIN_H, y + 9f, paintBodyBold)
                y += 15f
                aiSummary.suggestedDiscussionPoints.forEachIndexed { idx, point ->
                    val wrapped = wrapText("${idx + 1}. $point", paintBody, CONTENT_WIDTH - 8f, maxLines = 3)
                    ensureSpace(wrapped.size * 12f + 4f)
                    wrapped.forEach { w ->
                        canvas.drawText(w, MARGIN_H + 6f, y + 9f, paintBody)
                        y += 12f
                    }
                    y += 2f
                }
            }
            y += 12f
        }

        fun finish(): Int {
            finishCurrentPage()
            return pageNumber
        }

        private fun startNewPage(isFirstPage: Boolean) {
            finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas

            if (isFirstPage) {
                y = 32f
            } else {
                // Compact continuation header on subsequent pages
                canvas.drawText(
                    "Harbor Clinical Wellness Report — Last ${options.daysWindow} Days (Continued)",
                    MARGIN_H,
                    34f,
                    paintMuted
                )
                canvas.drawLine(MARGIN_H, 42f, PAGE_WIDTH - MARGIN_H, 42f, paintDivider)
                y = 58f
            }
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val footerY = PAGE_HEIGHT - 22f
            canvas.drawLine(MARGIN_H, footerY - 12f, PAGE_WIDTH - MARGIN_H, footerY - 12f, paintDivider)
            canvas.drawText(
                "CONFIDENTIAL • Self-reported patient wellness log generated by Harbor (not a clinical diagnosis)",
                MARGIN_H,
                footerY,
                paintFooter
            )
            val pageText = "Page $pageNumber"
            val textW = paintFooter.measureText(pageText)
            canvas.drawText(pageText, PAGE_WIDTH - MARGIN_H - textW, footerY, paintFooter)
            document.finishPage(page)
            currentPage = null
        }

        private fun ensureSpace(requiredHeight: Float) {
            if (y + requiredHeight > PAGE_HEIGHT - FOOTER_RESERVED) {
                startNewPage(isFirstPage = false)
            }
        }

        private fun drawHeaderBanner() {
            val hasCustomMeta = options.patientLabel.isNotBlank() || options.clinicianName.isNotBlank()
            val bannerHeight = if (hasCustomMeta) 84f else 68f
            val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + bannerHeight)
            canvas.drawRoundRect(rect, 10f, 10f, paintBannerBg)

            canvas.drawText("Harbor Clinical Progress Report", MARGIN_H + 16f, y + 26f, paintBannerTitle)
            canvas.drawText(
                "Timeframe: Last ${options.daysWindow} Days   •   Generated: ${dtf.format(Date(nowMillis))}",
                MARGIN_H + 16f,
                y + 44f,
                paintBannerSub
            )
            if (hasCustomMeta) {
                val metaParts = buildList {
                    if (options.patientLabel.isNotBlank()) add("Patient: ${options.patientLabel.trim()}")
                    if (options.clinicianName.isNotBlank()) add("Clinician: ${options.clinicianName.trim()}")
                }.joinToString("   •   ")
                canvas.drawText(metaParts, MARGIN_H + 16f, y + 60f, paintBannerSub)
                canvas.drawText(
                    "Prepared for healthcare consultation • Securely exported via Android FileProvider",
                    MARGIN_H + 16f,
                    y + 74f,
                    paintBannerSub
                )
            } else {
                canvas.drawText(
                    "Prepared for healthcare consultation • Securely exported via Android FileProvider",
                    MARGIN_H + 16f,
                    y + 58f,
                    paintBannerSub
                )
            }
            y += bannerHeight + 16f
        }

        private fun drawKpiRow(
            filteredMoods: List<MoodEntry>,
            filteredLogs: List<DoseLog>,
            adherencePct: Int?,
            takenOrLateCount: Int
        ) {
            val cardHeight = 58f
            ensureSpace(cardHeight + 16f)

            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * 3) / 4f
            val avgMood = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.moodScore }.average() else null
            val avgEnergy = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.energyLevel }.average() else null
            val avgSleep = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.sleepHours }.average() else null

            val cards = listOf(
                Triple(
                    "AVG MOOD",
                    avgMood?.let { String.format(Locale.US, "%.1f / 5", it) } ?: "—",
                    "${filteredMoods.size} check-ins"
                ),
                Triple(
                    "AVG ENERGY",
                    avgEnergy?.let { String.format(Locale.US, "%.1f / 5", it) } ?: "—",
                    "Self-rated scale"
                ),
                Triple(
                    "AVG SLEEP",
                    avgSleep?.let { String.format(Locale.US, "%.1f hrs", it) } ?: "—",
                    "Per night logged"
                ),
                Triple(
                    "MED ADHERENCE",
                    adherencePct?.let { "$it%" } ?: "—",
                    if (filteredLogs.isNotEmpty()) "$takenOrLateCount/${filteredLogs.size} on-track" else "No doses logged"
                )
            )

            cards.forEachIndexed { idx, (label, value, sub) ->
                val left = MARGIN_H + idx * (cardW + gap)
                val rect = RectF(left, y, left + cardW, y + cardHeight)
                canvas.drawRoundRect(rect, 8f, 8f, paintCardBg)
                canvas.drawText(label, left + 10f, y + 16f, paintKpiLabel)
                canvas.drawText(value, left + 10f, y + 36f, paintKpiValue)
                canvas.drawText(sub, left + 10f, y + 50f, paintKpiSub)
            }

            y += cardHeight + 18f
        }

        private fun drawSectionHeader(title: String, subtitle: String? = null) {
            ensureSpace(if (subtitle != null) 38f else 26f)
            canvas.drawText(title, MARGIN_H, y, paintSectionTitle)
            y += 6f
            canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paintDivider)
            y += 12f
            if (subtitle != null) {
                canvas.drawText(subtitle, MARGIN_H, y, paintMuted)
                y += 14f
            }
        }

        private fun drawMoodTrendChartSection(filteredMoods: List<MoodEntry>) {
            val topEmotions = filteredMoods.flatMap { it.emotions }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .joinToString(", ") { "${it.key} (${it.value})" }
                .ifBlank { "No emotion tags logged" }

            drawSectionHeader(
                title = "1. Mood & Energy Trajectory",
                subtitle = "Frequent emotions: $topEmotions"
            )

            val chronological = filteredMoods.reversed().takeLast(30)
            if (chronological.isEmpty()) {
                ensureSpace(22f)
                canvas.drawText("No mood check-ins recorded in the last ${options.daysWindow} days.", MARGIN_H, y, paintMuted)
                y += 20f
                return
            }

            val boxHeight = 136f
            ensureSpace(boxHeight + 16f)

            val boxRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + boxHeight)
            canvas.drawRoundRect(boxRect, 8f, 8f, paintCardBg)

            // Legend inside top of chart card
            val legendY = y + 15f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            dotPaint.color = colorPrimary
            canvas.drawCircle(MARGIN_H + 16f, legendY - 3f, 3.5f, dotPaint)
            canvas.drawText("Mood (1–5)", MARGIN_H + 24f, legendY, paintKpiSub)

            dotPaint.color = colorAccent
            canvas.drawCircle(MARGIN_H + 90f, legendY - 3f, 3.5f, dotPaint)
            canvas.drawText("Energy (1–5)", MARGIN_H + 98f, legendY, paintKpiSub)

            val chartLeft = MARGIN_H + 28f
            val chartRight = PAGE_WIDTH - MARGIN_H - 16f
            val chartTop = y + 26f
            val chartBottom = y + boxHeight - 24f
            val chartW = (chartRight - chartLeft).coerceAtLeast(1f)
            val chartH = (chartBottom - chartTop).coerceAtLeast(1f)

            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDivider
                strokeWidth = 0.7f
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            }
            val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 7.5f
            }

            for (score in 1..5) {
                val gy = chartBottom - ((score - 1) / 4f) * chartH
                canvas.drawLine(chartLeft, gy, chartRight, gy, gridPaint)
                canvas.drawText("$score", MARGIN_H + 12f, gy + 3f, axisPaint)
            }

            fun xAt(index: Int): Float = if (chronological.size == 1) {
                chartLeft + chartW / 2f
            } else {
                chartLeft + (index.toFloat() / (chronological.size - 1)) * chartW
            }

            fun yAt(score: Float): Float {
                val clamped = score.coerceIn(1f, 5f)
                return chartBottom - ((clamped - 1f) / 4f) * chartH
            }

            if (chronological.size >= 2) {
                // Shaded gradient under mood line
                val areaPath = Path().apply {
                    moveTo(xAt(0), chartBottom)
                    chronological.forEachIndexed { idx, entry ->
                        lineTo(xAt(idx), yAt(entry.moodScore.toFloat()))
                    }
                    lineTo(xAt(chronological.lastIndex), chartBottom)
                    close()
                }
                val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, chartTop, 0f, chartBottom,
                        Color.argb(65, 31, 78, 70),
                        Color.argb(5, 31, 78, 70),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(areaPath, areaPaint)

                val energyPath = Path().apply {
                    chronological.forEachIndexed { idx, entry ->
                        val px = xAt(idx)
                        val py = yAt(entry.energyLevel.toFloat())
                        if (idx == 0) moveTo(px, py) else lineTo(px, py)
                    }
                }
                val energyStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorAccent
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(energyPath, energyStroke)

                val moodPath = Path().apply {
                    chronological.forEachIndexed { idx, entry ->
                        val px = xAt(idx)
                        val py = yAt(entry.moodScore.toFloat())
                        if (idx == 0) moveTo(px, py) else lineTo(px, py)
                    }
                }
                val moodStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimary
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(moodPath, moodStroke)
            }

            // Data point markers
            val pointWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            chronological.forEachIndexed { idx, entry ->
                val px = xAt(idx)
                dotPaint.color = colorAccent
                canvas.drawCircle(px, yAt(entry.energyLevel.toFloat()), 2.4f, dotPaint)
                dotPaint.color = colorPrimary
                canvas.drawCircle(px, yAt(entry.moodScore.toFloat()), 3.4f, dotPaint)
                canvas.drawCircle(px, yAt(entry.moodScore.toFloat()), 1.4f, pointWhite)
            }

            // Start & End date labels along X-axis
            val firstLabel = chronological.first().createdAt?.toDate()?.let { axisDtf.format(it) } ?: "Start"
            val lastLabel = chronological.last().createdAt?.toDate()?.let { axisDtf.format(it) } ?: "Today"
            val labelY = y + boxHeight - 8f
            canvas.drawText(firstLabel, chartLeft, labelY, axisPaint)
            val endW = axisPaint.measureText(lastLabel)
            canvas.drawText(lastLabel, chartRight - endW, labelY, axisPaint)

            y += boxHeight + 16f
        }

        private fun drawMoodLogsTable(filteredMoods: List<MoodEntry>) {
            if (filteredMoods.isEmpty()) return

            ensureSpace(46f)
            canvas.drawText("Mood Check-In Log (Most Recent ${filteredMoods.take(30).size})", MARGIN_H, y, paintBodyBold)
            y += 10f

            val colDate = MARGIN_H + 6f
            val colMood = MARGIN_H + 108f
            val colEnergy = MARGIN_H + 152f
            val colSleep = MARGIN_H + 196f
            val colDetails = MARGIN_H + 242f
            val detailsMaxW = (PAGE_WIDTH - MARGIN_H - 6f) - colDetails

            fun drawMoodTableHeader() {
                canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 18f, paintHeaderTint)
                canvas.drawText("DATE / TIME", colDate, y + 12.5f, paintTableHeader)
                canvas.drawText("MOOD", colMood, y + 12.5f, paintTableHeader)
                canvas.drawText("ENERGY", colEnergy, y + 12.5f, paintTableHeader)
                canvas.drawText("SLEEP", colSleep, y + 12.5f, paintTableHeader)
                canvas.drawText("EMOTIONS & NOTES", colDetails, y + 12.5f, paintTableHeader)
                y += 18f
            }

            drawMoodTableHeader()

            filteredMoods.take(30).forEachIndexed { idx, entry ->
                val detailParts = buildList {
                    if (entry.emotions.isNotEmpty()) add(entry.emotions.joinToString(", "))
                    if (entry.note.isNotBlank()) add(entry.note.trim())
                }.joinToString(" — ").ifBlank { "—" }

                val wrappedDetail = wrapText(detailParts, paintBody, detailsMaxW, maxLines = 3)
                val rowHeight = (wrappedDetail.size * 11.5f + 8f).coerceAtLeast(18f)

                if (y + rowHeight > PAGE_HEIGHT - FOOTER_RESERVED) {
                    startNewPage(isFirstPage = false)
                    drawMoodTableHeader()
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, paintRowAlt)
                }

                val dateText = entry.createdAt?.toDate()?.let { shortDtf.format(it) } ?: "Recent"
                val textBaseY = y + 12f
                canvas.drawText(dateText, colDate, textBaseY, paintBody)
                canvas.drawText("${entry.moodScore}/5", colMood, textBaseY, paintBodyBold)
                canvas.drawText("${entry.energyLevel}/5", colEnergy, textBaseY, paintBody)
                canvas.drawText("${String.format(Locale.US, "%.1f", entry.sleepHours)}h", colSleep, textBaseY, paintBody)

                wrappedDetail.forEachIndexed { lineIdx, line ->
                    canvas.drawText(line, colDetails, textBaseY + lineIdx * 11.5f, paintBody)
                }

                y += rowHeight
                canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paintDivider)
            }

            y += 16f
        }

        private fun drawMedicationAdherenceSection(
            medications: List<Medication>,
            filteredLogs: List<DoseLog>,
            adherencePct: Int?,
            takenOrLateCount: Int
        ) {
            val summarySub = if (filteredLogs.isNotEmpty() && adherencePct != null) {
                "Overall adherence: $adherencePct% ($takenOrLateCount of ${filteredLogs.size} logged doses taken or on-track)"
            } else {
                "Active medications tracked: ${medications.count { it.active }} • No dose logs in this window"
            }

            drawSectionHeader(
                title = "2. Medication Schedule & Dose Adherence",
                subtitle = summarySub
            )

            val medStats = buildMedicationAdherenceStats(medications, filteredLogs)
            if (medStats.isEmpty()) {
                ensureSpace(22f)
                canvas.drawText("No medications or dose adherence logs recorded.", MARGIN_H, y, paintMuted)
                y += 18f
                return
            }

            // Per-medication adherence summary table
            val colMed = MARGIN_H + 6f
            val colSched = MARGIN_H + 175f
            val colStatus = MARGIN_H + 315f
            val colAdh = MARGIN_H + 375f
            val colBreakdown = MARGIN_H + 432f

            fun drawMedSummaryHeader() {
                canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 18f, paintHeaderTint)
                canvas.drawText("MEDICATION", colMed, y + 12.5f, paintTableHeader)
                canvas.drawText("SCHEDULE", colSched, y + 12.5f, paintTableHeader)
                canvas.drawText("STATUS", colStatus, y + 12.5f, paintTableHeader)
                canvas.drawText("ADHERENCE", colAdh, y + 12.5f, paintTableHeader)
                canvas.drawText("T / L / S", colBreakdown, y + 12.5f, paintTableHeader)
                y += 18f
            }

            ensureSpace(44f)
            drawMedSummaryHeader()

            medStats.forEachIndexed { idx, row ->
                val rowHeight = 20f
                if (y + rowHeight > PAGE_HEIGHT - FOOTER_RESERVED) {
                    startNewPage(isFirstPage = false)
                    drawMedSummaryHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, paintRowAlt)
                }

                val nameLabel = ellipsize(
                    if (row.dosage.isNotBlank()) "${row.medicationName} (${row.dosage})" else row.medicationName,
                    paintBodyBold,
                    162f
                )
                val schedLabel = ellipsize(row.schedule, paintBody, 134f)
                val adhText = row.adherencePercent?.let { "$it%" } ?: "—"
                val adhPaint = Paint(paintBodyBold).apply {
                    color = when {
                        row.adherencePercent == null -> colorMuted
                        row.adherencePercent!! >= 80 -> colorSuccess
                        row.adherencePercent!! >= 50 -> colorWarn
                        else -> colorDanger
                    }
                }

                val baseY = y + 13f
                canvas.drawText(nameLabel, colMed, baseY, paintBodyBold)
                canvas.drawText(schedLabel, colSched, baseY, paintBody)
                canvas.drawText(if (row.active) "Active" else "Paused", colStatus, baseY, paintMuted)
                canvas.drawText(adhText, colAdh, baseY, adhPaint)
                canvas.drawText("${row.takenCount} / ${row.lateCount} / ${row.skippedCount}", colBreakdown, baseY, paintBody)

                y += rowHeight
                canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paintDivider)
            }
            y += 6f
            canvas.drawText("T = Taken on time   •   L = Taken late   •   S = Skipped", MARGIN_H, y + 6f, paintKpiSub)
            y += 18f

            // Chronological Dose History table
            if (filteredLogs.isNotEmpty()) {
                ensureSpace(44f)
                canvas.drawText("Recent Dose History (Most Recent ${filteredLogs.take(35).size})", MARGIN_H, y, paintBodyBold)
                y += 10f

                val dColDate = MARGIN_H + 6f
                val dColMed = MARGIN_H + 112f
                val dColSched = MARGIN_H + 265f
                val dColStatus = MARGIN_H + 340f
                val dColNotes = MARGIN_H + 408f
                val notesMaxW = (PAGE_WIDTH - MARGIN_H - 6f) - dColNotes

                fun drawDoseHistoryHeader() {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 18f, paintHeaderTint)
                    canvas.drawText("LOGGED AT", dColDate, y + 12.5f, paintTableHeader)
                    canvas.drawText("MEDICATION", dColMed, y + 12.5f, paintTableHeader)
                    canvas.drawText("SCHEDULED", dColSched, y + 12.5f, paintTableHeader)
                    canvas.drawText("STATUS", dColStatus, y + 12.5f, paintTableHeader)
                    canvas.drawText("NOTES", dColNotes, y + 12.5f, paintTableHeader)
                    y += 18f
                }

                drawDoseHistoryHeader()

                filteredLogs.take(35).forEachIndexed { idx, log ->
                    val status = log.parsedStatus()
                    val notesWrapped = wrapText(log.notes.trim().ifBlank { "—" }, paintBody, notesMaxW, maxLines = 2)
                    val rowHeight = (notesWrapped.size * 11.5f + 7f).coerceAtLeast(18f)

                    if (y + rowHeight > PAGE_HEIGHT - FOOTER_RESERVED) {
                        startNewPage(isFirstPage = false)
                        drawDoseHistoryHeader()
                    }
                    if (idx % 2 == 1) {
                        canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, paintRowAlt)
                    }

                    val ts = (log.loggedAt ?: log.createdAt)?.toDate()?.let { shortDtf.format(it) } ?: "Recent"
                    val medText = ellipsize(
                        if (log.dosage.isNotBlank()) "${log.medicationName} ${log.dosage}" else log.medicationName,
                        paintBody,
                        146f
                    )
                    val statusPaint = Paint(paintBodyBold).apply {
                        color = when (status) {
                            DoseStatus.TAKEN -> colorSuccess
                            DoseStatus.LATE -> colorWarn
                            DoseStatus.SKIPPED -> colorDanger
                        }
                    }

                    val baseY = y + 12f
                    canvas.drawText(ts, dColDate, baseY, paintBody)
                    canvas.drawText(medText, dColMed, baseY, paintBody)
                    canvas.drawText(log.scheduledTime.ifBlank { "—" }, dColSched, baseY, paintMuted)
                    canvas.drawText(status.label, dColStatus, baseY, statusPaint)
                    notesWrapped.forEachIndexed { lineIdx, line ->
                        canvas.drawText(line, dColNotes, baseY + lineIdx * 11.5f, paintBody)
                    }

                    y += rowHeight
                    canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paintDivider)
                }
                y += 16f
            }
        }

        private fun drawJournalSection(filteredJournal: List<JournalEntry>) {
            drawSectionHeader(
                title = "3. Private Journal Summary",
                subtitle = "Entries recorded in window: ${filteredJournal.size}"
            )

            if (!options.includeJournalExcerpts) {
                ensureSpace(22f)
                canvas.drawText(
                    "Private journal contents redacted per user privacy controls.",
                    MARGIN_H,
                    y,
                    paintMuted
                )
                y += 18f
                return
            }

            if (filteredJournal.isEmpty()) {
                ensureSpace(22f)
                canvas.drawText("No journal entries recorded in this reporting window.", MARGIN_H, y, paintMuted)
                y += 18f
                return
            }

            filteredJournal.take(10).forEach { entry ->
                val ts = entry.createdAt?.toDate()?.let { dtf.format(it) } ?: "Recent"
                val header = "$ts  •  ${entry.title.ifBlank { "Untitled Reflection" }}" +
                    if (entry.moodTag.isNotBlank()) " (${entry.moodTag})" else ""
                val bodyLines = wrapText(entry.body.take(360), paintBody, CONTENT_WIDTH - 16f, maxLines = 6)
                val blockHeight = 20f + bodyLines.size * 12f + 10f

                ensureSpace(blockHeight + 6f)
                val cardRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + blockHeight)
                canvas.drawRoundRect(cardRect, 6f, 6f, paintCardBg)

                canvas.drawText(ellipsize(header, paintBodyBold, CONTENT_WIDTH - 16f), MARGIN_H + 8f, y + 14f, paintBodyBold)
                bodyLines.forEachIndexed { idx, line ->
                    canvas.drawText(line, MARGIN_H + 8f, y + 28f + idx * 12f, paintBody)
                }
                y += blockHeight + 8f
            }
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
            val cleaned = text.replace('\n', ' ').trim()
            if (cleaned.isEmpty()) return listOf("—")
            val result = mutableListOf<String>()
            var remaining = cleaned
            while (remaining.isNotEmpty() && result.size < maxLines) {
                val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                if (count >= remaining.length) {
                    result.add(remaining)
                    break
                }
                // Try breaking neatly on whitespace if available
                val splitAt = remaining.lastIndexOf(' ', count - 1)
                val breakIdx = if (splitAt > count / 2) splitAt else count
                val isLastAllowed = result.size == maxLines - 1
                if (isLastAllowed) {
                    result.add(ellipsize(remaining, paint, maxWidth))
                    break
                } else {
                    result.add(remaining.substring(0, breakIdx).trimEnd())
                    remaining = remaining.substring(breakIdx).trimStart()
                }
            }
            return result
        }

        private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            val count = paint.breakText(text, true, (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(1f), null)
                .coerceAtLeast(1)
            return text.substring(0, count).trimEnd() + ellipsis
        }
    }
}
