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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HealthAndSafety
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

                // 3-Mode Selector: Monthly PHQ-9, Monthly GAD-7, Weekly Quick Pulse
                item {
                    val modes = listOf(
                        ClinicalCheckInMode.PHQ9 to stringResource(R.string.clinical_checkins_phq9_tab),
                        ClinicalCheckInMode.GAD7 to stringResource(R.string.clinical_checkins_gad7_tab),
                        ClinicalCheckInMode.WEEKLY_PULSE to stringResource(R.string.clinical_checkins_weekly_tab)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_mode_selector"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { (tabMode, label) ->
                            val isSelected = mode == tabMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Tab
                                        selected = isSelected
                                        contentDescription = "Select $label clinical check-in"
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
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Timeframe instruction header
                item {
                    val scaleHeader = when (mode) {
                        ClinicalCheckInMode.PHQ9 -> "Monthly PHQ-9 • Depression Check-In (9 items)"
                        ClinicalCheckInMode.GAD7 -> "Monthly GAD-7 • Anxiety Check-In (7 items)"
                        ClinicalCheckInMode.WEEKLY_PULSE -> "Weekly PHQ-2 & GAD-2 Quick Pulse (4 items)"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = scaleHeader,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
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

                // Live Score Preview + Save CTA + Link to 30-Day Report
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = MaterialTheme.shapes.large,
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
                                    Text(
                                        text = "PHQ-9 Score: $phq9Total / 27 • $band",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Standard bands: 0–4 Minimal • 5–9 Mild • 10–14 Moderate • 15–19 Moderately Severe • 20–27 Severe",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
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
                                    Text(
                                        text = "GAD-7 Score: $gad7Total / 21 • $band",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Standard bands: 0–4 Minimal • 5–9 Mild • 10–14 Moderate • 15–21 Severe",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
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
                                    Text(
                                        text = "Weekly Quick Pulse • PHQ-2: $phq2Total/6 • GAD-2: $gad2Total/6",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "A score of 3 or higher on PHQ-2 or GAD-2 suggests following up with the full monthly PHQ-9 or GAD-7 when ready.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${assessment.totalScore}/${type.maxScore} • ${assessment.severityBand}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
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
