package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Spa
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiCompanionContext
import com.example.model.AiInteractionStyle
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalScalesAnalytics
import com.example.model.CopingFavorite
import com.example.model.CopingSession
import com.example.model.DailyPracticeTile
import com.example.model.DoseLog
import com.example.model.JournalEntry
import com.example.model.MoodEntry
import com.example.model.UserProfile
import com.example.model.WellnessPracticeAnalytics
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDashboardScreen(
    profile: UserProfile?,
    aiContext: AiCompanionContext,
    copingSessions: List<CopingSession>,
    copingFavorites: List<CopingFavorite>,
    moodEntries: List<MoodEntry>,
    journalEntries: List<JournalEntry>,
    doseLogs: List<DoseLog>,
    clinicalAssessments: List<ClinicalAssessment> = emptyList(),
    onDeleteCopingSession: (String) -> Unit,
    onUpdateAiPreferences: (String, AiInteractionStyle) -> Unit,
    onOpenClinicalCheckIns: () -> Unit = {},
    onOpenAiChat: () -> Unit,
    onOpenCopingToolkit: () -> Unit,
    onNavigateBack: () -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summary = remember(copingSessions, copingFavorites, moodEntries, journalEntries, doseLogs) {
        WellnessPracticeAnalytics.aggregate(
            copingSessions = copingSessions,
            copingFavorites = copingFavorites,
            moodEntries = moodEntries,
            journalEntries = journalEntries,
            doseLogs = doseLogs
        )
    }
    val clinicalSummary = remember(clinicalAssessments) {
        ClinicalScalesAnalytics.summarize(clinicalAssessments, daysWindow = 30)
    }

    var selectedDayTile by remember { mutableStateOf<DailyPracticeTile?>(null) }
    var showAiSettings by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.profile_dashboard_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profile?.communityAlias?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.profile_dashboard_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("profile_back_button")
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
                    .testTag("profile_dashboard_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. 14-Day Practice Heatmap & Non-Punitive Monthly Check-In Summary
                item {
                    PracticeRhythmCard(
                        summary = summary,
                        selectedDayTile = selectedDayTile,
                        onSelectDayTile = { selectedDayTile = it },
                        onPracticeCoping = onOpenCopingToolkit
                    )
                }

                // 1b. Clinical Check-In (PHQ-9 / GAD-7) Link Card
                item {
                    val phq9Cadence = remember(clinicalAssessments) {
                        ClinicalScalesAnalytics.computeMonthlyCadence(
                            clinicalAssessments,
                            com.example.model.ClinicalAssessmentType.PHQ9
                        )
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_clinical_checkins_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${stringResource(R.string.clinical_checkins_care_card_title)} • ${phq9Cadence.badgeText}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = if (clinicalSummary.hasAnyData) {
                                            val phqLabel = clinicalSummary.phq9Latest?.let {
                                                "PHQ-9: $it/27 (${clinicalSummary.phq9SeverityBand})"
                                            } ?: "PHQ-9: Not logged"
                                            val gadLabel = clinicalSummary.gad7Latest?.let {
                                                "GAD-7: $it/21 (${clinicalSummary.gad7SeverityBand})"
                                            } ?: "GAD-7: Not logged"
                                            "$phqLabel • $gadLabel • Screening, not diagnosis"
                                        } else {
                                            "Nothing is lost if you miss a check-in — complete PHQ-9 / GAD-7 (${phq9Cadence.badgeText}) or a 4-question weekly pulse anytime."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenClinicalCheckIns,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_open_clinical_checkins")
                            ) {
                                Text(stringResource(R.string.clinical_scales_open_checkins))
                            }
                        }
                    }
                }

                // 2. AI Companion Personalization Card
                item {
                    AiCompanionPreferenceCard(
                        aiContext = aiContext,
                        onEditPreferences = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else showAiSettings = true
                        },
                        onOpenAiChat = onOpenAiChat
                    )
                }

                // 3. Coping Strategy Milestones Ladder
                item {
                    CopingMilestonesCard(milestones = summary.milestones)
                }

                // 4. Category Mastery Breakdown
                item {
                    CategoryMasteryCard(
                        categories = summary.categoryMastery,
                        onPracticeCoping = onOpenCopingToolkit
                    )
                }

                // 5. Recent Coping Sessions Log
                if (copingSessions.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.profile_recent_sessions_section),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(copingSessions.take(8), key = { it.id }) { session ->
                        CopingSessionHistoryRow(
                            session = session,
                            onDelete = {
                                if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteCopingSession(session.id)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAiSettings) {
        AiCompanionSettingsDialog(
            currentName = aiContext.aiName,
            currentStyle = aiContext.interactionStyle,
            currentMood = aiContext.currentMood,
            onDismiss = { showAiSettings = false },
            onSave = { name, style ->
                onUpdateAiPreferences(name, style)
                showAiSettings = false
            }
        )
    }
}

@Composable
private fun CopingSessionHistoryRow(
    session: CopingSession,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val timeLabel = (session.completedAt ?: session.createdAt)?.toDate()?.let { formatter.format(it) } ?: "Just now"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.strategyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${session.category} • ${session.durationMinutes} min • $timeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete coping session",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
