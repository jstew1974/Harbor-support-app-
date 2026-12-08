package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalAssessmentType
import com.example.model.ClinicalScaleCatalog
import com.example.model.ClinicalScaleQuestion
import com.example.model.ClinicalScalesAnalytics
import com.example.model.SeverityTone
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer
import java.text.SimpleDateFormat
import java.util.Locale

private enum class ClinicalCheckInMode(val tagSuffix: String) {
    WEEKLY_PULSE("weekly"),
    PHQ9("phq9"),
    GAD7("gad7")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalCheckInsScreen(
    assessmentsState: UiState<List<ClinicalAssessment>>,
    onSubmitAssessment: (ClinicalAssessmentType, List<Int>, String) -> Unit,
    onSubmitWeeklyPulse: (List<Int>, List<Int>) -> Unit,
    onDeleteAssessment: (String) -> Unit,
    onItem9SafetyTriggered: () -> Unit,
    onOpenReports: () -> Unit,
    onNavigateBack: () -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var mode by rememberSaveable { mutableStateOf(ClinicalCheckInMode.PHQ9) }
    var phq9Answers by remember { mutableStateOf(List(9) { 0 }) }
    var gad7Answers by remember { mutableStateOf(List(7) { 0 }) }
    var phq2Answers by remember { mutableStateOf(List(2) { 0 }) }
    var gad2Answers by remember { mutableStateOf(List(2) { 0 }) }

    val assessments = (assessmentsState as? UiState.Success)?.data.orEmpty()
    val phq9Total = remember(phq9Answers) { phq9Answers.sum() }
    val gad7Total = remember(gad7Answers) { gad7Answers.sum() }
    val phq2Total = remember(phq2Answers) { phq2Answers.sum() }
    val gad2Total = remember(gad2Answers) { gad2Answers.sum() }
    val phq9Cadence = remember(assessments) {
        ClinicalScalesAnalytics.computeMonthlyCadence(assessments, ClinicalAssessmentType.PHQ9)
    }
    val gad7Cadence = remember(assessments) {
        ClinicalScalesAnalytics.computeMonthlyCadence(assessments, ClinicalAssessmentType.GAD7)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.clinical_checkins_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.clinical_checkins_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("clinical_checkins_back_button")
                    ) {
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
                    .widthIn(max = 760.dp)
                    .testTag("clinical_checkins_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Calm, non-punitive framing card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_checkins_reassurance_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Spa,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.clinical_checkins_gentle_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // 3-Mode Selector with dynamic due-date cadence (replaces static "Monthly")
                item {
                    val modes = listOf(
                        Triple(ClinicalCheckInMode.PHQ9, stringResource(R.string.clinical_checkins_phq9_tab), phq9Cadence.badgeText),
                        Triple(ClinicalCheckInMode.GAD7, stringResource(R.string.clinical_checkins_gad7_tab), gad7Cadence.badgeText),
                        Triple(ClinicalCheckInMode.WEEKLY_PULSE, stringResource(R.string.clinical_checkins_weekly_tab), "4 items")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_mode_selector"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { (tabMode, label, cadenceSub) ->
                            val isSelected = mode == tabMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Tab
                                        selected = isSelected
                                        contentDescription = "Select $label clinical check-in, $cadenceSub"
                                    }
                                    .clickable { mode = tabMode }
                                    .testTag("clinical_mode_${tabMode.tagSuffix}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = cadenceSub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Timeframe & Actionable Cadence Header
                item {
                    val scaleHeader = when (mode) {
                        ClinicalCheckInMode.PHQ9 -> "PHQ-9 Depression Check-In (9 items)"
                        ClinicalCheckInMode.GAD7 -> "GAD-7 Anxiety Check-In (7 items)"
                        ClinicalCheckInMode.WEEKLY_PULSE -> "Weekly PHQ-2 & GAD-2 Quick Pulse (4 items)"
                    }
                    val cadenceDetail = when (mode) {
                        ClinicalCheckInMode.PHQ9 -> phq9Cadence.detailText
                        ClinicalCheckInMode.GAD7 -> gad7Cadence.detailText
                        ClinicalCheckInMode.WEEKLY_PULSE -> "Between-month pulse • Escalates to full PHQ-9 / GAD-7 if ≥ 3"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = scaleHeader,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = when (mode) {
                                            ClinicalCheckInMode.PHQ9 -> phq9Cadence.badgeText
                                            ClinicalCheckInMode.GAD7 -> gad7Cadence.badgeText
                                            ClinicalCheckInMode.WEEKLY_PULSE -> "Weekly"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$cadenceDetail • ${stringResource(R.string.clinical_scales_screening_disclaimer)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.clinical_checkins_timeframe_prompt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Question items with clear 0-3 word labels
                when (mode) {
                    ClinicalCheckInMode.PHQ9 -> {
                        items(
                            items = ClinicalScaleCatalog.phq9Questions,
                            key = { "phq9_${it.number}" }
                        ) { question ->
                            val idx = question.number - 1
                            val selectedScore = phq9Answers[idx]
                            ClinicalQuestionCard(
                                prefix = "phq9",
                                question = question,
                                selectedScore = selectedScore,
                                onSelectScore = { score ->
                                    phq9Answers = phq9Answers.toMutableList().also { it[idx] = score }
                                    if (question.isSafetyItem && score > 0) {
                                        onItem9SafetyTriggered()
                                    }
                                },
                                showItem9SafetyBanner = question.isSafetyItem && selectedScore > 0,
                                onOpenSafetyPlan = onItem9SafetyTriggered
                            )
                        }
                    }

                    ClinicalCheckInMode.GAD7 -> {
                        items(
                            items = ClinicalScaleCatalog.gad7Questions,
                            key = { "gad7_${it.number}" }
                        ) { question ->
                            val idx = question.number - 1
                            ClinicalQuestionCard(
                                prefix = "gad7",
                                question = question,
                                selectedScore = gad7Answers[idx],
                                onSelectScore = { score ->
                                    gad7Answers = gad7Answers.toMutableList().also { it[idx] = score }
                                }
                            )
                        }
                    }

                    ClinicalCheckInMode.WEEKLY_PULSE -> {
                        item {
                            Text(
                                text = "PHQ-2 Mood Pulse (2 items)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(
                            items = ClinicalScaleCatalog.phq2Questions,
                            key = { "phq2_${it.number}" }
                        ) { question ->
                            val idx = question.number - 1
                            ClinicalQuestionCard(
                                prefix = "phq2",
                                question = question,
                                selectedScore = phq2Answers[idx],
                                onSelectScore = { score ->
                                    phq2Answers = phq2Answers.toMutableList().also { it[idx] = score }
                                }
                            )
                        }
                        item {
                            Text(
                                text = "GAD-2 Anxiety Pulse (2 items)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(
                            items = ClinicalScaleCatalog.gad2Questions,
                            key = { "gad2_${it.number}" }
                        ) { question ->
                            val idx = question.number - 1
                            ClinicalQuestionCard(
                                prefix = "gad2",
                                question = question,
                                selectedScore = gad2Answers[idx],
                                onSelectScore = { score ->
                                    gad2Answers = gad2Answers.toMutableList().also { it[idx] = score }
                                }
                            )
                        }
                    }
                }

                // Live Score Preview + Color Severity Pills + Disclaimer + Weekly Pulse Escalation
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_score_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (mode) {
                                ClinicalCheckInMode.PHQ9 -> {
                                    val band = ClinicalScaleCatalog.phq9SeverityBand(phq9Total)
                                    val tone = ClinicalScaleCatalog.phq9SeverityTone(phq9Total)
                                    val elevated = ClinicalScaleCatalog.isElevated(ClinicalAssessmentType.PHQ9, phq9Total)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "PHQ-9 Score: $phq9Total / 27",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.clinical_scales_screening_disclaimer),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ClinicalSeverityPill(
                                                label = band,
                                                tone = tone,
                                                modifier = Modifier.testTag("live_phq9_severity_pill")
                                            )
                                            if (elevated) {
                                                ClinicalSeverityPill(
                                                    label = "Elevated",
                                                    tone = tone,
                                                    modifier = Modifier.testTag("live_phq9_elevated_pill")
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.clinical_scales_phq9_legend),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            if (phq9Answers[8] > 0) {
                                                onItem9SafetyTriggered()
                                            }
                                            if (isReadOnlyPreview) {
                                                onReadOnlyBlocked()
                                            } else {
                                                onSubmitAssessment(ClinicalAssessmentType.PHQ9, phq9Answers, "")
                                                phq9Answers = List(9) { 0 }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("save_clinical_assessment_button")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save PHQ-9 Check-In")
                                    }
                                }

                                ClinicalCheckInMode.GAD7 -> {
                                    val band = ClinicalScaleCatalog.gad7SeverityBand(gad7Total)
                                    val tone = ClinicalScaleCatalog.gad7SeverityTone(gad7Total)
                                    val elevated = ClinicalScaleCatalog.isElevated(ClinicalAssessmentType.GAD7, gad7Total)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "GAD-7 Score: $gad7Total / 21",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.clinical_scales_screening_disclaimer),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ClinicalSeverityPill(
                                                label = band,
                                                tone = tone,
                                                modifier = Modifier.testTag("live_gad7_severity_pill")
                                            )
                                            if (elevated) {
                                                ClinicalSeverityPill(
                                                    label = "Elevated",
                                                    tone = tone,
                                                    modifier = Modifier.testTag("live_gad7_elevated_pill")
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.clinical_scales_gad7_legend),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            if (isReadOnlyPreview) {
                                                onReadOnlyBlocked()
                                            } else {
                                                onSubmitAssessment(ClinicalAssessmentType.GAD7, gad7Answers, "")
                                                gad7Answers = List(7) { 0 }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("save_clinical_assessment_button")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save GAD-7 Check-In")
                                    }
                                }

                                ClinicalCheckInMode.WEEKLY_PULSE -> {
                                    val phq2Elevated = phq2Total >= 3
                                    val gad2Elevated = gad2Total >= 3
                                    val phq2Tone = ClinicalScaleCatalog.briefPulseSeverityTone(phq2Total)
                                    val gad2Tone = ClinicalScaleCatalog.briefPulseSeverityTone(gad2Total)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Weekly Quick Pulse • ${stringResource(R.string.clinical_scales_screening_disclaimer)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "PHQ-2: $phq2Total / 6",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    ClinicalSeverityPill(
                                                        label = if (phq2Elevated) "Elevated" else "Below threshold",
                                                        tone = phq2Tone,
                                                        modifier = Modifier.testTag("live_phq2_severity_pill")
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "GAD-2: $gad2Total / 6",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    ClinicalSeverityPill(
                                                        label = if (gad2Elevated) "Elevated" else "Below threshold",
                                                        tone = gad2Tone,
                                                        modifier = Modifier.testTag("live_gad2_severity_pill")
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // One-Tap Weekly Pulse Escalation right next to recommendation text
                                    if (phq2Elevated || gad2Elevated) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("weekly_pulse_escalation_banner")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Text(
                                                        text = if (phq2Elevated && gad2Elevated) {
                                                            "PHQ-2 and GAD-2 are elevated (≥ 3). Follow up with the full PHQ-9 or GAD-7 now."
                                                        } else if (phq2Elevated) {
                                                            "PHQ-2 is elevated (≥ 3). Follow up with the full PHQ-9 when ready."
                                                        } else {
                                                            "GAD-2 is elevated (≥ 3). Follow up with the full GAD-7 when ready."
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (phq2Elevated && !gad2Elevated) {
                                                        Button(
                                                            onClick = {
                                                                phq9Answers = phq9Answers.toMutableList().also {
                                                                    it[0] = phq2Answers[0]
                                                                    it[1] = phq2Answers[1]
                                                                }
                                                                mode = ClinicalCheckInMode.PHQ9
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("escalate_to_phq9_button")
                                                        ) {
                                                            Text("Start PHQ-9")
                                                            Spacer(Modifier.width(4.dp))
                                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        }
                                                    } else if (gad2Elevated && !phq2Elevated) {
                                                        Button(
                                                            onClick = {
                                                                gad7Answers = gad7Answers.toMutableList().also {
                                                                    it[0] = gad2Answers[0]
                                                                    it[1] = gad2Answers[1]
                                                                }
                                                                mode = ClinicalCheckInMode.GAD7
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("escalate_to_gad7_button")
                                                        ) {
                                                            Text("Start GAD-7")
                                                            Spacer(Modifier.width(4.dp))
                                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                                if (phq2Elevated && gad2Elevated) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Button(
                                                            onClick = {
                                                                phq9Answers = phq9Answers.toMutableList().also {
                                                                    it[0] = phq2Answers[0]
                                                                    it[1] = phq2Answers[1]
                                                                }
                                                                mode = ClinicalCheckInMode.PHQ9
                                                            },
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .heightIn(min = 48.dp)
                                                                .testTag("escalate_to_phq9_button")
                                                        ) {
                                                            Text("Start PHQ-9")
                                                        }
                                                        FilledTonalButton(
                                                            onClick = {
                                                                gad7Answers = gad7Answers.toMutableList().also {
                                                                    it[0] = gad2Answers[0]
                                                                    it[1] = gad2Answers[1]
                                                                }
                                                                mode = ClinicalCheckInMode.GAD7
                                                            },
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .heightIn(min = 48.dp)
                                                                .testTag("escalate_to_gad7_button")
                                                        ) {
                                                            Text("Start GAD-7")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "A score of 3 or higher on PHQ-2 or GAD-2 surfaces a one-tap option to launch the full PHQ-9 or GAD-7.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (isReadOnlyPreview) {
                                                onReadOnlyBlocked()
                                            } else {
                                                onSubmitWeeklyPulse(phq2Answers, gad2Answers)
                                                phq2Answers = List(2) { 0 }
                                                gad2Answers = List(2) { 0 }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("save_weekly_pulse_button")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save Weekly Quick Pulse")
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = onOpenReports,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("clinical_open_reports_button")
                            ) {
                                Icon(Icons.Outlined.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("View in 30-Day Clinician Summary")
                            }
                        }
                    }
                }

                // History section
                if (assessments.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recent Clinical Check-Ins",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(assessments.take(12), key = { it.id }) { item ->
                        ClinicalAssessmentHistoryRow(
                            assessment = item,
                            onDelete = {
                                if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteAssessment(item.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClinicalQuestionCard(
    prefix: String,
    question: ClinicalScaleQuestion,
    selectedScore: Int,
    onSelectScore: (Int) -> Unit,
    showItem9SafetyBanner: Boolean = false,
    onOpenSafetyPlan: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clinical_question_${prefix}_${question.number}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (question.isSafetyItem) CrisisCoralContainer
                    else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${question.number}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (question.isSafetyItem) OnCrisisCoralContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = question.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            // 2x2 grid of 0-3 frequency options with full word labels (never bare numbers)
            val optionRows = ClinicalScaleCatalog.frequencyOptions.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                optionRows.forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { opt ->
                            val isSelected = selectedScore == opt.score
                            val containerColor = when {
                                isSelected && question.isSafetyItem && opt.score > 0 -> CrisisCoralContainer
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val borderColor = when {
                                isSelected && question.isSafetyItem && opt.score > 0 -> CrisisCoral
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val textColor = when {
                                isSelected && question.isSafetyItem && opt.score > 0 -> OnCrisisCoralContainer
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .semantics(mergeDescendants = true) {
                                        role = Role.RadioButton
                                        selected = isSelected
                                        contentDescription =
                                            "Question ${question.number}, score ${opt.score}: ${opt.label}"
                                    }
                                    .clickable { onSelectScore(opt.score) }
                                    .testTag("clinical_q_${prefix}_${question.number}_opt_${opt.score}"),
                                shape = RoundedCornerShape(14.dp),
                                color = containerColor,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = borderColor
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${opt.score}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected && question.isSafetyItem && opt.score > 0) CrisisCoral
                                        else if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = textColor,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showItem9SafetyBanner) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CrisisCoralContainer,
                    border = BorderStroke(1.dp, CrisisCoral),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phq9_item9_safety_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HealthAndSafety,
                                contentDescription = null,
                                tint = CrisisCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.clinical_checkins_item9_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = OnCrisisCoralContainer
                            )
                        }
                        Button(
                            onClick = onOpenSafetyPlan,
                            colors = ButtonDefaults.buttonColors(containerColor = CrisisCoral),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("phq9_item9_open_safety_button")
                        ) {
                            Text(stringResource(R.string.clinical_checkins_item9_open_safety))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClinicalAssessmentHistoryRow(
    assessment: ClinicalAssessment,
    onDelete: () -> Unit
) {
    val type = assessment.parsedType()
    val formatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val dateLabel = (assessment.completedAt ?: assessment.createdAt)?.toDate()
        ?.let { formatter.format(it) } ?: "Just now"
    val metaLabel = buildString {
        if (assessment.weekLabel.isNotBlank()) {
            append(assessment.weekLabel)
            append(" • ")
        }
        append(dateLabel)
        if (type == ClinicalAssessmentType.PHQ9) {
            append(" • Item 9: ")
            append(if (assessment.item9Flagged) "Flagged (${assessment.item9Score}/3)" else "Denied (0/3)")
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clinical_history_row_${assessment.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (assessment.item9Flagged) CrisisCoralContainer
                else MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = type.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (assessment.item9Flagged) OnCrisisCoralContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${assessment.totalScore}/${type.maxScore}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    ClinicalSeverityPill(
                        label = assessment.severityBand,
                        tone = ClinicalScaleCatalog.severityToneFor(type, assessment.totalScore.toInt())
                    )
                }
                Text(
                    text = metaLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete clinical check-in",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun ClinicalSeverityPill(
    label: String,
    tone: SeverityTone,
    modifier: Modifier = Modifier
) {
    val containerColor = when (tone) {
        SeverityTone.LOW_CALM -> MaterialTheme.colorScheme.secondaryContainer
        SeverityTone.ELEVATED -> MaterialTheme.colorScheme.tertiaryContainer
        SeverityTone.HIGH_ALERT -> CrisisCoralContainer
    }
    val contentColor = when (tone) {
        SeverityTone.LOW_CALM -> MaterialTheme.colorScheme.onSecondaryContainer
        SeverityTone.ELEVATED -> MaterialTheme.colorScheme.onTertiaryContainer
        SeverityTone.HIGH_ALERT -> OnCrisisCoralContainer
    }
    val borderStroke = when (tone) {
        SeverityTone.LOW_CALM -> null
        SeverityTone.ELEVATED -> BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
        SeverityTone.HIGH_ALERT -> BorderStroke(1.dp, CrisisCoral)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = borderStroke,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
