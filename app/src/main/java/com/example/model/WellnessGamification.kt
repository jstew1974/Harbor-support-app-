package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class BadgeTier {
    BRONZE,
    SILVER,
    GOLD,
    SANCTUARY
}

enum class BadgeIconKey {
    ANCHOR,
    BREATH,
    GROUNDED,
    COMPASS,
    FLAME,
    CROWN,
    ARCHITECT,
    TIMER
}

data class GamificationBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val criteriaLabel: String,
    val currentProgress: Int,
    val targetProgress: Int,
    val isUnlocked: Boolean,
    val tier: BadgeTier,
    val iconKey: BadgeIconKey
) {
    val progressFraction: Float
        get() = if (targetProgress <= 0) 1f else (currentProgress.toFloat() / targetProgress.toFloat()).coerceIn(0f, 1f)
}

data class CopingMilestone(
    val id: String,
    val title: String,
    val description: String,
    val rewardXp: Int,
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

data class GamificationSummary(
    val level: Int,
    val levelTitle: String,
    val totalXp: Int,
    val xpIntoCurrentLevel: Int,
    val xpNeededForNextLevel: Int,
    val levelProgress: Float,
    val currentCopingStreakDays: Int,
    val longestCopingStreakDays: Int,
    val practicedCopingToday: Boolean,
    val currentWellnessStreakDays: Int,
    val longestWellnessStreakDays: Int,
    val totalCopingSessions: Int,
    val totalCopingMinutes: Int,
    val distinctCopingCategories: Int,
    val customStrategiesCount: Int,
    val totalMoodCheckIns: Int,
    val totalJournalEntries: Int,
    val totalTakenDoses: Int,
    val badges: List<GamificationBadge>,
    val earnedBadgesCount: Int,
    val milestones: List<CopingMilestone>,
    val achievedMilestonesCount: Int,
    val categoryMastery: List<CopingCategoryMastery>,
    val practiceRhythm14Days: List<DailyPracticeTile>
)

object WellnessGamification {

    private const val XP_PER_COPING_SESSION = 25
    private const val XP_PER_CUSTOM_STRATEGY = 30
    private const val XP_PER_MOOD_ENTRY = 15
    private const val XP_PER_JOURNAL_ENTRY = 20
    private const val XP_PER_TAKEN_DOSE = 10

    private val levelThresholds = listOf(
        0 to "Quiet Seeker",
        100 to "Gentle Anchor",
        250 to "Calm Navigator",
        450 to "Steady Harbor",
        700 to "Resilient Mariner",
        1000 to "Lighthouse Keeper",
        1350 to "Serene Horizon",
        1750 to "Sanctuary Guide",
        2200 to "Deep Tide Master",
        2750 to "Radiant Beacon"
    )

    fun aggregate(
        copingSessions: List<CopingSession>,
        copingFavorites: List<CopingFavorite>,
        moodEntries: List<MoodEntry>,
        journalEntries: List<JournalEntry>,
        doseLogs: List<DoseLog>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): GamificationSummary {
        val takenDoses = doseLogs.filter {
            it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
        }

        val totalXp = (copingSessions.size * XP_PER_COPING_SESSION) +
            (copingFavorites.size * XP_PER_CUSTOM_STRATEGY) +
            (moodEntries.size * XP_PER_MOOD_ENTRY) +
            (journalEntries.size * XP_PER_JOURNAL_ENTRY) +
            (takenDoses.size * XP_PER_TAKEN_DOSE)

        val levelIndex = levelThresholds.indexOfLast { totalXp >= it.first }.coerceAtLeast(0)
        val level = levelIndex + 1
        val levelTitle = levelThresholds[levelIndex].second
        val currentFloor = levelThresholds[levelIndex].first
        val nextCeiling = levelThresholds.getOrNull(levelIndex + 1)?.first
        val xpIntoLevel = (totalXp - currentFloor).coerceAtLeast(0)
        val xpNeeded = if (nextCeiling != null) (nextCeiling - currentFloor).coerceAtLeast(1) else 0
        val levelProgress = if (nextCeiling == null) {
            1f
        } else {
            (xpIntoLevel.toFloat() / xpNeeded.toFloat()).coerceIn(0f, 1f)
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

        val (currentCopingStreak, longestCopingStreak) = computeStreaks(copingDays, todayKey)
        val (currentWellnessStreak, longestWellnessStreak) = computeStreaks(allWellnessDays, todayKey)
        val practicedToday = todayKey in copingDays

        val totalMinutes = copingSessions.sumOf { it.durationMinutes.toInt().coerceAtLeast(1) }
        val normalizedCategories = copingSessions
            .map { it.category.trim().ifBlank { "Grounding" } }
            .distinctBy { it.lowercase(locale) }
        val distinctCategoriesCount = normalizedCategories.size

        val breathingCount = copingSessions.count { session ->
            val hay = "${session.strategyId} ${session.strategyTitle} ${session.category}".lowercase(locale)
            "breath" in hay || "nervous system" in hay
        }
        val groundingCount = copingSessions.count { session ->
            val hay = "${session.strategyId} ${session.strategyTitle} ${session.category}".lowercase(locale)
            "ground" in hay || "5-4-3-2-1" in hay || "54321" in hay
        }

        val bestStreakForBadge = maxOf(currentCopingStreak, longestCopingStreak)

        val badges = listOf(
            GamificationBadge(
                id = "first_anchor",
                title = "First Anchor",
                subtitle = "Completed your first coping strategy session",
                criteriaLabel = "1 coping session",
                currentProgress = copingSessions.size.coerceAtMost(1),
                targetProgress = 1,
                isUnlocked = copingSessions.size >= 1,
                tier = BadgeTier.BRONZE,
                iconKey = BadgeIconKey.ANCHOR
            ),
            GamificationBadge(
                id = "breath_keeper",
                title = "Breath Keeper",
                subtitle = "Used breathing or nervous system resets 3 times",
                criteriaLabel = "3 breathing resets",
                currentProgress = breathingCount.coerceAtMost(3),
                targetProgress = 3,
                isUnlocked = breathingCount >= 3,
                tier = BadgeTier.SILVER,
                iconKey = BadgeIconKey.BREATH
            ),
            GamificationBadge(
                id = "grounded_soul",
                title = "Grounded Soul",
                subtitle = "Completed 3 sensory or physical grounding practices",
                criteriaLabel = "3 grounding sessions",
                currentProgress = groundingCount.coerceAtMost(3),
                targetProgress = 3,
                isUnlocked = groundingCount >= 3,
                tier = BadgeTier.SILVER,
                iconKey = BadgeIconKey.GROUNDED
            ),
            GamificationBadge(
                id = "steady_rhythm",
                title = "Steady Rhythm",
                subtitle = "Practiced coping skills 3 days in a row",
                criteriaLabel = "3-day coping streak",
                currentProgress = bestStreakForBadge.coerceAtMost(3),
                targetProgress = 3,
                isUnlocked = bestStreakForBadge >= 3,
                tier = BadgeTier.SILVER,
                iconKey = BadgeIconKey.FLAME
            ),
            GamificationBadge(
                id = "toolkit_explorer",
                title = "Toolkit Explorer",
                subtitle = "Practiced across 4 distinct coping categories",
                criteriaLabel = "4 coping categories",
                currentProgress = distinctCategoriesCount.coerceAtMost(4),
                targetProgress = 4,
                isUnlocked = distinctCategoriesCount >= 4,
                tier = BadgeTier.GOLD,
                iconKey = BadgeIconKey.COMPASS
            ),
            GamificationBadge(
                id = "personal_architect",
                title = "Toolkit Architect",
                subtitle = "Authored a custom personal coping card",
                criteriaLabel = "1 custom card",
                currentProgress = copingFavorites.size.coerceAtMost(1),
                targetProgress = 1,
                isUnlocked = copingFavorites.isNotEmpty(),
                tier = BadgeTier.BRONZE,
                iconKey = BadgeIconKey.ARCHITECT
            ),
            GamificationBadge(
                id = "mindful_mariner",
                title = "Mindful Mariner",
                subtitle = "Logged 30+ total mindful minutes of coping practice",
                criteriaLabel = "30 mindful minutes",
                currentProgress = totalMinutes.coerceAtMost(30),
                targetProgress = 30,
                isUnlocked = totalMinutes >= 30,
                tier = BadgeTier.GOLD,
                iconKey = BadgeIconKey.TIMER
            ),
            GamificationBadge(
                id = "week_of_calm",
                title = "Week of Calm",
                subtitle = "Maintained a 7-day consecutive coping practice streak",
                criteriaLabel = "7-day coping streak",
                currentProgress = bestStreakForBadge.coerceAtMost(7),
                targetProgress = 7,
                isUnlocked = bestStreakForBadge >= 7,
                tier = BadgeTier.SANCTUARY,
                iconKey = BadgeIconKey.CROWN
            )
        )

        val milestones = listOf(
            CopingMilestone(
                id = "ms_first_step",
                title = "First Calm Breath",
                description = "Complete your very first guided or personal coping strategy.",
                rewardXp = 25,
                currentCount = copingSessions.size.coerceAtMost(1),
                targetCount = 1,
                unitLabel = "session",
                isAchieved = copingSessions.size >= 1
            ),
            CopingMilestone(
                id = "ms_habit_builder",
                title = "Habit Builder",
                description = "Complete 5 coping strategy sessions to establish an anchor routine.",
                rewardXp = 75,
                currentCount = copingSessions.size.coerceAtMost(5),
                targetCount = 5,
                unitLabel = "sessions",
                isAchieved = copingSessions.size >= 5
            ),
            CopingMilestone(
                id = "ms_versatile_toolkit",
                title = "Versatile Toolkit",
                description = "Practice coping strategies across 3 different categories.",
                rewardXp = 100,
                currentCount = distinctCategoriesCount.coerceAtMost(3),
                targetCount = 3,
                unitLabel = "categories",
                isAchieved = distinctCategoriesCount >= 3
            ),
            CopingMilestone(
                id = "ms_steady_harbor",
                title = "Steady Harbor",
                description = "Reach 10 completed coping strategy sessions.",
                rewardXp = 150,
                currentCount = copingSessions.size.coerceAtMost(10),
                targetCount = 10,
                unitLabel = "sessions",
                isAchieved = copingSessions.size >= 10
            ),
            CopingMilestone(
                id = "ms_half_hour_sanctuary",
                title = "Half-Hour Sanctuary",
                description = "Accumulate 30 mindful minutes of active coping practice.",
                rewardXp = 175,
                currentCount = totalMinutes.coerceAtMost(30),
                targetCount = 30,
                unitLabel = "minutes",
                isAchieved = totalMinutes >= 30
            ),
            CopingMilestone(
                id = "ms_resilience_pillar",
                title = "Resilience Pillar",
                description = "Complete 25 coping sessions to cement long-term emotional agility.",
                rewardXp = 300,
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

        return GamificationSummary(
            level = level,
            levelTitle = levelTitle,
            totalXp = totalXp,
            xpIntoCurrentLevel = xpIntoLevel,
            xpNeededForNextLevel = xpNeeded,
            levelProgress = levelProgress,
            currentCopingStreakDays = currentCopingStreak,
            longestCopingStreakDays = longestCopingStreak,
            practicedCopingToday = practicedToday,
            currentWellnessStreakDays = currentWellnessStreak,
            longestWellnessStreakDays = longestWellnessStreak,
            totalCopingSessions = copingSessions.size,
            totalCopingMinutes = totalMinutes,
            distinctCopingCategories = distinctCategoriesCount,
            customStrategiesCount = copingFavorites.size,
            totalMoodCheckIns = moodEntries.size,
            totalJournalEntries = journalEntries.size,
            totalTakenDoses = takenDoses.size,
            badges = badges,
            earnedBadgesCount = badges.count { it.isUnlocked },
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
        // Calendar-day index using local midnight + DST-safe noon rounding
        val utcDays = (cal.timeInMillis + timeZone.getOffset(cal.timeInMillis)) / 86_400_000L
        return utcDays
    }

    internal fun computeStreaks(activeDayKeys: Set<Long>, todayKey: Long): Pair<Int, Int> {
        if (activeDayKeys.isEmpty()) return 0 to 0

        val sorted = activeDayKeys.sorted()
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        // Current streak stays alive if practiced today OR yesterday
        val anchor = when {
            todayKey in activeDayKeys -> todayKey
            (todayKey - 1L) in activeDayKeys -> todayKey - 1L
            else -> return 0 to longest
        }
        var current = 0
        var cursor = anchor
        while (cursor in activeDayKeys) {
            current++
            cursor -= 1L
        }
        return current to maxOf(longest, current)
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
        // Align baseCal to todayKey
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
