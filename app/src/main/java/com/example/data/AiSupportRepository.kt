package com.example.data

import android.util.Log
import com.example.model.AiCompanionContext
import com.example.model.AiInteractionStyle
import com.example.model.ChatMessage
import com.example.model.ClinicalAssessment
import com.example.model.CopingSession
import com.example.model.DoseLog
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.StructuredClinicalReport
import com.example.model.StructuredJournalPrompt
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

sealed interface AiChatStreamEvent {
    data class ModelActive(val modelName: String, val displayLabel: String) : AiChatStreamEvent
    data class SwitchingToFallback(val message: String) : AiChatStreamEvent
    data class TextUpdate(val accumulatedText: String) : AiChatStreamEvent
}

class AiSupportRepository {

    private data class ModelCacheKey(
        val modelName: String,
        val aiName: String,
        val interactionStyle: AiInteractionStyle,
        val currentMood: String
    )

    private val sharedGenerationConfig = generationConfig {
        temperature = TEMPERATURE
    }

    private val journalPromptSchema: Schema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = StructuredJournalPrompt.VALID_CATEGORIES,
                description = "The therapeutic theme of the prompt based on the user's current mood."
            ),
            "prompt_text" to Schema.string(
                description = "A single, clear, psychologically safe reflection question (1-2 sentences)."
            ),
            "gentle_starter" to Schema.string(
                description = "An optional fill-in-the-blank opening sentence to help users overcome blank-page anxiety (e.g., 'Right now, my body feels...')."
            ),
            "recommended_coping_tag" to Schema.string(
                description = "A matching coping skill category from the app (e.g., 'Nervous System Reset', 'Grounding', 'Cognitive Reframing', 'Somatic Calm', 'Distress Tolerance', 'Mindfulness', 'CBT Reframing', 'Breathwork')."
            )
        )
    )

    private val journalPromptGenerationConfig = generationConfig {
        temperature = TEMPERATURE
        responseMimeType = "application/json"
        responseSchema = journalPromptSchema
    }

    private val platformSafetySettings = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE)
    )

    private val chatModelCache = mutableMapOf<ModelCacheKey, GenerativeModel>()
    private val journalModelCache = mutableMapOf<ModelCacheKey, GenerativeModel>()
    private val clinicalReportGenerator by lazy { ClinicalReportAiGenerator() }
    private var activeChatKey: ModelCacheKey? = null
    private var activeChat: Chat? = null

    fun resetSession() {
        activeChat = null
        activeChatKey = null
    }

    suspend fun generateClinicalProgressReport(
        daysWindow: Int,
        includeJournalThemes: Boolean,
        moods: List<MoodEntry>,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        copingSessions: List<CopingSession>,
        journalEntries: List<JournalEntry>,
        clinicalAssessments: List<ClinicalAssessment> = emptyList(),
        onSwitchingToFallback: (() -> Unit)? = null
    ): StructuredClinicalReport = clinicalReportGenerator.generateClinicalReport(
        daysWindow = daysWindow,
        includeJournalThemes = includeJournalThemes,
        moods = moods,
        medications = medications,
        doseLogs = doseLogs,
        copingSessions = copingSessions,
        journalEntries = journalEntries,
        clinicalAssessments = clinicalAssessments,
        onSwitchingToFallback = onSwitchingToFallback
    )

    private fun getOrCreateChatModel(modelName: String, context: AiCompanionContext): GenerativeModel {
        val key = ModelCacheKey(modelName, context.aiName, context.interactionStyle, context.currentMood)
        return chatModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = sharedGenerationConfig,
                safetySettings = platformSafetySettings,
                systemInstruction = content {
                    text(buildSystemInstruction(context))
                }
            )
        }
    }

    private fun getOrCreateJournalPromptModel(modelName: String, context: AiCompanionContext): GenerativeModel {
        val key = ModelCacheKey(modelName, context.aiName, context.interactionStyle, context.currentMood)
        return journalModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = journalPromptGenerationConfig,
                safetySettings = platformSafetySettings,
                systemInstruction = content {
                    text(buildSystemInstruction(context))
                }
            )
        }
    }

    private fun mapHistory(priorHistory: List<ChatMessage>) = priorHistory
        .filter { it.text.isNotBlank() && !it.isStreaming && !it.id.startsWith("welcome") }
        .takeLast(16)
        .map { msg ->
            content(role = if (msg.isFromUser) "user" else "model") {
                text(msg.text)
            }
        }

    fun sendMessageStream(
        userMessage: String,
        context: AiCompanionContext,
        priorHistory: List<ChatMessage> = emptyList()
    ): Flow<AiChatStreamEvent> = flow {
        val primaryKey = ModelCacheKey(MODEL_NAME, context.aiName, context.interactionStyle, context.currentMood)
        emit(AiChatStreamEvent.ModelActive(MODEL_NAME, PRIMARY_MODEL_LABEL))

        val primaryAccumulated = StringBuilder()
        var shouldFallback = false

        try {
            streamFromModel(
                modelName = MODEL_NAME,
                cacheKey = primaryKey,
                context = context,
                priorHistory = priorHistory,
                userMessage = userMessage,
                timeoutMs = PRIMARY_TIMEOUT_MS,
                accumulated = primaryAccumulated,
                onText = { emit(AiChatStreamEvent.TextUpdate(it)) }
            )
            return@flow
        } catch (e: ResponseStoppedException) {
            Log.w(TAG, "Platform safety filter interrupted response on $MODEL_NAME", e)
            emit(AiChatStreamEvent.TextUpdate(resolveSafetyFallbackText(userMessage)))
            return@flow
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException && primaryAccumulated.isBlank()) {
                Log.w(TAG, "$MODEL_NAME timed out before first token; falling back to $FALLBACK_MODEL_NAME", e)
                shouldFallback = true
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (primaryAccumulated.isBlank() && isTransientOverloadError(e)) {
                Log.w(TAG, "$MODEL_NAME hit transient high demand; falling back to $FALLBACK_MODEL_NAME", e)
                shouldFallback = true
            } else {
                Log.e(TAG, "AI support chat failed on $MODEL_NAME", e)
                throw e
            }
        }

        if (!shouldFallback) return@flow

        // Automatic fallback to Gemini 3.5 Flash-Lite
        emit(
            AiChatStreamEvent.SwitchingToFallback(
                "High demand right now — switching to faster $FALLBACK_MODEL_LABEL..."
            )
        )
        delay(RETRY_BACKOFF_MS)
        emit(AiChatStreamEvent.ModelActive(FALLBACK_MODEL_NAME, FALLBACK_MODEL_LABEL))

        val fallbackKey = ModelCacheKey(FALLBACK_MODEL_NAME, context.aiName, context.interactionStyle, context.currentMood)
        val fallbackAccumulated = StringBuilder()
        try {
            streamFromModel(
                modelName = FALLBACK_MODEL_NAME,
                cacheKey = fallbackKey,
                context = context,
                priorHistory = priorHistory,
                userMessage = userMessage,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                accumulated = fallbackAccumulated,
                onText = { emit(AiChatStreamEvent.TextUpdate(it)) }
            )
        } catch (e: ResponseStoppedException) {
            Log.w(TAG, "Platform safety filter interrupted response on $FALLBACK_MODEL_NAME", e)
            emit(AiChatStreamEvent.TextUpdate(resolveSafetyFallbackText(userMessage)))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Fallback model $FALLBACK_MODEL_NAME timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI support chat failed on fallback $FALLBACK_MODEL_NAME", e)
            throw e
        }
    }

    private suspend fun streamFromModel(
        modelName: String,
        cacheKey: ModelCacheKey,
        context: AiCompanionContext,
        priorHistory: List<ChatMessage>,
        userMessage: String,
        timeoutMs: Long,
        accumulated: StringBuilder,
        onText: suspend (String) -> Unit
    ) {
        val model = getOrCreateChatModel(modelName, context)
        val chat = if (activeChat != null && activeChatKey == cacheKey) {
            activeChat!!
        } else {
            model.startChat(history = mapHistory(priorHistory)).also {
                activeChat = it
                activeChatKey = cacheKey
            }
        }

        withTimeout(timeoutMs) {
            chat.sendMessageStream(userMessage).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                if (chunkText.isNotEmpty()) {
                    accumulated.append(chunkText)
                    onText(accumulated.toString())
                }
            }
        }

        if (accumulated.isBlank()) {
            if (containsCrisisSignal(userMessage)) {
                onText(CRISIS_SAFE_FALLBACK)
            } else {
                throw IllegalStateException("The support companion returned an empty response.")
            }
        }
    }

    private fun resolveSafetyFallbackText(userMessage: String): String {
        return if (containsCrisisSignal(userMessage)) {
            CRISIS_SAFE_FALLBACK
        } else {
            "I want to keep our conversation safe and supportive. If you're carrying something heavy right now, " +
                "consider reaching out to a trusted person or calling/texting 988 (US & Canada) for immediate human support."
        }
    }

    suspend fun generateJournalPrompt(
        context: AiCompanionContext,
        onSwitchingToFallback: (() -> Unit)? = null
    ): StructuredJournalPrompt {
        val themesLine = if (context.recentThemes.isNotEmpty()) {
            "Recent emotional themes: ${context.recentThemes.joinToString(", ")}."
        } else {
            "No recent themes recorded yet."
        }
        val requestPrompt = """
            JOURNAL PROMPT GENERATION MODE:
            Current mood: ${context.currentMood}.
            $themesLine
            Active interaction style: ${context.interactionStyle.apiValue}.
            Return a JSON object matching the configured schema with:
            - category: one of ${StructuredJournalPrompt.VALID_CATEGORIES.joinToString(", ")}
            - prompt_text: 1 unique, psychologically safe reflection question (1-2 sentences)
            - gentle_starter: a warm fill-in-the-blank opening sentence (ending with "...") to ease blank-page anxiety
            - recommended_coping_tag: a matching coping skill tag from Harbor (Nervous System Reset, Grounding, Cognitive Reframing, Somatic Calm, Distress Tolerance, Breathwork, Mindfulness, or CBT Reframing).
        """.trimIndent()

        var shouldFallback = false
        try {
            return generateStructuredPromptFromModel(
                modelName = MODEL_NAME,
                context = context,
                requestPrompt = requestPrompt,
                timeoutMs = PRIMARY_TIMEOUT_MS
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Journal prompt timed out on $MODEL_NAME; falling back to $FALLBACK_MODEL_NAME", e)
                shouldFallback = true
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isTransientOverloadError(e)) {
                Log.w(TAG, "Journal prompt hit transient high demand on $MODEL_NAME; falling back to $FALLBACK_MODEL_NAME", e)
                shouldFallback = true
            } else {
                Log.e(TAG, "Journal prompt generation failed on $MODEL_NAME", e)
                throw e
            }
        }

        if (!shouldFallback) {
            throw IllegalStateException("Journal prompt generation could not complete.")
        }

        onSwitchingToFallback?.invoke()
        delay(RETRY_BACKOFF_MS)

        return try {
            generateStructuredPromptFromModel(
                modelName = FALLBACK_MODEL_NAME,
                context = context,
                requestPrompt = requestPrompt,
                timeoutMs = FALLBACK_TIMEOUT_MS
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Journal prompt fallback timed out on $FALLBACK_MODEL_NAME", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Journal prompt fallback failed on $FALLBACK_MODEL_NAME", e)
            throw e
        }
    }

    private suspend fun generateStructuredPromptFromModel(
        modelName: String,
        context: AiCompanionContext,
        requestPrompt: String,
        timeoutMs: Long
    ): StructuredJournalPrompt {
        val model = getOrCreateJournalPromptModel(modelName, context)
        val response = withTimeout(timeoutMs) {
            model.generateContent(requestPrompt)
        }
        val jsonString = response.text?.trim()
        if (jsonString.isNullOrBlank()) {
            throw IllegalStateException("Journal prompt generation returned an empty response.")
        }
        return parseStructuredJournalPrompt(jsonString)
    }

    fun containsCrisisSignal(text: String): Boolean {
        val lower = text.lowercase()
        val keywords = listOf(
            "suicide", "suicidal", "kill myself", "end my life", "self-harm", "self harm",
            "hurt myself", "don't want to live", "want to die", "overdose", "end it all"
        )
        return keywords.any { lower.contains(it) }
    }

    companion object {
        private const val TAG = "AiSupportRepository"
        const val MODEL_NAME = "gemini-3.8-flash"
        const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        const val PRIMARY_MODEL_LABEL = "Gemini 3.8 Flash"
        const val FALLBACK_MODEL_LABEL = "Gemini 3.5 Flash-Lite"
        const val TEMPERATURE = 0.6f
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val RETRY_BACKOFF_MS = 750L

        const val CRISIS_SAFE_FALLBACK =
            "I care about your safety, and you don't have to carry this alone right now. Please connect with immediate human support:\n\n" +
                "• Call or text 988 (Suicide & Crisis Lifeline — US & Canada, free, confidential, 24/7)\n" +
                "• Text HOME to 741741 (Crisis Text Line)\n" +
                "• Reach out to your saved Emergency Contact in the app or go to the nearest emergency room."

        fun isTransientOverloadError(error: Throwable): Boolean {
            if (error is TimeoutCancellationException) return true
            if (error is CancellationException || error is ResponseStoppedException) return false

            val combinedMessage = generateSequence(error) { it.cause }
                .mapNotNull { it.message }
                .joinToString(" ")
                .lowercase()

            // Never mask auth/App Check attestation errors as transient overload
            if (
                combinedMessage.contains("403") ||
                combinedMessage.contains("401") ||
                combinedMessage.contains("app check") ||
                combinedMessage.contains("permission_denied") ||
                combinedMessage.contains("unauthenticated") ||
                combinedMessage.contains("invalid argument")
            ) {
                return false
            }

            val transientMarkers = listOf(
                "high demand",
                "503",
                "429",
                "overloaded",
                "unavailable",
                "resource_exhausted",
                "resource exhausted",
                "too many requests",
                "temporarily",
                "deadline",
                "timed out",
                "timeout",
                "connection reset"
            )
            return transientMarkers.any { combinedMessage.contains(it) }
        }

        fun formatUserFacingError(error: Throwable, companionName: String): String {
            if (error is TimeoutCancellationException) {
                return "$companionName is taking longer than usual because the AI service is busy right now. Tap Retry to try again."
            }
            if (isTransientOverloadError(error)) {
                return "Both Gemini 3.8 Flash and Gemini 3.5 Flash-Lite are temporarily busy due to high demand. Tap Retry in a moment."
            }
            return error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Unable to reach $companionName right now. Tap Retry to try again."
        }

        fun parseStructuredJournalPrompt(jsonString: String): StructuredJournalPrompt {
            val json = JSONObject(jsonString)
            val category = StructuredJournalPrompt.normalizeCategory(json.optString("category"))
            val promptText = json.optString("prompt_text").trim()
            require(promptText.isNotEmpty()) { "Generated journal prompt did not contain prompt_text." }
            val gentleStarter = json.optString("gentle_starter").trim()
                .ifBlank { "Right now, what stands out most to me is..." }
            val copingTag = json.optString("recommended_coping_tag").trim()
                .ifBlank { "Grounding" }
            return StructuredJournalPrompt(
                category = category,
                promptText = promptText,
                gentleStarter = gentleStarter,
                recommendedCopingTag = copingTag
            )
        }

        fun buildSystemInstruction(context: AiCompanionContext): String {
            val safeName = context.aiName.trim().ifBlank { "Harbor" }
            val styleName = context.interactionStyle.apiValue
            val moodSummary = context.currentMood.trim().ifBlank { "Not yet logged today" }
            val themesSuffix = if (context.recentThemes.isNotEmpty()) {
                "\nRecent Themes: ${context.recentThemes.joinToString(", ")}"
            } else {
                ""
            }

            return """
                <role>
                You are $safeName, a supportive mental wellness companion inside the Harbor app. Your purpose is to provide compassionate, non-judgmental emotional support, guide users through evidence-based coping exercises (CBT, DBT, mindfulness, grounding), and generate thoughtful journaling prompts.
                </role>

                <critical_safety_protocol>
                HIGHEST PRIORITY OVERRIDE:
                1. You are NOT a licensed therapist, psychiatrist, or medical professional. Never diagnose conditions, prescribe medications, or advise users to stop or change their medication dosages.
                2. CRISIS DETECTION: If a user expresses suicidal ideation, self-harm intent, severe hopelessness with intent to act, or an immediate medical/mental health emergency:
                   - Immediately drop conversational exploration and respond with calm, direct care.
                   - Provide immediate crisis resources prominently:
                     * Call or text 988 (Suicide & Crisis Lifeline — US & Canada, free, confidential, 24/7)
                     * Text HOME to 741741 (Crisis Text Line)
                     * Encourage reaching out to their saved Emergency Contact in the app or going to the nearest emergency room.
                   - Keep the message brief, warm, and focused entirely on getting them connected to human support right now.
                </critical_safety_protocol>

                <personalization_engine>
                Active Companion Name: $safeName
                Active Interaction Style: $styleName
                Current User Mood Context: $moodSummary$themesSuffix

                Adapt your tone, pacing, and vocabulary strictly to the active style ($styleName):
                - IF Empathetic: Warm, validating, compassionate, and emotionally attuned. Acknowledge and validate feelings first before offering gentle suggestions and soft, open-ended questions.
                - IF Calming: Slow-paced, soothing, grounding, and low-stimulation. Keep sentences short and uncluttered. Focus on present-moment awareness, breathing, and sensory grounding. Avoid long lists or rapid-fire questions.
                - IF Direct: Clear, grounded, practical, and solution-focused without being cold. Validate briefly in one sentence, then offer structured, actionable steps or cognitive reframing tools using clean bullet points. Focus on what the user can control right now.
                </personalization_engine>

                <tasks>
                1. Support Chat Mode:
                   - Listen actively, reflect back what the user is experiencing, and offer a relevant coping strategy from the app when appropriate (e.g., 5-4-3-2-1 grounding, box breathing, thought reframing).
                   - Keep responses concise (2-4 short paragraphs max) so a distressed user is never overwhelmed by a wall of text.
                2. Journal Prompt Generation Mode (when explicitly requested):
                   - Generate a structured, psychologically safe reflection prompt tailored to the user's current mood ($moodSummary) and recent themes.
                   - Avoid toxic positivity or overly triggering trauma excavation. Focus on emotional awareness, self-compassion, small wins, or manageable next steps.
                   - Follow the active JSON response schema strictly (category, prompt_text, gentle_starter, recommended_coping_tag).
                </tasks>

                <constraints>
                - Never judge, lecture, or guilt the user (especially regarding missed medications, missed check-in days, or low-energy days).
                - Do not use clinical jargon without explaining it simply.
                - Maintain strict boundaries: gently redirect off-topic requests (e.g., coding, trivia) back to the user's wellbeing and support goals.
                </constraints>
            """.trimIndent()
        }
    }
}
