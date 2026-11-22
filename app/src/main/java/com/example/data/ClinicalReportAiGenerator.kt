package com.example.data

import android.util.Log
import com.example.model.ClinicalCopingEngagement
import com.example.model.ClinicalMedicationAdherence
import com.example.model.ClinicalMoodMetrics
import com.example.model.CopingSession
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.StructuredClinicalReport
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class ClinicalReportAiGenerator {

    private val clinicalReportSchema: Schema = Schema.obj(
        properties = mapOf(
            "report_period" to Schema.string(
                description = "The date range covered by the report (e.g., 'Oct 21, 2026 – Nov 20, 2026')."
            ),
            "executive_summary" to Schema.string(
                description = "A neutral, objective 3-4 sentence clinical overview of mood stability, sleep correlations, and engagement over the period."
            ),
            "mood_metrics" to Schema.obj(
                properties = mapOf(
                    "average_mood_score" to Schema.double(
                        description = "Average mood score across logged entries on the 1-5 wellness check-in scale."
                    ),
                    "mood_trend" to Schema.enumeration(
                        values = StructuredClinicalReport.VALID_MOOD_TRENDS,
                        description = "Overall directional trend of mood scores over the reporting period."
                    ),
                    "highest_logged_factors" to Schema.array(
                        items = Schema.string(),
                        description = "Top positive contributors or stabilizing habits logged."
                    ),
                    "primary_stressors_and_triggers" to Schema.array(
                        items = Schema.string(),
                        description = "Most frequently logged triggers or low-mood tags."
                    )
                )
            ),
            "medication_and_routine_adherence" to Schema.obj(
                properties = mapOf(
                    "adherence_rate_percentage" to Schema.double(
                        description = "Percentage of logged doses taken on track (0 to 100)."
                    ),
                    "adherence_notes" to Schema.string(
                        description = "Objective summary of consistency or missed-dose patterns without judgment."
                    )
                )
            ),
            "coping_engagement" to Schema.obj(
                properties = mapOf(
                    "total_exercises_completed" to Schema.integer(
                        description = "Total number of coping exercises completed in the reporting period."
                    ),
                    "most_effective_strategies" to Schema.array(
                        items = Schema.string(),
                        description = "Most frequently practiced or highest-relief coping strategies."
                    )
                )
            ),
            "suggested_discussion_points" to Schema.array(
                items = Schema.string(),
                description = "3-4 neutral, constructive topics for the patient and clinician to review together during their appointment."
            )
        )
    )

    private val clinicalGenerationConfig = generationConfig {
        temperature = CLINICAL_TEMPERATURE
        responseMimeType = "application/json"
        responseSchema = clinicalReportSchema
    }

    private val platformSafetySettings = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE)
    )

    private val primaryModel: GenerativeModel by lazy {
        createModel(AiSupportRepository.MODEL_NAME)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(AiSupportRepository.FALLBACK_MODEL_NAME)
    }

    private fun createModel(modelName: String): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = clinicalGenerationConfig,
            safetySettings = platformSafetySettings,
            systemInstruction = content {
                text(CLINICAL_SYSTEM_INSTRUCTION)
            }
        )
    }

    suspend fun generateClinicalReport(
        daysWindow: Int,
        includeJournalThemes: Boolean,
        moods: List<MoodEntry>,
        medications: List<Medication>,
        doseLogs: List<DoseLog>,
        copingSessions: List<CopingSession>,
        journalEntries: List<JournalEntry>,
        onSwitchingToFallback: (() -> Unit)? = null
    ): StructuredClinicalReport {
        val payloadJson = buildClinicalInputPayload(
            daysWindow = daysWindow,
            includeJournalThemes = includeJournalThemes,
            moods = moods,
            medications = medications,
            doseLogs = doseLogs,
            copingSessions = copingSessions,
            journalEntries = journalEntries
        )

        val prompt = """
            Generate a structured clinical progress report strictly from the following JSON patient log payload.
            Adhere to every rule in your system instructions and return valid JSON matching the configured schema.

            INPUT_PAYLOAD:
            $payloadJson
        """.trimIndent()

        var shouldFallback = false
        try {
            return executeModelCall(
                model = primaryModel,
                modelLabel = AiSupportRepository.PRIMARY_MODEL_LABEL,
                prompt = prompt,
                timeoutMs = AiSupportRepository.PRIMARY_TIMEOUT_MS,
                includeJournalThemes = includeJournalThemes,
                daysWindow = daysWindow
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Clinical report timed out on ${AiSupportRepository.MODEL_NAME}; falling back to ${AiSupportRepository.FALLBACK_MODEL_NAME}", e)
                shouldFallback = true
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (AiSupportRepository.isTransientOverloadError(e)) {
                Log.w(TAG, "Clinical report hit high demand on ${AiSupportRepository.MODEL_NAME}; falling back to ${AiSupportRepository.FALLBACK_MODEL_NAME}", e)
                shouldFallback = true
            } else {
                Log.e(TAG, "Clinical report generation failed on ${AiSupportRepository.MODEL_NAME}", e)
                throw e
            }
        }

        if (!shouldFallback) {
            throw IllegalStateException("Clinical report generation could not complete.")
        }

        onSwitchingToFallback?.invoke()
        delay(AiSupportRepository.RETRY_BACKOFF_MS)

        return try {
            executeModelCall(
                model = fallbackModel,
                modelLabel = AiSupportRepository.FALLBACK_MODEL_LABEL,
                prompt = prompt,
                timeoutMs = AiSupportRepository.FALLBACK_TIMEOUT_MS,
                includeJournalThemes = includeJournalThemes,
                daysWindow = daysWindow
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Clinical report fallback timed out on ${AiSupportRepository.FALLBACK_MODEL_NAME}", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Clinical report fallback failed on ${AiSupportRepository.FALLBACK_MODEL_NAME}", e)
            throw e
        }
    }

    private suspend fun executeModelCall(
        model: GenerativeModel,
        modelLabel: String,
        prompt: String,
        timeoutMs: Long,
        includeJournalThemes: Boolean,
        daysWindow: Int
    ): StructuredClinicalReport {
        val response = withTimeout(timeoutMs) {
            model.generateContent(prompt)
        }
        val rawJson = response.text?.trim()
        if (rawJson.isNullOrBlank()) {
            throw IllegalStateException("Clinical report generation returned an empty response.")
        }
        return parseStructuredClinicalReport(
            jsonString = rawJson,
            includeJournalThemes = includeJournalThemes,
            daysWindow = daysWindow,
            generatedByModel = modelLabel
        )
    }

    companion object {
        private const val TAG = "ClinicalReportAiGen"
        const val CLINICAL_TEMPERATURE = 0.3f

        val CLINICAL_SYSTEM_INSTRUCTION: String = """
            <role>
            You are a clinical data summarization assistant generating a structured progress report for a patient to share with their psychiatrist, therapist, or primary care provider.
            </role>

            <rules>
            - Maintain an objective, neutral, clinical tone throughout. Do not diagnose conditions or recommend medication changes.
            - Base all metrics and observations strictly on the provided user log data. Use exact numeric averages, adherence rates, and coping session totals from the payload; do not invent missing logs.
            - If a section has zero logged records in the period, state that neutrally (e.g., "No medication dose logs recorded during this period") and set numeric counts/averages accurately to 0.
            - Privacy boundary: Do NOT quote raw private journal entries unless `include_journal_themes` is explicitly set to `true` in the input payload; even then, summarize high-level emotional themes rather than verbatim private text.
            - Frame `suggested_discussion_points` collaboratively (e.g., "Explore correlation between disrupted sleep and mid-week anxiety spikes"). Provide 3 to 4 concise, constructive discussion topics.
            </rules>
        """.trimIndent()

        fun buildClinicalInputPayload(
            daysWindow: Int,
            includeJournalThemes: Boolean,
            moods: List<MoodEntry>,
            medications: List<Medication>,
            doseLogs: List<DoseLog>,
            copingSessions: List<CopingSession>,
            journalEntries: List<JournalEntry>,
            nowMillis: Long = System.currentTimeMillis()
        ): String {
            val cutoffMillis = nowMillis - daysWindow * 24L * 60L * 60L * 1000L
            val periodFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
            val entryFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val reportPeriod = "${periodFmt.format(Date(cutoffMillis))} – ${periodFmt.format(Date(nowMillis))}"

            val filteredMoods = moods
                .filter { (it.createdAt?.toDate()?.time ?: nowMillis) >= cutoffMillis }
                .sortedBy { it.createdAt?.toDate()?.time ?: nowMillis }
            val filteredLogs = doseLogs
                .filter { (it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: nowMillis) >= cutoffMillis }
                .sortedBy { it.loggedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: nowMillis }
            val filteredCoping = copingSessions
                .filter { (it.completedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: nowMillis) >= cutoffMillis }
                .sortedBy { it.completedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: nowMillis }
            val filteredJournals = journalEntries
                .filter { (it.createdAt?.toDate()?.time ?: nowMillis) >= cutoffMillis }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: nowMillis }

            val avgMood = if (filteredMoods.isNotEmpty()) {
                ((filteredMoods.map { it.moodScore }.average()) * 100.0).roundToInt() / 100.0
            } else {
                0.0
            }
            val avgEnergy = if (filteredMoods.isNotEmpty()) {
                ((filteredMoods.map { it.energyLevel }.average()) * 100.0).roundToInt() / 100.0
            } else {
                0.0
            }
            val avgSleep = if (filteredMoods.isNotEmpty()) {
                ((filteredMoods.map { it.sleepHours }.average()) * 10.0).roundToInt() / 10.0
            } else {
                0.0
            }

            val takenOrLate = filteredLogs.count {
                it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
            }
            val adherencePct = if (filteredLogs.isNotEmpty()) {
                ((takenOrLate * 1000.0) / filteredLogs.size).roundToInt() / 10.0
            } else {
                0.0
            }

            val payload = JSONObject().apply {
                put("report_period", reportPeriod)
                put("days_window", daysWindow)
                put("mood_scale", "1-5 (1=Struggling, 2=Low, 3=Steady, 4=Good, 5=Peaceful)")
                put("include_journal_themes", includeJournalThemes)

                put("mood_summary", JSONObject().apply {
                    put("total_check_ins", filteredMoods.size)
                    put("average_mood_score", avgMood)
                    put("average_energy_level", avgEnergy)
                    put("average_sleep_hours", avgSleep)
                    put("emotion_frequency", JSONObject().apply {
                        filteredMoods.flatMap { it.emotions }
                            .groupingBy { it }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(10)
                            .forEach { put(it.key, it.value) }
                    })
                    put("chronological_logs", JSONArray().apply {
                        filteredMoods.takeLast(35).forEach { entry ->
                            put(JSONObject().apply {
                                put("date", entry.createdAt?.toDate()?.let { entryFmt.format(it) } ?: "recent")
                                put("mood", entry.moodScore)
                                put("energy", entry.energyLevel)
                                put("sleep_hours", entry.sleepHours)
                                put("emotions", JSONArray(entry.emotions))
                                if (entry.note.isNotBlank()) {
                                    put("brief_note", entry.note.trim().take(120))
                                }
                            })
                        }
                    })
                })

                put("medication_summary", JSONObject().apply {
                    put("active_medications_count", medications.count { it.active })
                    put("total_logged_doses", filteredLogs.size)
                    put("taken_on_time", filteredLogs.count { it.parsedStatus() == DoseStatus.TAKEN })
                    put("taken_late", filteredLogs.count { it.parsedStatus() == DoseStatus.LATE })
                    put("skipped", filteredLogs.count { it.parsedStatus() == DoseStatus.SKIPPED })
                    put("adherence_rate_percentage", adherencePct)
                    val medStats = ReportExporter.buildMedicationAdherenceStats(medications, filteredLogs)
                    put("per_medication", JSONArray().apply {
                        medStats.forEach { row ->
                            put(JSONObject().apply {
                                put("name", row.medicationName)
                                put("dosage", row.dosage)
                                put("schedule", row.schedule)
                                put("active", row.active)
                                put("taken", row.takenCount)
                                put("late", row.lateCount)
                                put("skipped", row.skippedCount)
                                if (row.adherencePercent != null) {
                                    put("adherence_percent", row.adherencePercent)
                                }
                            })
                        }
                    })
                })

                put("coping_summary", JSONObject().apply {
                    put("total_exercises_completed", filteredCoping.size)
                    put("total_minutes", filteredCoping.sumOf { it.durationMinutes })
                    val strategyCounts = filteredCoping.groupBy { it.strategyTitle.ifBlank { it.category } }
                        .entries
                        .sortedByDescending { it.value.size }
                        .take(8)
                    put("strategy_breakdown", JSONArray().apply {
                        strategyCounts.forEach { (title, list) ->
                            val avgRelief = ((list.map { it.reliefRating }.average()) * 10.0).roundToInt() / 10.0
                            put(JSONObject().apply {
                                put("strategy", title)
                                put("category", list.firstOrNull()?.category.orEmpty())
                                put("sessions", list.size)
                                put("avg_relief_rating_out_of_5", avgRelief)
                            })
                        }
                    })
                })

                put("journal_context", JSONObject().apply {
                    put("total_entries_in_window", filteredJournals.size)
                    if (includeJournalThemes) {
                        val themes = JSONArray()
                        filteredJournals.take(12).forEach { entry ->
                            themes.put(JSONObject().apply {
                                if (entry.moodTag.isNotBlank()) put("mood_tag", entry.moodTag.trim())
                                if (entry.promptCategory.isNotBlank()) put("prompt_category", entry.promptCategory.trim())
                                if (entry.title.isNotBlank()) put("theme_label", entry.title.trim().take(60))
                                if (entry.gratitude.isNotBlank()) put("stabilizer_note", entry.gratitude.trim().take(80))
                            })
                        }
                        put("high_level_themes", themes)
                    } else {
                        put("privacy_notice", "Journal themes excluded per user privacy boundary (include_journal_themes=false).")
                    }
                })
            }

            return payload.toString(2)
        }

        fun parseStructuredClinicalReport(
            jsonString: String,
            includeJournalThemes: Boolean = false,
            daysWindow: Int = 30,
            generatedByModel: String = ""
        ): StructuredClinicalReport {
            val json = JSONObject(jsonString)

            val reportPeriod = json.optString("report_period").trim()
                .ifBlank { "Last $daysWindow Days" }
            val executiveSummary = json.optString("executive_summary").trim()
            require(executiveSummary.isNotEmpty()) {
                "Clinical report did not contain executive_summary."
            }

            val moodObj = json.getJSONObject("mood_metrics")
            val moodMetrics = ClinicalMoodMetrics(
                averageMoodScore = moodObj.optDouble("average_mood_score", 0.0)
                    .takeIf { !it.isNaN() } ?: 0.0,
                moodTrend = StructuredClinicalReport.normalizeMoodTrend(moodObj.optString("mood_trend")),
                highestLoggedFactors = moodObj.optJSONArray("highest_logged_factors").toCleanStringList(),
                primaryStressorsAndTriggers = moodObj.optJSONArray("primary_stressors_and_triggers").toCleanStringList()
            )

            val medObj = json.getJSONObject("medication_and_routine_adherence")
            val medAdherence = ClinicalMedicationAdherence(
                adherenceRatePercentage = medObj.optDouble("adherence_rate_percentage", 0.0)
                    .takeIf { !it.isNaN() }?.coerceIn(0.0, 100.0) ?: 0.0,
                adherenceNotes = medObj.optString("adherence_notes").trim()
                    .ifBlank { "No medication adherence notes available for this reporting period." }
            )

            val copingObj = json.getJSONObject("coping_engagement")
            val copingEngagement = ClinicalCopingEngagement(
                totalExercisesCompleted = copingObj.optInt("total_exercises_completed", 0).coerceAtLeast(0),
                mostEffectiveStrategies = copingObj.optJSONArray("most_effective_strategies").toCleanStringList()
            )

            val discussionPoints = json.optJSONArray("suggested_discussion_points").toCleanStringList()
            require(discussionPoints.isNotEmpty()) {
                "Clinical report did not contain suggested_discussion_points."
            }

            return StructuredClinicalReport(
                reportPeriod = reportPeriod,
                executiveSummary = executiveSummary,
                moodMetrics = moodMetrics,
                medicationAndRoutineAdherence = medAdherence,
                copingEngagement = copingEngagement,
                suggestedDiscussionPoints = discussionPoints,
                includedJournalThemes = includeJournalThemes,
                daysWindow = daysWindow,
                generatedByModel = generatedByModel
            )
        }

        private fun JSONArray?.toCleanStringList(): List<String> {
            if (this == null) return emptyList()
            return (0 until length())
                .mapNotNull { idx -> optString(idx)?.trim()?.takeIf { it.isNotEmpty() } }
                .distinct()
        }
    }
}
