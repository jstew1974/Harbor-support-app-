package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BadgeIconKey
import com.example.model.BadgeTier
import com.example.model.CopingCategoryMastery
import com.example.model.CopingMilestone
import com.example.model.DailyPracticeTile
import com.example.model.GamificationBadge
import com.example.model.GamificationSummary
import com.example.ui.theme.CalmAmber
import com.example.ui.theme.DeepPineContainer
import com.example.ui.theme.HarborPine
import com.example.ui.theme.HeroOnScrim
import com.example.ui.theme.HeroOnScrimSecondary
import com.example.ui.theme.HeroScrimDeep
import com.example.ui.theme.MoodGoodColor
import com.example.ui.theme.MoodGreatColor
import com.example.ui.theme.SeafoamSage
import com.example.ui.theme.WarmTerracotta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProfileSanctuaryHeroCard(
    alias: String,
    summary: GamificationSummary,
    onPracticeCoping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedLevelProgress by animateFloatAsState(
        targetValue = summary.levelProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "level_ring_progress"
    )
    val initials = alias.trim().take(2).uppercase().ifEmpty { "HB" }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = HeroScrimDeep,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            HeroScrimDeep,
                            DeepPineContainer,
                            HarborPine
                        )
                    )
                )
                .drawBehind {
                    // Subtle sanctuary tide/compass arcs for atmosphere
                    val arcOrigin = Offset(size.width * 0.92f, size.height * 0.14f)
                    listOf(90.dp.toPx(), 150.dp.toPx(), 215.dp.toPx()).forEachIndexed { idx, r ->
                        drawCircle(
                            color = SeafoamSage.copy(alpha = 0.08f - (idx * 0.02f)),
                            radius = r,
                            center = arcOrigin,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Animated Circular XP Ring & Level Crest
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 7.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            drawArc(
                                color = HeroOnScrim.copy(alpha = 0.16f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(SeafoamSage, CalmAmber, SeafoamSage)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedLevelProgress.coerceAtLeast(0.04f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = HeroScrimDeep.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, SeafoamSage.copy(alpha = 0.45f)),
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = HeroOnScrim
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = CalmAmber,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 4.dp)
                        ) {
                            Text(
                                text = "LV ${summary.level}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = HeroScrimDeep,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = alias,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = HeroOnScrim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summary.levelTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = SeafoamSage,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${summary.totalXp} Resilience XP",
                                style = MaterialTheme.typography.labelMedium,
                                color = HeroOnScrim,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (summary.xpNeededForNextLevel > 0) {
                                    "${summary.xpIntoCurrentLevel}/${summary.xpNeededForNextLevel} to Lv ${summary.level + 1}"
                                } else {
                                    "Max Sanctuary Rank"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroOnScrimSecondary.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { animatedLevelProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = CalmAmber,
                            trackColor = HeroOnScrim.copy(alpha = 0.16f)
                        )
                    }
                }

                // Bottom Summary Strip & Quick Practice CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroMetricPill(
                        label = "Badges",
                        value = "${summary.earnedBadgesCount}/${summary.badges.size}",
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Milestones",
                        value = "${summary.achievedMilestonesCount}/${summary.milestones.size}",
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Coping Logs",
                        value = "${summary.totalCopingSessions}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onPracticeCoping,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SeafoamSage,
                        contentColor = HeroScrimDeep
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
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = HeroOnScrim.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, HeroOnScrim.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = HeroOnScrim
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = HeroOnScrimSecondary.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
fun StreakAndRhythmCard(
    summary: GamificationSummary,
    selectedDayTile: DailyPracticeTile?,
    onSelectDayTile: (DailyPracticeTile) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_streaks_card")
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
                    text = stringResource(R.string.profile_streaks_section),
                    style = MaterialTheme.typography.titleLarge
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (summary.practicedCopingToday) {
                        MoodGreatColor.copy(alpha = 0.15f)
                    } else {
                        WarmTerracotta.copy(alpha = 0.15f)
                    }
                ) {
                    Text(
                        text = if (summary.practicedCopingToday) "Active Today" else "Log Today",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.practicedCopingToday) MoodGreatColor else WarmTerracotta,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Dual Streak Highlights
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StreakMetricTile(
                    title = "Coping Streak",
                    value = "${summary.currentCopingStreakDays}",
                    unit = if (summary.currentCopingStreakDays == 1) "day" else "days",
                    footnote = "Best: ${summary.longestCopingStreakDays}d • ${summary.totalCopingMinutes} min",
                    accentColor = WarmTerracotta,
                    icon = Icons.Filled.LocalFireDepartment,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coping_streak_tile")
                )
                StreakMetricTile(
                    title = "Wellness Streak",
                    value = "${summary.currentWellnessStreakDays}",
                    unit = if (summary.currentWellnessStreakDays == 1) "day" else "days",
                    footnote = "Best: ${summary.longestWellnessStreakDays}d • All habits",
                    accentColor = MoodGreatColor,
                    icon = Icons.Filled.AutoAwesome,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wellness_streak_tile")
                )
            }

            // 14-Day Coping Practice Rhythm Heatmap
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "14-Day Practice Rhythm",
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

                // Inline inspected day readout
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
        }
    }
}

@Composable
private fun StreakMetricTile(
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
        color = accentColor.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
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
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bgColor,
                border = border,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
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
fun BadgeMedallionCard(
    badge: GamificationBadge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tierColor = badgeTierColor(badge.tier)
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (badge.isUnlocked) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (badge.isUnlocked) tierColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("badge_card_${badge.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HexBadgeMedallion(
                badge = badge,
                size = 68.dp
            )
            Text(
                text = badge.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (badge.isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = badge.criteriaLabel,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badge.isUnlocked) tierColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = if (badge.isUnlocked) "Earned" else "${badge.currentProgress}/${badge.targetProgress}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (badge.isUnlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun HexBadgeMedallion(
    badge: GamificationBadge,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val tierColor = badgeTierColor(badge.tier)
    val lockedRing = MaterialTheme.colorScheme.outlineVariant
    val lockedFill = MaterialTheme.colorScheme.surfaceContainerHigh
    val progress by animateFloatAsState(
        targetValue = badge.progressFraction,
        animationSpec = tween(durationMillis = 450),
        label = "badge_progress_${badge.id}"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            val hexPath = buildHexagonPath(center, radius * 0.90f)
            if (badge.isUnlocked) {
                drawCircle(
                    color = tierColor.copy(alpha = 0.16f),
                    radius = radius,
                    center = center
                )
                drawPath(
                    path = hexPath,
                    brush = Brush.linearGradient(
                        colors = listOf(tierColor, tierColor.copy(alpha = 0.72f))
                    )
                )
                drawPath(
                    path = buildHexagonPath(center, radius * 0.78f),
                    color = HeroOnScrim.copy(alpha = 0.25f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            } else {
                drawPath(path = hexPath, color = lockedFill)
                drawPath(
                    path = hexPath,
                    color = lockedRing,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Progress arc around locked badge
                val stroke = 3.dp.toPx()
                val inset = stroke / 2f
                drawArc(
                    color = tierColor.copy(alpha = 0.75f),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Icon(
            imageVector = if (badge.isUnlocked) badgeIconVector(badge.iconKey) else Icons.Outlined.Lock,
            contentDescription = badge.title,
            tint = if (badge.isUnlocked) HeroOnScrim else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.42f)
        )
    }
}

private fun buildHexagonPath(center: Offset, radius: Float): Path {
    return Path().apply {
        for (i in 0 until 6) {
            val angleRad = ((-90.0 + i * 60.0) * PI / 180.0)
            val x = center.x + (radius * cos(angleRad)).toFloat()
            val y = center.y + (radius * sin(angleRad)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

fun badgeTierColor(tier: BadgeTier): Color = when (tier) {
    BadgeTier.BRONZE -> WarmTerracotta
    BadgeTier.SILVER -> MoodGoodColor
    BadgeTier.GOLD -> CalmAmber
    BadgeTier.SANCTUARY -> HarborPine
}

fun badgeIconVector(key: BadgeIconKey): ImageVector = when (key) {
    BadgeIconKey.ANCHOR -> Icons.Filled.Anchor
    BadgeIconKey.BREATH -> Icons.Filled.Air
    BadgeIconKey.GROUNDED -> Icons.Filled.Spa
    BadgeIconKey.COMPASS -> Icons.Filled.Explore
    BadgeIconKey.FLAME -> Icons.Filled.LocalFireDepartment
    BadgeIconKey.CROWN -> Icons.Filled.EmojiEvents
    BadgeIconKey.ARCHITECT -> Icons.Filled.WorkspacePremium
    BadgeIconKey.TIMER -> Icons.Filled.Timer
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
        // Vertical timeline rail + node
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
                            contentDescription = "Achieved",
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
                        text = if (milestone.isAchieved) "Achieved" else "+${milestone.rewardXp} XP",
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
