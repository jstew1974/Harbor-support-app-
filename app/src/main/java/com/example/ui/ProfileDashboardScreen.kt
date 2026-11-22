package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiCompanionContext
import com.example.model.AiInteractionStyle
import com.example.model.CopingFavorite
import com.example.model.CopingSession
import com.example.model.DailyPracticeTile
import com.example.model.DoseLog
import com.example.model.GamificationBadge
import com.example.model.JournalEntry
import com.example.model.MoodEntry
import com.example.model.UserProfile
import com.example.model.WellnessGamification
import com.example.ui.theme.MoodGreatColor
import java.text.SimpleDateFormat
import java.util.Locale

private enum class BadgeFilter(val label: String) {
    ALL("All"),
    EARNED("Earned"),
    IN_PROGRESS("In Progress")
}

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
    onDeleteCopingSession: (String) -> Unit,
    onUpdateAiPreferences: (String, AiInteractionStyle) -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenCopingToolkit: () -> Unit,
    onNavigateBack: () -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summary = remember(copingSessions, copingFavorites, moodEntries, journalEntries, doseLogs) {
        WellnessGamification.aggregate(
            copingSessions = copingSessions,
            copingFavorites = copingFavorites,
            moodEntries = moodEntries,
            journalEntries = journalEntries,
            doseLogs = doseLogs
        )
    }

    var badgeFilter by remember { mutableStateOf(BadgeFilter.ALL) }
    var selectedBadge by remember { mutableStateOf<GamificationBadge?>(null) }
    var selectedDayTile by remember { mutableStateOf<DailyPracticeTile?>(null) }
    var showAiSettings by remember { mutableStateOf(false) }

    val filteredBadges = remember(summary.badges, badgeFilter) {
        when (badgeFilter) {
            BadgeFilter.ALL -> summary.badges
            BadgeFilter.EARNED -> summary.badges.filter { it.isUnlocked }
            BadgeFilter.IN_PROGRESS -> summary.badges.filter { !it.isUnlocked }
        }
    }

    val alias = profile?.communityAlias?.takeIf { it.isNotBlank() } ?: "CalmHarbor"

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
                            text = stringResource(R.string.profile_dashboard_subtitle),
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val badgeColumns = if (maxWidth >= 560.dp) 3 else 2

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .testTag("profile_dashboard_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Sanctuary Hero Level & XP Card
                item {
                    ProfileSanctuaryHeroCard(
                        alias = alias,
                        summary = summary,
                        onPracticeCoping = onOpenCopingToolkit
                    )
                }

                // 2. Streaks & 14-Day Coping Rhythm Heatmap
                item {
                    StreakAndRhythmCard(
                        summary = summary,
                        selectedDayTile = selectedDayTile,
                        onSelectDayTile = { selectedDayTile = it }
                    )
                }

                // 2b. AI Companion Personalization Card
                item {
                    AiCompanionPreferenceCard(
                        aiContext = aiContext,
                        onEditPreferences = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else showAiSettings = true
                        },
                        onOpenAiChat = onOpenAiChat
                    )
                }

                // 3. Earned & In-Progress Badges Showcase
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.profile_badges_section),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${summary.earnedBadgesCount} of ${summary.badges.size} unlocked",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BadgeFilter.entries.forEach { filter ->
                                val count = when (filter) {
                                    BadgeFilter.ALL -> summary.badges.size
                                    BadgeFilter.EARNED -> summary.earnedBadgesCount
                                    BadgeFilter.IN_PROGRESS -> summary.badges.size - summary.earnedBadgesCount
                                }
                                FilterChip(
                                    selected = badgeFilter == filter,
                                    onClick = { badgeFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier.testTag("badge_filter_${filter.name.lowercase()}")
                                )
                            }
                        }

                        if (filteredBadges.isEmpty()) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (badgeFilter == BadgeFilter.EARNED) {
                                        "No badges earned yet. Complete your first coping session to unlock First Anchor."
                                    } else {
                                        "Every Harbor badge is unlocked! Amazing consistency."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        } else {
                            val rows = filteredBadges.chunked(badgeColumns)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { rowBadges ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowBadges.forEach { badge ->
                                            BadgeMedallionCard(
                                                badge = badge,
                                                onClick = { selectedBadge = badge },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(badgeColumns - rowBadges.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Coping Strategy Milestones Ladder
                item {
                    CopingMilestonesCard(milestones = summary.milestones)
                }

                // 5. Category Mastery Breakdown
                item {
                    CategoryMasteryCard(
                        categories = summary.categoryMastery,
                        onPracticeCoping = onOpenCopingToolkit
                    )
                }

                // 6. Recent Coping Sessions Log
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

    selectedBadge?.let { badge ->
        AlertDialog(
            onDismissRequest = { selectedBadge = null },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HexBadgeMedallion(badge = badge, size = 84.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = badge.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { badge.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = badgeTierColor(badge.tier),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Text(
                        text = if (badge.isUnlocked) {
                            "Badge Earned • ${badge.criteriaLabel}"
                        } else {
                            "Progress: ${badge.currentProgress} of ${badge.targetProgress} (${badge.criteriaLabel})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (badge.isUnlocked) MoodGreatColor else MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                if (!badge.isUnlocked) {
                    Button(
                        onClick = {
                            selectedBadge = null
                            onOpenCopingToolkit()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SelfImprovement,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Practice Now")
                    }
                } else {
                    Button(onClick = { selectedBadge = null }) {
                        Text("Done")
                    }
                }
            },
            dismissButton = {
                if (!badge.isUnlocked) {
                    TextButton(onClick = { selectedBadge = null }) {
                        Text("Close")
                    }
                }
            }
        )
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
