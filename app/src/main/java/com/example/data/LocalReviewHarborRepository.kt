package com.example.data

import com.example.core.ReviewModeConfig
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalAssessmentType
import com.example.model.ClinicalScaleCatalog
import com.example.model.CommunityPost
import com.example.model.CommunityReply
import com.example.model.CopingFavorite
import com.example.model.CopingSession
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.EmergencyContact
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.Date
import java.util.UUID

/**
 * Isolated in-memory [HarborDataStore] used exclusively during temporary Review Mode.
 * Pre-populated with realistic local sample data across 30 days so mood charts,
 * medication adherence, journal reflections, community controls, and clinician PDF
 * reports can be evaluated immediately without touching Firebase Firestore.
 */
class LocalReviewHarborRepository(
    private val nowMillis: Long = System.currentTimeMillis()
) : HarborDataStore {

    private val uid = ReviewModeConfig.REVIEW_USER_ID
    private val hourMs = 60L * 60L * 1000L
    private val dayMs = 24L * hourMs

    private fun tsAgo(daysAgo: Int, hoursOffset: Int = 0): Timestamp {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            if (daysAgo <= 0) {
                // Stay strictly inside today's calendar day so entries never spill across midnight
                val startOfToday = (clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 5)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val shifted = nowMillis + (hoursOffset * hourMs)
                timeInMillis = shifted.coerceIn(startOfToday, nowMillis)
            } else {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, (12 + hoursOffset).coerceIn(7, 21))
                set(Calendar.MINUTE, 15)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        return Timestamp(Date(cal.timeInMillis))
    }

    private val profileFlow = MutableStateFlow(
        UserProfile(
            id = uid,
            userId = uid,
            communityAlias = "GentleHarbor42",
            forumReadOnly = false,
            hideTriggerWarnings = true,
            journalLockEnabled = true,
            blockedAliases = emptyList(),
            safetyWarningSigns = "Tight chest, racing thoughts late at night, pulling away from texts, skipping meals.",
            safetyCalmingSteps = "Two rounds of 4-4-4-4 box breathing, splash cool water on wrists, wrap in weighted blanket with warm tea.",
            safetyDistractions = "Sit on the porch with music, walk to the neighborhood library, text Jordan Rivera for a quiet check-in.",
            safetyEnvironmentReminders = "Put phone on Do Not Disturb except favorites, dim harsh lights, keep comfort items and 988 card in reach.",
            createdAt = tsAgo(28),
            updatedAt = tsAgo(0)
        )
    )

    private val moodsFlow = MutableStateFlow(
        listOf(
            // Past Week (7 days) — shows upward trend & multi-check-in same-day averaging
            MoodEntry(
                id = "rev_mood_1",
                userId = uid,
                moodScore = 4,
                energyLevel = 4,
                sleepHours = 7.5,
                emotions = listOf("Calm", "Hopeful"),
                note = "Morning walk and box breathing helped start the day steady.",
                createdAt = tsAgo(0, -2)
            ),
            MoodEntry(
                id = "rev_mood_2",
                userId = uid,
                moodScore = 5,
                energyLevel = 4,
                sleepHours = 8.0,
                emotions = listOf("Grateful", "Grounded"),
                note = "Productive check-in with therapist; feeling supported.",
                createdAt = tsAgo(1, -3)
            ),
            MoodEntry(
                id = "rev_mood_3",
                userId = uid,
                moodScore = 4,
                energyLevel = 3,
                sleepHours = 7.0,
                emotions = listOf("Calm", "Tired"),
                note = "Quieter evening, read before bed instead of scrolling.",
                createdAt = tsAgo(2, -1)
            ),
            MoodEntry(
                id = "rev_mood_4",
                userId = uid,
                moodScore = 3,
                energyLevel = 3,
                sleepHours = 6.5,
                emotions = listOf("Restless"),
                note = "Busy afternoon at work; 5-4-3-2-1 grounding eased tension.",
                createdAt = tsAgo(3, -2)
            ),
            MoodEntry(
                id = "rev_mood_5",
                userId = uid,
                moodScore = 4,
                energyLevel = 4,
                sleepHours = 7.5,
                emotions = listOf("Hopeful"),
                note = "Good energy after consistent morning medication.",
                createdAt = tsAgo(4, -1)
            ),
            MoodEntry(
                id = "rev_mood_6",
                userId = uid,
                moodScore = 3,
                energyLevel = 2,
                sleepHours = 6.0,
                emotions = listOf("Anxious", "Tired"),
                note = "Woke up early with racing thoughts; journaling helped.",
                createdAt = tsAgo(5, -2)
            ),
            MoodEntry(
                id = "rev_mood_7",
                userId = uid,
                moodScore = 4,
                energyLevel = 3,
                sleepHours = 7.0,
                emotions = listOf("Grounded"),
                note = "Took a slow weekend morning.",
                createdAt = tsAgo(6, -1)
            ),
            // Prior weeks inside Past Month (30 days) — drives trend delta & monthly chart
            MoodEntry(
                id = "rev_mood_8",
                userId = uid,
                moodScore = 3,
                energyLevel = 3,
                sleepHours = 6.5,
                emotions = listOf("Steady"),
                note = "Holding steady through midweek.",
                createdAt = tsAgo(9)
            ),
            MoodEntry(
                id = "rev_mood_9",
                userId = uid,
                moodScore = 2,
                energyLevel = 2,
                sleepHours = 5.5,
                emotions = listOf("Overwhelmed", "Anxious"),
                note = "Poor sleep made stress feel heavier today.",
                createdAt = tsAgo(12)
            ),
            MoodEntry(
                id = "rev_mood_10",
                userId = uid,
                moodScore = 3,
                energyLevel = 3,
                sleepHours = 7.0,
                emotions = listOf("Calm"),
                note = "Recovered energy with an afternoon rest.",
                createdAt = tsAgo(16)
            ),
            MoodEntry(
                id = "rev_mood_11",
                userId = uid,
                moodScore = 4,
                energyLevel = 4,
                sleepHours = 7.5,
                emotions = listOf("Hopeful", "Grateful"),
                note = "Caught up with a close friend over tea.",
                createdAt = tsAgo(20)
            ),
            MoodEntry(
                id = "rev_mood_12",
                userId = uid,
                moodScore = 2,
                energyLevel = 2,
                sleepHours = 6.0,
                emotions = listOf("Tired", "Irritable"),
                note = "Felt drained after a long commute.",
                createdAt = tsAgo(24)
            ),
            MoodEntry(
                id = "rev_mood_13",
                userId = uid,
                moodScore = 3,
                energyLevel = 3,
                sleepHours = 7.0,
                emotions = listOf("Grounded"),
                note = "Started logging daily mood and sleep consistently.",
                createdAt = tsAgo(27)
            )
        )
    )

    private val initialMeds = listOf(
        Medication(
            id = "rev_med_1",
            userId = uid,
            name = "Sertraline",
            dosage = "50 mg",
            reminderHour = 8,
            reminderMinute = 0,
            frequency = "Daily",
            instructions = "Take with breakfast and a full glass of water.",
            active = true,
            createdAt = tsAgo(28)
        ),
        Medication(
            id = "rev_med_2",
            userId = uid,
            name = "Magnesium Glycinate",
            dosage = "200 mg",
            reminderHour = 21,
            reminderMinute = 30,
            frequency = "Nightly",
            instructions = "Take 30 minutes before sleep.",
            active = true,
            createdAt = tsAgo(20)
        )
    )
    private val medicationsFlow = MutableStateFlow(initialMeds)

    private val doseLogsFlow = MutableStateFlow(
        listOf(
            DoseLog(
                id = "rev_dose_1",
                userId = uid,
                medicationId = "rev_med_1",
                medicationName = "Sertraline",
                dosage = "50 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "08:00 AM",
                notes = "Taken with breakfast",
                loggedAt = tsAgo(0, -1),
                createdAt = tsAgo(0, -1)
            ),
            DoseLog(
                id = "rev_dose_2",
                userId = uid,
                medicationId = "rev_med_2",
                medicationName = "Magnesium Glycinate",
                dosage = "200 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "09:30 PM",
                notes = "",
                loggedAt = tsAgo(1),
                createdAt = tsAgo(1)
            ),
            DoseLog(
                id = "rev_dose_3",
                userId = uid,
                medicationId = "rev_med_1",
                medicationName = "Sertraline",
                dosage = "50 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "08:00 AM",
                notes = "",
                loggedAt = tsAgo(1, -2),
                createdAt = tsAgo(1, -2)
            ),
            DoseLog(
                id = "rev_dose_4",
                userId = uid,
                medicationId = "rev_med_1",
                medicationName = "Sertraline",
                dosage = "50 mg",
                status = DoseStatus.LATE.name,
                scheduledTime = "08:00 AM",
                notes = "Taken at 10:15 AM after commute",
                loggedAt = tsAgo(2),
                createdAt = tsAgo(2)
            ),
            DoseLog(
                id = "rev_dose_5",
                userId = uid,
                medicationId = "rev_med_2",
                medicationName = "Magnesium Glycinate",
                dosage = "200 mg",
                status = DoseStatus.SKIPPED.name,
                scheduledTime = "09:30 PM",
                notes = "Fell asleep early",
                loggedAt = tsAgo(3),
                createdAt = tsAgo(3)
            ),
            DoseLog(
                id = "rev_dose_6",
                userId = uid,
                medicationId = "rev_med_1",
                medicationName = "Sertraline",
                dosage = "50 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "08:00 AM",
                notes = "",
                loggedAt = tsAgo(3, -1),
                createdAt = tsAgo(3, -1)
            ),
            DoseLog(
                id = "rev_dose_7",
                userId = uid,
                medicationId = "rev_med_1",
                medicationName = "Sertraline",
                dosage = "50 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "08:00 AM",
                notes = "",
                loggedAt = tsAgo(4),
                createdAt = tsAgo(4)
            ),
            DoseLog(
                id = "rev_dose_8",
                userId = uid,
                medicationId = "rev_med_2",
                medicationName = "Magnesium Glycinate",
                dosage = "200 mg",
                status = DoseStatus.TAKEN.name,
                scheduledTime = "09:30 PM",
                notes = "",
                loggedAt = tsAgo(5),
                createdAt = tsAgo(5)
            )
        )
    )

    private val journalFlow = MutableStateFlow(
        listOf(
            JournalEntry(
                id = "rev_journal_1",
                userId = uid,
                title = "Finding small pockets of calm",
                body = "Noticed that stepping away from screens for ten minutes after lunch kept my afternoon anxiety noticeably lower. Want to keep this routine up during busy workdays.",
                moodTag = "Calm",
                gratitude = "Warm herbal tea and a quiet afternoon walk",
                promptUsed = "What felt gentle or grounding today?",
                promptCategory = "Grounding & Calm",
                createdAt = tsAgo(1),
                updatedAt = tsAgo(1)
            ),
            JournalEntry(
                id = "rev_journal_2",
                userId = uid,
                title = "Notes before my next appointment",
                body = "Sleep has improved since setting a consistent 9:30 PM reminder. Mornings still feel a bit sluggish twice a week, which I want to mention alongside my mood trend chart.",
                moodTag = "Hopeful",
                gratitude = "Consistent support from my care team",
                promptUsed = "What would I like to share with my clinician?",
                promptCategory = "Actionable Next Step",
                createdAt = tsAgo(4),
                updatedAt = tsAgo(4)
            )
        )
    )

    private val contactsFlow = MutableStateFlow(
        listOf(
            EmergencyContact(
                id = "rev_contact_1",
                userId = uid,
                name = "Jordan Rivera",
                relationship = "Trusted Friend",
                phoneNumber = "555-0148",
                primaryContact = true,
                createdAt = tsAgo(15)
            )
        )
    )

    private val copingFlow = MutableStateFlow(
        listOf(
            CopingFavorite(
                id = "rev_coping_1",
                userId = uid,
                title = "Cold Water Reset",
                category = "Grounding",
                steps = "1. Splash cool water over your wrists and face for 20 seconds.\n2. Drop your shoulders and unclench your jaw.\n3. Take three slow exhales longer than each inhale.",
                createdAt = tsAgo(10)
            )
        )
    )

    private val copingSessionsFlow = MutableStateFlow(
        listOf(
            CopingSession(
                id = "rev_cs_1",
                userId = uid,
                strategyId = "box_breathing",
                strategyTitle = "Box Breathing (4-4-4-4)",
                category = "Nervous System Reset",
                durationMinutes = 4L,
                reliefRating = 5L,
                completedAt = tsAgo(0, -1),
                createdAt = tsAgo(0, -1)
            ),
            CopingSession(
                id = "rev_cs_2",
                userId = uid,
                strategyId = "grounding_54321",
                strategyTitle = "5-4-3-2-1 Sensory Grounding",
                category = "Grounding",
                durationMinutes = 3L,
                reliefRating = 4L,
                completedAt = tsAgo(1, -2),
                createdAt = tsAgo(1, -2)
            ),
            CopingSession(
                id = "rev_cs_3",
                userId = uid,
                strategyId = "box_breathing",
                strategyTitle = "Box Breathing (4-4-4-4)",
                category = "Nervous System Reset",
                durationMinutes = 3L,
                reliefRating = 4L,
                completedAt = tsAgo(1, -6),
                createdAt = tsAgo(1, -6)
            ),
            CopingSession(
                id = "rev_cs_4",
                userId = uid,
                strategyId = "cognitive_reframe",
                strategyTitle = "Compassionate Thought Check",
                category = "Cognitive Reframing",
                durationMinutes = 5L,
                reliefRating = 5L,
                completedAt = tsAgo(2, -1),
                createdAt = tsAgo(2, -1)
            ),
            CopingSession(
                id = "rev_cs_5",
                userId = uid,
                strategyId = "grounding_54321",
                strategyTitle = "5-4-3-2-1 Sensory Grounding",
                category = "Grounding",
                durationMinutes = 3L,
                reliefRating = 4L,
                completedAt = tsAgo(3, -3),
                createdAt = tsAgo(3, -3)
            ),
            CopingSession(
                id = "rev_cs_6",
                userId = uid,
                strategyId = "pmr",
                strategyTitle = "Progressive Muscle Release",
                category = "Somatic Calm",
                durationMinutes = 6L,
                reliefRating = 5L,
                completedAt = tsAgo(4, -2),
                createdAt = tsAgo(4, -2)
            ),
            CopingSession(
                id = "rev_cs_7",
                userId = uid,
                strategyId = "box_breathing",
                strategyTitle = "Box Breathing (4-4-4-4)",
                category = "Nervous System Reset",
                durationMinutes = 4L,
                reliefRating = 4L,
                completedAt = tsAgo(6, -1),
                createdAt = tsAgo(6, -1)
            ),
            CopingSession(
                id = "rev_cs_8",
                userId = uid,
                strategyId = "tipp_cool",
                strategyTitle = "TIPP Temperature Reset",
                category = "Distress Tolerance",
                durationMinutes = 2L,
                reliefRating = 4L,
                completedAt = tsAgo(7, -2),
                createdAt = tsAgo(7, -2)
            ),
            CopingSession(
                id = "rev_cs_9",
                userId = uid,
                strategyId = "rev_coping_1",
                strategyTitle = "Cold Water Reset",
                category = "Grounding",
                durationMinutes = 2L,
                reliefRating = 5L,
                completedAt = tsAgo(9, -1),
                createdAt = tsAgo(9, -1)
            ),
            CopingSession(
                id = "rev_cs_10",
                userId = uid,
                strategyId = "cognitive_reframe",
                strategyTitle = "Compassionate Thought Check",
                category = "Cognitive Reframing",
                durationMinutes = 5L,
                reliefRating = 4L,
                completedAt = tsAgo(11, -2),
                createdAt = tsAgo(11, -2)
            ),
            CopingSession(
                id = "rev_cs_11",
                userId = uid,
                strategyId = "box_breathing",
                strategyTitle = "Box Breathing (4-4-4-4)",
                category = "Nervous System Reset",
                durationMinutes = 3L,
                reliefRating = 4L,
                completedAt = tsAgo(12, -1),
                createdAt = tsAgo(12, -1)
            )
        )
    )

    private val clinicalAssessmentsFlow = MutableStateFlow(
        listOf(
            // Day 30 Current Monthly Screenings — measurable 30-day improvement (Mild)
            ClinicalAssessment(
                id = "rev_ca_phq9_current",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ9.apiValue,
                responses = listOf(1L, 1L, 1L, 1L, 0L, 1L, 1L, 0L, 0L),
                totalScore = 6L,
                severityBand = "Mild",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Day 30",
                completedAt = tsAgo(1, -1),
                createdAt = tsAgo(1, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad7_current",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD7.apiValue,
                responses = listOf(1L, 1L, 1L, 1L, 0L, 1L, 0L),
                totalScore = 5L,
                severityBand = "Mild",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Day 30",
                completedAt = tsAgo(1, -2),
                createdAt = tsAgo(1, -2)
            ),
            // Week 4 Quick Pulse
            ClinicalAssessment(
                id = "rev_ca_phq2_w4",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ2.apiValue,
                responses = listOf(1L, 0L),
                totalScore = 1L,
                severityBand = "Low / Below threshold",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 4",
                completedAt = tsAgo(4, -1),
                createdAt = tsAgo(4, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad2_w4",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD2.apiValue,
                responses = listOf(1L, 1L),
                totalScore = 2L,
                severityBand = "Low / Below threshold",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 4",
                completedAt = tsAgo(4, -1),
                createdAt = tsAgo(4, -1)
            ),
            // Week 3 Quick Pulse
            ClinicalAssessment(
                id = "rev_ca_phq2_w3",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ2.apiValue,
                responses = listOf(1L, 1L),
                totalScore = 2L,
                severityBand = "Low / Below threshold",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 3",
                completedAt = tsAgo(11, -1),
                createdAt = tsAgo(11, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad2_w3",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD2.apiValue,
                responses = listOf(1L, 1L),
                totalScore = 2L,
                severityBand = "Low / Below threshold",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 3",
                completedAt = tsAgo(11, -1),
                createdAt = tsAgo(11, -1)
            ),
            // Week 2 Quick Pulse
            ClinicalAssessment(
                id = "rev_ca_phq2_w2",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ2.apiValue,
                responses = listOf(2L, 1L),
                totalScore = 3L,
                severityBand = "Elevated (follow-up check suggested)",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 2",
                completedAt = tsAgo(18, -1),
                createdAt = tsAgo(18, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad2_w2",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD2.apiValue,
                responses = listOf(2L, 1L),
                totalScore = 3L,
                severityBand = "Elevated (follow-up check suggested)",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 2",
                completedAt = tsAgo(18, -1),
                createdAt = tsAgo(18, -1)
            ),
            // Week 1 Quick Pulse
            ClinicalAssessment(
                id = "rev_ca_phq2_w1",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ2.apiValue,
                responses = listOf(2L, 2L),
                totalScore = 4L,
                severityBand = "Elevated (follow-up check suggested)",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 1",
                completedAt = tsAgo(25, -1),
                createdAt = tsAgo(25, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad2_w1",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD2.apiValue,
                responses = listOf(2L, 2L),
                totalScore = 4L,
                severityBand = "Elevated (follow-up check suggested)",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Week 1",
                completedAt = tsAgo(25, -1),
                createdAt = tsAgo(25, -1)
            ),
            // Day 1 Baseline Monthly Screenings (Moderate)
            ClinicalAssessment(
                id = "rev_ca_phq9_baseline",
                userId = uid,
                scaleType = ClinicalAssessmentType.PHQ9.apiValue,
                responses = listOf(2L, 2L, 2L, 2L, 1L, 2L, 2L, 1L, 0L),
                totalScore = 14L,
                severityBand = "Moderate",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Baseline",
                completedAt = tsAgo(29, -1),
                createdAt = tsAgo(29, -1)
            ),
            ClinicalAssessment(
                id = "rev_ca_gad7_baseline",
                userId = uid,
                scaleType = ClinicalAssessmentType.GAD7.apiValue,
                responses = listOf(2L, 2L, 2L, 2L, 1L, 2L, 1L),
                totalScore = 12L,
                severityBand = "Moderate",
                item9Score = 0L,
                item9Flagged = false,
                weekLabel = "Baseline",
                completedAt = tsAgo(29, -2),
                createdAt = tsAgo(29, -2)
            )
        )
    )

    private val postsFlow = MutableStateFlow(
        listOf(
            CommunityPost(
                id = "rev_post_1",
                authorId = "peer_willow",
                authorAlias = "QuietWillow19",
                category = "Coping Wins",
                title = "Small win: stayed consistent with evening wind-down",
                body = "For the first time in months I kept my phone in another room for 4 nights straight. Still had an anxious morning once, but I bounced back faster.",
                contentWarning = "",
                visibility = "COMMUNITY",
                supportCount = 6,
                replyCount = 1,
                createdAt = tsAgo(1)
            ),
            CommunityPost(
                id = "rev_post_2",
                authorId = "peer_cedar",
                authorAlias = "SteadyCedar84",
                category = "Medication Journey",
                title = "Reminder checklist finally helped me stop second-guessing doses",
                body = "I used to forget whether I actually took my morning dose or just thought about it. Checking it off right after breakfast took away so much daily stress.",
                contentWarning = "",
                visibility = "COMMUNITY",
                supportCount = 4,
                replyCount = 0,
                createdAt = tsAgo(3)
            ),
            CommunityPost(
                id = "rev_post_3",
                authorId = "peer_lantern",
                authorAlias = "WarmLantern73",
                category = "Listening Ear",
                title = "Tough week with panic spikes before crowded commutes",
                body = "Sharing in case anyone else feels exhausted after fighting off panic on transit. Box breathing helped me get through today's ride one stop at a time.",
                contentWarning = "Mentions panic attacks",
                visibility = "COMMUNITY",
                supportCount = 9,
                replyCount = 1,
                createdAt = tsAgo(5)
            )
        )
    )

    private val repliesByPost = MutableStateFlow<Map<String, List<CommunityReply>>>(
        mapOf(
            "rev_post_1" to listOf(
                CommunityReply(
                    id = "rev_reply_1",
                    authorId = "peer_brook",
                    authorAlias = "StillBrook52",
                    body = "That is a huge win! Four nights in a row builds real momentum.",
                    visibility = "COMMUNITY",
                    createdAt = tsAgo(0, -5)
                )
            ),
            "rev_post_3" to listOf(
                CommunityReply(
                    id = "rev_reply_2",
                    authorId = "peer_meadow",
                    authorAlias = "KindMeadow11",
                    body = "Sending calm thoughts your way—taking it one stop at a time counts.",
                    visibility = "COMMUNITY",
                    createdAt = tsAgo(4)
                )
            )
        )
    )

    private val supportedPostIds = mutableSetOf<String>()

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override suspend fun ensureUserProfile(userId: String): Result<UserProfile> =
        Result.success(profileFlow.value)

    override suspend fun updatePrivacySettings(
        userId: String,
        communityAlias: String,
        forumReadOnly: Boolean,
        hideTriggerWarnings: Boolean,
        journalLockEnabled: Boolean,
        blockedAliases: List<String>
    ): Result<Unit> {
        val cleanAlias = communityAlias.trim()
        if (cleanAlias.length !in 3..30) {
            return Result.failure(IllegalArgumentException("Alias must be between 3 and 30 characters."))
        }
        profileFlow.update { current ->
            current.copy(
                communityAlias = cleanAlias,
                forumReadOnly = forumReadOnly,
                hideTriggerWarnings = hideTriggerWarnings,
                journalLockEnabled = journalLockEnabled,
                blockedAliases = blockedAliases.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(50),
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateAiPreferences(
        userId: String,
        aiName: String,
        interactionStyle: String
    ): Result<Unit> {
        val cleanName = aiName.trim()
        if (cleanName.length !in 2..24) {
            return Result.failure(IllegalArgumentException("Companion name must be between 2 and 24 characters."))
        }
        val normalizedStyle = com.example.model.AiInteractionStyle.fromRaw(interactionStyle).apiValue
        profileFlow.update { current ->
            current.copy(
                aiName = cleanName,
                interactionStyle = normalizedStyle,
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateSafetyPlan(
        userId: String,
        warningSigns: String,
        calmingSteps: String,
        distractions: String,
        environmentReminders: String
    ): Result<Unit> {
        profileFlow.update { current ->
            current.copy(
                safetyWarningSigns = warningSigns.trim().take(1000),
                safetyCalmingSteps = calmingSteps.trim().take(1000),
                safetyDistractions = distractions.trim().take(1000),
                safetyEnvironmentReminders = environmentReminders.trim().take(1000),
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override fun observeMoodEntries(userId: String): Flow<List<MoodEntry>> =
        moodsFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override suspend fun addMoodEntry(
        userId: String,
        moodScore: Int,
        energyLevel: Int,
        sleepHours: Double,
        emotions: List<String>,
        note: String
    ): Result<Unit> {
        val now = Timestamp.now()
        val entry = MoodEntry(
            id = "rev_mood_${UUID.randomUUID()}",
            userId = userId,
            moodScore = moodScore.coerceIn(1, 5).toLong(),
            energyLevel = energyLevel.coerceIn(1, 5).toLong(),
            sleepHours = sleepHours.coerceIn(0.0, 24.0),
            emotions = emotions.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10),
            note = note.trim().take(1000),
            createdAt = now,
            updatedAt = now
        )
        moodsFlow.update { listOf(entry) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteMoodEntry(userId: String, entryId: String): Result<Unit> {
        moodsFlow.update { list -> list.filterNot { it.id == entryId } }
        return Result.success(Unit)
    }

    override fun observeJournalEntries(userId: String): Flow<List<JournalEntry>> =
        journalFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override suspend fun addJournalEntry(
        userId: String,
        title: String,
        body: String,
        moodTag: String,
        gratitude: String,
        promptUsed: String,
        promptCategory: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(10000)
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and reflection text are required."))
        }
        val now = Timestamp.now()
        val entry = JournalEntry(
            id = "rev_journal_${UUID.randomUUID()}",
            userId = userId,
            title = cleanTitle,
            body = cleanBody,
            moodTag = moodTag.trim().take(40),
            gratitude = gratitude.trim().take(500),
            promptUsed = promptUsed.trim().take(200),
            promptCategory = promptCategory.trim().take(60),
            createdAt = now,
            updatedAt = now
        )
        journalFlow.update { listOf(entry) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteJournalEntry(userId: String, entryId: String): Result<Unit> {
        journalFlow.update { list -> list.filterNot { it.id == entryId } }
        return Result.success(Unit)
    }

    override fun observeMedications(userId: String): Flow<List<Medication>> =
        medicationsFlow.map { list ->
            list.sortedWith(compareBy({ !it.active }, { it.reminderHour }, { it.reminderMinute }))
        }

    override suspend fun addMedication(
        userId: String,
        name: String,
        dosage: String,
        reminderHour: Int,
        reminderMinute: Int,
        frequency: String,
        instructions: String
    ): Result<Medication> {
        val cleanName = name.trim().take(100)
        val cleanDosage = dosage.trim().take(60)
        if (cleanName.isEmpty() || cleanDosage.isEmpty()) {
            return Result.failure(IllegalArgumentException("Medication name and dosage are required."))
        }
        val med = Medication(
            id = "rev_med_${UUID.randomUUID()}",
            userId = userId,
            name = cleanName,
            dosage = cleanDosage,
            reminderHour = reminderHour.coerceIn(0, 23).toLong(),
            reminderMinute = reminderMinute.coerceIn(0, 59).toLong(),
            frequency = frequency.trim().ifBlank { "Daily" }.take(60),
            instructions = instructions.trim().take(300),
            active = true,
            createdAt = Timestamp.now()
        )
        medicationsFlow.update { it + med }
        return Result.success(med)
    }

    override suspend fun toggleMedicationActive(
        userId: String,
        medicationId: String,
        active: Boolean
    ): Result<Unit> {
        medicationsFlow.update { list ->
            list.map { med -> if (med.id == medicationId) med.copy(active = active) else med }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMedication(userId: String, medicationId: String): Result<Unit> {
        medicationsFlow.update { list -> list.filterNot { it.id == medicationId } }
        return Result.success(Unit)
    }

    override fun observeDoseLogs(userId: String): Flow<List<DoseLog>> =
        doseLogsFlow.map { list ->
            list.sortedByDescending { it.loggedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    override suspend fun logDose(
        userId: String,
        medication: Medication,
        status: DoseStatus,
        notes: String
    ): Result<Unit> {
        val now = Timestamp.now()
        val log = DoseLog(
            id = "rev_dose_${UUID.randomUUID()}",
            userId = userId,
            medicationId = medication.id,
            medicationName = medication.name.take(100),
            dosage = medication.dosage.take(60),
            status = status.name,
            scheduledTime = medication.formattedReminderTime().take(30),
            notes = notes.trim().take(300),
            loggedAt = now,
            createdAt = now
        )
        doseLogsFlow.update { listOf(log) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteDoseLog(userId: String, logId: String): Result<Unit> {
        doseLogsFlow.update { list -> list.filterNot { it.id == logId } }
        return Result.success(Unit)
    }

    override fun observeEmergencyContacts(userId: String): Flow<List<EmergencyContact>> =
        contactsFlow.map { list -> list.sortedByDescending { it.primaryContact } }

    override suspend fun addEmergencyContact(
        userId: String,
        name: String,
        relationship: String,
        phoneNumber: String,
        primaryContact: Boolean
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        val cleanPhone = phoneNumber.trim().take(30)
        if (cleanName.isEmpty() || cleanPhone.length < 3) {
            return Result.failure(IllegalArgumentException("Name and phone number are required."))
        }
        val contact = EmergencyContact(
            id = "rev_contact_${UUID.randomUUID()}",
            userId = userId,
            name = cleanName,
            relationship = relationship.trim().ifBlank { "Trusted Contact" }.take(60),
            phoneNumber = cleanPhone,
            primaryContact = primaryContact,
            createdAt = Timestamp.now()
        )
        contactsFlow.update { listOf(contact) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteEmergencyContact(userId: String, contactId: String): Result<Unit> {
        contactsFlow.update { list -> list.filterNot { it.id == contactId } }
        return Result.success(Unit)
    }

    override fun observeCopingFavorites(userId: String): Flow<List<CopingFavorite>> =
        copingFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    override suspend fun addCopingFavorite(
        userId: String,
        title: String,
        category: String,
        steps: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        val cleanSteps = steps.trim().take(1500)
        if (cleanTitle.isEmpty() || cleanSteps.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and steps are required."))
        }
        val card = CopingFavorite(
            id = "rev_coping_${UUID.randomUUID()}",
            userId = userId,
            title = cleanTitle,
            category = category.trim().ifBlank { "Grounding" }.take(50),
            steps = cleanSteps,
            createdAt = Timestamp.now()
        )
        copingFlow.update { listOf(card) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteCopingFavorite(userId: String, strategyId: String): Result<Unit> {
        copingFlow.update { list -> list.filterNot { it.id == strategyId } }
        return Result.success(Unit)
    }

    override fun observeCopingSessions(userId: String): Flow<List<CopingSession>> =
        copingSessionsFlow.map { list ->
            list.sortedByDescending { it.completedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    override suspend fun logCopingSession(
        userId: String,
        strategyId: String,
        strategyTitle: String,
        category: String,
        durationMinutes: Int,
        reliefRating: Int
    ): Result<Unit> {
        val cleanTitle = strategyTitle.trim().take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Strategy title is required."))
        }
        val now = Timestamp.now()
        val session = CopingSession(
            id = "rev_cs_${UUID.randomUUID()}",
            userId = userId,
            strategyId = strategyId.trim().ifBlank { "custom_coping" }.take(128),
            strategyTitle = cleanTitle,
            category = category.trim().ifBlank { "Grounding" }.take(50),
            durationMinutes = durationMinutes.coerceIn(1, 120).toLong(),
            reliefRating = reliefRating.coerceIn(1, 5).toLong(),
            completedAt = now,
            createdAt = now
        )
        copingSessionsFlow.update { listOf(session) + it }
        return Result.success(Unit)
    }

    override suspend fun deleteCopingSession(userId: String, sessionId: String): Result<Unit> {
        copingSessionsFlow.update { list -> list.filterNot { it.id == sessionId } }
        return Result.success(Unit)
    }

    override fun observeClinicalAssessments(userId: String): Flow<List<ClinicalAssessment>> =
        clinicalAssessmentsFlow.map { list ->
            list.sortedByDescending { it.completedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    override suspend fun addClinicalAssessment(
        userId: String,
        scaleType: ClinicalAssessmentType,
        responses: List<Int>,
        weekLabel: String
    ): Result<ClinicalAssessment> {
        if (responses.size != scaleType.expectedItemCount) {
            return Result.failure(
                IllegalArgumentException("${scaleType.shortLabel} requires ${scaleType.expectedItemCount} responses.")
            )
        }
        val cleanResponses = responses.map { it.coerceIn(0, 3).toLong() }
        val total = cleanResponses.sum().toInt().coerceIn(0, scaleType.maxScore)
        val item9Score = if (scaleType == ClinicalAssessmentType.PHQ9 && cleanResponses.size >= 9) {
            cleanResponses[8].toInt().coerceIn(0, 3)
        } else {
            0
        }
        val now = Timestamp.now()
        val assessment = ClinicalAssessment(
            id = "rev_ca_${UUID.randomUUID()}",
            userId = userId,
            scaleType = scaleType.apiValue,
            responses = cleanResponses,
            totalScore = total.toLong(),
            severityBand = ClinicalScaleCatalog.severityBandFor(scaleType, total),
            item9Score = item9Score.toLong(),
            item9Flagged = item9Score > 0,
            weekLabel = weekLabel.trim().take(40),
            completedAt = now,
            createdAt = now
        )
        clinicalAssessmentsFlow.update { listOf(assessment) + it }
        return Result.success(assessment)
    }

    override suspend fun deleteClinicalAssessment(userId: String, assessmentId: String): Result<Unit> {
        clinicalAssessmentsFlow.update { list -> list.filterNot { it.id == assessmentId } }
        return Result.success(Unit)
    }

    override fun observeCommunityPosts(userId: String): Flow<List<CommunityPost>> =
        postsFlow.map { list ->
            list.filter { it.visibility == "COMMUNITY" }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeMyPosts(userId: String): Flow<List<CommunityPost>> =
        postsFlow.map { list ->
            list.filter { it.authorId == userId }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observePostReplies(userId: String, postId: String): Flow<List<CommunityReply>> =
        repliesByPost.map { map ->
            map[postId].orEmpty().sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    override suspend fun createCommunityPost(
        userId: String,
        authorAlias: String,
        category: String,
        title: String,
        body: String,
        contentWarning: String,
        visibility: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(2000)
        if (cleanTitle.length < 3 || cleanBody.length < 5) {
            return Result.failure(IllegalArgumentException("Please enter a title and message."))
        }
        val now = Timestamp.now()
        val post = CommunityPost(
            id = "rev_post_${UUID.randomUUID()}",
            authorId = userId,
            authorAlias = authorAlias.trim().take(30),
            category = category,
            title = cleanTitle,
            body = cleanBody,
            contentWarning = contentWarning.trim().take(100),
            visibility = visibility,
            supportCount = 0L,
            replyCount = 0L,
            createdAt = now
        )
        postsFlow.update { listOf(post) + it }
        return Result.success(Unit)
    }

    override suspend fun toggleCommunitySupport(userId: String, postId: String): Result<Boolean> {
        val added = if (postId in supportedPostIds) {
            supportedPostIds.remove(postId)
            false
        } else {
            supportedPostIds.add(postId)
            true
        }
        postsFlow.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val nextCount = (post.supportCount + if (added) 1L else -1L).coerceAtLeast(0L)
                    post.copy(supportCount = nextCount)
                } else post
            }
        }
        return Result.success(added)
    }

    override suspend fun addCommunityReply(
        userId: String,
        postId: String,
        authorAlias: String,
        body: String
    ): Result<Unit> {
        val cleanBody = body.trim().take(1000)
        if (cleanBody.length < 2) {
            return Result.failure(IllegalArgumentException("Reply must be at least 2 characters."))
        }
        val reply = CommunityReply(
            id = "rev_reply_${UUID.randomUUID()}",
            authorId = userId,
            authorAlias = authorAlias.trim().take(30),
            body = cleanBody,
            visibility = "COMMUNITY",
            createdAt = Timestamp.now()
        )
        repliesByPost.update { current ->
            current + (postId to (current[postId].orEmpty() + reply))
        }
        postsFlow.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(replyCount = post.replyCount + 1L) else post
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteCommunityPost(userId: String, postId: String): Result<Unit> {
        postsFlow.update { list -> list.filterNot { it.id == postId } }
        return Result.success(Unit)
    }

    override suspend fun reportCommunityPost(userId: String, postId: String, reason: String): Result<Unit> {
        return Result.success(Unit)
    }
}
