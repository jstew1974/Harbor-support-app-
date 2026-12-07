package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class ClinicalAssessmentType(
    val apiValue: String,
    val displayTitle: String,
    val shortLabel: String,
    val maxScore: Int,
    val expectedItemCount: Int
) {
    PHQ9(
        apiValue = "PHQ9",
        displayTitle = "PHQ-9 Depression Check-In",
        shortLabel = "PHQ-9",
        maxScore = 27,
        expectedItemCount = 9
    ),
    GAD7(
        apiValue = "GAD7",
        displayTitle = "GAD-7 Anxiety Check-In",
        shortLabel = "GAD-7",
        maxScore = 21,
        expectedItemCount = 7
    ),
    PHQ2(
        apiValue = "PHQ2",
        displayTitle = "PHQ-2 Weekly Mood Pulse",
        shortLabel = "PHQ-2",
        maxScore = 6,
        expectedItemCount = 2
    ),
    GAD2(
        apiValue = "GAD2",
        displayTitle = "GAD-2 Weekly Anxiety Pulse",
        shortLabel = "GAD-2",
        maxScore = 6,
        expectedItemCount = 2
    );

    companion object {
        fun fromRaw(raw: String?): ClinicalAssessmentType {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.apiValue.equals(clean, ignoreCase = true) } ?: PHQ9
        }
    }
}

data class ClinicalFrequencyOption(
    val score: Int,
    val label: String,
    val shortLabel: String
)

data class ClinicalScaleQuestion(
    val number: Int,
    val prompt: String,
    val isSafetyItem: Boolean = false
)

object ClinicalScaleCatalog {

    val frequencyOptions: List<ClinicalFrequencyOption> = listOf(
        ClinicalFrequencyOption(score = 0, label = "Not at all", shortLabel = "Not at all"),
        ClinicalFrequencyOption(score = 1, label = "Several days", shortLabel = "Several days"),
        ClinicalFrequencyOption(score = 2, label = "More than half the days", shortLabel = "More than half"),
        ClinicalFrequencyOption(score = 3, label = "Nearly every day", shortLabel = "Nearly every day")
    )

    val phq9Questions: List<ClinicalScaleQuestion> = listOf(
        ClinicalScaleQuestion(1, "Little interest or pleasure in doing things"),
        ClinicalScaleQuestion(2, "Feeling down, depressed, or hopeless"),
        ClinicalScaleQuestion(3, "Trouble falling or staying asleep, or sleeping too much"),
        ClinicalScaleQuestion(4, "Feeling tired or having little energy"),
        ClinicalScaleQuestion(5, "Poor appetite or overeating"),
        ClinicalScaleQuestion(6, "Feeling bad about yourself — or that you are a failure or have let yourself or your family down"),
        ClinicalScaleQuestion(7, "Trouble concentrating on things, such as reading or watching television"),
        ClinicalScaleQuestion(8, "Moving or speaking so slowly that other people could have noticed — or the opposite, being so fidgety or restless that you have been moving around a lot more than usual"),
        ClinicalScaleQuestion(
            number = 9,
            prompt = "Thoughts that you would be better off dead, or of hurting yourself in some way",
            isSafetyItem = true
        )
    )

    val gad7Questions: List<ClinicalScaleQuestion> = listOf(
        ClinicalScaleQuestion(1, "Feeling nervous, anxious, or on edge"),
        ClinicalScaleQuestion(2, "Not being able to stop or control worrying"),
        ClinicalScaleQuestion(3, "Worrying too much about different things"),
        ClinicalScaleQuestion(4, "Trouble relaxing"),
        ClinicalScaleQuestion(5, "Being so restless that it is hard to sit still"),
        ClinicalScaleQuestion(6, "Becoming easily annoyed or irritable"),
        ClinicalScaleQuestion(7, "Feeling afraid, as if something awful might happen")
    )

    val phq2Questions: List<ClinicalScaleQuestion> = phq9Questions.take(2)

    val gad2Questions: List<ClinicalScaleQuestion> = gad7Questions.take(2)

    fun phq9SeverityBand(score: Int): String = when {
        score <= 4 -> "Minimal"
        score <= 9 -> "Mild"
        score <= 14 -> "Moderate"
        score <= 19 -> "Moderately Severe"
        else -> "Severe"
    }

    fun gad7SeverityBand(score: Int): String = when {
        score <= 4 -> "Minimal"
        score <= 9 -> "Mild"
        score <= 14 -> "Moderate"
        else -> "Severe"
    }

    fun briefPulseSeverityBand(score: Int): String = when {
        score <= 2 -> "Low / Below threshold"
        else -> "Elevated (follow-up check suggested)"
    }

    fun severityBandFor(type: ClinicalAssessmentType, totalScore: Int): String = when (type) {
        ClinicalAssessmentType.PHQ9 -> phq9SeverityBand(totalScore)
        ClinicalAssessmentType.GAD7 -> gad7SeverityBand(totalScore)
        ClinicalAssessmentType.PHQ2, ClinicalAssessmentType.GAD2 -> briefPulseSeverityBand(totalScore)
    }
}

@Keep
@IgnoreExtraProperties
data class ClinicalAssessment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scaleType: String = ClinicalAssessmentType.PHQ9.apiValue,
    val responses: List<Long> = emptyList(),
    val totalScore: Long = 0L,
    val severityBand: String = "Minimal",
    val item9Score: Long = 0L,
    val item9Flagged: Boolean = false,
    val weekLabel: String = "",
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedType(): ClinicalAssessmentType = ClinicalAssessmentType.fromRaw(scaleType)
}

data class WeeklyScreeningPoint(
    val week: String,
    val phq2: Int,
    val gad2: Int
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("week", week)
        put("phq2", phq2)
        put("gad2", gad2)
    }
}

data class ClinicalScalesSummary(
    val phq9Baseline: Int?,
    val phq9Latest: Int?,
    val phq9SeverityBand: String,
    val gad7Baseline: Int?,
    val gad7Latest: Int?,
    val gad7SeverityBand: String,
    val weeklyScreenings: List<WeeklyScreeningPoint>,
    val phq9Item9Flagged: Boolean
) {
    val hasAnyData: Boolean
        get() = phq9Latest != null || gad7Latest != null || weeklyScreenings.isNotEmpty()

    val phq9Delta: Int?
        get() = if (phq9Baseline != null && phq9Latest != null) phq9Latest - phq9Baseline else null

    val gad7Delta: Int?
        get() = if (gad7Baseline != null && gad7Latest != null) gad7Latest - gad7Baseline else null

    fun item9StatusLabel(): String = if (phq9Item9Flagged) {
        "Flagged — safety plan surfaced"
    } else if (phq9Latest != null) {
        "Denied (0/3)"
    } else {
        "Not yet screened"
    }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("phq9_baseline", phq9Baseline ?: JSONObject.NULL)
        put("phq9_latest", phq9Latest ?: JSONObject.NULL)
        put("phq9_severity_band", phq9SeverityBand)
        put("gad7_baseline", gad7Baseline ?: JSONObject.NULL)
        put("gad7_latest", gad7Latest ?: JSONObject.NULL)
        put("gad7_severity_band", gad7SeverityBand)
        put("weekly_screenings", JSONArray().apply {
            weeklyScreenings.forEach { put(it.toJsonObject()) }
        })
        put("phq9_item9_flagged", phq9Item9Flagged)
    }
}

object ClinicalScalesAnalytics {

    fun summarize(
        assessments: List<ClinicalAssessment>,
        daysWindow: Int = 30,
        nowMillis: Long = System.currentTimeMillis()
    ): ClinicalScalesSummary {
        val cutoffMillis = nowMillis - daysWindow * 24L * 60L * 60L * 1000L
        val inWindow = assessments.filter { record ->
            val ts = record.completedAt?.toDate()?.time
                ?: record.createdAt?.toDate()?.time
                ?: nowMillis
            ts >= cutoffMillis
        }.sortedBy { record ->
            record.completedAt?.toDate()?.time
                ?: record.createdAt?.toDate()?.time
                ?: nowMillis
        }

        val phq9List = inWindow.filter { it.parsedType() == ClinicalAssessmentType.PHQ9 }
        val gad7List = inWindow.filter { it.parsedType() == ClinicalAssessmentType.GAD7 }
        val phq2List = inWindow.filter { it.parsedType() == ClinicalAssessmentType.PHQ2 }
        val gad2List = inWindow.filter { it.parsedType() == ClinicalAssessmentType.GAD2 }

        val phq9Baseline = phq9List.firstOrNull()?.totalScore?.toInt()
        val phq9LatestRecord = phq9List.lastOrNull()
        val phq9Latest = phq9LatestRecord?.totalScore?.toInt()
        val phq9SeverityBand = phq9Latest?.let { ClinicalScaleCatalog.phq9SeverityBand(it) }
            ?: "Not recorded"

        val gad7Baseline = gad7List.firstOrNull()?.totalScore?.toInt()
        val gad7LatestRecord = gad7List.lastOrNull()
        val gad7Latest = gad7LatestRecord?.totalScore?.toInt()
        val gad7SeverityBand = gad7Latest?.let { ClinicalScaleCatalog.gad7SeverityBand(it) }
            ?: "Not recorded"

        val phq9Item9Flagged = phq9List.any { it.item9Flagged || it.item9Score > 0L }

        // Pair PHQ-2 and GAD-2 weekly pulse check-ins by weekLabel (or chronological order)
        val weeklyMap = LinkedHashMap<String, Pair<Int?, Int?>>()
        phq2List.forEachIndexed { idx, rec ->
            val key = rec.weekLabel.trim().ifBlank { "Week ${idx + 1}" }
            val existing = weeklyMap[key]
            weeklyMap[key] = rec.totalScore.toInt() to existing?.second
        }
        gad2List.forEachIndexed { idx, rec ->
            val key = rec.weekLabel.trim().ifBlank { "Week ${idx + 1}" }
            val existing = weeklyMap[key]
            weeklyMap[key] = existing?.first to rec.totalScore.toInt()
        }

        val weeklyScreenings = weeklyMap.entries.map { (week, scores) ->
            WeeklyScreeningPoint(
                week = week,
                phq2 = scores.first ?: 0,
                gad2 = scores.second ?: 0
            )
        }

        return ClinicalScalesSummary(
            phq9Baseline = phq9Baseline,
            phq9Latest = phq9Latest,
            phq9SeverityBand = phq9SeverityBand,
            gad7Baseline = gad7Baseline,
            gad7Latest = gad7Latest,
            gad7SeverityBand = gad7SeverityBand,
            weeklyScreenings = weeklyScreenings,
            phq9Item9Flagged = phq9Item9Flagged
        )
    }

    fun formatDeltaLabel(baseline: Int?, latest: Int?): String {
        if (baseline == null || latest == null) return "Single reading"
        val diff = latest - baseline
        return when {
            diff < 0 -> "$baseline → $latest (${diff} pts improved)"
            diff > 0 -> "$baseline → $latest (+$diff pts)"
            else -> "$baseline → $latest (unchanged)"
        }
    }
}
