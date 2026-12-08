package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GeneratedPdfReport
import com.example.data.PdfReportOptions
import com.example.data.ReportExporter
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalScalesAnalytics
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.MoodTrendRange
import com.example.model.StructuredClinicalReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalReportsScreen(
    moods: List<MoodEntry>,
    medications: List<Medication>,
    doseLogs: List<DoseLog>,
    journalEntries: List<JournalEntry>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    clinicalAssessments: List<ClinicalAssessment> = emptyList(),
    structuredClinicalReport: StructuredClinicalReport? = null,
    isGeneratingClinicalReport: Boolean = false,
    clinicalReportStatusHint: String? = null,
    clinicalReportError: String? = null,
    onGenerateClinicalReport: (daysWindow: Int, includeJournalThemes: Boolean) -> Unit = { _, _ -> },
    onOpenClinicalCheckIns: () -> Unit = {},
    onOpenSafetyPathway: () -> Unit = {},
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var daysWindow by remember { mutableIntStateOf(30) }
    var includeMoodLogs by remember { mutableStateOf(true) }
    var includeMedicationAdherence by remember { mutableStateOf(true) }
    var includeJournal by remember { mutableStateOf(false) }
    var includeJournalThemesForAi by remember { mutableStateOf(false) }
    var patientLabel by remember { mutableStateOf("") }
    var clinicianName by remember { mutableStateOf("") }

    var isGeneratingPdf by remember { mutableStateOf(false) }
    var generatedReport by remember { mutableStateOf<GeneratedPdfReport?>(null) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    val filteredMoods = remember(moods, daysWindow) {
        val cutoff = System.currentTimeMillis() - daysWindow * 24L * 60L * 60L * 1000L
        moods.filter { (it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= cutoff }
    }
    val filteredDoseLogs = remember(doseLogs, daysWindow) {
        val cutoff = System.currentTimeMillis() - daysWindow * 24L * 60L * 60L * 1000L
        doseLogs.filter {
            (it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= cutoff
        }
    }
    val takenCount = filteredDoseLogs.count {
        it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
    }
    val medicationStats = remember(medications, filteredDoseLogs) {
        ReportExporter.buildMedicationAdherenceStats(medications, filteredDoseLogs)
    }
    val clinicalScalesSummary = remember(clinicalAssessments, daysWindow) {
        ClinicalScalesAnalytics.summarize(clinicalAssessments, daysWindow = daysWindow)
    }

    val summaryPreview = remember(
        daysWindow,
        moods,
        medications,
        doseLogs,
        journalEntries,
        clinicalAssessments,
        includeMoodLogs,
        includeMedicationAdherence,
        includeJournal,
        patientLabel,
        clinicianName,
        structuredClinicalReport
    ) {
        ReportExporter.buildPlainTextSummary(
            daysWindow = daysWindow,
            moods = moods,
            medications = medications,
            doseLogs = doseLogs,
            journalEntries = journalEntries,
            includeJournalExcerpts = includeJournal,
            includeMoodLogs = includeMoodLogs,
            includeMedicationAdherence = includeMedicationAdherence,
            patientLabel = patientLabel,
            clinicianName = clinicianName,
            aiSummary = structuredClinicalReport,
            clinicalAssessments = clinicalAssessments
        )
    }

    val canExport = includeMoodLogs || includeMedicationAdherence || includeJournal

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.clinical_reports_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Timeframe selector
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 to "7 Days", 30 to "30 Days", 90 to "90 Days").forEach { (days, label) ->
                            FilterChip(
                                selected = daysWindow == days,
                                onClick = { daysWindow = days },
                                label = { Text(label) },
                                modifier = Modifier.testTag("report_window_${days}d")
                            )
                        }
                    }
                }

                // Standardized Clinical Scales (PHQ-9, GAD-7, Weekly PHQ-2/GAD-2 & Item 9 Status)
                item {
                    StandardizedClinicalScalesCard(
                        summary = clinicalScalesSummary,
                        daysWindow = daysWindow,
                        onOpenClinicalCheckIns = onOpenClinicalCheckIns,
                        onOpenSafetyPathway = onOpenSafetyPathway,
                        isReadOnlyPreview = isReadOnlyPreview
                    )
                }

                // AI Structured Clinical Progress Summary Card
                item {
                    ClinicalAiSummaryCard(
                        daysWindow = daysWindow,
                        includeJournalThemes = includeJournalThemesForAi,
                        onIncludeJournalThemesChange = { includeJournalThemesForAi = it },
                        report = structuredClinicalReport,
                        isGenerating = isGeneratingClinicalReport,
                        statusHint = clinicalReportStatusHint,
                        errorMessage = clinicalReportError,
                        onGenerate = {
                            onGenerateClinicalReport(daysWindow, includeJournalThemesForAi)
                        },
                        isReadOnlyPreview = isReadOnlyPreview,
                        onReadOnlyBlocked = onReadOnlyBlocked
                    )
                }

                // Visual Mood & Medication Adherence Summary Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Mood & Energy Trajectory", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(10.dp))
                            MoodTrendChart(
                                entries = moods,
                                range = if (daysWindow <= 7) MoodTrendRange.PAST_WEEK else MoodTrendRange.PAST_MONTH
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val avgMood = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.moodScore }.average() else 0.0
                                    val avgSleep = if (filteredMoods.isNotEmpty()) filteredMoods.map { it.sleepHours }.average() else 0.0
                                    Text(
                                        text = "Period Averages ($daysWindow Days)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (filteredMoods.isNotEmpty()) {
                                            "Avg Mood: ${String.format(Locale.US, "%.2f", avgMood)} / 5"
                                        } else {
                                            "Avg Mood: No logs yet"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (filteredMoods.isNotEmpty()) {
                                            "Avg Sleep: ${String.format(Locale.US, "%.1f", avgSleep)} hrs • ${filteredMoods.size} check-ins"
                                        } else {
                                            "${filteredDoseLogs.size} dose logs in window"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AdherenceRingChart(takenCount = takenCount, totalCount = filteredDoseLogs.size)
                            }

                            if (medicationStats.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Per-Medication Adherence",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                medicationStats.forEach { medRow ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (medRow.dosage.isNotBlank()) {
                                                "${medRow.medicationName} (${medRow.dosage})"
                                            } else {
                                                medRow.medicationName
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = medRow.adherencePercent?.let {
                                                "$it% (${medRow.takenCount + medRow.lateCount}/${medRow.totalLogged})"
                                            } ?: "No doses logged",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // PDF Report Configuration & Secure Share Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.clinical_pdf_card_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.clinical_pdf_card_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = patientLabel,
                                onValueChange = {
                                    if (!isReadOnlyPreview) patientLabel = it.take(60)
                                },
                                readOnly = isReadOnlyPreview,
                                label = {
                                    Text(
                                        if (isReadOnlyPreview) "Patient Name (locked in read-only preview)"
                                        else "Patient Name or Initials (optional)"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("report_patient_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = clinicianName,
                                onValueChange = {
                                    if (!isReadOnlyPreview) clinicianName = it.take(60)
                                },
                                readOnly = isReadOnlyPreview,
                                label = {
                                    Text(
                                        if (isReadOnlyPreview) "Clinician Name (locked in read-only preview)"
                                        else "Clinician or Clinic Name (optional)"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("report_clinician_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            ReportToggleRow(
                                title = "Mood Logs & Trend Chart",
                                subtitle = "${filteredMoods.size} check-ins with embedded trajectory chart",
                                checked = includeMoodLogs,
                                onCheckedChange = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked() else includeMoodLogs = it
                                },
                                testTag = "toggle_include_moods"
                            )
                            ReportToggleRow(
                                title = "Medication Adherence & Dose History",
                                subtitle = "${medications.size} prescriptions • ${filteredDoseLogs.size} dose records",
                                checked = includeMedicationAdherence,
                                onCheckedChange = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked() else includeMedicationAdherence = it
                                },
                                testTag = "toggle_include_meds"
                            )
                            ReportToggleRow(
                                title = "Include Private Journal Excerpts",
                                subtitle = "Redacted by default for privacy unless toggled on.",
                                checked = includeJournal,
                                onCheckedChange = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked() else includeJournal = it
                                },
                                testTag = "toggle_include_journal"
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.clinical_pdf_privacy_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    enabled = canExport && !isGeneratingPdf,
                                    onClick = {
                                        if (isReadOnlyPreview) {
                                            onReadOnlyBlocked()
                                        } else {
                                            isGeneratingPdf = true
                                            isErrorStatus = false
                                            exportStatus = null
                                            val options = PdfReportOptions(
                                                daysWindow = daysWindow,
                                                includeMoodLogs = includeMoodLogs,
                                                includeMedicationAdherence = includeMedicationAdherence,
                                                includeJournalExcerpts = includeJournal,
                                                patientLabel = patientLabel,
                                                clinicianName = clinicianName
                                            )
                                            scope.launch {
                                                val result = withContext(Dispatchers.IO) {
                                                    ReportExporter.generateClinicalPdfReport(
                                                        context = context,
                                                        options = options,
                                                        moods = moods,
                                                        medications = medications,
                                                        doseLogs = doseLogs,
                                                        journalEntries = journalEntries,
                                                        aiSummary = structuredClinicalReport,
                                                        clinicalAssessments = clinicalAssessments
                                                    )
                                                }
                                                isGeneratingPdf = false
                                                result.onSuccess { report ->
                                                    generatedReport = report
                                                    isErrorStatus = false
                                                    exportStatus = "Generated ${report.pageCount}-page PDF (${formatFileSize(report.fileSizeBytes)}). Opening secure Share Sheet…"
                                                    ReportExporter.sharePdfReport(
                                                        context = context,
                                                        pdfUri = report.uri,
                                                        daysWindow = daysWindow,
                                                        clinicianName = clinicianName
                                                    )
                                                }.onFailure { err ->
                                                    isErrorStatus = true
                                                    exportStatus = err.localizedMessage ?: "Unable to generate PDF report."
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(48.dp)
                                        .testTag("export_pdf_button")
                                ) {
                                    if (isGeneratingPdf) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Filled.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isGeneratingPdf) "Generating…" else "Share PDF")
                                }
                                OutlinedButton(
                                    enabled = canExport && !isGeneratingPdf,
                                    onClick = {
                                        if (isReadOnlyPreview) {
                                            onReadOnlyBlocked()
                                        } else {
                                            ReportExporter.shareTextReport(context, summaryPreview)
                                            isErrorStatus = false
                                            exportStatus = "Text clinical summary opened in Share Sheet."
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .height(48.dp)
                                        .testTag("export_text_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share Text")
                                }
                            }

                            if (exportStatus != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = exportStatus.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isErrorStatus) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.testTag("report_export_status")
                                )
                            }

                            // Generated PDF Quick Actions Card (Re-share, Open Preview, Delete Local Copy)
                            generatedReport?.let { report ->
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("generated_pdf_card")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = report.fileName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${report.pageCount} page(s) • ${formatFileSize(report.fileSizeBytes)} • Scoped read-only URI",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val opened = ReportExporter.openPdfPreview(context, report.uri)
                                                    if (!opened) {
                                                        isErrorStatus = true
                                                        exportStatus = "No PDF viewer installed; use Share PDF to send to your clinician."
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("preview_pdf_button")
                                            ) {
                                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Open PDF")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    ReportExporter.sharePdfReport(
                                                        context = context,
                                                        pdfUri = report.uri,
                                                        daysWindow = daysWindow,
                                                        clinicianName = clinicianName
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("reshare_pdf_button")
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Share Again")
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                val removed = ReportExporter.clearCachedReports(context)
                                                generatedReport = null
                                                isErrorStatus = false
                                                exportStatus = if (removed > 0) {
                                                    "Deleted $removed temporary local PDF copy from app cache."
                                                } else {
                                                    "No cached PDF copies found."
                                                }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .testTag("clear_cached_reports_button")
                                        ) {
                                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Delete Local Copy")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Plain-Text Preview Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Clinician Report Preview", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = summaryPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
