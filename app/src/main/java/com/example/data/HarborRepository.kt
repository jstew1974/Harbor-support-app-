package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class HarborRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : HarborDataStore {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> safeSnapshotFlow(
        userId: String,
        path: String,
        operationType: OperationType = OperationType.LIST,
        source: () -> Flow<T>
    ): Flow<T> = flow {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != userId) {
            throw IllegalStateException("Authenticated session mismatch or signed out.")
        }
        emitAll(
            source().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, operationType, path)
                }
                throw error
            }
        )
    }

    // --- User Profile & Privacy Settings ---

    override fun observeUserProfile(userId: String): Flow<UserProfile?> =
        safeSnapshotFlow(userId, "users/$userId", OperationType.GET) {
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        }

    override suspend fun ensureUserProfile(userId: String): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid)
                return Result.success(profile)
            }
            val alias = generateAnonymousAlias()
            val payload = mapOf(
                "userId" to uid,
                "communityAlias" to alias,
                "forumReadOnly" to false,
                "hideTriggerWarnings" to true,
                "journalLockEnabled" to true,
                "blockedAliases" to emptyList<String>(),
                "aiName" to "Harbor",
                "interactionStyle" to "Empathetic",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(UserProfile(id = uid, userId = uid, communityAlias = alias))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePrivacySettings(
        userId: String,
        communityAlias: String,
        forumReadOnly: Boolean,
        hideTriggerWarnings: Boolean,
        journalLockEnabled: Boolean,
        blockedAliases: List<String>
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanAlias = communityAlias.trim()
            require(cleanAlias.length in 3..30) { "Alias must be between 3 and 30 characters." }
            val cleanBlocked = blockedAliases.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(50)
            db.collection("users").document(uid).update(
                mapOf(
                    "communityAlias" to cleanAlias,
                    "forumReadOnly" to forumReadOnly,
                    "hideTriggerWarnings" to hideTriggerWarnings,
                    "journalLockEnabled" to journalLockEnabled,
                    "blockedAliases" to cleanBlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateAiPreferences(
        userId: String,
        aiName: String,
        interactionStyle: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = aiName.trim()
            require(cleanName.length in 2..24) { "Companion name must be between 2 and 24 characters." }
            val normalizedStyle = com.example.model.AiInteractionStyle.fromRaw(interactionStyle).apiValue
            db.collection("users").document(uid).update(
                mapOf(
                    "aiName" to cleanName,
                    "interactionStyle" to normalizedStyle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSafetyPlan(
        userId: String,
        warningSigns: String,
        calmingSteps: String,
        distractions: String,
        environmentReminders: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanWarningSigns = warningSigns.trim().take(1000)
            val cleanCalmingSteps = calmingSteps.trim().take(1000)
            val cleanDistractions = distractions.trim().take(1000)
            val cleanEnvironmentReminders = environmentReminders.trim().take(1000)
            db.collection("users").document(uid).update(
                mapOf(
                    "safetyWarningSigns" to cleanWarningSigns,
                    "safetyCalmingSteps" to cleanCalmingSteps,
                    "safetyDistractions" to cleanDistractions,
                    "safetyEnvironmentReminders" to cleanEnvironmentReminders,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Mood Tracking ---

    override fun observeMoodEntries(userId: String): Flow<List<MoodEntry>> =
        safeSnapshotFlow(userId, "users/$userId/mood_entries") {
            db.collection("users").document(userId).collection("mood_entries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MoodEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun addMoodEntry(
        userId: String,
        moodScore: Int,
        energyLevel: Int,
        sleepHours: Double,
        emotions: List<String>,
        note: String
    ): Result<Unit> {
        val path = "users/$userId/mood_entries"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(moodScore in 1..5) { "Mood score must be 1 to 5." }
            require(energyLevel in 1..5) { "Energy level must be 1 to 5." }
            require(sleepHours in 0.0..24.0) { "Sleep hours must be between 0 and 24." }
            val trimmedNote = note.trim().take(1000)
            val cleanEmotions = emotions.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
            val docRef = db.collection("users").document(uid).collection("mood_entries").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "moodScore" to moodScore.toLong(),
                    "energyLevel" to energyLevel.toLong(),
                    "sleepHours" to sleepHours,
                    "emotions" to cleanEmotions,
                    "note" to trimmedNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMoodEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/mood_entries/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(entryId.isNotBlank())
            db.collection("users").document(uid).collection("mood_entries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Private Secure Journal ---

    override fun observeJournalEntries(userId: String): Flow<List<JournalEntry>> =
        safeSnapshotFlow(userId, "users/$userId/journal_entries") {
            db.collection("users").document(userId).collection("journal_entries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JournalEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun addJournalEntry(
        userId: String,
        title: String,
        body: String,
        moodTag: String,
        gratitude: String,
        promptUsed: String,
        promptCategory: String
    ): Result<Unit> {
        val path = "users/$userId/journal_entries"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(10000)
            require(cleanTitle.isNotEmpty()) { "Journal title cannot be empty." }
            require(cleanBody.isNotEmpty()) { "Journal body cannot be empty." }
            val docRef = db.collection("users").document(uid).collection("journal_entries").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "moodTag" to moodTag.trim().take(40),
                    "gratitude" to gratitude.trim().take(500),
                    "promptUsed" to promptUsed.trim().take(200),
                    "promptCategory" to promptCategory.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteJournalEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/journal_entries/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(entryId.isNotBlank())
            db.collection("users").document(uid).collection("journal_entries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Medications & Persistent Dose History ---

    override fun observeMedications(userId: String): Flow<List<Medication>> =
        safeSnapshotFlow(userId, "users/$userId/medications") {
            db.collection("users").document(userId).collection("medications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Medication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ !it.active }, { it.reminderHour }, { it.reminderMinute }))
                }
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
        val path = "users/$userId/medications"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim().take(100)
            val cleanDosage = dosage.trim().take(60)
            val cleanFrequency = frequency.trim().ifBlank { "Daily" }.take(60)
            require(cleanName.isNotEmpty()) { "Medication name is required." }
            require(cleanDosage.isNotEmpty()) { "Dosage is required." }
            require(reminderHour in 0..23) { "Hour must be 0..23." }
            require(reminderMinute in 0..59) { "Minute must be 0..59." }

            val docRef = db.collection("users").document(uid).collection("medications").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "dosage" to cleanDosage,
                    "reminderHour" to reminderHour.toLong(),
                    "reminderMinute" to reminderMinute.toLong(),
                    "frequency" to cleanFrequency,
                    "instructions" to instructions.trim().take(300),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                Medication(
                    id = docRef.id,
                    userId = uid,
                    name = cleanName,
                    dosage = cleanDosage,
                    reminderHour = reminderHour.toLong(),
                    reminderMinute = reminderMinute.toLong(),
                    frequency = cleanFrequency,
                    instructions = instructions.trim().take(300),
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleMedicationActive(userId: String, medicationId: String, active: Boolean): Result<Unit> {
        val path = "users/$userId/medications/$medicationId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(medicationId.isNotBlank())
            db.collection("users").document(uid).collection("medications").document(medicationId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMedication(userId: String, medicationId: String): Result<Unit> {
        val path = "users/$userId/medications/$medicationId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(medicationId.isNotBlank())
            db.collection("users").document(uid).collection("medications").document(medicationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeDoseLogs(userId: String): Flow<List<DoseLog>> =
        safeSnapshotFlow(userId, "users/$userId/dose_logs") {
            db.collection("users").document(userId).collection("dose_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DoseLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.loggedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun logDose(
        userId: String,
        medication: Medication,
        status: DoseStatus,
        notes: String
    ): Result<Unit> {
        val path = "users/$userId/dose_logs"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(medication.id.isNotBlank()) { "Medication ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("dose_logs").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "medicationId" to medication.id,
                    "medicationName" to medication.name.take(100),
                    "dosage" to medication.dosage.take(60),
                    "status" to status.name,
                    "scheduledTime" to medication.formattedReminderTime().take(30),
                    "notes" to notes.trim().take(300),
                    "loggedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteDoseLog(userId: String, logId: String): Result<Unit> {
        val path = "users/$userId/dose_logs/$logId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(logId.isNotBlank())
            db.collection("users").document(uid).collection("dose_logs").document(logId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Emergency Contacts ---

    override fun observeEmergencyContacts(userId: String): Flow<List<EmergencyContact>> =
        safeSnapshotFlow(userId, "users/$userId/emergency_contacts") {
            db.collection("users").document(userId).collection("emergency_contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EmergencyContact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.primaryContact }
                }
        }

    override suspend fun addEmergencyContact(
        userId: String,
        name: String,
        relationship: String,
        phoneNumber: String,
        primaryContact: Boolean
    ): Result<Unit> {
        val path = "users/$userId/emergency_contacts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim().take(80)
            val cleanRel = relationship.trim().ifBlank { "Trusted Contact" }.take(60)
            val cleanPhone = phoneNumber.trim().take(30)
            require(cleanName.isNotEmpty()) { "Contact name is required." }
            require(cleanPhone.length >= 3) { "Valid phone number is required." }
            val docRef = db.collection("users").document(uid).collection("emergency_contacts").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "relationship" to cleanRel,
                    "phoneNumber" to cleanPhone,
                    "primaryContact" to primaryContact,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteEmergencyContact(userId: String, contactId: String): Result<Unit> {
        val path = "users/$userId/emergency_contacts/$contactId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(contactId.isNotBlank())
            db.collection("users").document(uid).collection("emergency_contacts").document(contactId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Custom Coping Strategies ---

    override fun observeCopingFavorites(userId: String): Flow<List<CopingFavorite>> =
        safeSnapshotFlow(userId, "users/$userId/coping_favorites") {
            db.collection("users").document(userId).collection("coping_favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CopingFavorite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun addCopingFavorite(
        userId: String,
        title: String,
        category: String,
        steps: String
    ): Result<Unit> {
        val path = "users/$userId/coping_favorites"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanTitle = title.trim().take(100)
            val cleanCategory = category.trim().ifBlank { "Grounding" }.take(50)
            val cleanSteps = steps.trim().take(1500)
            require(cleanTitle.isNotEmpty() && cleanSteps.isNotEmpty()) {
                "Title and steps are required."
            }
            val docRef = db.collection("users").document(uid).collection("coping_favorites").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "steps" to cleanSteps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCopingFavorite(userId: String, strategyId: String): Result<Unit> {
        val path = "users/$userId/coping_favorites/$strategyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(strategyId.isNotBlank())
            db.collection("users").document(uid).collection("coping_favorites").document(strategyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Coping Strategy Practice Sessions ---

    override fun observeCopingSessions(userId: String): Flow<List<CopingSession>> =
        safeSnapshotFlow(userId, "users/$userId/coping_sessions") {
            db.collection("users").document(userId).collection("coping_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CopingSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.completedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun logCopingSession(
        userId: String,
        strategyId: String,
        strategyTitle: String,
        category: String,
        durationMinutes: Int,
        reliefRating: Int
    ): Result<Unit> {
        val path = "users/$userId/coping_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanStrategyId = strategyId.trim().ifBlank { "custom_coping" }.take(128)
            val cleanTitle = strategyTitle.trim().take(100)
            val cleanCategory = category.trim().ifBlank { "Grounding" }.take(50)
            require(cleanTitle.isNotEmpty()) { "Strategy title is required." }
            val safeDuration = durationMinutes.coerceIn(1, 120).toLong()
            val safeRelief = reliefRating.coerceIn(1, 5).toLong()

            val docRef = db.collection("users").document(uid).collection("coping_sessions").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "strategyId" to cleanStrategyId,
                    "strategyTitle" to cleanTitle,
                    "category" to cleanCategory,
                    "durationMinutes" to safeDuration,
                    "reliefRating" to safeRelief,
                    "completedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCopingSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/coping_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(sessionId.isNotBlank())
            db.collection("users").document(uid).collection("coping_sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Standardized Clinical Assessments (PHQ-9, GAD-7, PHQ-2, GAD-2) ---

    override fun observeClinicalAssessments(userId: String): Flow<List<ClinicalAssessment>> =
        safeSnapshotFlow(userId, "users/$userId/clinical_assessments") {
            db.collection("users").document(userId).collection("clinical_assessments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ClinicalAssessment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.completedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override suspend fun addClinicalAssessment(
        userId: String,
        scaleType: ClinicalAssessmentType,
        responses: List<Int>,
        weekLabel: String
    ): Result<ClinicalAssessment> {
        val path = "users/$userId/clinical_assessments"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(responses.size == scaleType.expectedItemCount) {
                "${scaleType.shortLabel} requires ${scaleType.expectedItemCount} answers."
            }
            val cleanResponses = responses.map { it.coerceIn(0, 3).toLong() }
            val totalScoreInt = cleanResponses.sum().toInt().coerceIn(0, scaleType.maxScore)
            val severityBand = ClinicalScaleCatalog.severityBandFor(scaleType, totalScoreInt).take(40)
            val item9ScoreInt = if (scaleType == ClinicalAssessmentType.PHQ9 && cleanResponses.size >= 9) {
                cleanResponses[8].toInt().coerceIn(0, 3)
            } else {
                0
            }
            val item9Flagged = item9ScoreInt > 0
            val cleanWeekLabel = weekLabel.trim().take(40)

            val docRef = db.collection("users").document(uid).collection("clinical_assessments").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "scaleType" to scaleType.apiValue,
                    "responses" to cleanResponses,
                    "totalScore" to totalScoreInt.toLong(),
                    "severityBand" to severityBand,
                    "item9Score" to item9ScoreInt.toLong(),
                    "item9Flagged" to item9Flagged,
                    "weekLabel" to cleanWeekLabel,
                    "completedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                ClinicalAssessment(
                    id = docRef.id,
                    userId = uid,
                    scaleType = scaleType.apiValue,
                    responses = cleanResponses,
                    totalScore = totalScoreInt.toLong(),
                    severityBand = severityBand,
                    item9Score = item9ScoreInt.toLong(),
                    item9Flagged = item9Flagged,
                    weekLabel = cleanWeekLabel,
                    completedAt = Timestamp.now(),
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteClinicalAssessment(userId: String, assessmentId: String): Result<Unit> {
        val path = "users/$userId/clinical_assessments/$assessmentId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(assessmentId.isNotBlank())
            db.collection("users").document(uid).collection("clinical_assessments").document(assessmentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Pseudonymous Community Support Forum ---

    override fun observeCommunityPosts(userId: String): Flow<List<CommunityPost>> =
        safeSnapshotFlow(userId, "community_posts") {
            db.collection("community_posts")
                .whereEqualTo("visibility", "COMMUNITY")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override fun observeMyPosts(userId: String): Flow<List<CommunityPost>> =
        safeSnapshotFlow(userId, "community_posts") {
            db.collection("community_posts")
                .whereEqualTo("authorId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    override fun observePostReplies(userId: String, postId: String): Flow<List<CommunityReply>> =
        safeSnapshotFlow(userId, "community_posts/$postId/replies") {
            db.collection("community_posts").document(postId).collection("replies")
                .whereEqualTo("visibility", "COMMUNITY")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityReply::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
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
        val path = "community_posts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanAlias = authorAlias.trim().take(30)
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(2000)
            val cleanWarning = contentWarning.trim().take(100)
            require(cleanAlias.length >= 3) { "Alias must be at least 3 characters." }
            require(cleanTitle.length >= 3) { "Title must be at least 3 characters." }
            require(cleanBody.length >= 5) { "Message must be at least 5 characters." }
            require(category in ALLOWED_FORUM_CATEGORIES) { "Invalid category." }
            require(visibility in listOf("COMMUNITY", "PRIVATE")) { "Invalid visibility." }

            val docRef = db.collection("community_posts").document()
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorAlias" to cleanAlias,
                    "category" to category,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "contentWarning" to cleanWarning,
                    "visibility" to visibility,
                    "supportCount" to 0L,
                    "replyCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleCommunitySupport(userId: String, postId: String): Result<Boolean> {
        val path = "community_posts/$postId/supports/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(postId.isNotBlank())
            val postRef = db.collection("community_posts").document(postId)
            val supportRef = postRef.collection("supports").document(uid)
            val alreadySupported = supportRef.get().await().exists()
            val batch = db.batch()
            if (alreadySupported) {
                batch.delete(supportRef)
                batch.update(postRef, mapOf("supportCount" to FieldValue.increment(-1L)))
            } else {
                batch.set(
                    supportRef,
                    mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(postRef, mapOf("supportCount" to FieldValue.increment(1L)))
            }
            batch.commit().await()
            Result.success(!alreadySupported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addCommunityReply(
        userId: String,
        postId: String,
        authorAlias: String,
        body: String
    ): Result<Unit> {
        val path = "community_posts/$postId/replies"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanAlias = authorAlias.trim().take(30)
            val cleanBody = body.trim().take(1000)
            require(cleanAlias.length >= 3) { "Alias must be at least 3 characters." }
            require(cleanBody.length >= 2) { "Reply must be at least 2 characters." }
            val postRef = db.collection("community_posts").document(postId)
            val replyRef = postRef.collection("replies").document()
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "authorId" to uid,
                    "authorAlias" to cleanAlias,
                    "body" to cleanBody,
                    "visibility" to "COMMUNITY",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(postRef, mapOf("replyCount" to FieldValue.increment(1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCommunityPost(userId: String, postId: String): Result<Unit> {
        val path = "community_posts/$postId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(postId.isNotBlank())
            db.collection("community_posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun reportCommunityPost(userId: String, postId: String, reason: String): Result<Unit> {
        val path = "community_reports"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanReason = reason.trim().take(200)
            require(cleanReason.length >= 3) { "Please provide a brief reason." }
            db.collection("community_reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "postId" to postId,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        val ALLOWED_FORUM_CATEGORIES = listOf(
            "Encouragement",
            "Coping Wins",
            "Daily Check-in",
            "Medication Journey",
            "Listening Ear"
        )

        fun generateAnonymousAlias(): String {
            val adjectives = listOf("Quiet", "Gentle", "Steady", "Warm", "Kind", "Still", "Calm", "Hopeful")
            val nouns = listOf("Willow", "Harbor", "Cedar", "Meadow", "Brook", "Lantern", "Breeze", "Pebble")
            val number = Random.nextInt(10, 99)
            return "${adjectives.random()}${nouns.random()}$number"
        }
    }
}
