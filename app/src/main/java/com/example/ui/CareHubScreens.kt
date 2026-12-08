package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.BuiltInCopingResources
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalAssessmentType
import com.example.model.ClinicalScalesAnalytics
import com.example.model.CopingFavorite
import com.example.model.CopingSkillFilterMapper
import com.example.model.EmergencyContact
import com.example.model.UserProfile
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer
import kotlinx.coroutines.delay

@Composable
fun CareHubScreen(
    onOpenProfile: () -> Unit,
    onOpenClinicalCheckIns: () -> Unit,
    onOpenAiSupport: () -> Unit,
    onOpenCoping: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenEmergency: () -> Unit,
    modifier: Modifier = Modifier,
    clinicalAssessments: List<ClinicalAssessment> = emptyList()
) {
    val phq9Cadence = remember(clinicalAssessments) {
        ClinicalScalesAnalytics.computeMonthlyCadence(clinicalAssessments, ClinicalAssessmentType.PHQ9)
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Care & Resources",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Support tools, clinical check-ins, clinician reports, and crisis care",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            item {
                CareFeatureCard(
                    title = "Wellness Profile & Practice",
                    subtitle = "View your 14-day practice rhythm, monthly check-ins, coping log, and AI companion style.",
                    icon = Icons.Outlined.Spa,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenProfile,
                    testTag = "care_open_profile"
                )
            }

            item {
                CareFeatureCard(
                    title = stringResource(R.string.clinical_checkins_care_card_title),
                    subtitle = "PHQ-9 & GAD-7 (${phq9Cadence.badgeText}) plus a 4-question weekly pulse for your clinician summary. Screening, not diagnosis.",
                    icon = Icons.Filled.HealthAndSafety,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = onOpenClinicalCheckIns,
                    testTag = "care_open_clinical_checkins"
                )
            }

            item {
                CareFeatureCard(
                    title = "Harbor AI Support Companion",
                    subtitle = "24/7 empathetic reflection, coping guidance, and gentle reframing powered by Gemini.",
                    icon = Icons.Filled.Psychology,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onOpenAiSupport,
                    testTag = "care_open_ai"
                )
            }

            item {
                CareFeatureCard(
                    title = "Coping Strategy Toolkit",
                    subtitle = "Interactive 4-4-4-4 Box Breathing pacer, 5-4-3-2-1 grounding, and your personal coping cards.",
                    icon = Icons.Filled.SelfImprovement,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onOpenCoping,
                    testTag = "care_open_coping"
                )
            }

            item {
                CareFeatureCard(
                    title = "Clinician Reports & Progress Analytics",
                    subtitle = "Visualize PHQ-9/GAD-7 scores, mood, and medication adherence. Export PDF or summary for your provider.",
                    icon = Icons.Outlined.Assessment,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onOpenReports,
                    testTag = "care_open_reports"
                )
            }

            item {
                CareFeatureCard(
                    title = "Emergency Contacts & Crisis Helplines",
                    subtitle = "1-tap call or SOS text to trusted contacts, 988 Lifeline, Crisis Text Line, and 911.",
                    icon = Icons.Filled.Emergency,
                    containerColor = CrisisCoralContainer,
                    contentColor = OnCrisisCoralContainer,
                    onClick = onOpenEmergency,
                    testTag = "care_open_emergency"
                )
            }
        }
    }
}

@Composable
private fun CareFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(32.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = contentColor)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.85f))
            }
        }
    }
}

private data class CopingCompletionNotice(
    val practiceTitle: String,
    val supportiveMessage: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopingToolkitScreen(
    favoritesState: UiState<List<CopingFavorite>>,
    onSaveCustomStrategy: (title: String, category: String, steps: String) -> Unit,
    onDeleteCustomStrategy: (String) -> Unit,
    onLogCopingSession: (strategyId: String, strategyTitle: String, category: String, durationMinutes: Int) -> Unit,
    onNavigateBack: () -> Unit,
    initialCategoryFilter: String = CopingSkillFilterMapper.FILTER_ALL,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember(initialCategoryFilter) {
        mutableStateOf(CopingSkillFilterMapper.resolveToolkitCategory(initialCategoryFilter))
    }
    var breathingRunning by remember { mutableStateOf(false) }
    var breathingPhase by remember { mutableIntStateOf(0) } // 0 Inhale, 1 Hold, 2 Exhale, 3 Rest
    var breathingCycles by remember { mutableIntStateOf(0) }
    var groundingChecks by remember { mutableStateOf(List(5) { false }) }
    var showAddDialog by remember { mutableStateOf(false) }
    var recentCompletion by remember { mutableStateOf<CopingCompletionNotice?>(null) }

    val breathingBody = stringResource(R.string.coping_completion_breathing_body)
    val groundingBody = stringResource(R.string.coping_completion_grounding_body)
    val generalBody = stringResource(R.string.coping_completion_general_body)

    fun recordCompletion(strategyTitle: String, category: String) {
        val normalized = "$strategyTitle $category".lowercase()
        val body = when {
            normalized.contains("breath") || normalized.contains("nervous system") -> breathingBody
            normalized.contains("grounding") -> groundingBody
            else -> generalBody
        }
        recentCompletion = CopingCompletionNotice(
            practiceTitle = strategyTitle,
            supportiveMessage = body
        )
    }

    LaunchedEffect(breathingRunning) {
        if (!breathingRunning) {
            breathingPhase = 0
            return@LaunchedEffect
        }
        while (breathingRunning) {
            for (phase in 0..3) {
                breathingPhase = phase
                delay(4000L)
                if (!breathingRunning) break
            }
            if (breathingRunning) {
                breathingCycles++
            }
        }
    }

    val targetScale = when {
        !breathingRunning -> 0.55f
        breathingPhase == 0 || breathingPhase == 1 -> 1.0f
        else -> 0.55f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (breathingPhase == 0 || breathingPhase == 2) 3800 else 300),
        label = "breathing_scale"
    )

    val phaseText = when (breathingPhase) {
        0 -> "Breathe In (4s)"
        1 -> "Hold Gently (4s)"
        2 -> "Breathe Out (4s)"
        else -> "Rest (4s)"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Coping Strategy Toolkit") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else showAddDialog = true
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add custom coping strategy")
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
            val showAll = selectedCategory == CopingSkillFilterMapper.FILTER_ALL
            val filteredStrategies = remember(selectedCategory) {
                if (showAll) BuiltInCopingResources.strategies
                else BuiltInCopingResources.strategies.filter {
                    it.category.equals(selectedCategory, ignoreCase = true)
                }
            }
            val customList = (favoritesState as? UiState.Success)?.data.orEmpty()
            val filteredCustomList = remember(customList, selectedCategory) {
                if (showAll) customList
                else customList.filter {
                    CopingSkillFilterMapper.resolveToolkitCategory(it.category)
                        .equals(selectedCategory, ignoreCase = true)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                AnimatedVisibility(
                    visible = recentCompletion != null,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically()
                ) {
                    recentCompletion?.let { notice ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                                .testTag("coping_completion_confirmation")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Spa,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.coping_completion_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = notice.practiceTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = notice.supportiveMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                TextButton(
                                    onClick = { recentCompletion = null },
                                    modifier = Modifier.testTag("coping_completion_dismiss_button")
                                ) {
                                    Text(stringResource(R.string.coping_completion_dismiss))
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coping_category_filter_row")
                    ) {
                        items(CopingSkillFilterMapper.filterCategories) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                                modifier = Modifier.testTag(
                                    "coping_filter_${category.lowercase().replace(" ", "_")}"
                                )
                            )
                        }
                    }
                }

                if (!showAll) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("coping_active_filter_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Filtered to: $selectedCategory",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { selectedCategory = CopingSkillFilterMapper.FILTER_ALL },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("coping_clear_filter_button")
                                ) {
                                    Text(stringResource(R.string.coping_filter_clear))
                                }
                            }
                        }
                    }
                }

                // Interactive Box Breathing Pacer
                if (showAll || selectedCategory == CopingSkillFilterMapper.CAT_BREATHWORK) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Interactive Box Breathing",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            val circleColor = MaterialTheme.colorScheme.primary
                            Box(
                                modifier = Modifier.size(132.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = circleColor.copy(alpha = 0.2f),
                                        radius = size.minDimension / 2f
                                    )
                                    drawCircle(
                                        color = circleColor,
                                        radius = (size.minDimension / 2f) * animatedScale
                                    )
                                }
                                Text(
                                    text = if (breathingRunning) phaseText else "Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (breathingCycles > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (breathingCycles == 1) {
                                        "1 cycle completed — stay as long as you'd like"
                                    } else {
                                        "$breathingCycles cycles completed — steady and unhurried"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("breathing_cycles_note")
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isReadOnlyPreview) onReadOnlyBlocked()
                                        else breathingRunning = !breathingRunning
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("toggle_breathing_button")
                                ) {
                                    Text(if (breathingRunning) "Pause Pacer" else "Start 4-4-4-4")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (isReadOnlyPreview) {
                                            onReadOnlyBlocked()
                                        } else {
                                            breathingRunning = false
                                            val mins = (breathingCycles.coerceAtLeast(1) * 16 / 60).coerceAtLeast(2)
                                            onLogCopingSession(
                                                "box_breathing",
                                                "Box Breathing (4-4-4-4)",
                                                "Nervous System Reset",
                                                mins
                                            )
                                            recordCompletion("Box Breathing (4-4-4-4)", "Nervous System Reset")
                                            breathingCycles = 0
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("log_breathing_session_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.coping_breathing_log))
                                }
                            }
                        }
                    }
                }
                }

                // Interactive 5-4-3-2-1 Grounding Checklist
                if (showAll || selectedCategory == CopingSkillFilterMapper.CAT_GROUNDING) {
                item {
                    val groundingLabels = listOf(
                        "5 things you can see around you",
                        "4 things you can physically touch",
                        "3 distinct sounds you can hear",
                        "2 things you can smell",
                        "1 gentle thing you appreciate right now"
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("5-4-3-2-1 Grounding Check", style = MaterialTheme.typography.titleMedium)
                                TextButton(
                                    onClick = {
                                        if (isReadOnlyPreview) onReadOnlyBlocked()
                                        else groundingChecks = List(5) { false }
                                    }
                                ) {
                                    Text("Reset")
                                }
                            }
                            groundingLabels.forEachIndexed { idx, label ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = groundingChecks[idx],
                                        onCheckedChange = { checked ->
                                            if (isReadOnlyPreview) {
                                                onReadOnlyBlocked()
                                            } else {
                                                groundingChecks = groundingChecks.toMutableList().also { it[idx] = checked }
                                            }
                                        }
                                    )
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val completedChecks = groundingChecks.count { it }
                            FilledTonalButton(
                                onClick = {
                                    if (isReadOnlyPreview) {
                                        onReadOnlyBlocked()
                                    } else {
                                        onLogCopingSession(
                                            "grounding_54321",
                                            "5-4-3-2-1 Sensory Grounding",
                                            "Grounding",
                                            3
                                        )
                                        recordCompletion("5-4-3-2-1 Sensory Grounding", "Grounding")
                                        groundingChecks = List(5) { false }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("log_grounding_session_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (completedChecks == 5) {
                                        stringResource(R.string.coping_grounding_complete)
                                    } else {
                                        stringResource(R.string.coping_grounding_log_partial, completedChecks)
                                    }
                                )
                            }
                        }
                    }
                }
                }

                item {
                    Text(
                        text = if (showAll) "Evidence-Based Coping Guides" else "$selectedCategory Guides",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(filteredStrategies, key = { it.id }) { strategy ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strategy.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strategy.durationLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = strategy.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(strategy.summary, style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            strategy.steps.forEachIndexed { i, step ->
                                Text(
                                    text = "${i + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val parsedMins = Regex("\\d+").find(strategy.durationLabel)?.value?.toIntOrNull() ?: 3
                            FilledTonalButton(
                                onClick = {
                                    if (isReadOnlyPreview) {
                                        onReadOnlyBlocked()
                                    } else {
                                        onLogCopingSession(
                                            strategy.id,
                                            strategy.title,
                                            strategy.category,
                                            parsedMins
                                        )
                                        recordCompletion(strategy.title, strategy.category)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("log_strategy_${strategy.id}")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.coping_mark_completed))
                            }
                        }
                    }
                }

                if (filteredCustomList.isNotEmpty()) {
                    item {
                        Text(
                            text = "Your Personal Coping Cards",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(filteredCustomList, key = { it.id }) { custom ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Outlined.Spa,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(custom.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        custom.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(custom.steps, style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FilledTonalButton(
                                        onClick = {
                                            if (isReadOnlyPreview) {
                                                onReadOnlyBlocked()
                                            } else {
                                                onLogCopingSession(
                                                    custom.id,
                                                    custom.title,
                                                    custom.category,
                                                    3
                                                )
                                                recordCompletion(custom.title, custom.category)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("log_custom_${custom.id}")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.coping_mark_completed))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteCustomStrategy(custom.id)
                                    }
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete strategy")
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Grounding") }
        var steps by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Personal Coping Card") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        label = { Text("Strategy Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it.take(50) },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = steps,
                        onValueChange = { steps = it.take(1500) },
                        label = { Text("What helps you step by step?") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomStrategy(title, category, steps)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank() && steps.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyContactsScreen(
    contactsState: UiState<List<EmergencyContact>>,
    userProfile: UserProfile? = null,
    onAddContact: (name: String, relationship: String, phone: String, primary: Boolean) -> Unit,
    onDeleteContact: (String) -> Unit,
    onUpdateSafetyPlan: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onOpenSafetyPathway: () -> Unit = {},
    onNavigateBack: () -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditSafetyPlanDialog by remember { mutableStateOf(false) }

    fun dialNumber(phone: String) {
        if (isReadOnlyPreview) {
            onReadOnlyBlocked()
            return
        }
        launchDialerSafely(context, phone)
    }

    fun textContact(phone: String, message: String) {
        if (isReadOnlyPreview) {
            onReadOnlyBlocked()
            return
        }
        launchSmsSafely(context, phone, message)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Emergency Support & Safety Plan") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else showAddDialog = true
                        },
                        modifier = Modifier.testTag("add_emergency_contact_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add emergency contact")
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Column {
                                    Text(
                                        text = "Feeling overwhelmed or unsafe right now?",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Start a calm, 4-step guided reset with 60-second grounding, 988 options, and your safety plan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Button(
                                onClick = onOpenSafetyPathway,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("emergency_feel_unsafe_button")
                            ) {
                                Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.safety_feel_unsafe_cta))
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CrisisCoralContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "24/7 Crisis Helplines",
                                style = MaterialTheme.typography.titleLarge,
                                color = OnCrisisCoralContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Free, confidential support from trained counselors anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnCrisisCoralContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { dialNumber("988") },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrisisCoral),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("call_988_button")
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Call 988")
                                }
                                FilledTonalButton(
                                    onClick = { textContact("988", "") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("text_988_button")
                                ) {
                                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Text 988")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { textContact("741741", "HOME") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("text_741741_button")
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Text HOME to 741741 (Crisis Text Line)")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { dialNumber("911") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("call_911_button")
                            ) {
                                Text("Call 911 Emergency Services")
                            }
                        }
                    }
                }

                item {
                    PersonalSafetyPlanCard(
                        userProfile = userProfile,
                        contacts = (contactsState as? UiState.Success)?.data.orEmpty(),
                        onEditClick = {
                            if (isReadOnlyPreview) onReadOnlyBlocked()
                            else showEditSafetyPlanDialog = true
                        },
                        isReadOnlyPreview = isReadOnlyPreview
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Trusted Personal Contacts",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = {
                                if (isReadOnlyPreview) onReadOnlyBlocked() else showAddDialog = true
                            }
                        ) {
                            Text("Add Contact")
                        }
                    }
                }

                val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
                if (contacts.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("No trusted contacts added", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add a family member, friend, or clinician so you can call or send a pre-filled SOS check-in message in one tap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(contacts, key = { it.id }) { contact ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name + if (contact.primaryContact) " (Primary)" else "",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${contact.relationship} • ${contact.phoneNumber}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteContact(contact.id)
                                        }
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove contact")
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { dialNumber(contact.phoneNumber) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Call")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            textContact(
                                                contact.phoneNumber,
                                                "Hi ${contact.name}, I'm having a difficult mental health moment and could really use some support right now."
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("SOS Text")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var relationship by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var primary by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Emergency Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it.take(60) },
                        label = { Text("Relationship (e.g. Partner, Therapist)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(30) },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Primary Contact", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = primary, onCheckedChange = { primary = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddContact(name, relationship, phone, primary)
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank() && phone.trim().length >= 3
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEditSafetyPlanDialog) {
        EditSafetyPlanDialog(
            userProfile = userProfile,
            contacts = (contactsState as? UiState.Success)?.data.orEmpty(),
            onDismiss = { showEditSafetyPlanDialog = false },
            onSave = { warningSigns, calmingSteps, distractions, environmentReminders ->
                onUpdateSafetyPlan(warningSigns, calmingSteps, distractions, environmentReminders)
                showEditSafetyPlanDialog = false
            }
        )
    }
}
