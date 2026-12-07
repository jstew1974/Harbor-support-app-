package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val communityAlias: String = "CalmHarbor",
    val forumReadOnly: Boolean = false,
    val hideTriggerWarnings: Boolean = true,
    val journalLockEnabled: Boolean = true,
    val blockedAliases: List<String> = emptyList(),
    val aiName: String = "Harbor",
    val interactionStyle: String = AiInteractionStyle.EMPATHETIC.apiValue,
    val safetyWarningSigns: String = "",
    val safetyCalmingSteps: String = "",
    val safetyDistractions: String = "",
    val safetyEnvironmentReminders: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedInteractionStyle(): AiInteractionStyle =
        AiInteractionStyle.fromRaw(interactionStyle)

    fun resolvedAiName(): String =
        aiName.trim().takeIf { it.length in 2..24 } ?: "Harbor"

    fun hasPersonalSafetyPlan(): Boolean =
        safetyWarningSigns.isNotBlank() ||
            safetyCalmingSteps.isNotBlank() ||
            safetyDistractions.isNotBlank() ||
            safetyEnvironmentReminders.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class MoodEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val moodScore: Long = 3L,
    val energyLevel: Long = 3L,
    val sleepHours: Double = 7.0,
    val emotions: List<String> = emptyList(),
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val moodTag: String = "",
    val gratitude: String = "",
    val promptUsed: String = "",
    val promptCategory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Medication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val dosage: String = "",
    val reminderHour: Long = 8L,
    val reminderMinute: Long = 0L,
    val frequency: String = "Daily",
    val instructions: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedReminderTime(): String {
        val hour12 = when {
            reminderHour == 0L -> 12
            reminderHour > 12L -> (reminderHour - 12).toInt()
            else -> reminderHour.toInt()
        }
        val amPm = if (reminderHour < 12L) "AM" else "PM"
        return String.format("%02d:%02d %s", hour12, reminderMinute.toInt(), amPm)
    }
}

enum class DoseStatus(val label: String) {
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    LATE("Taken Late");

    companion object {
        fun fromRaw(raw: String?): DoseStatus {
            return entries.firstOrNull { it.name == raw } ?: TAKEN
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DoseLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val medicationId: String = "",
    val medicationName: String = "",
    val dosage: String = "",
    val status: String = DoseStatus.TAKEN.name,
    val scheduledTime: String = "",
    val notes: String = "",
    @ServerTimestamp val loggedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedStatus(): DoseStatus = DoseStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class EmergencyContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = "",
    val primaryContact: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CopingFavorite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "",
    val steps: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CopingSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val strategyId: String = "",
    val strategyTitle: String = "",
    val category: String = "",
    val durationMinutes: Long = 3L,
    val reliefRating: Long = 4L,
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorAlias: String = "",
    val category: String = "Encouragement",
    val title: String = "",
    val body: String = "",
    val contentWarning: String = "",
    val visibility: String = "COMMUNITY",
    val supportCount: Long = 0L,
    val replyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityReply(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorAlias: String = "",
    val body: String = "",
    val visibility: String = "COMMUNITY",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val showCrisisBanner: Boolean = false
)

data class BuiltInCopingStrategy(
    val id: String,
    val title: String,
    val category: String,
    val durationLabel: String,
    val summary: String,
    val steps: List<String>
)

enum class AiInteractionStyle(
    val apiValue: String,
    val headline: String,
    val description: String
) {
    EMPATHETIC(
        apiValue = "Empathetic",
        headline = "Empathetic",
        description = "Warm, validating, emotionally attuned, with gentle open-ended reflections."
    ),
    CALMING(
        apiValue = "Calming",
        headline = "Calming",
        description = "Slow-paced, soothing, low-stimulation, focused on breath and sensory grounding."
    ),
    DIRECT(
        apiValue = "Direct",
        headline = "Direct",
        description = "Clear, grounded, practical bullet-point steps focused on what you can control now."
    );

    companion object {
        fun fromRaw(raw: String?): AiInteractionStyle {
            return entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) }
                ?: EMPATHETIC
        }
    }
}

data class AiCompanionContext(
    val aiName: String = "Harbor",
    val interactionStyle: AiInteractionStyle = AiInteractionStyle.EMPATHETIC,
    val currentMood: String = "Not yet logged today",
    val recentThemes: List<String> = emptyList()
)

data class StructuredJournalPrompt(
    val category: String,
    val promptText: String,
    val gentleStarter: String,
    val recommendedCopingTag: String
) {
    companion object {
        val VALID_CATEGORIES = listOf(
            "Emotional Awareness",
            "Self-Compassion",
            "Grounding & Calm",
            "Actionable Next Step",
            "Gratitude & Wins"
        )

        fun normalizeCategory(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return VALID_CATEGORIES.firstOrNull { it.equals(trimmed, ignoreCase = true) }
                ?: "Emotional Awareness"
        }
    }
}

object CopingSkillFilterMapper {
    const val FILTER_ALL = "All"
    const val CAT_BREATHWORK = "Nervous System Reset"
    const val CAT_GROUNDING = "Grounding"
    const val CAT_COGNITIVE = "Cognitive Reframing"
    const val CAT_SOMATIC = "Somatic Calm"
    const val CAT_DISTRESS = "Distress Tolerance"

    val filterCategories = listOf(
        FILTER_ALL,
        CAT_BREATHWORK,
        CAT_GROUNDING,
        CAT_COGNITIVE,
        CAT_SOMATIC,
        CAT_DISTRESS
    )

    fun resolveToolkitCategory(rawTag: String?): String {
        val clean = rawTag?.trim().orEmpty()
        if (clean.isBlank()) return FILTER_ALL
        val exact = filterCategories.firstOrNull { it.equals(clean, ignoreCase = true) }
        if (exact != null) return exact

        val lower = clean.lowercase()
        return when {
            lower.contains("breath") || lower.contains("nervous") || lower.contains("box") || lower.contains("pace") ->
                CAT_BREATHWORK
            lower.contains("ground") || lower.contains("mindful") || lower.contains("sensory") || lower.contains("5-4-3-2-1") || lower.contains("present") ->
                CAT_GROUNDING
            lower.contains("cbt") || lower.contains("cognit") || lower.contains("refram") || lower.contains("thought") || lower.contains("compassion") ->
                CAT_COGNITIVE
            lower.contains("somatic") || lower.contains("muscle") || lower.contains("body") || lower.contains("pmr") || lower.contains("relax") ->
                CAT_SOMATIC
            lower.contains("distress") || lower.contains("tipp") || lower.contains("dbt") || lower.contains("cold") || lower.contains("tolerance") ->
                CAT_DISTRESS
            else -> FILTER_ALL
        }
    }
}

data class ClinicalMoodMetrics(
    val averageMoodScore: Double,
    val moodTrend: String,
    val highestLoggedFactors: List<String>,
    val primaryStressorsAndTriggers: List<String>
)

data class ClinicalMedicationAdherence(
    val adherenceRatePercentage: Double,
    val adherenceNotes: String
)

data class ClinicalCopingEngagement(
    val totalExercisesCompleted: Int,
    val mostEffectiveStrategies: List<String>
)

data class StructuredClinicalReport(
    val reportPeriod: String,
    val executiveSummary: String,
    val moodMetrics: ClinicalMoodMetrics,
    val medicationAndRoutineAdherence: ClinicalMedicationAdherence,
    val copingEngagement: ClinicalCopingEngagement,
    val suggestedDiscussionPoints: List<String>,
    val clinicalScales: ClinicalScalesSummary? = null,
    val includedJournalThemes: Boolean = false,
    val daysWindow: Int = 30,
    val generatedByModel: String = ""
) {
    companion object {
        val VALID_MOOD_TRENDS = listOf("Improving", "Stable", "Fluctuating", "Declining")

        fun normalizeMoodTrend(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return VALID_MOOD_TRENDS.firstOrNull { it.equals(clean, ignoreCase = true) } ?: "Stable"
        }
    }
}

