package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class MoodTrendRange(
    val days: Int,
    val label: String,
    val shortLabel: String
) {
    PAST_WEEK(days = 7, label = "Past Week", shortLabel = "7D"),
    PAST_MONTH(days = 30, label = "Past Month", shortLabel = "30D")
}

data class DailyMoodPoint(
    val dayStartMillis: Long,
    val dayIndex: Int,
    val axisLabel: String,
    val fullDateLabel: String,
    val avgMood: Double,
    val avgEnergy: Double,
    val avgSleepHours: Double,
    val entryCount: Int,
    val topEmotions: List<String>
)

data class MoodTrendSummary(
    val range: MoodTrendRange,
    val dailyPoints: List<DailyMoodPoint>,
    val totalCheckIns: Int,
    val loggedDaysCount: Int,
    val averageMood: Double?,
    val averageEnergy: Double?,
    val averageSleepHours: Double?,
    val moodDeltaVsPriorPeriod: Double?,
    val highestDay: DailyMoodPoint?,
    val lowestDay: DailyMoodPoint?,
    val moodDistribution: Map<Int, Int>,
    val topEmotions: List<Pair<String, Int>>
) {
    /**
     * Concise, human-readable and screen-reader-friendly summary of the chart trend
     * (e.g., "Past 7 days: Average mood 3.9/5, average sleep 7.1 hours, lowest day 3/5, highest day 5/5").
     */
    fun accessibleTextSummary(): String {
        val periodLabel = "Past ${range.days} days"
        if (dailyPoints.isEmpty() || averageMood == null) {
            return "$periodLabel: No mood check-ins logged yet."
        }
        val avgMoodFormatted = String.format(Locale.US, "%.1f", averageMood)
        val parts = mutableListOf("Average mood $avgMoodFormatted/5")
        if (averageSleepHours != null) {
            parts.add("average sleep ${String.format(Locale.US, "%.1f", averageSleepHours)} hours")
        }
        lowestDay?.let { low ->
            parts.add("lowest day ${formatMoodScoreCompact(low.avgMood)}/5 (${low.axisLabel})")
        }
        highestDay?.let { high ->
            parts.add("highest day ${formatMoodScoreCompact(high.avgMood)}/5 (${high.axisLabel})")
        }
        return "$periodLabel: ${parts.joinToString(", ")}."
    }

    private fun formatMoodScoreCompact(score: Double): String {
        val rounded = kotlin.math.round(score * 10.0) / 10.0
        return if (kotlin.math.abs(rounded - kotlin.math.round(rounded)) < 0.05) {
            kotlin.math.round(rounded).toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }
}

object MoodTrendAnalytics {

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun analyze(
        entries: List<MoodEntry>,
        range: MoodTrendRange,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): MoodTrendSummary {
        val todayStart = startOfDayMillis(nowMillis, timeZone)
        val windowStart = addDaysMillis(todayStart, -(range.days - 1), timeZone)
        val windowEndExclusive = addDaysMillis(todayStart, 1, timeZone)
        val priorWindowStart = addDaysMillis(windowStart, -range.days, timeZone)

        val currentEntries = mutableListOf<Pair<Long, MoodEntry>>()
        val priorEntries = mutableListOf<MoodEntry>()

        for (entry in entries) {
            val ts = entry.createdAt?.toDate()?.time ?: nowMillis
            when {
                ts in windowStart until windowEndExclusive -> currentEntries.add(ts to entry)
                ts in priorWindowStart until windowStart -> priorEntries.add(entry)
            }
        }

        val axisPattern = if (range == MoodTrendRange.PAST_WEEK) "EEE" else "MMM d"
        val axisFormatter = SimpleDateFormat(axisPattern, locale).apply {
            this.timeZone = timeZone
        }
        val fullDateFormatter = SimpleDateFormat("EEE, MMM d", locale).apply {
            this.timeZone = timeZone
        }

        val groupedByDay = currentEntries.groupBy { (ts, _) ->
            startOfDayMillis(ts, timeZone)
        }

        val dailyPoints = groupedByDay.entries
            .sortedBy { it.key }
            .map { (dayStart, dayPairs) ->
                val dayEntries = dayPairs.map { it.second }
                val dayOffset = (((dayStart - windowStart).toDouble() / DAY_MILLIS) + 0.5)
                    .toInt()
                    .coerceIn(0, range.days - 1)
                val emotionCounts = dayEntries
                    .flatMap { it.emotions }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .map { it.key }

                val date = Date(dayStart)
                DailyMoodPoint(
                    dayStartMillis = dayStart,
                    dayIndex = dayOffset,
                    axisLabel = axisFormatter.format(date),
                    fullDateLabel = fullDateFormatter.format(date),
                    avgMood = dayEntries.map { it.moodScore.toDouble() }.average(),
                    avgEnergy = dayEntries.map { it.energyLevel.toDouble() }.average(),
                    avgSleepHours = dayEntries.map { it.sleepHours }.average(),
                    entryCount = dayEntries.size,
                    topEmotions = emotionCounts
                )
            }

        val allCurrent = currentEntries.map { it.second }
        val avgMood = if (allCurrent.isNotEmpty()) allCurrent.map { it.moodScore.toDouble() }.average() else null
        val avgEnergy = if (allCurrent.isNotEmpty()) allCurrent.map { it.energyLevel.toDouble() }.average() else null
        val avgSleep = if (allCurrent.isNotEmpty()) allCurrent.map { it.sleepHours }.average() else null
        val priorAvgMood = if (priorEntries.isNotEmpty()) priorEntries.map { it.moodScore.toDouble() }.average() else null
        val delta = if (avgMood != null && priorAvgMood != null) avgMood - priorAvgMood else null

        val distribution = (1..5).associateWith { score ->
            allCurrent.count { it.moodScore.toInt() == score }
        }

        val topEmotions = allCurrent
            .flatMap { it.emotions }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return MoodTrendSummary(
            range = range,
            dailyPoints = dailyPoints,
            totalCheckIns = allCurrent.size,
            loggedDaysCount = dailyPoints.size,
            averageMood = avgMood,
            averageEnergy = avgEnergy,
            averageSleepHours = avgSleep,
            moodDeltaVsPriorPeriod = delta,
            highestDay = dailyPoints.maxByOrNull { it.avgMood },
            lowestDay = dailyPoints.minByOrNull { it.avgMood },
            moodDistribution = distribution,
            topEmotions = topEmotions
        )
    }

    fun axisLabelForDayIndex(
        dayIndex: Int,
        range: MoodTrendRange,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val todayStart = startOfDayMillis(nowMillis, timeZone)
        val windowStart = addDaysMillis(todayStart, -(range.days - 1), timeZone)
        val targetDay = addDaysMillis(windowStart, dayIndex.coerceIn(0, range.days - 1), timeZone)
        val pattern = if (range == MoodTrendRange.PAST_WEEK) "EEE" else "M/d"
        return SimpleDateFormat(pattern, locale).apply {
            this.timeZone = timeZone
        }.format(Date(targetDay))
    }

    private fun startOfDayMillis(millis: Long, timeZone: TimeZone): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun addDaysMillis(baseStartOfDay: Long, deltaDays: Int, timeZone: TimeZone): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = baseStartOfDay
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }.timeInMillis
    }
}
