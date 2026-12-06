package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CopingMilestone(
    val id: String,
    val title: String,
    val description: String,
    val currentCount: Int,
    val targetCount: Int,
    val unitLabel: String,
    val isAchieved: Boolean
) {
    val progressFraction: Float
        get() = if (targetCount <= 0) 1f else (currentCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)
}

data class CopingCategoryMastery(
    val category: String,
    val sessionCount: Int,
    val totalMinutes: Int,
    val shareFraction: Float
)

data class DailyPracticeTile(
    val dayKey: Long,
    val dayLetter: String,
    val shortDateLabel: String,
    val copingSessionCount: Int,
    val otherWellnessCount: Int,
    val isToday: Boolean
)

data class WellnessPracticeSummary(
    val practicedCopingToday: Boolean,
    val daysCheckedInThisMonth: Int,
    val totalCopingSessions: Int,
    val totalCopingMinutes: Int,
    val distinctCopingCategories: Int,
    val customStrategiesCount: Int,
    val totalMoodCheckIns: Int,
    val totalJournalEntries: Int,
    val totalTakenDoses: Int,
    val milestones: List<CopingMilestone>,
    val achievedMilestonesCount: Int,
    val categoryMastery: List<CopingCategoryMastery>,
    val practiceRhythm14Days: List<DailyPracticeTile>
)

object WellnessPracticeAnalytics {

    fun aggregate(
        copingSessions: List<CopingSession>,
        copingFavorites: List<CopingFavorite>,
        moodEntries: List<MoodEntry>,
        journalEntries: List<JournalEntry>,
        doseLogs: List<DoseLog>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): WellnessPracticeSummary {
        val takenDoses = doseLogs.filter {
            it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
        }

        val todayKey = dayKeyFor(nowMillis, timeZone)

        val copingCountsByDay = mutableMapOf<Long, Int>()
        copingSessions.forEach { session ->
            val ts = session.completedAt ?: session.createdAt
            val millis = ts?.toDate()?.time ?: nowMillis
            val key = dayKeyFor(millis, timeZone)
            copingCountsByDay[key] = (copingCountsByDay[key] ?: 0) + 1
        }

        val otherWellnessByDay = mutableMapOf<Long, Int>()
        fun addOtherDay(millis: Long?) {
            if (millis == null) return
            val key = dayKeyFor(millis, timeZone)
            otherWellnessByDay[key] = (otherWellnessByDay[key] ?: 0) + 1
        }
        moodEntries.forEach { addOtherDay(it.createdAt?.toDate()?.time) }
        journalEntries.forEach { addOtherDay(it.createdAt?.toDate()?.time) }
        takenDoses.forEach { addOtherDay((it.loggedAt ?: it.createdAt)?.toDate()?.time) }

        val copingDays = copingCountsByDay.keys
        val allWellnessDays = copingDays + otherWellnessByDay.keys

        val practicedToday = todayKey in copingDays
        val daysCheckedInThisMonth = allWellnessDays.count { it in (todayKey - 29L)..todayKey }

        val totalMinutes = copingSessions.sumOf { it.durationMinutes.toInt().coerceAtLeast(1) }
        val normalizedCategories = copingSessions
            .map { it.category.trim().ifBlank { "Grounding" } }
            .distinctBy { it.lowercase(locale) }
        val distinctCategoriesCount = normalizedCategories.size

        val milestones = listOf(
            CopingMilestone(
                id = "ms_first_step",
                title = "First Calm Breath",
                description = "Complete your very first guided or personal coping strategy.",
                currentCount = copingSessions.size.coerceAtMost(1),
                targetCount = 1,
                unitLabel = "session",
                isAchieved = copingSessions.size >= 1
            ),
            CopingMilestone(
                id = "ms_habit_builder",
                title = "Habit Builder",
                description = "Complete 5 coping strategy sessions to establish an anchor routine.",
                currentCount = copingSessions.size.coerceAtMost(5),
                targetCount = 5,
                unitLabel = "sessions",
                isAchieved = copingSessions.size >= 5
            ),
            CopingMilestone(
                id = "ms_versatile_toolkit",
                title = "Versatile Toolkit",
                description = "Practice coping strategies across 3 different categories.",
                currentCount = distinctCategoriesCount.coerceAtMost(3),
                targetCount = 3,
                unitLabel = "categories",
                isAchieved = distinctCategoriesCount >= 3
            ),
            CopingMilestone(
                id = "ms_steady_harbor",
                title = "Steady Harbor",
                description = "Reach 10 completed coping strategy sessions.",
                currentCount = copingSessions.size.coerceAtMost(10),
                targetCount = 10,
                unitLabel = "sessions",
                isAchieved = copingSessions.size >= 10
            ),
            CopingMilestone(
                id = "ms_half_hour_sanctuary",
                title = "Half-Hour Sanctuary",
                description = "Accumulate 30 mindful minutes of active coping practice.",
                currentCount = totalMinutes.coerceAtMost(30),
                targetCount = 30,
                unitLabel = "minutes",
                isAchieved = totalMinutes >= 30
            ),
            CopingMilestone(
                id = "ms_resilience_pillar",
                title = "Resilience Pillar",
                description = "Complete 25 coping sessions to support long-term emotional steadiness.",
                currentCount = copingSessions.size.coerceAtMost(25),
                targetCount = 25,
                unitLabel = "sessions",
                isAchieved = copingSessions.size >= 25
            )
        )

        val groupedCategories = copingSessions
            .groupBy { it.category.trim().ifBlank { "Grounding" } }
            .map { (cat, list) ->
                CopingCategoryMastery(
                    category = cat,
                    sessionCount = list.size,
                    totalMinutes = list.sumOf { it.durationMinutes.toInt().coerceAtLeast(1) },
                    shareFraction = if (copingSessions.isEmpty()) 0f else list.size.toFloat() / copingSessions.size.toFloat()
                )
            }
            .sortedByDescending { it.sessionCount }

        val practiceRhythm = build14DayRhythm(
            todayKey = todayKey,
            copingCountsByDay = copingCountsByDay,
            otherWellnessByDay = otherWellnessByDay,
            timeZone = timeZone,
            locale = locale
        )

        return WellnessPracticeSummary(
            practicedCopingToday = practicedToday,
            daysCheckedInThisMonth = daysCheckedInThisMonth,
            totalCopingSessions = copingSessions.size,
            totalCopingMinutes = totalMinutes,
            distinctCopingCategories = distinctCategoriesCount,
            customStrategiesCount = copingFavorites.size,
            totalMoodCheckIns = moodEntries.size,
            totalJournalEntries = journalEntries.size,
            totalTakenDoses = takenDoses.size,
            milestones = milestones,
            achievedMilestonesCount = milestones.count { it.isAchieved },
            categoryMastery = groupedCategories,
            practiceRhythm14Days = practiceRhythm
        )
    }

    internal fun dayKeyFor(millis: Long, timeZone: TimeZone): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis + timeZone.getOffset(cal.timeInMillis)) / 86_400_000L
    }

    private fun build14DayRhythm(
        todayKey: Long,
        copingCountsByDay: Map<Long, Int>,
        otherWellnessByDay: Map<Long, Int>,
        timeZone: TimeZone,
        locale: Locale
    ): List<DailyPracticeTile> {
        val dayLetterFormat = SimpleDateFormat("EEEEE", locale).apply { this.timeZone = timeZone }
        val shortDateFormat = SimpleDateFormat("MMM d", locale).apply { this.timeZone = timeZone }
        val baseCal = Calendar.getInstance(timeZone).apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calTodayKey = dayKeyFor(baseCal.timeInMillis, timeZone)
        val deltaDays = (todayKey - calTodayKey).toInt()
        baseCal.add(Calendar.DAY_OF_YEAR, deltaDays)

        return (13 downTo 0).map { daysAgo ->
            val c = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = todayKey - daysAgo.toLong()
            val date = Date(c.timeInMillis)
            DailyPracticeTile(
                dayKey = key,
                dayLetter = dayLetterFormat.format(date).uppercase(locale).take(1),
                shortDateLabel = shortDateFormat.format(date),
                copingSessionCount = copingCountsByDay[key] ?: 0,
                otherWellnessCount = otherWellnessByDay[key] ?: 0,
                isToday = daysAgo == 0
            )
        }
    }
}
