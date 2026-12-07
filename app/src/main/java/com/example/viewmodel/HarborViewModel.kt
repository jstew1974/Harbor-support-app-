package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ReviewModeConfig
import com.example.core.UiState
import com.example.data.AiChatStreamEvent
import com.example.data.AiSupportRepository
import com.example.data.HarborDataStore
import com.example.model.AiCompanionContext
import com.example.model.AiInteractionStyle
import com.example.model.ChatMessage
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalAssessmentType
import com.example.model.ClinicalCopingEngagement
import com.example.model.ClinicalMedicationAdherence
import com.example.model.ClinicalMoodMetrics
import com.example.model.ClinicalScalesSummary
import com.example.model.CommunityPost
import com.example.model.WeeklyScreeningPoint
import com.example.model.CommunityReply
import com.example.model.CopingFavorite
import com.example.model.CopingSession
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.EmergencyContact
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.StructuredClinicalReport
import com.example.model.StructuredJournalPrompt
import com.example.model.UserProfile
import com.example.notifications.MedicationScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class HarborViewModel(
    private val repository: HarborDataStore,
    private val aiRepository: AiSupportRepository,
    private val currentUserId: String,
    startUnlockedForReview: Boolean = false,
    val isReadOnlyPreview: Boolean = false
) : ViewModel() {

    private val _statusMessages = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val statusMessages: SharedFlow<String> = _statusMessages.asSharedFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiState("Failed to load privacy profile")

    val moodEntries: StateFlow<UiState<List<MoodEntry>>> = repository.observeMoodEntries(currentUserId)
        .toUiState("Failed to load mood history")

    val journalEntries: StateFlow<UiState<List<JournalEntry>>> = repository.observeJournalEntries(currentUserId)
        .toUiState("Failed to load private journal")

    val medications: StateFlow<UiState<List<Medication>>> = repository.observeMedications(currentUserId)
        .toUiState("Failed to load medications")

    val doseLogs: StateFlow<UiState<List<DoseLog>>> = repository.observeDoseLogs(currentUserId)
        .toUiState("Failed to load dose history")

    val emergencyContacts: StateFlow<UiState<List<EmergencyContact>>> =
        repository.observeEmergencyContacts(currentUserId)
            .toUiState("Failed to load emergency contacts")

    val copingFavorites: StateFlow<UiState<List<CopingFavorite>>> =
        repository.observeCopingFavorites(currentUserId)
            .toUiState("Failed to load saved coping strategies")

    val copingSessions: StateFlow<UiState<List<CopingSession>>> =
        repository.observeCopingSessions(currentUserId)
            .toUiState("Failed to load coping practice history")

    val clinicalAssessments: StateFlow<UiState<List<ClinicalAssessment>>> =
        repository.observeClinicalAssessments(currentUserId)
            .toUiState("Failed to load clinical check-in history")

    val communityPosts: StateFlow<UiState<List<CommunityPost>>> =
        repository.observeCommunityPosts(currentUserId)
            .toUiState("Failed to load community posts")

    val myCommunityPosts: StateFlow<UiState<List<CommunityPost>>> =
        repository.observeMyPosts(currentUserId)
            .toUiState("Failed to load your posts")

    // Live AI Companion context dynamically derived from UserProfile + latest MoodEntries
    val aiCompanionContext: StateFlow<AiCompanionContext> =
        combine(userProfile, moodEntries) { profileUi, moodsUi ->
            val profile = (profileUi as? UiState.Success)?.data
            val moods = (moodsUi as? UiState.Success)?.data.orEmpty()
            buildCompanionContext(profile, moods)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AiCompanionContext()
        )

    // AI Chat state
    private val _chatMessages = MutableStateFlow(
        if (isReadOnlyPreview) {
            buildReadOnlySampleChatMessages()
        } else {
            listOf(
                ChatMessage(
                    id = "welcome",
                    isFromUser = false,
                    text = "Hello, I'm Harbor. You don't have to carry everything alone right now. How are you feeling in this moment?"
                )
            )
        }
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _isAiStreaming = MutableStateFlow(false)
    val isAiStreaming: StateFlow<Boolean> = _isAiStreaming.asStateFlow()

    private val _activeAiModelLabel = MutableStateFlow(
        if (isReadOnlyPreview) "Sample Preview" else AiSupportRepository.PRIMARY_MODEL_LABEL
    )
    val activeAiModelLabel: StateFlow<String> = _activeAiModelLabel.asStateFlow()

    private val _aiStatusHint = MutableStateFlow<String?>(null)
    val aiStatusHint: StateFlow<String?> = _aiStatusHint.asStateFlow()

    private val _lastFailedAiMessage = MutableStateFlow<String?>(null)
    val lastFailedAiMessage: StateFlow<String?> = _lastFailedAiMessage.asStateFlow()

    // AI Journal Prompt Generation state
    private val _isGeneratingJournalPrompt = MutableStateFlow(false)
    val isGeneratingJournalPrompt: StateFlow<Boolean> = _isGeneratingJournalPrompt.asStateFlow()

    private val _journalPromptStatusHint = MutableStateFlow<String?>(null)
    val journalPromptStatusHint: StateFlow<String?> = _journalPromptStatusHint.asStateFlow()

    private val _generatedJournalPrompt = MutableStateFlow<StructuredJournalPrompt?>(null)
    val generatedJournalPrompt: StateFlow<StructuredJournalPrompt?> = _generatedJournalPrompt.asStateFlow()

    private val _journalPromptError = MutableStateFlow<String?>(null)
    val journalPromptError: StateFlow<String?> = _journalPromptError.asStateFlow()

    // AI Clinical Progress Report Generation state
    private val _isGeneratingClinicalReport = MutableStateFlow(false)
    val isGeneratingClinicalReport: StateFlow<Boolean> = _isGeneratingClinicalReport.asStateFlow()

    private val _clinicalReportStatusHint = MutableStateFlow<String?>(null)
    val clinicalReportStatusHint: StateFlow<String?> = _clinicalReportStatusHint.asStateFlow()

    private val _structuredClinicalReport = MutableStateFlow<StructuredClinicalReport?>(
        if (isReadOnlyPreview) buildReadOnlySampleClinicalReport() else null
    )
    val structuredClinicalReport: StateFlow<StructuredClinicalReport?> = _structuredClinicalReport.asStateFlow()

    private val _clinicalReportError = MutableStateFlow<String?>(null)
    val clinicalReportError: StateFlow<String?> = _clinicalReportError.asStateFlow()

    // Biometric privacy lock state for sensitive screens (Journal & Mood Tracking)
    private val _journalUnlocked = MutableStateFlow(startUnlockedForReview || isReadOnlyPreview)
    val journalUnlocked: StateFlow<Boolean> = _journalUnlocked.asStateFlow()

    private val _moodUnlocked = MutableStateFlow(startUnlockedForReview || isReadOnlyPreview)
    val moodUnlocked: StateFlow<Boolean> = _moodUnlocked.asStateFlow()

    // Guided 4-Step Low-Mood & "I Feel Unsafe" Safety Pathway state
    private val _showSafetyPathway = MutableStateFlow(false)
    val showSafetyPathway: StateFlow<Boolean> = _showSafetyPathway.asStateFlow()

    private val _safetyPathwayTrigger = MutableStateFlow("manual")
    val safetyPathwayTrigger: StateFlow<String> = _safetyPathwayTrigger.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId)
        }
    }

    private var lastReadOnlyNoticeMs: Long = 0L

    fun notifyReadOnlyBlocked() {
        val now = System.currentTimeMillis()
        if (now - lastReadOnlyNoticeMs < READ_ONLY_NOTICE_COOLDOWN_MS) return
        lastReadOnlyNoticeMs = now
        _statusMessages.tryEmit(ReviewModeConfig.READ_ONLY_LOCK_MESSAGE)
    }

    private fun guardReadOnly(): Boolean {
        if (isReadOnlyPreview) {
            notifyReadOnlyBlocked()
            return true
        }
        return false
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun setJournalUnlocked(unlocked: Boolean) {
        if (isReadOnlyPreview && !unlocked) {
            notifyReadOnlyBlocked()
            return
        }
        _journalUnlocked.value = unlocked
    }

    fun setMoodUnlocked(unlocked: Boolean) {
        if (isReadOnlyPreview && !unlocked) {
            notifyReadOnlyBlocked()
            return
        }
        _moodUnlocked.value = unlocked
    }

    fun lockAllSensitiveScreens() {
        if (isReadOnlyPreview) return
        _journalUnlocked.value = false
        _moodUnlocked.value = false
    }

    // --- Guided Low-Mood & "I Feel Unsafe" Safety Pathway ---

    fun openSafetyPathway(trigger: String = "manual") {
        _safetyPathwayTrigger.value = trigger
        _showSafetyPathway.value = true
    }

    fun dismissSafetyPathway() {
        _showSafetyPathway.value = false
    }

    // --- Mood ---

    fun logMood(
        moodScore: Int,
        energyLevel: Int,
        sleepHours: Double,
        emotions: List<String>,
        note: String
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addMoodEntry(
                userId = currentUserId,
                moodScore = moodScore,
                energyLevel = energyLevel,
                sleepHours = sleepHours,
                emotions = emotions,
                note = note
            )
            if (result.isSuccess && moodScore <= 1) {
                _safetyPathwayTrigger.value = "low_mood"
                _showSafetyPathway.value = true
                _statusMessages.tryEmit("Mood check-in saved. Support options are right here with you.")
            } else {
                emitFeedback(result, "Mood check-in saved.")
            }
        }
    }

    fun deleteMood(entryId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteMoodEntry(currentUserId, entryId)
            emitFeedback(result, "Mood entry removed.")
        }
    }

    // --- Journal ---

    fun addJournalEntry(
        title: String,
        body: String,
        moodTag: String,
        gratitude: String,
        promptUsed: String,
        promptCategory: String = ""
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addJournalEntry(
                userId = currentUserId,
                title = title,
                body = body,
                moodTag = moodTag,
                gratitude = gratitude,
                promptUsed = promptUsed,
                promptCategory = promptCategory
            )
            emitFeedback(result, "Private journal entry saved.")
        }
    }

    fun deleteJournalEntry(entryId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteJournalEntry(currentUserId, entryId)
            emitFeedback(result, "Journal entry deleted.")
        }
    }

    // --- Medications & WorkManager Reminders + Dose History ---

    fun addMedication(
        context: Context,
        name: String,
        dosage: String,
        reminderHour: Int,
        reminderMinute: Int,
        frequency: String,
        instructions: String
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addMedication(
                userId = currentUserId,
                name = name,
                dosage = dosage,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                frequency = frequency,
                instructions = instructions
            )
            result.onSuccess { med ->
                MedicationScheduler.scheduleDailyReminder(context, med)
                _statusMessages.tryEmit("Daily reminder scheduled for ${med.name} at ${med.formattedReminderTime()}.")
            }.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Failed to add medication.")
            }
        }
    }

    fun toggleMedicationActive(context: Context, medication: Medication, active: Boolean) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.toggleMedicationActive(currentUserId, medication.id, active)
            result.onSuccess {
                if (active) {
                    MedicationScheduler.scheduleDailyReminder(context, medication.copy(active = true))
                    _statusMessages.tryEmit("Reminders enabled for ${medication.name}.")
                } else {
                    MedicationScheduler.cancelReminder(context, medication.id)
                    _statusMessages.tryEmit("Reminders paused for ${medication.name}.")
                }
            }.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Failed to update reminder.")
            }
        }
    }

    fun deleteMedication(context: Context, medicationId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteMedication(currentUserId, medicationId)
            result.onSuccess {
                MedicationScheduler.cancelReminder(context, medicationId)
                _statusMessages.tryEmit("Medication and reminder removed.")
            }.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Failed to remove medication.")
            }
        }
    }

    fun sendTestMedicationNotification(context: Context, medication: Medication) {
        if (guardReadOnly()) return
        MedicationScheduler.triggerImmediateTestReminder(context, medication)
        _statusMessages.tryEmit("WorkManager test reminder queued for ${medication.name}.")
    }

    fun logMedicationDose(medication: Medication, status: DoseStatus, notes: String = "") {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.logDose(currentUserId, medication, status, notes)
            emitFeedback(result, "${medication.name} marked as ${status.label}.")
        }
    }

    fun deleteDoseLog(logId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteDoseLog(currentUserId, logId)
            emitFeedback(result, "Dose log entry removed.")
        }
    }

    // --- Emergency Contacts ---

    fun addEmergencyContact(
        name: String,
        relationship: String,
        phoneNumber: String,
        primaryContact: Boolean
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addEmergencyContact(
                userId = currentUserId,
                name = name,
                relationship = relationship,
                phoneNumber = phoneNumber,
                primaryContact = primaryContact
            )
            emitFeedback(result, "Emergency contact saved.")
        }
    }

    fun deleteEmergencyContact(contactId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteEmergencyContact(currentUserId, contactId)
            emitFeedback(result, "Emergency contact removed.")
        }
    }

    fun updateSafetyPlan(
        warningSigns: String,
        calmingSteps: String,
        distractions: String,
        environmentReminders: String
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.updateSafetyPlan(
                userId = currentUserId,
                warningSigns = warningSigns,
                calmingSteps = calmingSteps,
                distractions = distractions,
                environmentReminders = environmentReminders
            )
            emitFeedback(result, "Personal safety plan saved.")
        }
    }

    // --- Coping Favorites ---

    fun saveCopingStrategy(title: String, category: String, steps: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addCopingFavorite(currentUserId, title, category, steps)
            emitFeedback(result, "Coping strategy saved to your toolkit.")
        }
    }

    fun deleteCopingStrategy(strategyId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteCopingFavorite(currentUserId, strategyId)
            emitFeedback(result, "Saved strategy removed.")
        }
    }

    // --- Coping Strategy Practice Sessions ---

    fun logCopingSession(
        strategyId: String,
        strategyTitle: String,
        category: String,
        durationMinutes: Int,
        reliefRating: Int = 4
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.logCopingSession(
                userId = currentUserId,
                strategyId = strategyId,
                strategyTitle = strategyTitle,
                category = category,
                durationMinutes = durationMinutes,
                reliefRating = reliefRating
            )
            emitFeedback(result, buildCopingCompletionMessage(strategyTitle, category))
        }
    }

    fun deleteCopingSession(sessionId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteCopingSession(currentUserId, sessionId)
            emitFeedback(result, "Coping session removed.")
        }
    }

    // --- Standardized Clinical Check-Ins (PHQ-9, GAD-7, PHQ-2, GAD-2) ---

    fun submitClinicalAssessment(
        scaleType: ClinicalAssessmentType,
        responses: List<Int>,
        weekLabel: String = ""
    ) {
        val item9Positive = scaleType == ClinicalAssessmentType.PHQ9 &&
            responses.size >= 9 &&
            responses[8] > 0
        if (item9Positive) {
            _safetyPathwayTrigger.value = "phq9_item9"
            _showSafetyPathway.value = true
        }
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.addClinicalAssessment(
                userId = currentUserId,
                scaleType = scaleType,
                responses = responses,
                weekLabel = weekLabel
            )
            result.onSuccess { saved ->
                if (saved.item9Flagged) {
                    _safetyPathwayTrigger.value = "phq9_item9"
                    _showSafetyPathway.value = true
                    _statusMessages.tryEmit(
                        "${scaleType.shortLabel} saved (${saved.totalScore}/${scaleType.maxScore} • ${saved.severityBand}). Crisis & Safety Plan opened for immediate support."
                    )
                } else {
                    _statusMessages.tryEmit(
                        "${scaleType.shortLabel} saved (${saved.totalScore}/${scaleType.maxScore} • ${saved.severityBand})."
                    )
                }
            }.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Could not save clinical check-in.")
            }
        }
    }

    fun submitWeeklyQuickPulse(
        phq2Responses: List<Int>,
        gad2Responses: List<Int>
    ) {
        if (guardReadOnly()) return
        val existingCount = (clinicalAssessments.value as? UiState.Success)?.data
            ?.count { it.parsedType() == ClinicalAssessmentType.PHQ2 }
            ?: 0
        val label = "Week ${existingCount + 1}"
        viewModelScope.launch {
            val phq2Res = repository.addClinicalAssessment(
                userId = currentUserId,
                scaleType = ClinicalAssessmentType.PHQ2,
                responses = phq2Responses,
                weekLabel = label
            )
            val gad2Res = repository.addClinicalAssessment(
                userId = currentUserId,
                scaleType = ClinicalAssessmentType.GAD2,
                responses = gad2Responses,
                weekLabel = label
            )
            if (phq2Res.isSuccess && gad2Res.isSuccess) {
                val phq2Score = phq2Res.getOrNull()?.totalScore ?: 0L
                val gad2Score = gad2Res.getOrNull()?.totalScore ?: 0L
                _statusMessages.tryEmit(
                    "Weekly Quick Pulse saved ($label • PHQ-2: $phq2Score/6, GAD-2: $gad2Score/6)."
                )
            } else {
                val err = phq2Res.exceptionOrNull() ?: gad2Res.exceptionOrNull()
                _statusMessages.tryEmit(err?.localizedMessage ?: "Could not save weekly quick pulse.")
            }
        }
    }

    fun deleteClinicalAssessment(assessmentId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteClinicalAssessment(currentUserId, assessmentId)
            emitFeedback(result, "Clinical check-in removed.")
        }
    }

    // --- Community Support Forum & Privacy Controls ---

    fun updatePrivacySettings(
        communityAlias: String,
        forumReadOnly: Boolean,
        hideTriggerWarnings: Boolean,
        journalLockEnabled: Boolean,
        blockedAliases: List<String>
    ) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.updatePrivacySettings(
                userId = currentUserId,
                communityAlias = communityAlias,
                forumReadOnly = forumReadOnly,
                hideTriggerWarnings = hideTriggerWarnings,
                journalLockEnabled = journalLockEnabled,
                blockedAliases = blockedAliases
            )
            emitFeedback(result, "Privacy controls updated.")
        }
    }

    fun blockAlias(alias: String) {
        if (guardReadOnly()) return
        val current = (userProfile.value as? UiState.Success)?.data ?: return
        if (alias.isBlank() || alias == current.communityAlias) return
        val updatedBlocked = (current.blockedAliases + alias).distinct().take(50)
        updatePrivacySettings(
            communityAlias = current.communityAlias,
            forumReadOnly = current.forumReadOnly,
            hideTriggerWarnings = current.hideTriggerWarnings,
            journalLockEnabled = current.journalLockEnabled,
            blockedAliases = updatedBlocked
        )
    }

    fun createCommunityPost(
        title: String,
        body: String,
        category: String,
        contentWarning: String,
        visibility: String
    ) {
        if (guardReadOnly()) return
        val profile = (userProfile.value as? UiState.Success)?.data
        val alias = profile?.communityAlias?.takeIf { it.length >= 3 } ?: "QuietHarbor"
        viewModelScope.launch {
            val result = repository.createCommunityPost(
                userId = currentUserId,
                authorAlias = alias,
                category = category,
                title = title,
                body = body,
                contentWarning = contentWarning,
                visibility = visibility
            )
            val msg = if (visibility == "PRIVATE") "Saved as private draft." else "Shared anonymously as $alias."
            emitFeedback(result, msg)
        }
    }

    fun toggleSupport(postId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.toggleCommunitySupport(currentUserId, postId)
            result.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Could not update support reaction.")
            }
        }
    }

    fun observePostReplies(postId: String): Flow<List<CommunityReply>> =
        repository.observePostReplies(currentUserId, postId)

    fun addReply(postId: String, body: String) {
        if (guardReadOnly()) return
        val profile = (userProfile.value as? UiState.Success)?.data
        val alias = profile?.communityAlias?.takeIf { it.length >= 3 } ?: "QuietHarbor"
        viewModelScope.launch {
            val result = repository.addCommunityReply(currentUserId, postId, alias, body)
            emitFeedback(result, "Reply posted anonymously.")
        }
    }

    fun deleteCommunityPost(postId: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.deleteCommunityPost(currentUserId, postId)
            emitFeedback(result, "Post deleted.")
        }
    }

    fun reportCommunityPost(postId: String, reason: String) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.reportCommunityPost(currentUserId, postId, reason)
            emitFeedback(result, "Report submitted for safety review.")
        }
    }

    // --- AI Companion Preferences, Support Chat & Journal Prompt Generation ---

    fun updateAiPreferences(aiName: String, style: AiInteractionStyle) {
        if (guardReadOnly()) return
        viewModelScope.launch {
            val result = repository.updateAiPreferences(
                userId = currentUserId,
                aiName = aiName,
                interactionStyle = style.apiValue
            )
            result.onSuccess {
                val safeName = aiName.trim().ifBlank { "Harbor" }
                // Refresh welcome greeting if the user hasn't started chatting yet
                if (_chatMessages.value.size == 1 && _chatMessages.value.first().id.startsWith("welcome")) {
                    _chatMessages.value = listOf(buildWelcomeMessage(safeName, style))
                }
                _statusMessages.tryEmit("AI companion updated: $safeName (${style.headline} style).")
            }.onFailure { err ->
                _statusMessages.tryEmit(err.localizedMessage ?: "Failed to save AI preferences.")
            }
        }
    }

    fun sendAiMessage(userText: String) {
        if (guardReadOnly()) return
        val cleanText = userText.trim()
        if (cleanText.isBlank() || _isAiStreaming.value) return
        dispatchAiMessage(cleanText = cleanText, appendUserBubble = true)
    }

    fun retryLastAiMessage() {
        if (guardReadOnly()) return
        val pendingText = _lastFailedAiMessage.value ?: return
        if (_isAiStreaming.value) return
        dispatchAiMessage(cleanText = pendingText, appendUserBubble = false)
    }

    private fun dispatchAiMessage(cleanText: String, appendUserBubble: Boolean) {
        val currentMessages = _chatMessages.value
        val activeContext = aiCompanionContext.value
        val crisisDetected = aiRepository.containsCrisisSignal(cleanText)

        val priorHistory = if (appendUserBubble) {
            currentMessages
        } else if (currentMessages.lastOrNull()?.isFromUser == true) {
            currentMessages.dropLast(1)
        } else {
            currentMessages
        }

        val aiMsgId = UUID.randomUUID().toString()
        val placeholderAiMsg = ChatMessage(
            id = aiMsgId,
            isFromUser = false,
            text = "",
            isStreaming = true,
            showCrisisBanner = crisisDetected
        )

        _aiError.value = null
        _aiStatusHint.value = null
        _lastFailedAiMessage.value = null
        _isAiStreaming.value = true

        _chatMessages.value = if (appendUserBubble) {
            val userMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                isFromUser = true,
                text = cleanText,
                showCrisisBanner = crisisDetected
            )
            currentMessages + userMsg + placeholderAiMsg
        } else {
            currentMessages + placeholderAiMsg
        }

        viewModelScope.launch {
            try {
                aiRepository.sendMessageStream(
                    userMessage = cleanText,
                    context = activeContext,
                    priorHistory = priorHistory
                ).collect { event ->
                    when (event) {
                        is AiChatStreamEvent.ModelActive -> {
                            _activeAiModelLabel.value = event.displayLabel
                        }
                        is AiChatStreamEvent.SwitchingToFallback -> {
                            _aiStatusHint.value = event.message
                        }
                        is AiChatStreamEvent.TextUpdate -> {
                            _aiStatusHint.value = null
                            _chatMessages.value = _chatMessages.value.map { msg ->
                                if (msg.id == aiMsgId) msg.copy(text = event.accumulatedText, isStreaming = true) else msg
                            }
                        }
                    }
                }
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(isStreaming = false) else msg
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _lastFailedAiMessage.value = cleanText
                    _aiError.value = AiSupportRepository.formatUserFacingError(e, activeContext.aiName)
                    removeStreamingPlaceholder(aiMsgId)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                _lastFailedAiMessage.value = cleanText
                _aiError.value = AiSupportRepository.formatUserFacingError(e, activeContext.aiName)
                removeStreamingPlaceholder(aiMsgId)
            } finally {
                _aiStatusHint.value = null
                _isAiStreaming.value = false
            }
        }
    }

    fun resetAiChat() {
        if (guardReadOnly()) return
        aiRepository.resetSession()
        _aiError.value = null
        _aiStatusHint.value = null
        _lastFailedAiMessage.value = null
        _activeAiModelLabel.value = AiSupportRepository.PRIMARY_MODEL_LABEL
        val ctx = aiCompanionContext.value
        _chatMessages.value = listOf(buildWelcomeMessage(ctx.aiName, ctx.interactionStyle))
    }

    fun generateAiJournalPrompt() {
        if (guardReadOnly()) return
        if (_isGeneratingJournalPrompt.value) return
        val activeContext = aiCompanionContext.value
        _isGeneratingJournalPrompt.value = true
        _journalPromptStatusHint.value = null
        _journalPromptError.value = null

        viewModelScope.launch {
            try {
                val prompt = aiRepository.generateJournalPrompt(
                    context = activeContext,
                    onSwitchingToFallback = {
                        _journalPromptStatusHint.value =
                            "High demand — switching to ${AiSupportRepository.FALLBACK_MODEL_LABEL}..."
                    }
                )
                _generatedJournalPrompt.value = prompt
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _journalPromptError.value =
                        "AI prompt generation timed out due to high demand. Tap Retry or pick a built-in prompt."
                } else {
                    throw e
                }
            } catch (e: Exception) {
                _journalPromptError.value = AiSupportRepository.formatUserFacingError(e, activeContext.aiName)
            } finally {
                _journalPromptStatusHint.value = null
                _isGeneratingJournalPrompt.value = false
            }
        }
    }

    fun clearGeneratedJournalPrompt() {
        if (isReadOnlyPreview) return
        _generatedJournalPrompt.value = null
        _journalPromptError.value = null
        _journalPromptStatusHint.value = null
    }

    fun generateClinicalProgressReport(
        daysWindow: Int,
        includeJournalThemes: Boolean
    ) {
        if (guardReadOnly()) return
        if (_isGeneratingClinicalReport.value) return
        val currentMoods = (moodEntries.value as? UiState.Success)?.data.orEmpty()
        val currentMeds = (medications.value as? UiState.Success)?.data.orEmpty()
        val currentDoseLogs = (doseLogs.value as? UiState.Success)?.data.orEmpty()
        val currentCopingSessions = (copingSessions.value as? UiState.Success)?.data.orEmpty()
        val currentJournalEntries = (journalEntries.value as? UiState.Success)?.data.orEmpty()
        val currentClinicalAssessments = (clinicalAssessments.value as? UiState.Success)?.data.orEmpty()

        _isGeneratingClinicalReport.value = true
        _clinicalReportStatusHint.value = null
        _clinicalReportError.value = null

        viewModelScope.launch {
            try {
                val report = aiRepository.generateClinicalProgressReport(
                    daysWindow = daysWindow,
                    includeJournalThemes = includeJournalThemes,
                    moods = currentMoods,
                    medications = currentMeds,
                    doseLogs = currentDoseLogs,
                    copingSessions = currentCopingSessions,
                    journalEntries = currentJournalEntries,
                    clinicalAssessments = currentClinicalAssessments,
                    onSwitchingToFallback = {
                        _clinicalReportStatusHint.value =
                            "High demand — switching to ${AiSupportRepository.FALLBACK_MODEL_LABEL}..."
                    }
                )
                _structuredClinicalReport.value = report
                _statusMessages.tryEmit("AI clinical progress summary ready for your provider.")
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _clinicalReportError.value =
                        "Clinical report synthesis timed out due to high demand. Tap Retry to try again."
                } else {
                    throw e
                }
            } catch (e: Exception) {
                _clinicalReportError.value =
                    AiSupportRepository.formatUserFacingError(e, "Clinical Report Assistant")
            } finally {
                _clinicalReportStatusHint.value = null
                _isGeneratingClinicalReport.value = false
            }
        }
    }

    fun clearClinicalProgressReport() {
        if (guardReadOnly()) return
        _structuredClinicalReport.value = null
        _clinicalReportError.value = null
        _clinicalReportStatusHint.value = null
    }

    private fun buildWelcomeMessage(aiName: String, style: AiInteractionStyle): ChatMessage {
        val text = when (style) {
            AiInteractionStyle.EMPATHETIC ->
                "Hello, I'm $aiName. You don't have to carry everything alone right now. How are you feeling in this moment?"
            AiInteractionStyle.CALMING ->
                "Hi, I'm $aiName. Take one slow breath with me. Whenever you're ready, share what's here right now."
            AiInteractionStyle.DIRECT ->
                "Hi, I'm $aiName. Tell me what's weighing on you right now, and we'll break it down into clear, manageable steps."
        }
        return ChatMessage(
            id = "welcome_${System.currentTimeMillis()}",
            isFromUser = false,
            text = text
        )
    }

    private fun buildCompanionContext(
        profile: UserProfile?,
        moods: List<MoodEntry>
    ): AiCompanionContext {
        val aiName = profile?.resolvedAiName() ?: "Harbor"
        val style = profile?.parsedInteractionStyle() ?: AiInteractionStyle.EMPATHETIC
        val latest = moods.firstOrNull()
        val moodLabel = if (latest == null) {
            "Not yet logged today"
        } else {
            val scoreName = when (latest.moodScore.toInt()) {
                1 -> "Struggling"
                2 -> "Low"
                3 -> "Steady"
                4 -> "Good"
                else -> "Peaceful"
            }
            val emotionPart = latest.emotions.take(2).joinToString(", ")
            if (emotionPart.isNotBlank()) "$scoreName (${latest.moodScore}/5 • $emotionPart)"
            else "$scoreName (${latest.moodScore}/5)"
        }
        val themes = moods.take(4)
            .flatMap { it.emotions }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)

        return AiCompanionContext(
            aiName = aiName,
            interactionStyle = style,
            currentMood = moodLabel,
            recentThemes = themes
        )
    }

    private fun removeStreamingPlaceholder(aiMsgId: String) {
        _chatMessages.value = _chatMessages.value.filterNot { it.id == aiMsgId && it.text.isBlank() }
            .map { if (it.id == aiMsgId) it.copy(isStreaming = false) else it }
    }

    private fun emitFeedback(result: Result<*>, successMsg: String) {
        result.onSuccess {
            _statusMessages.tryEmit(successMsg)
        }.onFailure { err ->
            _statusMessages.tryEmit(err.localizedMessage ?: "Something went wrong.")
        }
    }

    private fun buildReadOnlySampleChatMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            id = "preview_welcome",
            isFromUser = false,
            text = "Hello, I'm Harbor. You don't have to carry everything alone right now. How are you feeling in this moment?"
        ),
        ChatMessage(
            id = "preview_user_1",
            isFromUser = true,
            text = "My chest feels tight after back-to-back meetings and my thoughts are racing about tomorrow's deadlines."
        ),
        ChatMessage(
            id = "preview_ai_1",
            isFromUser = false,
            text = "It makes complete sense that your body feels wound up after hours of back-to-back demands. When everything stacks up at once, your nervous system stays on high alert.\n\nBefore worrying about tomorrow, let's gently anchor in the next 60 seconds together. Would you like to try a quick 5-4-3-2-1 sensory grounding check—starting with naming 3 calm objects you can see right where you are—or take two rounds of 4-4-4-4 box breathing?"
        ),
        ChatMessage(
            id = "preview_user_2",
            isFromUser = true,
            text = "Let's do the grounding check. I can see my warm lamp, a ceramic tea mug, and the rain on the window."
        ),
        ChatMessage(
            id = "preview_ai_2",
            isFromUser = false,
            text = "Those are wonderful anchors—notice the warm glow of the lamp and the steady rhythm of the rain. Now let your shoulders drop an inch and notice 2 physical sensations supporting you right now, like your feet resting on the floor or the warmth of the mug.\n\nYou're doing a great job slowing the momentum down. You can also log this grounding exercise in your Coping Toolkit whenever you're ready."
        )
    )

    private fun buildReadOnlySampleClinicalReport(): StructuredClinicalReport =
        StructuredClinicalReport(
            reportPeriod = "Past 30 Days • Partner Preview Sample",
            executiveSummary = "Over the 30-day review window, logged mood ratings averaged 3.67/5 with an upward stabilizing trend during the final two weeks. Higher mood check-ins consistently aligned with nights averaging 7.0+ hours of sleep and consistent morning medication routines. Mid-week work deadlines correlated with brief dips in energy and elevated anxiety tags, both of which responded well to brief breathwork and sensory grounding.",
            moodMetrics = ClinicalMoodMetrics(
                averageMoodScore = 3.67,
                moodTrend = "Improving",
                highestLoggedFactors = listOf(
                    "7+ hours of sleep",
                    "Morning walk & sunlight",
                    "Consistent medication timing",
                    "Box Breathing practice"
                ),
                primaryStressorsAndTriggers = listOf(
                    "Mid-week deadline pressure",
                    "Disrupted sleep (<6 hrs)",
                    "Evening screen fatigue"
                )
            ),
            medicationAndRoutineAdherence = ClinicalMedicationAdherence(
                adherenceRatePercentage = 88.0,
                adherenceNotes = "88% of logged doses were taken on time or within the late window. Occasional skipped doses clustered on weekend evenings when routine cues shifted; morning adherence remained steady."
            ),
            copingEngagement = ClinicalCopingEngagement(
                totalExercisesCompleted = 14,
                mostEffectiveStrategies = listOf(
                    "Box Breathing (4-4-4-4)",
                    "5-4-3-2-1 Sensory Grounding",
                    "CBT Thought Reframing"
                )
            ),
            suggestedDiscussionPoints = listOf(
                "Review the measurable 30-day reduction in standardized screening scores (PHQ-9: 14 → 6 Mild; GAD-7: 12 → 5 Mild) and confirm which routines drove the biggest relief.",
                "Explore the correlation between nights with fewer than 6 hours of sleep and next-day anxiety spikes.",
                "Review gentle weekend evening cues to support evening medication consistency without added pressure.",
                "Discuss continuing brief mid-afternoon nervous system resets before high-demand workdays."
            ),
            clinicalScales = ClinicalScalesSummary(
                phq9Baseline = 14,
                phq9Latest = 6,
                phq9SeverityBand = "Mild",
                gad7Baseline = 12,
                gad7Latest = 5,
                gad7SeverityBand = "Mild",
                weeklyScreenings = listOf(
                    WeeklyScreeningPoint(week = "Week 1", phq2 = 4, gad2 = 4),
                    WeeklyScreeningPoint(week = "Week 2", phq2 = 3, gad2 = 3),
                    WeeklyScreeningPoint(week = "Week 3", phq2 = 2, gad2 = 2),
                    WeeklyScreeningPoint(week = "Week 4", phq2 = 1, gad2 = 2)
                ),
                phq9Item9Flagged = false
            ),
            includedJournalThemes = false,
            daysWindow = 30,
            generatedByModel = "Partner Preview • Sample Synthesis"
        )

    companion object {
        private const val TAG = "HarborViewModel"
        private const val READ_ONLY_NOTICE_COOLDOWN_MS = 2600L

        internal fun buildCopingCompletionMessage(
            strategyTitle: String,
            category: String
        ): String {
            val cleanTitle = strategyTitle.trim().ifBlank { "Coping Practice" }
            val normalized = "$cleanTitle $category".lowercase()
            return when {
                normalized.contains("breath") || normalized.contains("nervous system") ->
                    "Completed \"$cleanTitle\". Take a slow moment to notice the steadiness of your breath."
                normalized.contains("grounding") ->
                    "Completed \"$cleanTitle\". You've anchored into the present moment — move forward at your own pace."
                else ->
                    "Completed \"$cleanTitle\". Thank you for taking a quiet moment to care for yourself."
            }
        }
    }
}
