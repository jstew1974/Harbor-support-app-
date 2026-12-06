package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CopingCategoryMastery
import com.example.model.CopingMilestone
import com.example.model.DailyPracticeTile
import com.example.model.WellnessPracticeSummary
import com.example.ui.theme.CalmAmber
import com.example.ui.theme.HarborPine
import com.example.ui.theme.HeroOnScrim
import com.example.ui.theme.MoodGoodColor
import com.example.ui.theme.MoodGreatColor
import com.example.ui.theme.SeafoamSage
import com.example.ui.theme.WarmTerracotta

@Composable
fun PracticeRhythmCard(
    summary: WellnessPracticeSummary,
    selectedDayTile: DailyPracticeTile?,
    onSelectDayTile: (DailyPracticeTile) -> Unit,
    onPracticeCoping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDaysIn14 = summary.practiceRhythm14Days.count {
        it.copingSessionCount > 0 || it.otherWellnessCount > 0
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_rhythm_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_rhythm_section),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "$activeDaysIn14 of 14 days",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Non-punitive monthly check-in & coping totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CalmMetricTile(
                    title = stringResource(R.string.profile_monthly_checkins_label),
                    value = "${summary.daysCheckedInThisMonth}",
                    unit = if (summary.daysCheckedInThisMonth == 1) "day" else "days",
                    footnote = "Mood, journal, meds & coping",
                    accentColor = MoodGreatColor,
                    icon = Icons.Filled.CalendarMonth,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_checkins_tile")
                )
                CalmMetricTile(
                    title = "Coping Practice",
                    value = "${summary.totalCopingSessions}",
                    unit = if (summary.totalCopingSessions == 1) "session" else "sessions",
                    footnote = "${summary.totalCopingMinutes} min of calm logged",
                    accentColor = MaterialTheme.colorScheme.primary,
                    icon = Icons.Filled.SelfImprovement,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coping_sessions_tile")
                )
            }

            // Gentle, non-punitive reassurance note
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gentle_rhythm_note")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.profile_gentle_rhythm_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 14-Day Coping Practice Rhythm Heatmap
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent 14 Days",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tap any day",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val firstWeek = summary.practiceRhythm14Days.take(7)
                val secondWeek = summary.practiceRhythm14Days.drop(7)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PracticeRhythmRow(
                        tiles = firstWeek,
                        selectedKey = selectedDayTile?.dayKey,
                        onSelect = onSelectDayTile
                    )
                    PracticeRhythmRow(
                        tiles = secondWeek,
                        selectedKey = selectedDayTile?.dayKey,
                        onSelect = onSelectDayTile
                    )
                }

                val activeDay = selectedDayTile ?: summary.practiceRhythm14Days.lastOrNull()
                if (activeDay != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeDay.isToday) "Today (${activeDay.shortDateLabel})" else activeDay.shortDateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${activeDay.copingSessionCount} coping • ${activeDay.otherWellnessCount} check-ins",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onPracticeCoping,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_practice_coping_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SelfImprovement,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_practice_cta),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CalmMetricTile(
    title: String,
    value: String,
    unit: String,
    footnote: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = accentColor.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PracticeRhythmRow(
    tiles: List<DailyPracticeTile>,
    selectedKey: Long?,
    onSelect: (DailyPracticeTile) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tiles.forEach { tile ->
            val isSelected = selectedKey == tile.dayKey
            val bgColor = when {
                tile.copingSessionCount >= 2 -> HarborPine
                tile.copingSessionCount == 1 -> MoodGoodColor
                tile.otherWellnessCount > 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val textColor = when {
                tile.copingSessionCount >= 1 -> HeroOnScrim
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val border = when {
                isSelected -> BorderStroke(2.dp, CalmAmber)
                tile.isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                else -> null
            }

            val dayA11y = buildString {
                append(if (tile.isToday) "Today, ${tile.shortDateLabel}" else tile.shortDateLabel)
                append(": ${tile.copingSessionCount} coping ")
                append(if (tile.copingSessionCount == 1) "session" else "sessions")
                append(", ${tile.otherWellnessCount} wellness ")
                append(if (tile.otherWellnessCount == 1) "check-in" else "check-ins")
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bgColor,
                border = border,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .semantics(mergeDescendants = true) {
                        contentDescription = dayA11y
                        selected = isSelected
                    }
                    .clickable { onSelect(tile) }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tile.dayLetter,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (tile.isToday || tile.copingSessionCount > 0) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                    if (tile.copingSessionCount > 0) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(if (tile.copingSessionCount >= 2) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(if (tile.copingSessionCount >= 2) CalmAmber else HeroOnScrim)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CopingMilestonesCard(
    milestones: List<CopingMilestone>,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_milestones_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_milestones_section),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${milestones.count { it.isAchieved }}/${milestones.size} reached",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            val nextUnachievedId = milestones.firstOrNull { !it.isAchieved }?.id

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                milestones.forEachIndexed { index, milestone ->
                    val isLast = index == milestones.lastIndex
                    val isNextTarget = milestone.id == nextUnachievedId
                    MilestoneTimelineRow(
                        milestone = milestone,
                        isNextTarget = isNextTarget,
                        showConnector = !isLast
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestoneTimelineRow(
    milestone: CopingMilestone,
    isNextTarget: Boolean,
    showConnector: Boolean
) {
    val nodeColor = when {
        milestone.isAchieved -> MoodGreatColor
        isNextTarget -> CalmAmber
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val connectorColor = if (milestone.isAchieved) {
        MoodGreatColor.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("milestone_row_${milestone.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(28.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (milestone.isAchieved) nodeColor else Color.Transparent,
                border = BorderStroke(2.dp, nodeColor),
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (milestone.isAchieved) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Reached",
                            tint = HeroOnScrim,
                            modifier = Modifier.size(15.dp)
                        )
                    } else if (isNextTarget) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(CalmAmber)
                        )
                    }
                }
            }
            if (showConnector) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(if (isNextTarget) 64.dp else 46.dp)
                        .background(connectorColor)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnector) 14.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (milestone.isAchieved || isNextTarget) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (milestone.isAchieved) {
                        MoodGreatColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = if (milestone.isAchieved) "Reached" else "In progress",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (milestone.isAchieved) MoodGreatColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = milestone.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isNextTarget || !milestone.isAchieved) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { milestone.progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (isNextTarget) CalmAmber else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Text(
                        text = "${milestone.currentCount}/${milestone.targetCount} ${milestone.unitLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryMasteryCard(
    categories: List<CopingCategoryMastery>,
    onPracticeCoping: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_mastery_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.profile_mastery_section),
                style = MaterialTheme.typography.titleLarge
            )
            if (categories.isEmpty()) {
                Text(
                    text = stringResource(R.string.profile_empty_sessions),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onPracticeCoping) {
                    Text("Open Coping Toolkit")
                }
            } else {
                val barPalette = listOf(HarborPine, MoodGoodColor, CalmAmber, WarmTerracotta, SeafoamSage)
                categories.forEachIndexed { idx, item ->
                    val barColor = barPalette[idx % barPalette.size]
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${item.sessionCount}x • ${item.totalMinutes} min",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { item.shareFraction.coerceIn(0.06f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            }
        }
    }
}
