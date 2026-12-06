package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.model.DoseLog
import com.example.model.DoseStatus
import com.example.model.Medication
import com.example.model.MoodEntry
import com.example.model.MoodTrendRange
import com.example.ui.theme.HeroOnScrim
import com.example.ui.theme.HeroOnScrimSecondary
import com.example.ui.theme.HeroScrimDeep
import com.example.ui.theme.MoodGoodColor
import com.example.ui.theme.MoodGreatColor
import com.example.ui.theme.MoodLowColor
import com.example.ui.theme.MoodSteadyColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val moodLabels = mapOf(
    1 to "Very Low / Struggling",
    2 to "Low",
    3 to "Okay / Neutral",
    4 to "Good",
    5 to "Steady / Very Good"
)

private val moodShortLabels = mapOf(
    1 to "Very Low",
    2 to "Low",
    3 to "Okay",
    4 to "Good",
    5 to "Steady"
)

private val emotionOptions = listOf(
    "Calm", "Anxious", "Hopeful", "Overwhelmed",
    "Grateful", "Restless", "Tired", "Grounded", "Irritable"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    moodsState: UiState<List<MoodEntry>>,
    medicationsState: UiState<List<Medication>>,
    doseLogsState: UiState<List<DoseLog>>,
    lockEnabled: Boolean,
    isUnlocked: Boolean,
    onUnlockChanged: (Boolean) -> Unit,
    onLogMood: (Int, Int, Double, List<String>, String) -> Unit,
    onDeleteMood: (String) -> Unit,
    onLogDose: (Medication, DoseStatus) -> Unit,
    onOpenAiSupport: () -> Unit,
    onOpenCoping: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenMedications: () -> Unit,
    onOpenSafetyPathway: () -> Unit = {},
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (lockEnabled && !isUnlocked) {
        BiometricPrivacyGate(
            screenKey = "mood_tracking",
            title = stringResource(R.string.biometric_mood_title),
            subtitle = stringResource(R.string.biometric_mood_subtitle),
            promptDescription = "Confirm your identity to unlock your mood tracking check-in and personal history.",
            unlockButtonTestTag = "unlock_mood_button",
            onUnlocked = { onUnlockChanged(true) },
            modifier = modifier
        )
        return
    }

    var selectedMood by remember { mutableIntStateOf(if (isReadOnlyPreview) 4 else 3) }
    var energySlider by remember { mutableFloatStateOf(if (isReadOnlyPreview) 4f else 3f) }
    var sleepSlider by remember { mutableFloatStateOf(if (isReadOnlyPreview) 7.5f else 7f) }
    var selectedEmotions by remember {
        mutableStateOf(if (isReadOnlyPreview) setOf("Calm", "Hopeful") else setOf<String>())
    }
    var moodNote by remember { mutableStateOf("") }
    var selectedTrendRange by remember { mutableStateOf(MoodTrendRange.PAST_WEEK) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val moods = (moodsState as? UiState.Success)?.data.orEmpty()
    val medications = (medicationsState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val doseLogs = (doseLogsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Greeting Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_harbor_hero),
                        contentDescription = "Calm twilight harbor sanctuary header",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to HeroScrimDeep.copy(alpha = 0.88f),
                                        0.58f to HeroScrimDeep.copy(alpha = 0.60f),
                                        1.0f to HeroScrimDeep.copy(alpha = 0.22f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                    ) {
                        val heroShadow = Shadow(
                            color = HeroScrimDeep.copy(alpha = 0.75f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium.copy(shadow = heroShadow),
                            color = HeroOnScrim
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Take one gentle breath. Check in with yourself below.",
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = heroShadow),
                            color = HeroOnScrimSecondary
                        )
                    }
                }
            }

            // Quick Actions Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "AI Support",
                        icon = Icons.Filled.Psychology,
                        onClick = onOpenAiSupport,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_ai_button")
                    )
                    QuickActionTile(
                        title = "Coping Tools",
                        icon = Icons.Filled.SelfImprovement,
                        onClick = onOpenCoping,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_coping_button")
                    )
                    QuickActionTile(
                        title = "Care Report",
                        icon = Icons.Outlined.Assessment,
                        onClick = onOpenReports,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_reports_button")
                    )
                }
            }

            // Quick Mood Check-in Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily Mood Check-in",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "How is your mind feeling right now?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (lockEnabled) {
                                OutlinedButton(
                                    onClick = {
                                        if (isReadOnlyPreview) onReadOnlyBlocked() else onUnlockChanged(false)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("lock_mood_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LockOpen,
                                        contentDescription = "Lock mood tracking",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.biometric_lock_now))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        val moodScaleWordPairs = mapOf(
                            1 to (stringResource(R.string.mood_scale_1_short) to stringResource(R.string.mood_scale_1_sub)),
                            2 to (stringResource(R.string.mood_scale_2_short) to stringResource(R.string.mood_scale_2_sub)),
                            3 to (stringResource(R.string.mood_scale_3_short) to stringResource(R.string.mood_scale_3_sub)),
                            4 to (stringResource(R.string.mood_scale_4_short) to stringResource(R.string.mood_scale_4_sub)),
                            5 to (stringResource(R.string.mood_scale_5_short) to stringResource(R.string.mood_scale_5_sub))
                        )
                        val moodA11yLabels = mapOf(
                            1 to stringResource(R.string.mood_a11y_1),
                            2 to stringResource(R.string.mood_a11y_2),
                            3 to stringResource(R.string.mood_a11y_3),
                            4 to stringResource(R.string.mood_a11y_4),
                            5 to stringResource(R.string.mood_a11y_5)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            (1..5).forEach { score ->
                                val isSelected = selectedMood == score
                                val scoreColor = moodScoreColor(score)
                                val (primaryWord, secondaryWord) = moodScaleWordPairs[score]
                                    ?: (moodShortLabels[score].orEmpty() to "")
                                val a11yDescription = moodA11yLabels[score]
                                    ?: "Mood $score of 5: ${moodLabels[score].orEmpty()}"
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(MaterialTheme.shapes.small)
                                        .semantics(mergeDescendants = true) {
                                            role = Role.RadioButton
                                            selected = isSelected
                                            contentDescription = a11yDescription
                                        }
                                        .clickable {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else selectedMood = score
                                        }
                                        .padding(vertical = 4.dp, horizontal = 2.dp)
                                        .testTag("mood_score_$score")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) scoreColor else MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$score",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = primaryWord,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) scoreColor else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (secondaryWord.isNotBlank()) {
                                        Text(
                                            text = secondaryWord,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) scoreColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("selected_mood_readout")
                        ) {
                            Text(
                                text = "Selected: $selectedMood/5 — ${moodLabels[selectedMood].orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        if (selectedMood == 1) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("low_mood_inline_notice")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.HealthAndSafety,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.safety_low_mood_notice),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenSafetyPathway,
                                        modifier = Modifier.testTag("checkin_low_mood_open_now")
                                    ) {
                                        Text(stringResource(R.string.safety_low_mood_open_now))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        val roundedEnergy = energySlider.roundToInt()
                        Text(
                            text = "Energy Level: $roundedEnergy/5",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = energySlider,
                            onValueChange = {
                                if (!isReadOnlyPreview) energySlider = it
                            },
                            enabled = !isReadOnlyPreview,
                            valueRange = 1f..5f,
                            steps = 3,
                            modifier = Modifier.semantics {
                                contentDescription = "Energy level slider, currently $roundedEnergy out of 5"
                            }
                        )

                        val roundedSleepLabel = String.format(Locale.US, "%.1f", (sleepSlider * 2).roundToInt() / 2.0)
                        Text(
                            text = "Sleep Last Night: $roundedSleepLabel hrs",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = sleepSlider,
                            onValueChange = {
                                if (!isReadOnlyPreview) sleepSlider = it
                            },
                            enabled = !isReadOnlyPreview,
                            valueRange = 0f..14f,
                            modifier = Modifier.semantics {
                                contentDescription = "Sleep last night slider, currently $roundedSleepLabel hours"
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Emotions present",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            emotionOptions.forEach { emotion ->
                                val selected = emotion in selectedEmotions
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (isReadOnlyPreview) {
                                            onReadOnlyBlocked()
                                        } else {
                                            selectedEmotions = if (selected) selectedEmotions - emotion else selectedEmotions + emotion
                                        }
                                    },
                                    label = { Text(emotion) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = moodNote,
                            onValueChange = {
                                if (!isReadOnlyPreview) moodNote = it.take(1000)
                            },
                            readOnly = isReadOnlyPreview,
                            label = {
                                Text(
                                    if (isReadOnlyPreview) "Mood note input locked in read-only preview"
                                    else "Context, triggers, or gentle note (optional)"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mood_note_input"),
                            minLines = 2,
                            maxLines = 4
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (isReadOnlyPreview) {
                                    onReadOnlyBlocked()
                                } else {
                                    val roundedSleep = ((sleepSlider * 2).roundToInt() / 2.0)
                                    onLogMood(
                                        selectedMood,
                                        energySlider.roundToInt(),
                                        roundedSleep,
                                        selectedEmotions.toList(),
                                        moodNote
                                    )
                                    moodNote = ""
                                    selectedEmotions = emptySet()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_mood_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Mood Check-in")
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenSafetyPathway,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("checkin_feel_unsafe_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HealthAndSafety,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.safety_feel_unsafe_cta))
                        }
                    }
                }
            }

            // Today's Medication Doses Quick Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Medication,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Today's Medications",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            TextButton(onClick = onOpenMedications) {
                                Text("Manage & History")
                            }
                        }

                        if (medications.isEmpty()) {
                            Text(
                                text = "No active medications yet. Add a medication schedule to enable daily WorkManager reminders and dose tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            medications.take(4).forEach { med ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${med.name} (${med.dosage})",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Scheduled ${med.formattedReminderTime()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                if (isReadOnlyPreview) onReadOnlyBlocked()
                                                else onLogDose(med, DoseStatus.SKIPPED)
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Skip dose", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Skip")
                                        }
                                        Button(
                                            onClick = {
                                                if (isReadOnlyPreview) onReadOnlyBlocked()
                                                else onLogDose(med, DoseStatus.TAKEN)
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = "Mark taken", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Taken")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress Visualization Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.mood_trends_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.mood_trends_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        when (moodsState) {
                            is UiState.Loading -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator() }

                            is UiState.Error -> Text(
                                text = moodsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )

                            is UiState.Success -> {
                                MoodTrendsVisualization(
                                    entries = moods,
                                    selectedRange = selectedTrendRange,
                                    onRangeSelected = { selectedTrendRange = it }
                                )
                                if (doseLogs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    val taken = doseLogs.count {
                                        it.parsedStatus() == DoseStatus.TAKEN || it.parsedStatus() == DoseStatus.LATE
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Medication Adherence",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "$taken of ${doseLogs.size} logged doses taken",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        AdherenceRingChart(takenCount = taken, totalCount = doseLogs.size)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Mood History
            if (moods.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Mood Logs",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(moods.take(6), key = { it.id }) { entry ->
                    MoodEntryRow(
                        entry = entry,
                        onDelete = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteMood(entry.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.height(84.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun MoodEntryRow(entry: MoodEntry, onDelete: () -> Unit) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val dateText = entry.createdAt?.toDate()?.let { formatter.format(it) } ?: "Just now"
    val badgeColor = moodScoreColor(entry.moodScore.toInt())

    val moodTitle = moodLabels[entry.moodScore.toInt()] ?: "Mood"
    val rowA11y = buildString {
        append("Mood ${entry.moodScore} of 5, $moodTitle, logged $dateText. ")
        append("Energy ${entry.energyLevel} of 5, sleep ${entry.sleepHours} hours.")
        if (entry.emotions.isNotEmpty()) {
            append(" Emotions: ${entry.emotions.joinToString(", ")}.")
        }
        if (entry.note.isNotBlank()) {
            append(" Note: ${entry.note}")
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = rowA11y
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(min = 52.dp)
                ) {
                    Surface(
                        color = badgeColor,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${entry.moodScore}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = moodShortLabels[entry.moodScore.toInt()] ?: moodTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$moodTitle (${entry.moodScore}/5) • Sleep ${entry.sleepHours}h",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = dateText + if (entry.emotions.isNotEmpty()) " • ${entry.emotions.joinToString(", ")}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete mood entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun moodScoreColor(score: Int): Color = when (score) {
    1, 2 -> MoodLowColor
    3 -> MoodSteadyColor
    4 -> MoodGoodColor
    else -> MoodGreatColor
}
