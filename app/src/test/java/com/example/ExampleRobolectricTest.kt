package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.biometric.BiometricManager
import com.example.core.BiometricAuthManager
import com.example.core.ReviewModeConfig
import com.example.data.AiSupportRepository
import com.example.data.ClinicalReportAiGenerator
import com.example.data.LocalReviewHarborRepository
import com.example.data.PdfReportOptions
import com.example.data.ReportExporter
import com.example.model.AiCompanionContext
import com.example.model.AiInteractionStyle
import com.example.model.CopingFavorite
import com.example.model.CopingSession
import com.example.model.CopingSkillFilterMapper
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.MoodTrendAnalytics
import com.example.model.MoodTrendRange
import com.example.model.CopingMilestone
import com.example.model.StructuredClinicalReport
import com.example.model.StructuredJournalPrompt
import com.example.model.UserProfile
import com.example.model.WellnessPracticeAnalytics
import com.example.model.WellnessPracticeSummary
import com.example.notifications.MedicationScheduler
import com.example.viewmodel.HarborViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context returns Harbor`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Harbor", appName)
    }

    @Test
    fun `computeInitialDelayMillis rolls over to next day when target time already passed`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 20, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val delay = MedicationScheduler.computeInitialDelayMillis(hour = 8, minute = 0, now = now)
        val eighteenHoursMs = 18L * 60L * 60L * 1000L
        assertEquals(eighteenHoursMs, delay)
    }

    @Test
    fun `clinical report summary redacts journal text when includeJournalExcerpts is false`() {
        val summary = ReportExporter.buildPlainTextSummary(
            daysWindow = 30,
            moods = listOf(MoodEntry(moodScore = 4, energyLevel = 3, sleepHours = 7.5)),
            medications = listOf(Medication(name = "Sertraline", dosage = "50 mg", reminderHour = 8, reminderMinute = 0)),
            doseLogs = listOf(DoseLog(medicationName = "Sertraline", dosage = "50 mg", status = DoseStatus.TAKEN.name, scheduledTime = "08:00 AM")),
            journalEntries = emptyList(),
            includeJournalExcerpts = false
        )
        assertTrue(summary.contains("Sertraline"))
        assertTrue(summary.contains("Journal text redacted per user privacy selection"))
    }

    @Test
    fun `BiometricAuthManager builds valid PromptInfo for fingerprint face and device credential`() {
        val authenticatorsWithCredential = BiometricAuthManager.resolveAuthenticators(allowDeviceCredential = true)
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            authenticatorsWithCredential
        )

        val promptInfo = BiometricAuthManager.buildPromptInfo(
            title = "Mood Tracking Locked",
            subtitle = "Use your fingerprint or face",
            description = "Confirm your identity to unlock mood records",
            allowDeviceCredential = true
        )
        assertEquals("Mood Tracking Locked", promptInfo.title)
        assertEquals(authenticatorsWithCredential, promptInfo.allowedAuthenticators)

        val biometricOnlyPrompt = BiometricAuthManager.buildPromptInfo(
            title = "Private Journal Locked",
            subtitle = "Biometrics only",
            description = "Confirm with fingerprint or face",
            allowDeviceCredential = false
        )
        assertEquals("Cancel", biometricOnlyPrompt.negativeButtonText)
        assertNotNull(BiometricAuthManager.createEnrollIntent().action)
    }

    @Test
    fun `MoodTrendAnalytics buckets past week daily averages and computes delta vs prior week`() {
        val utc = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.NOVEMBER, 20, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        fun tsDaysAgo(daysAgo: Int, hour: Int = 10): Timestamp {
            val c = (nowCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, hour)
            }
            return Timestamp(Date(c.timeInMillis))
        }

        val entries = listOf(
            // Today: two check-ins averaging mood 4.5, energy 4.0
            MoodEntry(id = "1", moodScore = 4, energyLevel = 3, sleepHours = 7.0, emotions = listOf("Calm"), createdAt = tsDaysAgo(0, 9)),
            MoodEntry(id = "2", moodScore = 5, energyLevel = 5, sleepHours = 8.0, emotions = listOf("Calm", "Grateful"), createdAt = tsDaysAgo(0, 14)),
            // 3 days ago: mood 3, energy 3
            MoodEntry(id = "3", moodScore = 3, energyLevel = 3, sleepHours = 6.5, emotions = listOf("Tired"), createdAt = tsDaysAgo(3, 12)),
            // Prior week (10 days ago): mood 2
            MoodEntry(id = "4", moodScore = 2, energyLevel = 2, sleepHours = 5.5, emotions = listOf("Anxious"), createdAt = tsDaysAgo(10, 11))
        )

        val weekSummary = MoodTrendAnalytics.analyze(
            entries = entries,
            range = MoodTrendRange.PAST_WEEK,
            nowMillis = nowCal.timeInMillis,
            timeZone = utc,
            locale = Locale.US
        )

        assertEquals(3, weekSummary.totalCheckIns)
        assertEquals(2, weekSummary.loggedDaysCount)
        assertEquals(4.0, weekSummary.averageMood!!, 0.001)
        assertEquals(2.0, weekSummary.moodDeltaVsPriorPeriod!!, 0.001)

        val todayBucket = weekSummary.dailyPoints.last()
        assertEquals(6, todayBucket.dayIndex)
        assertEquals(4.5, todayBucket.avgMood, 0.001)
        assertEquals(2, todayBucket.entryCount)
        assertEquals("Calm", todayBucket.topEmotions.first())
    }

    @Test
    fun `MoodTrendAnalytics past month includes 30 day window and excludes older entries`() {
        val utc = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.NOVEMBER, 20, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        fun tsDaysAgo(daysAgo: Int): Timestamp {
            val c = (nowCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 10)
            }
            return Timestamp(Date(c.timeInMillis))
        }

        val entries = listOf(
            MoodEntry(id = "m1", moodScore = 4, energyLevel = 4, sleepHours = 7.5, emotions = listOf("Hopeful"), createdAt = tsDaysAgo(1)),
            MoodEntry(id = "m2", moodScore = 2, energyLevel = 2, sleepHours = 6.0, emotions = listOf("Anxious"), createdAt = tsDaysAgo(25)),
            MoodEntry(id = "m3", moodScore = 5, energyLevel = 5, sleepHours = 8.0, emotions = listOf("Peaceful"), createdAt = tsDaysAgo(40))
        )

        val monthSummary = MoodTrendAnalytics.analyze(
            entries = entries,
            range = MoodTrendRange.PAST_MONTH,
            nowMillis = nowCal.timeInMillis,
            timeZone = utc,
            locale = Locale.US
        )

        assertEquals(2, monthSummary.totalCheckIns)
        assertEquals(2, monthSummary.loggedDaysCount)
        assertEquals(3.0, monthSummary.averageMood!!, 0.001)
        assertEquals(-2.0, monthSummary.moodDeltaVsPriorPeriod!!, 0.001)
        assertEquals(1, monthSummary.moodDistribution[4])
        assertEquals(1, monthSummary.moodDistribution[2])

        val emptySummary = MoodTrendAnalytics.analyze(
            entries = emptyList(),
            range = MoodTrendRange.PAST_WEEK,
            nowMillis = nowCal.timeInMillis,
            timeZone = utc,
            locale = Locale.US
        )
        assertEquals(0, emptySummary.totalCheckIns)
        assertNull(emptySummary.averageMood)
    }

    @Test
    fun `ReportExporter computes medication adherence, scopes FileProvider URI, builds secure share intents, and clears cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ReportExporter.clearCachedReports(context)

        val now = Date()
        val meds = listOf(
            Medication(id = "med1", name = "Sertraline", dosage = "50 mg", reminderHour = 8, reminderMinute = 0, active = true)
        )
        val logs = listOf(
            DoseLog(id = "l1", medicationId = "med1", medicationName = "Sertraline", dosage = "50 mg", scheduledTime = "08:00 AM", status = DoseStatus.TAKEN.name, loggedAt = Timestamp(now)),
            DoseLog(id = "l2", medicationId = "med1", medicationName = "Sertraline", dosage = "50 mg", scheduledTime = "08:00 AM", status = DoseStatus.LATE.name, loggedAt = Timestamp(now)),
            DoseLog(id = "l3", medicationId = "med1", medicationName = "Sertraline", dosage = "50 mg", scheduledTime = "08:00 AM", status = DoseStatus.SKIPPED.name, loggedAt = Timestamp(now))
        )
        val moods = listOf(
            MoodEntry(id = "e1", moodScore = 4, energyLevel = 4, sleepHours = 7.5, emotions = listOf("Calm", "Hopeful"), note = "Good therapy session", createdAt = Timestamp(now)),
            MoodEntry(id = "e2", moodScore = 3, energyLevel = 2, sleepHours = 6.0, emotions = listOf("Tired"), note = "Busy afternoon", createdAt = Timestamp(Date(now.time - 86_400_000L)))
        )

        val stats = ReportExporter.buildMedicationAdherenceStats(meds, logs)
        assertEquals(1, stats.size)
        assertEquals(67, stats.first().adherencePercent)
        assertEquals(1, stats.first().takenCount)
        assertEquals(1, stats.first().lateCount)
        assertEquals(1, stats.first().skippedCount)

        val summary = ReportExporter.buildPlainTextSummary(
            daysWindow = 30,
            moods = moods,
            medications = meds,
            doseLogs = logs,
            journalEntries = emptyList(),
            includeJournalExcerpts = false,
            includeMoodLogs = true,
            includeMedicationAdherence = true,
            patientLabel = "A. Rivera",
            clinicianName = "Dr. Patel"
        )
        assertTrue(summary.contains("Patient: A. Rivera"))
        assertTrue(summary.contains("Prepared For: Dr. Patel"))
        assertTrue(summary.contains("67% adherence"))

        // Verify FileProvider configuration maps cacheDir/reports/ cleanly to a content:// URI
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val testPdfFile = File(reportsDir, "harbor_clinical_report_30d_test.pdf").apply {
            writeText("%PDF-1.4\n%%EOF\n")
        }
        val scopedUri = ReportExporter.createScopedReportUri(context, testPdfFile)
        assertEquals("content", scopedUri.scheme)
        assertEquals("${context.packageName}.fileprovider", scopedUri.authority)

        // Verify secure system Share Intent (ACTION_SEND, application/pdf, ClipData, READ permission)
        val shareIntent = ReportExporter.buildSharePdfIntent(scopedUri, daysWindow = 30, clinicianName = "Dr. Patel")
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("application/pdf", shareIntent.type)
        assertEquals(scopedUri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java))
        assertNotNull(shareIntent.clipData)
        assertEquals(scopedUri, shareIntent.clipData?.getItemAt(0)?.uri)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertTrue(shareIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().contains("Dr. Patel"))

        // Verify PDF Preview Intent (ACTION_VIEW, application/pdf, READ permission)
        val viewIntent = ReportExporter.buildViewPdfIntent(scopedUri)
        assertEquals(Intent.ACTION_VIEW, viewIntent.action)
        assertEquals("application/pdf", viewIntent.type)
        assertEquals(scopedUri, viewIntent.data)
        assertTrue((viewIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        // Verify local report cache cleanup
        val deletedCount = ReportExporter.clearCachedReports(context)
        assertTrue(deletedCount >= 1)
        assertTrue(!testPdfFile.exists())
    }

    @Test
    fun `LocalReviewHarborRepository provides 30-day sample data and supports live local CRUD`() = runTest {
        val repo = LocalReviewHarborRepository()
        val uid = ReviewModeConfig.REVIEW_USER_ID

        val initialMoods = repo.observeMoodEntries(uid).first()
        val initialMeds = repo.observeMedications(uid).first()
        val initialLogs = repo.observeDoseLogs(uid).first()
        val initialJournals = repo.observeJournalEntries(uid).first()
        val initialPosts = repo.observeCommunityPosts(uid).first()

        assertTrue(initialMoods.size >= 10)
        assertTrue(initialMeds.size >= 2)
        assertTrue(initialLogs.size >= 6)
        assertTrue(initialJournals.isNotEmpty())
        assertTrue(initialPosts.isNotEmpty())

        // Verify both 7-day and 30-day trend analytics produce rich buckets & trend delta
        val weekSummary = MoodTrendAnalytics.analyze(initialMoods, MoodTrendRange.PAST_WEEK)
        val monthSummary = MoodTrendAnalytics.analyze(initialMoods, MoodTrendRange.PAST_MONTH)
        assertTrue(weekSummary.loggedDaysCount >= 5)
        assertNotNull(weekSummary.moodDeltaVsPriorPeriod)
        assertTrue(monthSummary.loggedDaysCount > weekSummary.loggedDaysCount)

        // Verify live local mutations update flows immediately
        assertTrue(repo.addMoodEntry(uid, 5, 4, 8.0, listOf("Calm"), "Review check-in").isSuccess)
        assertEquals(initialMoods.size + 1, repo.observeMoodEntries(uid).first().size)

        assertTrue(repo.logDose(uid, initialMeds.first(), DoseStatus.TAKEN, "Reviewed").isSuccess)
        assertEquals(initialLogs.size + 1, repo.observeDoseLogs(uid).first().size)

        val firstPost = initialPosts.first()
        assertTrue(repo.toggleCommunitySupport(uid, firstPost.id).isSuccess)
        val updatedPost = repo.observeCommunityPosts(uid).first().first { it.id == firstPost.id }
        assertEquals(firstPost.supportCount + 1L, updatedPost.supportCount)

        val initialCopingSessions = repo.observeCopingSessions(uid).first()
        assertTrue(initialCopingSessions.size >= 10)
        assertTrue(
            repo.logCopingSession(
                userId = uid,
                strategyId = "box_breathing",
                strategyTitle = "Box Breathing (4-4-4-4)",
                category = "Nervous System Reset",
                durationMinutes = 4,
                reliefRating = 5
            ).isSuccess
        )
        assertEquals(initialCopingSessions.size + 1, repo.observeCopingSessions(uid).first().size)
    }

    @Test
    fun `WellnessPracticeAnalytics aggregates 14-day rhythm, monthly check-ins, and milestones without gamified fields`() = runTest {
        val utc = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.NOVEMBER, 20, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        fun tsAgo(daysAgo: Int): Timestamp {
            val c = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            return Timestamp(Date(c.timeInMillis))
        }

        val sessions = listOf(
            CopingSession(id = "c1", strategyId = "box_breathing", strategyTitle = "Box Breathing", category = "Nervous System Reset", durationMinutes = 5, completedAt = tsAgo(0)),
            CopingSession(id = "c2", strategyId = "box_breathing", strategyTitle = "Box Breathing", category = "Nervous System Reset", durationMinutes = 5, completedAt = tsAgo(1)),
            CopingSession(id = "c3", strategyId = "grounding_54321", strategyTitle = "5-4-3-2-1 Grounding", category = "Grounding", durationMinutes = 6, completedAt = tsAgo(1)),
            CopingSession(id = "c4", strategyId = "cognitive_reframe", strategyTitle = "Thought Check", category = "Cognitive Reframing", durationMinutes = 5, completedAt = tsAgo(2)),
            CopingSession(id = "c5", strategyId = "pmr", strategyTitle = "Progressive Muscle Release", category = "Somatic Calm", durationMinutes = 6, completedAt = tsAgo(3)),
            CopingSession(id = "c6", strategyId = "box_breathing", strategyTitle = "Box Breathing", category = "Nervous System Reset", durationMinutes = 4, completedAt = tsAgo(6))
        )
        val favorites = listOf(
            CopingFavorite(id = "f1", title = "Cold Water Reset", category = "Grounding", steps = "Splash cool water")
        )
        val moods = listOf(
            MoodEntry(id = "m1", moodScore = 4, energyLevel = 4, sleepHours = 7.5, createdAt = tsAgo(4))
        )

        val summary = WellnessPracticeAnalytics.aggregate(
            copingSessions = sessions,
            copingFavorites = favorites,
            moodEntries = moods,
            journalEntries = emptyList(),
            doseLogs = emptyList(),
            nowMillis = nowCal.timeInMillis,
            timeZone = utc,
            locale = Locale.US
        )

        assertTrue(summary.practicedCopingToday)
        assertEquals(6, summary.totalCopingSessions)
        assertEquals(31, summary.totalCopingMinutes)
        assertEquals(4, summary.distinctCopingCategories)
        assertEquals(14, summary.practiceRhythm14Days.size)
        assertEquals(6, summary.daysCheckedInThisMonth) // Days 0, 1, 2, 3, 4, 6

        val milestonesById = summary.milestones.associateBy { it.id }
        assertTrue(milestonesById.getValue("ms_first_step").isAchieved)
        assertTrue(milestonesById.getValue("ms_habit_builder").isAchieved)
        assertTrue(milestonesById.getValue("ms_versatile_toolkit").isAchieved)
        assertTrue(milestonesById.getValue("ms_half_hour_sanctuary").isAchieved)
        assertTrue(!milestonesById.getValue("ms_steady_harbor").isAchieved) // 6/10

        // Ensure no state models contain xp, level, streak, longestStreak, or badges fields
        val forbiddenFieldFragments = listOf("xp", "level", "streak", "badge")
        val stateModels = listOf(
            WellnessPracticeSummary::class.java,
            CopingMilestone::class.java,
            UserProfile::class.java,
            CopingSession::class.java,
            StructuredClinicalReport::class.java
        )
        stateModels.forEach { modelClass ->
            modelClass.declaredFields.forEach { field ->
                val name = field.name.lowercase(Locale.US)
                forbiddenFieldFragments.forEach { forbidden ->
                    assertTrue(
                        "Unexpected gamified field ${modelClass.simpleName}.${field.name}",
                        !name.contains(forbidden)
                    )
                }
            }
        }

        // Verify the 30-day sample dataset clinician export contains no gamified terms
        val repo = LocalReviewHarborRepository(nowMillis = nowCal.timeInMillis)
        val uid = ReviewModeConfig.REVIEW_USER_ID
        val plainExport = ReportExporter.buildPlainTextSummary(
            daysWindow = 30,
            moods = repo.observeMoodEntries(uid).first(),
            medications = repo.observeMedications(uid).first(),
            doseLogs = repo.observeDoseLogs(uid).first(),
            journalEntries = repo.observeJournalEntries(uid).first(),
            includeJournalExcerpts = true
        ).lowercase(Locale.US)
        assertTrue(!plainExport.contains("xp"))
        assertTrue(!plainExport.contains("streak"))
        assertTrue(!plainExport.contains("badge"))
    }

    @Test
    fun `AiSupportRepository injects dynamic variables, enforces safety protocol, and uses Gemini 3_8 Flash at temp 0_6`() {
        assertEquals("gemini-3.8-flash", AiSupportRepository.MODEL_NAME)
        assertEquals(0.6f, AiSupportRepository.TEMPERATURE, 0.0001f)

        val context = AiCompanionContext(
            aiName = "Anchor",
            interactionStyle = AiInteractionStyle.CALMING,
            currentMood = "Low (2/5 • Anxious, Tired)",
            recentThemes = listOf("Anxious", "Tired", "Overwhelmed")
        )
        val systemPrompt = AiSupportRepository.buildSystemInstruction(context)

        assertTrue(systemPrompt.contains("You are Anchor"))
        assertTrue(systemPrompt.contains("Active Interaction Style: Calming"))
        assertTrue(systemPrompt.contains("Current User Mood Context: Low (2/5 • Anxious, Tired)"))
        assertTrue(systemPrompt.contains("Recent Themes: Anxious, Tired, Overwhelmed"))
        assertTrue(systemPrompt.contains("988"))
        assertTrue(systemPrompt.contains("741741"))
        assertTrue(systemPrompt.contains("Journal Prompt Generation Mode"))

        assertEquals(AiInteractionStyle.DIRECT, AiInteractionStyle.fromRaw("Direct"))
        assertEquals(AiInteractionStyle.EMPATHETIC, AiInteractionStyle.fromRaw("UnknownValue"))

        val aiRepo = AiSupportRepository()
        assertTrue(aiRepo.containsCrisisSignal("I don't want to live anymore"))
        assertTrue(!aiRepo.containsCrisisSignal("I feel a little tired after work"))
    }

    @Test
    fun `LocalReviewHarborRepository persists AI companion name and interaction style updates`() = runTest {
        val repo = LocalReviewHarborRepository()
        val uid = ReviewModeConfig.REVIEW_USER_ID

        val initial = repo.observeUserProfile(uid).first()
        assertNotNull(initial)
        assertEquals("Harbor", initial!!.resolvedAiName())
        assertEquals(AiInteractionStyle.EMPATHETIC, initial.parsedInteractionStyle())

        val updateResult = repo.updateAiPreferences(uid, "Sage", AiInteractionStyle.DIRECT.apiValue)
        assertTrue(updateResult.isSuccess)

        val updated = repo.observeUserProfile(uid).first()
        assertEquals("Sage", updated?.resolvedAiName())
        assertEquals(AiInteractionStyle.DIRECT, updated?.parsedInteractionStyle())

        val saveJournal = repo.addJournalEntry(
            userId = uid,
            title = "Evening Pause",
            body = "Right now, my body feels lighter after stepping outside.",
            moodTag = "Peaceful",
            gratitude = "Cool evening breeze",
            promptUsed = "Where do you notice ease in your body?",
            promptCategory = "Grounding & Calm"
        )
        assertTrue(saveJournal.isSuccess)
        val latestJournal = repo.observeJournalEntries(uid).first().first()
        assertEquals("Grounding & Calm", latestJournal.promptCategory)
    }

    @Test
    fun `AiSupportRepository parses structured journal prompt JSON and maps coping tags to toolkit filters`() {
        val rawJson = """
            {
              "category": "Self-Compassion",
              "prompt_text": "What is one kind boundary you can honor for yourself this evening?",
              "gentle_starter": "Right now, what I need most is...",
              "recommended_coping_tag": "CBT Reframing"
            }
        """.trimIndent()

        val parsed = AiSupportRepository.parseStructuredJournalPrompt(rawJson)
        assertEquals("Self-Compassion", parsed.category)
        assertEquals("What is one kind boundary you can honor for yourself this evening?", parsed.promptText)
        assertEquals("Right now, what I need most is...", parsed.gentleStarter)
        assertEquals("CBT Reframing", parsed.recommendedCopingTag)

        assertEquals(5, StructuredJournalPrompt.VALID_CATEGORIES.size)
        assertEquals(
            "Emotional Awareness",
            StructuredJournalPrompt.normalizeCategory("Unexpected Category")
        )

        assertEquals(CopingSkillFilterMapper.CAT_COGNITIVE, CopingSkillFilterMapper.resolveToolkitCategory("CBT Reframing"))
        assertEquals(CopingSkillFilterMapper.CAT_BREATHWORK, CopingSkillFilterMapper.resolveToolkitCategory("Breathwork"))
        assertEquals(CopingSkillFilterMapper.CAT_GROUNDING, CopingSkillFilterMapper.resolveToolkitCategory("Mindfulness"))
        assertEquals(CopingSkillFilterMapper.CAT_SOMATIC, CopingSkillFilterMapper.resolveToolkitCategory("Somatic Calm"))
        assertEquals(CopingSkillFilterMapper.CAT_DISTRESS, CopingSkillFilterMapper.resolveToolkitCategory("Distress Tolerance"))
        assertEquals(CopingSkillFilterMapper.FILTER_ALL, CopingSkillFilterMapper.resolveToolkitCategory("Unrecognized Skill"))
    }

    @Test
    fun `AiSupportRepository classifies high-demand errors for Gemini 3_5 Flash-Lite fallback without masking App Check errors`() {
        assertEquals("gemini-3.5-flash-lite", AiSupportRepository.FALLBACK_MODEL_NAME)
        assertTrue(AiSupportRepository.PRIMARY_TIMEOUT_MS + AiSupportRepository.FALLBACK_TIMEOUT_MS <= 60_000L)

        assertTrue(
            AiSupportRepository.isTransientOverloadError(
                RuntimeException("This model is currently experiencing high demand. Please try again later. (503)")
            )
        )
        assertTrue(
            AiSupportRepository.isTransientOverloadError(
                RuntimeException("HTTP 429 RESOURCE_EXHAUSTED")
            )
        )
        assertTrue(
            !AiSupportRepository.isTransientOverloadError(
                RuntimeException("HTTP 403 App Check token rejected")
            )
        )
        assertTrue(
            !AiSupportRepository.isTransientOverloadError(
                IllegalArgumentException("Invalid parameter")
            )
        )

        val friendly = AiSupportRepository.formatUserFacingError(
            RuntimeException("503 service unavailable: high demand"),
            "Harbor"
        )
        assertTrue(friendly.contains("Gemini 3.5 Flash-Lite"))
        assertTrue(friendly.contains("Retry"))
    }

    @Test
    fun `ClinicalReportAiGenerator parses structured clinical JSON, enforces journal privacy boundary, and exports cleanly`() {
        val rawJson = """
            {
              "report_period": "Oct 22, 2026 – Nov 21, 2026",
              "executive_summary": "Mood ratings remained generally steady across the 30-day window with mild mid-week fluctuations linked to shorter sleep durations. Medication adherence was consistently high, and regular coping exercises were practiced during elevated stress.",
              "mood_metrics": {
                "average_mood_score": 3.85,
                "mood_trend": "Improving",
                "highest_logged_factors": ["Consistent sleep (7.5+ hrs)", "Morning walks", "Calm"],
                "primary_stressors_and_triggers": ["Mid-week work deadlines", "Disrupted sleep"]
              },
              "medication_and_routine_adherence": {
                "adherence_rate_percentage": 92.5,
                "adherence_notes": "Routine morning doses were taken consistently with occasional delayed weekend timing."
              },
              "coping_engagement": {
                "total_exercises_completed": 14,
                "most_effective_strategies": ["Box Breathing (4-4-4-4)", "5-4-3-2-1 Grounding"]
              },
              "suggested_discussion_points": [
                "Explore correlation between disrupted sleep and mid-week anxiety spikes.",
                "Review weekend schedule anchors to support consistent medication timing.",
                "Discuss continuing breathwork and grounding tools during high-demand workdays."
              ]
            }
        """.trimIndent()

        val parsed = ClinicalReportAiGenerator.parseStructuredClinicalReport(
            jsonString = rawJson,
            includeJournalThemes = false,
            daysWindow = 30,
            generatedByModel = AiSupportRepository.PRIMARY_MODEL_LABEL
        )
        assertEquals("Oct 22, 2026 – Nov 21, 2026", parsed.reportPeriod)
        assertEquals(3.85, parsed.moodMetrics.averageMoodScore, 0.001)
        assertEquals("Improving", parsed.moodMetrics.moodTrend)
        assertEquals(3, parsed.moodMetrics.highestLoggedFactors.size)
        assertEquals(2, parsed.moodMetrics.primaryStressorsAndTriggers.size)
        assertEquals(92.5, parsed.medicationAndRoutineAdherence.adherenceRatePercentage, 0.001)
        assertEquals(14, parsed.copingEngagement.totalExercisesCompleted)
        assertEquals(2, parsed.copingEngagement.mostEffectiveStrategies.size)
        assertEquals(3, parsed.suggestedDiscussionPoints.size)
        assertEquals("Stable", StructuredClinicalReport.normalizeMoodTrend("UnknownTrend"))

        // Verify strict journal privacy boundary in input payload
        val now = Date()
        val secretBody = "TOP_SECRET_VERBATIM_JOURNAL_TEXT_12345"
        val privateJournals = listOf(
            JournalEntry(
                id = "j1",
                title = "Evening Reflection",
                body = secretBody,
                moodTag = "Reflective",
                promptCategory = "Self-Compassion",
                createdAt = Timestamp(now)
            )
        )
        val payloadExcluded = ClinicalReportAiGenerator.buildClinicalInputPayload(
            daysWindow = 30,
            includeJournalThemes = false,
            moods = emptyList(),
            medications = emptyList(),
            doseLogs = emptyList(),
            copingSessions = emptyList(),
            journalEntries = privateJournals,
            nowMillis = now.time
        )
        assertTrue(payloadExcluded.contains("\"include_journal_themes\": false"))
        assertTrue(!payloadExcluded.contains(secretBody))
        assertTrue(!payloadExcluded.contains("Evening Reflection"))

        val payloadThemesIncluded = ClinicalReportAiGenerator.buildClinicalInputPayload(
            daysWindow = 30,
            includeJournalThemes = true,
            moods = emptyList(),
            medications = emptyList(),
            doseLogs = emptyList(),
            copingSessions = emptyList(),
            journalEntries = privateJournals,
            nowMillis = now.time
        )
        assertTrue(payloadThemesIncluded.contains("\"include_journal_themes\": true"))
        assertTrue(payloadThemesIncluded.contains("Self-Compassion"))
        assertTrue(!payloadThemesIncluded.contains(secretBody))

        // Verify ReportExporter embeds the AI clinical synthesis into plain-text export
        val plainExport = ReportExporter.buildPlainTextSummary(
            daysWindow = 30,
            moods = emptyList(),
            medications = emptyList(),
            doseLogs = emptyList(),
            journalEntries = emptyList(),
            includeJournalExcerpts = false,
            aiSummary = parsed
        )
        assertTrue(plainExport.contains("EXECUTIVE CLINICAL SYNTHESIS"))
        assertTrue(plainExport.contains("Improving"))
        assertTrue(plainExport.contains("14 exercises completed"))
        assertTrue(plainExport.contains("Explore correlation between disrupted sleep"))
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `partner read-only preview preloads sample AI content and blocks all mutations and lock changes`() = runTest {
        assertTrue(ReviewModeConfig.PARTNER_READ_ONLY_MODE)

        val repo = LocalReviewHarborRepository()
        val uid = ReviewModeConfig.REVIEW_USER_ID
        val initialMoodsCount = repo.observeMoodEntries(uid).first().size
        val initialJournalCount = repo.observeJournalEntries(uid).first().size
        val initialDoseCount = repo.observeDoseLogs(uid).first().size
        val initialProfile = repo.observeUserProfile(uid).first()

        val vm = HarborViewModel(
            repository = repo,
            aiRepository = AiSupportRepository(),
            currentUserId = uid,
            startUnlockedForReview = true,
            isReadOnlyPreview = true
        )

        // Pre-loaded sample AI chat and clinical report are immediately available without live AI calls
        assertTrue(vm.chatMessages.value.size >= 4)
        assertEquals("Sample Preview", vm.activeAiModelLabel.value)
        val preloadedReport = vm.structuredClinicalReport.value
        assertNotNull(preloadedReport)
        assertEquals("Improving", preloadedReport?.moodMetrics?.moodTrend)
        assertTrue(vm.journalUnlocked.value)
        assertTrue(vm.moodUnlocked.value)

        // Collect lock toast notifications
        val emittedMessages = mutableListOf<String>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.statusMessages.collect { emittedMessages.add(it) }
        }

        // Attempt mutating actions and lock toggles — all must be blocked without modifying data
        vm.logMood(5, 5, 8.0, listOf("Calm"), "Should not save")
        vm.addJournalEntry("Locked", "Should not save", "Steady", "", "")
        vm.updateAiPreferences("OtherName", AiInteractionStyle.DIRECT)
        vm.updatePrivacySettings("NewAlias", true, false, false, emptyList())
        vm.sendAiMessage("Should not trigger Gemini")
        vm.resetAiChat()
        vm.generateClinicalProgressReport(daysWindow = 7, includeJournalThemes = true)
        vm.clearClinicalProgressReport()
        vm.setJournalUnlocked(false)
        vm.setMoodUnlocked(false)
        vm.lockAllSensitiveScreens()

        assertEquals(initialMoodsCount, repo.observeMoodEntries(uid).first().size)
        assertEquals(initialJournalCount, repo.observeJournalEntries(uid).first().size)
        assertEquals(initialDoseCount, repo.observeDoseLogs(uid).first().size)
        assertEquals(initialProfile?.aiName, repo.observeUserProfile(uid).first()?.aiName)
        assertEquals(initialProfile?.communityAlias, repo.observeUserProfile(uid).first()?.communityAlias)
        assertTrue(vm.journalUnlocked.value)
        assertTrue(vm.moodUnlocked.value)
        assertNotNull(vm.structuredClinicalReport.value)
        assertTrue(emittedMessages.isNotEmpty())
        assertTrue(emittedMessages.all { it == ReviewModeConfig.READ_ONLY_LOCK_MESSAGE })

        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Launch Interactive Demo", context.getString(R.string.partner_landing_cta))
        assertEquals("Overview", context.getString(R.string.partner_preview_overview))
        assertTrue(context.getString(R.string.partner_landing_headline).isNotBlank())
        assertTrue(context.getString(R.string.partner_landing_mission).isNotBlank())

        collectJob.cancel()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `completing breathing or grounding exercises emits calm supportive confirmation without XP, levels, or badges`() = runTest {
        val repo = LocalReviewHarborRepository()
        val uid = ReviewModeConfig.REVIEW_USER_ID
        val vm = HarborViewModel(
            repository = repo,
            aiRepository = AiSupportRepository(),
            currentUserId = uid,
            startUnlockedForReview = true,
            isReadOnlyPreview = false
        )

        val emittedMessages = mutableListOf<String>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.statusMessages.collect { emittedMessages.add(it) }
        }

        vm.logCopingSession(
            strategyId = "box_breathing",
            strategyTitle = "Box Breathing (4-4-4-4)",
            category = "Nervous System Reset",
            durationMinutes = 3
        )
        vm.logCopingSession(
            strategyId = "grounding_54321",
            strategyTitle = "5-4-3-2-1 Sensory Grounding",
            category = "Grounding",
            durationMinutes = 3
        )
        testScheduler.advanceUntilIdle()

        assertTrue(emittedMessages.size >= 2)
        val breathingMsg = HarborViewModel.buildCopingCompletionMessage("Box Breathing (4-4-4-4)", "Nervous System Reset")
        val groundingMsg = HarborViewModel.buildCopingCompletionMessage("5-4-3-2-1 Sensory Grounding", "Grounding")
        val generalMsg = HarborViewModel.buildCopingCompletionMessage("Thought Reframing", "Cognitive Reframing")

        val allFeedback = emittedMessages + listOf(breathingMsg, groundingMsg, generalMsg)
        allFeedback.forEach { msg ->
            val lower = msg.lowercase()
            assertTrue(!lower.contains("xp"))
            assertTrue(!lower.contains("level"))
            assertTrue(!lower.contains("badge"))
            assertTrue(!lower.contains("point"))
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val copingStrings = listOf(
            context.getString(R.string.coping_mark_completed),
            context.getString(R.string.coping_breathing_log),
            context.getString(R.string.coping_grounding_complete),
            context.getString(R.string.coping_completion_title),
            context.getString(R.string.coping_completion_breathing_body),
            context.getString(R.string.coping_completion_grounding_body),
            context.getString(R.string.coping_completion_general_body)
        )
        copingStrings.forEach { text ->
            val lower = text.lowercase()
            assertTrue(!lower.contains("xp"))
            assertTrue(!lower.contains("level"))
            assertTrue(!lower.contains("badge"))
            assertTrue(!lower.contains("point"))
        }

        collectJob.cancel()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `low mood check-in score 1 triggers safety pathway and Personal Safety Plan persists cleanly`() = runTest {
        val repo = LocalReviewHarborRepository()
        val uid = ReviewModeConfig.REVIEW_USER_ID

        val emptyProfile = UserProfile(userId = uid)
        assertTrue(!emptyProfile.hasPersonalSafetyPlan())

        val vm = HarborViewModel(
            repository = repo,
            aiRepository = AiSupportRepository(),
            currentUserId = uid,
            startUnlockedForReview = true,
            isReadOnlyPreview = false
        )

        // Mood 4 does not trigger the safety pathway
        vm.logMood(4, 4, 7.5, listOf("Calm"), "Steady morning")
        testScheduler.advanceUntilIdle()
        assertTrue(!vm.showSafetyPathway.value)

        // Mood 1 automatically triggers the low-mood safety pathway
        vm.logMood(1, 2, 5.0, listOf("Overwhelmed"), "Having a very hard evening")
        testScheduler.advanceUntilIdle()
        assertTrue(vm.showSafetyPathway.value)
        assertEquals("low_mood", vm.safetyPathwayTrigger.value)

        vm.dismissSafetyPathway()
        assertTrue(!vm.showSafetyPathway.value)

        // Saving Personal Safety Plan persists all 4 fields
        vm.updateSafetyPlan(
            warningSigns = "Tight chest and racing thoughts",
            calmingSteps = "60-second Box Breathing and cool water",
            distractions = "Walk to the park or text Jordan",
            environmentReminders = "Keep phone charged with 988 saved"
        )
        testScheduler.advanceUntilIdle()
        val updatedProfile = repo.observeUserProfile(uid).first()
        assertNotNull(updatedProfile)
        assertTrue(updatedProfile!!.hasPersonalSafetyPlan())
        assertEquals("Tight chest and racing thoughts", updatedProfile.safetyWarningSigns)
        assertEquals("60-second Box Breathing and cool water", updatedProfile.safetyCalmingSteps)
        assertEquals("Walk to the park or text Jordan", updatedProfile.safetyDistractions)
        assertEquals("Keep phone charged with 988 saved", updatedProfile.safetyEnvironmentReminders)

        // In read-only preview, opening the guided safety pathway still works while mutating safety plan is blocked
        val roVm = HarborViewModel(
            repository = repo,
            aiRepository = AiSupportRepository(),
            currentUserId = uid,
            startUnlockedForReview = true,
            isReadOnlyPreview = true
        )
        roVm.openSafetyPathway("sos")
        assertTrue(roVm.showSafetyPathway.value)
        assertEquals("sos", roVm.safetyPathwayTrigger.value)

        roVm.updateSafetyPlan("Blocked", "Blocked", "Blocked", "Blocked")
        testScheduler.advanceUntilIdle()
        assertEquals("Tight chest and racing thoughts", repo.observeUserProfile(uid).first()?.safetyWarningSigns)
    }
}
