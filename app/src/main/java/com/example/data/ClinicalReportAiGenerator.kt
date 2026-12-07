package com.example.data

import android.util.Log
import com.example.model.ClinicalAssessment
import com.example.model.ClinicalCopingEngagement
import com.example.model.ClinicalMedicationAdherence
import com.example.model.ClinicalMoodMetrics
import com.example.model.ClinicalScaleCatalog
import com.example.model.ClinicalScalesAnalytics
import com.example.model.ClinicalScalesSummary
import com.example.model.CopingSession
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.JournalEntry
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.StructuredClinicalReport
import com.example.model.WeeklyScreeningPoint
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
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
            ),
            "clinical_scales" to Schema.obj(
                properties = mapOf(
                    "phq9_baseline" to Schema.integer(
                        nullable = true,
                        description = "Baseline PHQ-9 total score (0-27) in the reporting window, or null if not recorded."
                    ),
                    "phq9_latest" to Schema.integer(
                        nullable = true,
                        description = "Most recent PHQ-9 total score (0-27) in the reporting window, or null if not recorded."
                    ),
                    "phq9_severity_band" to Schema.string(
                        description = "Standard PHQ-9 severity band (Minimal, Mild, Moderate, Moderately Severe, Severe, or Not recorded)."
                    ),
                    "gad7_baseline" to Schema.integer(
                        nullable = true,
                        description = "Baseline GAD-7 total score (0-21) in the reporting window, or null if not recorded."
                    ),
                    "gad7_latest" to Schema.integer(
                        nullable = true,
                        description = "Most recent GAD-7 total score (0-21) in the reporting window, or null if not recorded."
                    ),
                    "gad7_severity_band" to Schema.string(
                        description = "Standard GAD-7 severity band (Minimal, Mild, Moderate, Severe, or Not recorded)."
                    ),
                    "weekly_screenings" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "week" to Schema.string(
                                    description = "Week label such as 'Week 1'."
                                ),
                                "phq2" to Schema.integer(
                                    description = "Weekly PHQ-2 score (0-6)."
                                ),
                                "gad2" to Schema.integer(
                                    description = "Weekly GAD-2 score (0-6)."
                                )
                            )
                        ),
                        description = "Chronological weekly PHQ-2 and GAD-2 quick pulse scores."
                    ),
                    "phq9_item9_flagged" to Schema.boolean(
                        description = "True if any PHQ-9 Item 9 response in the reporting period was greater than 0."
                    )
                ),
                description = "Validated PHQ-9, GAD-7, and weekly PHQ-2/GAD-2 clinical screening summary matching INPUT_PAYLOAD.clinical_scales."
            )
        )
    )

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
        val level = if (modelName == AiSupportRepository.MODEL_NAME) {
            ThinkingLevel.LOW
        } else {
            ThinkingLevel.MINIMAL
        }
        val config = generationConfig {
            temperature = CLINICAL_TEMPERATURE
            maxOutputTokens = MAX_OUTPUT_TOKENS
            responseMimeType = "application/json"
            responseSchema = clinicalReportSchema
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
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
        clinicalAssessments: List<ClinicalAssessment> = emptyList(),
        onSwitchingToFallback: (() -> Unit)? = null
    ): StructuredClinicalReport {
        val nowMillis = System.currentTimeMillis()
        val computedScales = ClinicalScalesAnalytics.summarize(
            assessments = clinicalAssessments,
            daysWindow = daysWindow,
            nowMillis = nowMillis
        )
        val payloadJson = buildClinicalInputPayload(
            daysWindow = daysWindow,
            includeJournalThemes = includeJournalThemes,
            moods = moods,
            medications = medications,
            doseLogs = doseLogs,
            copingSessions = copingSessions,
            journalEntries = journalEntries,
            clinicalAssessments = clinicalAssessments,
            nowMillis = nowMillis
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
                daysWindow = daysWindow,
                fallbackClinicalScales = computedScales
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
                daysWindow = daysWindow,
                fallbackClinicalScales = computedScales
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
        daysWindow: Int,
        fallbackClinicalScales: ClinicalScalesSummary
    ): StructuredClinicalReport {
        val rawJsonBuilder = StringBuilder()
        withTimeout(timeoutMs) {
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    rawJsonBuilder.append(text)
                }
            }
        }
        val rawJson = rawJsonBuilder.toString().trim()
        if (rawJson.isBlank()) {
            throw IllegalStateException("Clinical report generation returned an empty response.")
        }
        return parseStructuredClinicalReport(
            jsonString = rawJson,
            includeJournalThemes = includeJournalThemes,
            daysWindow = daysWindow,
            generatedByModel = modelLabel,
            fallbackClinicalScales = fallbackClinicalScales
        )
    }

    companion object {
        private const val TAG = "ClinicalReportAiGen"
        const val CLINICAL_TEMPERATURE = 0.3f
        const val MAX_OUTPUT_TOKENS = 4096

        val CLINICAL_SYSTEM_INSTRUCTION: String = """
            <role>
            You are a clinical data summarization assistant generating a structured progress report for a patient to share with their psychiatrist, therapist, or primary care provider.
            </role>

            <rules>
            - Maintain an objective, neutral, clinical tone throughout. Do not diagnose conditions or recommend medication changes.
            - Base all metrics and observations strictly on the provided user log data. Use exact numeric averages, adherence rates, coping session totals, and standardized clinical scale scores (PHQ-9, GAD-7, weekly PHQ-2/GAD-2, and Item 9 flag) from the payload; do not invent missing logs.
            - Copy `clinical_scales` accurately from `INPUT_PAYLOAD.clinical_scales`, preserving exact baseline/latest scores, severity bands, weekly_screenings entries, and phq9_item9_flagged boolean. When PHQ-9 or GAD-7 data is present, reference the trajectory objectively in `executive_summary`.
            - If a section has zero logged records in the period, state that neutrally (e.g., "No medication dose logs recorded during this period") and set numeric counts/averages accurately to 0 (or null for absent PHQ-9/GAD-7 scores).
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
            clinicalAssessments: List<ClinicalAssessment> = emptyList(),
            nowMillis: Long = System.currentTimeMillis()
        ): String {
            val cutoffMillis = nowMillis - daysWindow * 24L * 60L * 60L * 1000L
            val periodFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
            val entryFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val reportPeriod = "${periodFmt.format(Date(cutoffMillis))} – ${periodFmt.format(Date(nowMillis))}"
            val clinicalScalesSummary = ClinicalScalesAnalytics.summarize(
                assessments = clinicalAssessments,
                daysWindow = daysWindow,
                nowMillis = nowMillis
            )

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

                put("clinical_scales", clinicalScalesSummary.toJsonObject())
            }

            return payload.toString(2)
        }

        fun parseStructuredClinicalReport(
            jsonString: String,
            includeJournalThemes: Boolean = false,
            daysWindow: Int = 30,
            generatedByModel: String = "",
            fallbackClinicalScales: ClinicalScalesSummary? = null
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

            val parsedClinicalScales = parseClinicalScalesObject(json.optJSONObject("clinical_scales"))
                ?: fallbackClinicalScales

            return StructuredClinicalReport(
                reportPeriod = reportPeriod,
                executiveSummary = executiveSummary,
                moodMetrics = moodMetrics,
                medicationAndRoutineAdherence = medAdherence,
                copingEngagement = copingEngagement,
                suggestedDiscussionPoints = discussionPoints,
                clinicalScales = parsedClinicalScales,
                includedJournalThemes = includeJournalThemes,
                daysWindow = daysWindow,
                generatedByModel = generatedByModel
            )
        }

        private fun parseClinicalScalesObject(scalesObj: JSONObject?): ClinicalScalesSummary? {
            if (scalesObj == null) return null
            val phq9Baseline = scalesObj.optNullableInt("phq9_baseline")?.coerceIn(0, 27)
            val phq9Latest = scalesObj.optNullableInt("phq9_latest")?.coerceIn(0, 27)
            val phq9Band = scalesObj.optString("phq9_severity_band").trim()
                .ifBlank { phq9Latest?.let { ClinicalScaleCatalog.phq9SeverityBand(it) } ?: "Not recorded" }

            val gad7Baseline = scalesObj.optNullableInt("gad7_baseline")?.coerceIn(0, 21)
            val gad7Latest = scalesObj.optNullableInt("gad7_latest")?.coerceIn(0, 21)
            val gad7Band = scalesObj.optString("gad7_severity_band").trim()
                .ifBlank { gad7Latest?.let { ClinicalScaleCatalog.gad7SeverityBand(it) } ?: "Not recorded" }

            val weeklyArr = scalesObj.optJSONArray("weekly_screenings")
            val weeklyList = buildList {
                if (weeklyArr != null) {
                    for (i in 0 until weeklyArr.length()) {
                        val item = weeklyArr.optJSONObject(i) ?: continue
                        val week = item.optString("week").trim().ifBlank { "Week ${i + 1}" }
                        val phq2 = item.optInt("phq2", 0).coerceIn(0, 6)
                        val gad2 = item.optInt("gad2", 0).coerceIn(0, 6)
                        add(WeeklyScreeningPoint(week = week, phq2 = phq2, gad2 = gad2))
                    }
                }
            }
            val item9Flagged = scalesObj.optBoolean("phq9_item9_flagged", false)

            return ClinicalScalesSummary(
                phq9Baseline = phq9Baseline,
                phq9Latest = phq9Latest,
                phq9SeverityBand = phq9Band,
                gad7Baseline = gad7Baseline,
                gad7Latest = gad7Latest,
                gad7SeverityBand = gad7Band,
                weeklyScreenings = weeklyList,
                phq9Item9Flagged = item9Flagged
            )
        }

        private fun JSONObject.optNullableInt(key: String): Int? {
            if (!has(key) || isNull(key)) return null
            val value = opt(key)
            return when (value) {
                is Number -> value.toInt()
                is String -> value.trim().toIntOrNull()
                else -> null
            }
        }

        private fun JSONArray?.toCleanStringList(): List<String> {
            if (this == null) return emptyList()
            return (0 until length())
                .mapNotNull { idx -> optString(idx)?.trim()?.takeIf { it.isNotEmpty() } }
                .distinct()
        }
    }
}
