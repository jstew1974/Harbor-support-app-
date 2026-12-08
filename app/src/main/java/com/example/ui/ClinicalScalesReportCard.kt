package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ClinicalAssessmentType
import com.example.model.ClinicalScaleCatalog
import com.example.model.ClinicalScalesAnalytics
import com.example.model.ClinicalScalesSummary
import com.example.model.ClinicalSummaryVersionEntry
import com.example.model.ClinicianSignOff
import com.example.model.SeverityTone
import com.example.model.WeeklyScreeningPoint
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandardizedClinicalScalesCard(
    summary: ClinicalScalesSummary,
    daysWindow: Int,
    onOpenClinicalCheckIns: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSafetyPathway: () -> Unit = {},
    isReadOnlyPreview: Boolean = false
) {
    var showJsonPreview by remember { mutableStateOf(false) }
    var previewItem9Flagged by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }

    // Versioned summary state preserving the original Baseline -> Current record
    var versionCounter by remember(summary) { mutableIntStateOf(0) }
    var amendedPhq9Latest by remember(summary) { mutableStateOf(summary.phq9Latest) }
    var amendedGad7Latest by remember(summary) { mutableStateOf(summary.gad7Latest) }
    var amendedItem9Flagged by remember(summary) { mutableStateOf(summary.phq9Item9Flagged) }
    var clinicianSignOff by remember(summary) { mutableStateOf<ClinicianSignOff?>(null) }

    val initialAuditEntry = remember(summary) {
        ClinicalSummaryVersionEntry(
            version = "v1.0",
            editedBy = "Patient Check-In Record",
            editedAtLabel = "30-day baseline → current",
            summaryOfChange = "Initial validated record: PHQ-9 ${summary.phq9Baseline ?: "—"} → ${summary.phq9Latest ?: "—"}, GAD-7 ${summary.gad7Baseline ?: "—"} → ${summary.gad7Latest ?: "—"}.",
            phq9Snapshot = summary.phq9Latest,
            gad7Snapshot = summary.gad7Latest,
            item9FlaggedSnapshot = summary.phq9Item9Flagged
        )
    }
    var auditTrail by remember(summary) {
        mutableStateOf(listOf(initialAuditEntry))
    }

    val currentVersion = "v1.$versionCounter"
    val effectivePhq9Latest = amendedPhq9Latest
    val effectiveGad7Latest = amendedGad7Latest
    val effectivePhq9Band = effectivePhq9Latest?.let { ClinicalScaleCatalog.phq9SeverityBand(it) }
        ?: summary.phq9SeverityBand
    val effectiveGad7Band = effectiveGad7Latest?.let { ClinicalScaleCatalog.gad7SeverityBand(it) }
        ?: summary.gad7SeverityBand
    val effectiveItem9Flagged = summary.phq9Item9Flagged || amendedItem9Flagged || previewItem9Flagged

    val originalBaselineLine = remember(summary) {
        val phq = if (summary.phq9Baseline != null && summary.phq9Latest != null) {
            "PHQ-9: ${summary.phq9Baseline} → ${summary.phq9Latest}"
        } else {
            "PHQ-9: ${summary.phq9Latest ?: "—"}"
        }
        val gad = if (summary.gad7Baseline != null && summary.gad7Latest != null) {
            "GAD-7: ${summary.gad7Baseline} → ${summary.gad7Latest}"
        } else {
            "GAD-7: ${summary.gad7Latest ?: "—"}"
        }
        "$phq • $gad"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("standardized_clinical_scales_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.clinical_scales_section_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = currentVersion,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.clinical_scales_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!summary.hasAnyData) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No PHQ-9, GAD-7, or weekly PHQ-2/GAD-2 check-ins recorded in the last $daysWindow days yet. Take a check-in anytime at your own pace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                // Side-by-side PHQ-9 and GAD-7 tiles with explicit "Screening, not diagnosis" & colored pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScaleMetricTile(
                        title = "PHQ-9",
                        subtitle = "Depression",
                        scaleType = ClinicalAssessmentType.PHQ9,
                        latestScore = effectivePhq9Latest,
                        maxScore = 27,
                        severityBand = effectivePhq9Band,
                        deltaLabel = ClinicalScalesAnalytics.formatDeltaLabel(
                            summary.phq9Baseline,
                            effectivePhq9Latest
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clinical_scales_phq9_tile")
                    )
                    ScaleMetricTile(
                        title = "GAD-7",
                        subtitle = "Anxiety",
                        scaleType = ClinicalAssessmentType.GAD7,
                        latestScore = effectiveGad7Latest,
                        maxScore = 21,
                        severityBand = effectiveGad7Band,
                        deltaLabel = ClinicalScalesAnalytics.formatDeltaLabel(
                            summary.gad7Baseline,
                            effectiveGad7Latest
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clinical_scales_gad7_tile")
                    )
                }

                // Standardized Severity Band Legends
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clinical_scales_severity_legends")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Standardized Severity Bands • ${stringResource(R.string.clinical_scales_screening_disclaimer)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.clinical_scales_phq9_legend),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.clinical_scales_gad7_legend),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Weekly PHQ-2 / GAD-2 Trend Table & Visual Sparkline Bars
                if (summary.weeklyScreenings.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    WeeklyPulseTrendTable(
                        weeklyScreenings = summary.weeklyScreenings
                    )
                }

                // PHQ-9 Item 9 Safety Status Banner (turns red + clinician/partner visible when flagged)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.clinical_scales_item9_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (effectiveItem9Flagged) CrisisCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isReadOnlyPreview || !summary.phq9Item9Flagged) {
                            FilterChip(
                                selected = previewItem9Flagged,
                                onClick = { previewItem9Flagged = !previewItem9Flagged },
                                label = {
                                    Text(
                                        text = if (previewItem9Flagged) "Item 9 Flagged Sample: ON" else "Preview Item 9 Flagged",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrisisCoralContainer,
                                    selectedLabelColor = OnCrisisCoralContainer
                                ),
                                modifier = Modifier.testTag("clinical_scales_item9_preview_toggle")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (effectiveItem9Flagged) CrisisCoralContainer
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(
                            if (effectiveItem9Flagged) 1.5.dp else 1.dp,
                            if (effectiveItem9Flagged) CrisisCoral else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_scales_item9_status")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (effectiveItem9Flagged) Icons.Filled.WarningAmber else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (effectiveItem9Flagged) CrisisCoral else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (effectiveItem9Flagged) {
                                                "Flagged (≥ Several days)"
                                            } else {
                                                summary.item9StatusLabel()
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (effectiveItem9Flagged) OnCrisisCoralContainer
                                            else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        if (effectiveItem9Flagged) {
                                            ClinicalSeverityPill(
                                                label = "Visible to Clinicians & Care Partners",
                                                tone = SeverityTone.HIGH_ALERT
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (effectiveItem9Flagged) {
                                            stringResource(R.string.clinical_scales_item9_clinician_flagged)
                                        } else {
                                            "Item 9 (thoughts of self-harm or being better off dead) denied on latest PHQ-9."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (effectiveItem9Flagged) OnCrisisCoralContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            if (effectiveItem9Flagged) {
                                Button(
                                    onClick = onOpenSafetyPathway,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CrisisCoral,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("clinical_scales_item9_crisis_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Emergency,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Crisis & Safety Plan (988)")
                                }
                            }
                        }
                    }
                }

                // Versioned Audit Trail (preserving original Baseline -> Current)
                ClinicalSummaryAuditTrailSection(
                    currentVersion = currentVersion,
                    originalBaselineLine = originalBaselineLine,
                    auditTrail = auditTrail,
                    onRequestCorrection = { showCorrectionDialog = true }
                )

                // Clinician Digital Sign-Off ("Reviewed by clinician")
                ClinicianSignOffSection(
                    currentVersion = currentVersion,
                    signOff = clinicianSignOff,
                    onSignOff = { name, creds ->
                        val timestamp = formatNowTimestamp()
                        clinicianSignOff = ClinicianSignOff(
                            clinicianName = name,
                            credentials = creds,
                            signedAtLabel = timestamp,
                            signedVersion = currentVersion
                        )
                        auditTrail = auditTrail + ClinicalSummaryVersionEntry(
                            version = currentVersion,
                            editedBy = "$name, $creds",
                            editedAtLabel = timestamp,
                            summaryOfChange = "Clinician digital sign-off recorded (Reviewed by clinician).",
                            phq9Snapshot = effectivePhq9Latest,
                            gad7Snapshot = effectiveGad7Latest,
                            item9FlaggedSnapshot = effectiveItem9Flagged
                        )
                    }
                )
            }

            // Actions: Open Clinical Check-Ins & Toggle Export JSON Schema Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onOpenClinicalCheckIns,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("report_open_clinical_checkins")
                ) {
                    Text(stringResource(R.string.clinical_scales_open_checkins))
                }
                if (summary.hasAnyData) {
                    TextButton(
                        onClick = { showJsonPreview = !showJsonPreview },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clinical_scales_json_toggle")
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showJsonPreview) "Hide JSON" else "JSON")
                    }
                }
            }

            if (showJsonPreview && summary.hasAnyData) {
                val jsonText = remember(
                    summary,
                    effectivePhq9Latest,
                    effectiveGad7Latest,
                    effectivePhq9Band,
                    effectiveGad7Band,
                    effectiveItem9Flagged,
                    currentVersion,
                    auditTrail,
                    clinicianSignOff
                ) {
                    val effectiveSummary = summary.copy(
                        phq9Latest = effectivePhq9Latest,
                        phq9SeverityBand = effectivePhq9Band,
                        gad7Latest = effectiveGad7Latest,
                        gad7SeverityBand = effectiveGad7Band,
                        phq9Item9Flagged = effectiveItem9Flagged
                    )
                    val root = effectiveSummary.toJsonObject().apply {
                        put("screening_disclaimer", ClinicalScaleCatalog.SCREENING_DISCLAIMER)
                        put("summary_version", currentVersion)
                        put("original_record_preserved", JSONObject().apply {
                            put("phq9_baseline", summary.phq9Baseline ?: JSONObject.NULL)
                            put("phq9_original_current", summary.phq9Latest ?: JSONObject.NULL)
                            put("gad7_baseline", summary.gad7Baseline ?: JSONObject.NULL)
                            put("gad7_original_current", summary.gad7Latest ?: JSONObject.NULL)
                        })
                        put("clinician_sign_off", clinicianSignOff?.toJsonObject() ?: JSONObject.NULL)
                        put("audit_trail", JSONArray().apply {
                            auditTrail.forEach { put(it.toJsonObject()) }
                        })
                    }
                    "\"clinical_scales\": " + root.toString(2)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clinical_scales_json_preview")
                ) {
                    Text(
                        text = jsonText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }

    if (showCorrectionDialog) {
        val nextVersion = "v1.${versionCounter + 1}"
        LogScoreCorrectionDialog(
            currentPhq9 = effectivePhq9Latest,
            currentGad7 = effectiveGad7Latest,
            currentItem9Flagged = effectiveItem9Flagged,
            nextVersion = nextVersion,
            onDismiss = { showCorrectionDialog = false },
            onSaveCorrection = { newPhq9, newGad7, newItem9, editor, reason ->
                versionCounter += 1
                amendedPhq9Latest = newPhq9
                amendedGad7Latest = newGad7
                amendedItem9Flagged = newItem9
                if (newItem9) previewItem9Flagged = false
                val timestamp = formatNowTimestamp()
                auditTrail = auditTrail + ClinicalSummaryVersionEntry(
                    version = "v1.$versionCounter",
                    editedBy = editor,
                    editedAtLabel = timestamp,
                    summaryOfChange = "$reason (PHQ-9: ${newPhq9 ?: "—"}, GAD-7: ${newGad7 ?: "—"}, Item 9: ${if (newItem9) "Flagged" else "Denied"})",
                    phq9Snapshot = newPhq9,
                    gad7Snapshot = newGad7,
                    item9FlaggedSnapshot = newItem9
                )
                showCorrectionDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScaleMetricTile(
    title: String,
    subtitle: String,
    scaleType: ClinicalAssessmentType,
    latestScore: Int?,
    maxScore: Int,
    severityBand: String,
    deltaLabel: String,
    modifier: Modifier = Modifier
) {
    val a11yText = if (latestScore != null) {
        "$title $subtitle latest score $latestScore out of $maxScore, screening not diagnosis, severity $severityBand, change $deltaLabel"
    } else {
        "$title $subtitle not recorded yet"
    }
    val tone = latestScore?.let { ClinicalScaleCatalog.severityToneFor(scaleType, it) }
        ?: ClinicalScaleCatalog.severityToneForBand(severityBand)
    val isElevated = latestScore != null && ClinicalScaleCatalog.isElevated(scaleType, latestScore)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = a11yText
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = latestScore?.let { "$it / $maxScore" } ?: "—",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.clinical_scales_screening_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ClinicalSeverityPill(
                    label = severityBand,
                    tone = tone
                )
                if (isElevated) {
                    ClinicalSeverityPill(
                        label = "Elevated",
                        tone = if (tone == SeverityTone.HIGH_ALERT) SeverityTone.HIGH_ALERT else SeverityTone.ELEVATED
                    )
                }
            }
            Text(
                text = deltaLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyPulseTrendTable(
    weeklyScreenings: List<WeeklyScreeningPoint>
) {
    val trendA11y = remember(weeklyScreenings) {
        weeklyScreenings.joinToString("; ") { "${it.week}: PHQ-2 ${it.phq2} of 6, GAD-2 ${it.gad2} of 6" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Weekly PHQ-2 and GAD-2 trend. $trendA11y" }
            .testTag("clinical_scales_weekly_trend"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Weekly PHQ-2 / GAD-2 Trend",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "0–6 scale (≥3 Elevated)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Table Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Week",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(64.dp)
            )
            Text(
                text = "PHQ-2 (Mood)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "GAD-2 (Anxiety)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }

        weeklyScreenings.forEach { point ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = point.week,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(56.dp)
                )
                PulseMiniBar(
                    score = point.phq2,
                    barColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                PulseMiniBar(
                    score = point.gad2,
                    barColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PulseMiniBar(
    score: Int,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val fraction = (score.coerceIn(0, 6) / 6f).coerceAtLeast(0.08f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
        Text(
            text = "$score/6",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatNowTimestamp(): String =
    SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date())
