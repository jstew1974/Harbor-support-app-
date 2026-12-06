package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyMoodPoint
import com.example.model.MoodEntry
import com.example.model.MoodTrendAnalytics
import com.example.model.MoodTrendRange
import com.example.model.MoodTrendSummary
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarkerVisibilityListener
import com.patrykandpatrick.vico.core.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.core.common.component.TextComponent
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import com.patrykandpatrick.vico.core.common.shape.DashedShape
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun moodDescriptor(score: Double): String = when {
    score < 1.5 -> "Very Low / Struggling"
    score < 2.5 -> "Low"
    score < 3.5 -> "Okay / Neutral"
    score < 4.5 -> "Good"
    else -> "Steady / Very Good"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoodTrendsVisualization(
    entries: List<MoodEntry>,
    selectedRange: MoodTrendRange,
    onRangeSelected: (MoodTrendRange) -> Unit,
    modifier: Modifier = Modifier,
    showRangeToggle: Boolean = true
) {
    val nowMillis = remember(entries, selectedRange) { System.currentTimeMillis() }
    val summary = remember(entries, selectedRange, nowMillis) {
        MoodTrendAnalytics.analyze(
            entries = entries,
            range = selectedRange,
            nowMillis = nowMillis
        )
    }

    var showEnergySeries by remember { mutableStateOf(true) }
    var showDailyTextBreakdown by remember { mutableStateOf(false) }
    var inspectedPoint by remember(selectedRange, entries) {
        mutableStateOf(summary.dailyPoints.lastOrNull())
    }
    val chartTextSummary = remember(summary) { summary.accessibleTextSummary() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceInverse = MaterialTheme.colorScheme.inverseSurface
    val onSurfaceInverse = MaterialTheme.colorScheme.inverseOnSurface

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mood_trends_visualization")
    ) {
        if (showRangeToggle) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trend_range_selector")
            ) {
                val ranges = MoodTrendRange.entries
                ranges.forEachIndexed { index, range ->
                    SegmentedButton(
                        selected = selectedRange == range,
                        onClick = { onRangeSelected(range) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ranges.size
                        ),
                        modifier = Modifier.testTag(
                            if (range == MoodTrendRange.PAST_WEEK) "trend_range_week" else "trend_range_month"
                        )
                    ) {
                        Text(
                            text = if (range == MoodTrendRange.PAST_WEEK) {
                                stringResource(R.string.mood_trends_past_week)
                            } else {
                                stringResource(R.string.mood_trends_past_month)
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (summary.dailyPoints.isEmpty()) {
            EmptyTrendState(
                range = selectedRange,
                hasOlderLogs = entries.isNotEmpty(),
                onSwitchToMonth = if (showRangeToggle && selectedRange == MoodTrendRange.PAST_WEEK && entries.isNotEmpty()) {
                    { onRangeSelected(MoodTrendRange.PAST_MONTH) }
                } else {
                    null
                }
            )
            return
        }

        // KPI Summary Strip
        MoodSummaryStrip(summary = summary)
        Spacer(modifier = Modifier.height(12.dp))

        // Interactive Series Controls & Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = primaryColor, label = "Mood (1–5)")
                if (showEnergySeries) {
                    LegendDot(color = tertiaryColor, label = "Energy (1–5)")
                }
            }
            FilterChip(
                selected = showEnergySeries,
                onClick = { showEnergySeries = !showEnergySeries },
                label = { Text("Energy overlay") },
                modifier = Modifier.testTag("toggle_energy_series")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Vico Cartesian Line/Area Chart
        val modelProducer = remember { CartesianChartModelProducer() }
        LaunchedEffect(summary.dailyPoints, showEnergySeries) {
            val points = summary.dailyPoints
            if (points.isNotEmpty()) {
                modelProducer.runTransaction {
                    lineSeries {
                        series(
                            x = points.map { it.dayIndex },
                            y = points.map { it.avgMood }
                        )
                        if (showEnergySeries) {
                            series(
                                x = points.map { it.dayIndex },
                                y = points.map { it.avgEnergy }
                            )
                        }
                    }
                }
            }
        }

        val xValueFormatter = remember(selectedRange, nowMillis) {
            CartesianValueFormatter { _, value, _ ->
                MoodTrendAnalytics.axisLabelForDayIndex(
                    dayIndex = value.roundToInt(),
                    range = selectedRange,
                    nowMillis = nowMillis
                )
            }
        }

        val yValueFormatter = remember {
            CartesianValueFormatter { _, value, _ ->
                value.roundToInt().toString()
            }
        }

        val rangeProvider = remember(selectedRange) {
            CartesianLayerRangeProvider.fixed(
                minX = 0.0,
                maxX = (selectedRange.days - 1).toDouble(),
                minY = 1.0,
                maxY = 5.0
            )
        }

        val markerVisibilityListener = remember(summary.dailyPoints) {
            object : CartesianMarkerVisibilityListener {
                override fun onShown(
                    marker: CartesianMarker,
                    targets: List<CartesianMarker.Target>
                ) {
                    val xVal = targets.firstOrNull()?.x?.roundToInt() ?: return
                    summary.dailyPoints.minByOrNull { abs(it.dayIndex - xVal) }?.let {
                        inspectedPoint = it
                    }
                }

                override fun onUpdated(
                    marker: CartesianMarker,
                    targets: List<CartesianMarker.Target>
                ) {
                    val xVal = targets.firstOrNull()?.x?.roundToInt() ?: return
                    summary.dailyPoints.minByOrNull { abs(it.dayIndex - xVal) }?.let {
                        inspectedPoint = it
                    }
                }

                override fun onHidden(marker: CartesianMarker) {
                    // Keep the last inspected point visible in the detail card below for readability
                }
            }
        }

        val markerValueFormatter = remember(summary.dailyPoints) {
            DefaultCartesianMarker.ValueFormatter { _, targets ->
                val xVal = targets.firstOrNull()?.x?.roundToInt()
                val point = xVal?.let { targetX ->
                    summary.dailyPoints.minByOrNull { abs(it.dayIndex - targetX) }
                }
                if (point != null) {
                    String.format(
                        Locale.US,
                        "%s • Mood %.1f",
                        point.axisLabel,
                        point.avgMood
                    )
                } else {
                    ""
                }
            }
        }

        ProvideVicoTheme(rememberM3VicoTheme()) {
            val moodPointDot = rememberShapeComponent(
                fill = fill(primaryColor),
                shape = CorneredShape.Pill,
                strokeFill = fill(MaterialTheme.colorScheme.surface),
                strokeThickness = 2.dp
            )
            val energyPointDot = rememberShapeComponent(
                fill = fill(tertiaryColor),
                shape = CorneredShape.Pill,
                strokeFill = fill(MaterialTheme.colorScheme.surface),
                strokeThickness = 1.5.dp
            )

            val moodLine = LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(fill(primaryColor)),
                areaFill = LineCartesianLayer.AreaFill.single(
                    fill(
                        ShaderProvider.verticalGradient(
                            arrayOf(
                                primaryColor.copy(alpha = 0.30f),
                                Color.Transparent
                            )
                        )
                    )
                ),
                pointConnector = LineCartesianLayer.PointConnector.cubic(curvature = 0.35f),
                pointProvider = LineCartesianLayer.PointProvider.single(
                    LineCartesianLayer.point(component = moodPointDot, size = 10.dp)
                )
            )

            val energyLine = LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(fill(tertiaryColor.copy(alpha = 0.85f))),
                pointConnector = LineCartesianLayer.PointConnector.cubic(curvature = 0.35f),
                pointProvider = LineCartesianLayer.PointProvider.single(
                    LineCartesianLayer.point(component = energyPointDot, size = 7.dp)
                )
            )

            val dashedGrid = rememberAxisGuidelineComponent(
                fill = fill(outlineColor.copy(alpha = 0.65f)),
                thickness = 1.dp,
                shape = DashedShape(
                    dashLengthDp = 4f,
                    gapLengthDp = 4f
                )
            )

            val markerLabel = rememberTextComponent(
                color = onSurfaceInverse,
                background = rememberShapeComponent(
                    fill = fill(surfaceInverse),
                    shape = CorneredShape.rounded(8)
                ),
                padding = insets(horizontal = 10.dp, vertical = 5.dp),
                textAlignment = android.text.Layout.Alignment.ALIGN_CENTER
            )

            val markerGuideline = rememberAxisGuidelineComponent(
                fill = fill(primaryColor.copy(alpha = 0.5f)),
                thickness = 1.5.dp,
                shape = DashedShape(
                    dashLengthDp = 5f,
                    gapLengthDp = 3f
                )
            )

            val marker = rememberDefaultCartesianMarker(
                label = markerLabel,
                valueFormatter = markerValueFormatter,
                guideline = markerGuideline
            )

            val bottomSpacing = if (selectedRange == MoodTrendRange.PAST_WEEK) 1 else 6
            val lineProvider = remember(showEnergySeries, moodLine, energyLine) {
                LineCartesianLayer.LineProvider.series(
                    if (showEnergySeries) listOf(moodLine, energyLine) else listOf(moodLine)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Mood and Sleep Rhythm chart. $chartTextSummary"
                    }
            ) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(
                            lineProvider = lineProvider,
                            rangeProvider = rangeProvider
                        ),
                        startAxis = VerticalAxis.rememberStart(
                            label = rememberAxisLabelComponent(color = labelColor),
                            guideline = dashedGrid,
                            valueFormatter = yValueFormatter,
                            itemPlacer = remember { VerticalAxis.ItemPlacer.step({ 1.0 }) }
                        ),
                        bottomAxis = HorizontalAxis.rememberBottom(
                            label = rememberAxisLabelComponent(color = labelColor),
                            guideline = null,
                            valueFormatter = xValueFormatter,
                            itemPlacer = remember(bottomSpacing) {
                                HorizontalAxis.ItemPlacer.aligned(
                                    spacing = { bottomSpacing },
                                    shiftExtremeLines = false
                                )
                            }
                        ),
                        marker = marker,
                        markerVisibilityListener = markerVisibilityListener
                    ),
                    modelProducer = modelProducer,
                    scrollState = rememberVicoScrollState(scrollEnabled = false),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(212.dp)
                        .testTag("mood_vico_chart")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.mood_trends_tap_hint),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )

        // Concise Readable Text Alternative & Screen-Reader Summary
        Spacer(modifier = Modifier.height(10.dp))
        MoodChartTextSummaryCard(
            summaryText = chartTextSummary,
            dailyPoints = summary.dailyPoints,
            expanded = showDailyTextBreakdown,
            onToggleExpanded = { showDailyTextBreakdown = !showDailyTextBreakdown }
        )

        // Selected Day Interactive Inspector Card
        inspectedPoint?.let { point ->
            Spacer(modifier = Modifier.height(10.dp))
            SelectedDayInspectorCard(point = point)
        }

        // Mood Distribution Bar (Scores 1..5)
        Spacer(modifier = Modifier.height(12.dp))
        MoodDistributionBar(summary = summary)
    }
}

@Composable
private fun MoodChartTextSummaryCard(
    summaryText: String,
    dailyPoints: List<DailyMoodPoint>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mood_chart_text_summary")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.mood_trends_text_summary_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (dailyPoints.isNotEmpty()) {
                    TextButton(
                        onClick = onToggleExpanded,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("toggle_chart_daily_breakdown")
                    ) {
                        Text(
                            text = stringResource(
                                if (expanded) R.string.mood_trends_hide_daily_breakdown
                                else R.string.mood_trends_show_daily_breakdown
                            ),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("mood_chart_text_summary_body")
            )
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    dailyPoints.asReversed().forEach { pt ->
                        val moodVal = String.format(Locale.US, "%.1f", pt.avgMood)
                        val sleepVal = String.format(Locale.US, "%.1f", pt.avgSleepHours)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "${pt.fullDateLabel}: mood $moodVal out of 5, ${moodDescriptor(pt.avgMood)}, sleep $sleepVal hours."
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pt.fullDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "$moodVal/5 (${moodDescriptor(pt.avgMood)}) • ${sleepVal}h sleep",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodSummaryStrip(summary: MoodTrendSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val avgMoodText = summary.averageMood?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
        val avgEnergyText = summary.averageEnergy?.let { String.format(Locale.US, "%.1f", it) } ?: "—"

        TrendKpiPill(
            label = "Avg Mood",
            value = "$avgMoodText / 5",
            delta = summary.moodDeltaVsPriorPeriod,
            modifier = Modifier.weight(1.15f)
        )
        TrendKpiPill(
            label = "Avg Energy",
            value = "$avgEnergyText / 5",
            delta = null,
            modifier = Modifier.weight(0.95f)
        )
        TrendKpiPill(
            label = "Logged",
            value = "${summary.loggedDaysCount}/${summary.range.days}d",
            delta = null,
            modifier = Modifier.weight(0.9f)
        )
    }
}

@Composable
private fun TrendKpiPill(
    label: String,
    value: String,
    delta: Double?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (delta != null) {
                val (icon, tint, formatted) = when {
                    delta > 0.1 -> Triple(
                        Icons.AutoMirrored.Filled.TrendingUp,
                        MaterialTheme.colorScheme.primary,
                        String.format(Locale.US, "+%.1f vs prior", delta)
                    )
                    delta < -0.1 -> Triple(
                        Icons.AutoMirrored.Filled.TrendingDown,
                        MaterialTheme.colorScheme.tertiary,
                        String.format(Locale.US, "%.1f vs prior", delta)
                    )
                    else -> Triple(
                        Icons.AutoMirrored.Filled.TrendingFlat,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        "Steady"
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDayInspectorCard(point: DailyMoodPoint) {
    val moodColor = moodScoreColor(point.avgMood.roundToInt())
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_day_inspector")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(moodColor)
                    )
                    Text(
                        text = point.fullDateLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = if (point.entryCount == 1) "1 check-in" else "${point.entryCount} check-ins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InspectorStat(
                    icon = Icons.Filled.Mood,
                    tint = moodColor,
                    text = "${String.format(Locale.US, "%.1f", point.avgMood)}/5 ${moodDescriptor(point.avgMood)}"
                )
                InspectorStat(
                    icon = Icons.Filled.Bolt,
                    tint = MaterialTheme.colorScheme.tertiary,
                    text = "Energy ${String.format(Locale.US, "%.1f", point.avgEnergy)}"
                )
                InspectorStat(
                    icon = Icons.Filled.Bedtime,
                    tint = MaterialTheme.colorScheme.secondary,
                    text = "${String.format(Locale.US, "%.1f", point.avgSleepHours)}h"
                )
            }
            if (point.topEmotions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    point.topEmotions.forEach { emotion ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = emotion,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MoodDistributionBar(summary: MoodTrendSummary) {
    val total = summary.totalCheckIns
    if (total <= 0) return

    val lowCount = (summary.moodDistribution[1] ?: 0) + (summary.moodDistribution[2] ?: 0)
    val midCount = summary.moodDistribution[3] ?: 0
    val highCount = (summary.moodDistribution[4] ?: 0) + (summary.moodDistribution[5] ?: 0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Mood balance for ${summary.range.label}: $lowCount very low or low, $midCount okay or neutral, and $highCount good to very good out of $total check-ins."
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mood Balance (${summary.range.label})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$total check-in${if (total == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            (1..5).forEach { score ->
                val count = summary.moodDistribution[score] ?: 0
                if (count > 0) {
                    Box(
                        modifier = Modifier
                            .weight(count.toFloat())
                            .fillMaxHeight()
                            .background(moodScoreColor(score))
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Low (1–2): $lowCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Okay (3): $midCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Good–Steady (4–5): $highCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyTrendState(
    range: MoodTrendRange,
    hasOlderLogs: Boolean,
    onSwitchToMonth: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mood_trends_empty_state")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (range == MoodTrendRange.PAST_WEEK) Icons.Filled.Insights else Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = if (range == MoodTrendRange.PAST_WEEK) {
                    stringResource(R.string.mood_trends_empty_week)
                } else {
                    stringResource(R.string.mood_trends_empty_month)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasOlderLogs && onSwitchToMonth != null) {
                FilterChip(
                    selected = false,
                    onClick = onSwitchToMonth,
                    label = { Text("View Past Month instead") }
                )
            }
        }
    }
}

/**
 * Backward-compatible wrapper preserving call sites that pass a list of [MoodEntry]
 * and an optional [MoodTrendRange].
 */
@Composable
fun MoodTrendChart(
    entries: List<MoodEntry>,
    modifier: Modifier = Modifier,
    range: MoodTrendRange = MoodTrendRange.PAST_WEEK
) {
    var activeRange by remember(range) { mutableStateOf(range) }
    MoodTrendsVisualization(
        entries = entries,
        selectedRange = activeRange,
        onRangeSelected = { activeRange = it },
        modifier = modifier,
        showRangeToggle = false
    )
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AdherenceRingChart(
    takenCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val ratio = if (totalCount > 0) (takenCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val pct = (ratio * 100).toInt()
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activeColor = MaterialTheme.colorScheme.primary

    val adherenceA11y = if (totalCount > 0) {
        "Medication adherence chart: $pct percent, $takenCount of $totalCount logged doses taken."
    } else {
        "Medication adherence chart: No doses logged yet."
    }

    Box(
        modifier = modifier
            .size(88.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = adherenceA11y
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * ratio,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (totalCount > 0) "$pct%" else "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Adherence",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
