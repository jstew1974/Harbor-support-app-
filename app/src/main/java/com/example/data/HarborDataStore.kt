package com.example.data

import com.example.model.ClinicalAssessment
import com.example.model.ClinicalAssessmentType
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
import kotlinx.coroutines.flow.Flow

interface HarborDataStore {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureUserProfile(userId: String): Result<UserProfile>
    suspend fun updatePrivacySettings(
        userId: String,
        communityAlias: String,
        forumReadOnly: Boolean,
        hideTriggerWarnings: Boolean,
        journalLockEnabled: Boolean,
        blockedAliases: List<String>
    ): Result<Unit>
    suspend fun updateAiPreferences(
        userId: String,
        aiName: String,
        interactionStyle: String
    ): Result<Unit>
    suspend fun updateSafetyPlan(
        userId: String,
        warningSigns: String,
        calmingSteps: String,
        distractions: String,
        environmentReminders: String
    ): Result<Unit>

    fun observeMoodEntries(userId: String): Flow<List<MoodEntry>>
    suspend fun addMoodEntry(
        userId: String,
        moodScore: Int,
        energyLevel: Int,
        sleepHours: Double,
        emotions: List<String>,
        note: String
    ): Result<Unit>
    suspend fun deleteMoodEntry(userId: String, entryId: String): Result<Unit>

    fun observeJournalEntries(userId: String): Flow<List<JournalEntry>>
    suspend fun addJournalEntry(
        userId: String,
        title: String,
        body: String,
        moodTag: String,
        gratitude: String,
        promptUsed: String,
        promptCategory: String = ""
    ): Result<Unit>
    suspend fun deleteJournalEntry(userId: String, entryId: String): Result<Unit>

    fun observeMedications(userId: String): Flow<List<Medication>>
    suspend fun addMedication(
        userId: String,
        name: String,
        dosage: String,
        reminderHour: Int,
        reminderMinute: Int,
        frequency: String,
        instructions: String
    ): Result<Medication>
    suspend fun toggleMedicationActive(userId: String, medicationId: String, active: Boolean): Result<Unit>
    suspend fun deleteMedication(userId: String, medicationId: String): Result<Unit>

    fun observeDoseLogs(userId: String): Flow<List<DoseLog>>
    suspend fun logDose(
        userId: String,
        medication: Medication,
        status: DoseStatus,
        notes: String = ""
    ): Result<Unit>
    suspend fun deleteDoseLog(userId: String, logId: String): Result<Unit>

    fun observeEmergencyContacts(userId: String): Flow<List<EmergencyContact>>
    suspend fun addEmergencyContact(
        userId: String,
        name: String,
        relationship: String,
        phoneNumber: String,
        primaryContact: Boolean
    ): Result<Unit>
    suspend fun deleteEmergencyContact(userId: String, contactId: String): Result<Unit>

    fun observeCopingFavorites(userId: String): Flow<List<CopingFavorite>>
    suspend fun addCopingFavorite(
        userId: String,
        title: String,
        category: String,
        steps: String
    ): Result<Unit>
    suspend fun deleteCopingFavorite(userId: String, strategyId: String): Result<Unit>

    fun observeCopingSessions(userId: String): Flow<List<CopingSession>>
    suspend fun logCopingSession(
        userId: String,
        strategyId: String,
        strategyTitle: String,
        category: String,
        durationMinutes: Int,
        reliefRating: Int = 4
    ): Result<Unit>
    suspend fun deleteCopingSession(userId: String, sessionId: String): Result<Unit>

    fun observeClinicalAssessments(userId: String): Flow<List<ClinicalAssessment>>
    suspend fun addClinicalAssessment(
        userId: String,
        scaleType: ClinicalAssessmentType,
        responses: List<Int>,
        weekLabel: String = ""
    ): Result<ClinicalAssessment>
    suspend fun deleteClinicalAssessment(userId: String, assessmentId: String): Result<Unit>

    fun observeCommunityPosts(userId: String): Flow<List<CommunityPost>>
    fun observeMyPosts(userId: String): Flow<List<CommunityPost>>
    fun observePostReplies(userId: String, postId: String): Flow<List<CommunityReply>>
    suspend fun createCommunityPost(
        userId: String,
        authorAlias: String,
        category: String,
        title: String,
        body: String,
        contentWarning: String,
        visibility: String = "COMMUNITY"
    ): Result<Unit>
    suspend fun toggleCommunitySupport(userId: String, postId: String): Result<Boolean>
    suspend fun addCommunityReply(
        userId: String,
        postId: String,
        authorAlias: String,
        body: String
    ): Result<Unit>
    suspend fun deleteCommunityPost(userId: String, postId: String): Result<Unit>
    suspend fun reportCommunityPost(userId: String, postId: String, reason: String): Result<Unit>
}
