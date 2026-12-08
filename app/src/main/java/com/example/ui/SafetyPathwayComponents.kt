package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.CopingSkillFilterMapper
import com.example.model.EmergencyContact
import com.example.model.UserProfile
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer
import kotlinx.coroutines.delay

internal fun launchDialerSafely(context: Context, number: String) {
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Device without telephony handler
    }
}

internal fun launchSmsSafely(context: Context, number: String, body: String = "") {
    try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
            if (body.isNotBlank()) {
                putExtra("sms_body", body)
            }
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Device without SMS handler
    }
}

internal const val TRUSTED_CONTACT_PREFILLED_SMS =
    "I'm having a really hard moment and could use some support"

@Composable
fun SafetyPathwayDialog(
    trigger: String,
    userProfile: UserProfile?,
    contacts: List<EmergencyContact>,
    onLaunchGrounding: (category: String) -> Unit,
    onUpdateSafetyPlan: (String, String, String, String) -> Unit,
    onOpenEmergencyScreen: () -> Unit,
    onDismiss: () -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {}
) {
    val context = LocalContext.current
    val initialStep = if (trigger == "phq9_item9") 2 else 1
    var currentStep by rememberSaveable(trigger) { mutableIntStateOf(initialStep) }
    var showEditSafetyPlanDialog by remember { mutableStateOf(false) }
    var keep988Pinned by rememberSaveable(trigger) { mutableStateOf(trigger == "phq9_item9") }
    var followUpSelection by rememberSaveable { mutableStateOf<String?>(null) }

    // 60-second Box Breathing inline state (Step 1)
    var isBreathingRunning by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(60) }

    LaunchedEffect(isBreathingRunning, remainingSeconds) {
        if (isBreathingRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isBreathingRunning = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 600.dp)
                .testTag("safety_pathway_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HealthAndSafety,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.safety_pathway_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    when (trigger) {
                                        "phq9_item9" -> R.string.safety_pathway_subtitle_phq9_item9
                                        "low_mood" -> R.string.safety_pathway_subtitle_low_mood
                                        else -> R.string.safety_pathway_subtitle_manual
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("safety_pathway_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close safety support"
                        )
                    }
                }

                // 4-Step Non-Blocking Step Selector Pills
                val stepLabels = listOf(
                    1 to stringResource(R.string.safety_pathway_step1_short),
                    2 to stringResource(R.string.safety_pathway_step2_short),
                    3 to stringResource(R.string.safety_pathway_step3_short),
                    4 to stringResource(R.string.safety_pathway_step4_short)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stepLabels.forEach { (stepNum, label) ->
                        val isSelected = currentStep == stepNum
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .semantics(mergeDescendants = true) {
                                    role = Role.Tab
                                    selected = isSelected
                                    contentDescription = "Step $stepNum of 4: $label"
                                }
                                .clickable { currentStep = stepNum }
                                .testTag("safety_step_tab_$stepNum"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Step Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (currentStep) {
                        1 -> SafetyPathwayStep1Grounding(
                            isRunning = isBreathingRunning,
                            remainingSeconds = remainingSeconds,
                            onToggleTimer = {
                                if (remainingSeconds == 0) {
                                    remainingSeconds = 60
                                    isBreathingRunning = true
                                } else {
                                    isBreathingRunning = !isBreathingRunning
                                }
                            },
                            onResetTimer = {
                                isBreathingRunning = false
                                remainingSeconds = 60
                            },
                            onLaunchBoxBreathing = {
                                isBreathingRunning = false
                                onLaunchGrounding(CopingSkillFilterMapper.CAT_BREATHWORK)
                            },
                            onLaunchFiveFourThreeTwoOne = {
                                isBreathingRunning = false
                                onLaunchGrounding(CopingSkillFilterMapper.CAT_GROUNDING)
                            }
                        )

                        2 -> {
                            val primaryContact = remember(contacts) {
                                contacts.firstOrNull { it.primaryContact } ?: contacts.firstOrNull()
                            }
                            SafetyPathwayStep2CrisisResources(
                                showPinnedReassurance = keep988Pinned,
                                primaryContact = primaryContact,
                                onCall988 = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchDialerSafely(context, "988")
                                },
                                onText988 = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchSmsSafely(context, "988")
                                },
                                onText741741 = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchSmsSafely(context, "741741", "HOME")
                                },
                                onCall911 = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchDialerSafely(context, "911")
                                },
                                onCallPrimaryContact = { phone ->
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchDialerSafely(context, phone)
                                },
                                onTextPrimaryContact = { phone ->
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchSmsSafely(context, phone, TRUSTED_CONTACT_PREFILLED_SMS)
                                },
                                onOpenEmergencyScreen = onOpenEmergencyScreen
                            )
                        }

                        3 -> {
                            Text(
                                text = stringResource(R.string.safety_pathway_step3_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.safety_pathway_step3_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PersonalSafetyPlanCard(
                                userProfile = userProfile,
                                contacts = contacts,
                                onEditClick = {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else showEditSafetyPlanDialog = true
                                },
                                isReadOnlyPreview = isReadOnlyPreview,
                                compact = true
                            )
                        }

                        else -> SafetyPathwayStep4ReachOut(
                            contacts = contacts,
                            followUpSelection = followUpSelection,
                            onCallContact = { phone ->
                                if (isReadOnlyPreview) onReadOnlyBlocked()
                                else launchDialerSafely(context, phone)
                            },
                            onSendPreFilledText = { phone ->
                                if (isReadOnlyPreview) onReadOnlyBlocked()
                                else launchSmsSafely(
                                    context,
                                    phone,
                                    TRUSTED_CONTACT_PREFILLED_SMS
                                )
                            },
                            onSelectSteadier = {
                                keep988Pinned = false
                                followUpSelection = "steadier"
                            },
                            onSelectKeep988Open = {
                                keep988Pinned = true
                                followUpSelection = "keep_988"
                                currentStep = 2
                            },
                            onSelectReachOutTrusted = { primaryContact ->
                                followUpSelection = "reach_out"
                                if (primaryContact != null) {
                                    if (isReadOnlyPreview) onReadOnlyBlocked()
                                    else launchSmsSafely(
                                        context,
                                        primaryContact.phoneNumber,
                                        TRUSTED_CONTACT_PREFILLED_SMS
                                    )
                                } else {
                                    onOpenEmergencyScreen()
                                }
                            },
                            onOpenEmergencyScreen = onOpenEmergencyScreen,
                            onDismiss = onDismiss
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Step Navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 1) {
                        OutlinedButton(
                            onClick = { currentStep -= 1 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safety_step_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Back")
                        }
                    } else {
                        TextButton(
                            onClick = { currentStep = 2 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safety_jump_988_button")
                        ) {
                            Text("Go to 988 Help", color = CrisisCoral)
                        }
                    }

                    if (currentStep < 4) {
                        Button(
                            onClick = { currentStep += 1 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safety_step_next_button")
                        ) {
                            Text("Next Step")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safety_done_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.safety_pathway_done_cta))
                        }
                    }
                }
            }
        }
    }

    if (showEditSafetyPlanDialog) {
        EditSafetyPlanDialog(
            userProfile = userProfile,
            contacts = contacts,
            onDismiss = { showEditSafetyPlanDialog = false },
            onSave = { warningSigns, calmingSteps, distractions, environmentReminders ->
                onUpdateSafetyPlan(warningSigns, calmingSteps, distractions, environmentReminders)
                showEditSafetyPlanDialog = false
            }
        )
    }
}

@Composable
private fun SafetyPathwayStep1Grounding(
    isRunning: Boolean,
    remainingSeconds: Int,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onLaunchBoxBreathing: () -> Unit,
    onLaunchFiveFourThreeTwoOne: () -> Unit
) {
    val elapsed = 60 - remainingSeconds
    val cyclePos = elapsed % 16
    val phaseLabel = when {
        remainingSeconds == 0 -> "60-second reset complete"
        !isRunning && elapsed == 0 -> "Ready when you are"
        !isRunning -> "Paused — breathe naturally"
        cyclePos < 4 -> "Breathe in slowly…"
        cyclePos < 8 -> "Hold gently…"
        cyclePos < 12 -> "Breathe out slowly…"
        else -> "Rest softly…"
    }
    val targetScale = when {
        !isRunning -> 0.88f
        cyclePos < 4 -> 1.08f
        cyclePos < 8 -> 1.08f
        cyclePos < 12 -> 0.78f
        else -> 0.78f
    }
    val circleScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "safety_breathing_scale"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.safety_pathway_step1_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.safety_pathway_step1_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Low-stimulation 60-second inline breathing box
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(circleScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format("0:%02d", remainingSeconds),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "4-4-4-4",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (remainingSeconds == 0) {
                    Text(
                        text = "You stayed with yourself for a full minute. Notice your feet on the floor and take your next step gently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleTimer,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("safety_60s_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (remainingSeconds == 0) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                remainingSeconds == 0 -> stringResource(R.string.safety_pathway_reset_60s)
                                isRunning -> stringResource(R.string.safety_pathway_pause_60s)
                                elapsed > 0 -> stringResource(R.string.safety_pathway_resume_60s)
                                else -> stringResource(R.string.safety_pathway_start_60s)
                            }
                        )
                    }
                    if (elapsed > 0 && remainingSeconds > 0) {
                        OutlinedButton(
                            onClick = onResetTimer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safety_60s_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Restart 60-second timer",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1-Tap Launch into Full Coping Tools
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onLaunchBoxBreathing,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("safety_launch_box_breathing"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Filled.Air, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.safety_pathway_launch_breathing),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2
                )
            }
            FilledTonalButton(
                onClick = onLaunchFiveFourThreeTwoOne,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("safety_launch_54321"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Filled.Spa, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.safety_pathway_launch_grounding),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun SafetyPathwayStep2CrisisResources(
    showPinnedReassurance: Boolean = false,
    primaryContact: EmergencyContact? = null,
    onCall988: () -> Unit,
    onText988: () -> Unit,
    onText741741: () -> Unit,
    onCall911: () -> Unit,
    onCallPrimaryContact: (String) -> Unit = {},
    onTextPrimaryContact: (String) -> Unit = {},
    onOpenEmergencyScreen: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.safety_pathway_step2_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = CrisisCoral
        )
        Text(
            text = stringResource(R.string.safety_pathway_step2_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (showPinnedReassurance) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_988_pinned_banner"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.safety_followup_988_pinned_banner),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = CrisisCoralContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCall988,
                    colors = ButtonDefaults.buttonColors(containerColor = CrisisCoral),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("safety_call_988_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_pathway_call_988))
                }

                FilledTonalButton(
                    onClick = onText988,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("safety_text_988_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_pathway_text_988))
                }

                FilledTonalButton(
                    onClick = onText741741,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("safety_text_741741_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_pathway_text_741741))
                }

                OutlinedButton(
                    onClick = onCall911,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("safety_call_911_button")
                ) {
                    Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = CrisisCoral)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.safety_pathway_call_911),
                        color = OnCrisisCoralContainer
                    )
                }
            }
        }

        // Immediate 1-tap access to the user's saved emergency contact right alongside 988
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("safety_step2_emergency_contact_card"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (primaryContact != null) {
                                "Saved Emergency Contact • ${primaryContact.name}"
                            } else {
                                "Saved Emergency Contact"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (primaryContact != null) {
                                "${primaryContact.relationship} • ${primaryContact.phoneNumber}"
                            } else {
                                "Add a trusted person for 1-tap calling or pre-filled support texting."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (primaryContact != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onCallPrimaryContact(primaryContact.phoneNumber) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("safety_step2_call_contact_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call ${primaryContact.name.substringBefore(" ")}")
                        }
                        FilledTonalButton(
                            onClick = { onTextPrimaryContact(primaryContact.phoneNumber) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("safety_step2_text_contact_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Text Support")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenEmergencyScreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Add Emergency Contact")
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyPathwayStep4ReachOut(
    contacts: List<EmergencyContact>,
    followUpSelection: String?,
    onCallContact: (String) -> Unit,
    onSendPreFilledText: (String) -> Unit,
    onSelectSteadier: () -> Unit,
    onSelectKeep988Open: () -> Unit,
    onSelectReachOutTrusted: (EmergencyContact?) -> Unit,
    onOpenEmergencyScreen: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryContact = remember(contacts) {
        contacts.firstOrNull { it.primaryContact } ?: contacts.firstOrNull()
    }
    val secondaryContacts = remember(contacts, primaryContact) {
        contacts.filterNot { it.id == primaryContact?.id }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.safety_pathway_step4_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.safety_pathway_step4_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Optional 1-Tap Pre-Filled Trusted-Contact Text Card
        if (primaryContact == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safety_trusted_optional_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "No trusted contact saved yet.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Add a trusted friend, family member, or care provider to send a pre-filled support text in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onOpenEmergencyScreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("safety_add_trusted_contact_button")
                    ) {
                        Icon(Icons.Filled.People, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add a Trusted Contact")
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_primary_trusted_contact_card"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safety_trusted_optional_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.People,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = primaryContact.name + if (primaryContact.primaryContact) " (Primary)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${primaryContact.relationship} • ${primaryContact.phoneNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Pre-filled message preview
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = "\"${stringResource(R.string.safety_trusted_prefilled_sms)}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Button(
                        onClick = { onSendPreFilledText(primaryContact.phoneNumber) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("safety_prefilled_text_primary_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Message,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.safety_trusted_send_prefilled_cta, primaryContact.name))
                    }

                    OutlinedButton(
                        onClick = { onCallContact(primaryContact.phoneNumber) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("safety_contact_call_${primaryContact.id}")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call ${primaryContact.name}")
                    }
                }
            }

            secondaryContacts.forEach { contact ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${contact.name} • ${contact.relationship}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onSendPreFilledText(contact.phoneNumber) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("safety_contact_text_${contact.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pre-Filled Text")
                            }
                            OutlinedButton(
                                onClick = { onCallContact(contact.phoneNumber) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("safety_contact_call_${contact.id}")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call")
                            }
                        }
                    }
                }
            }
        }

        // Gentle Follow-Up Check-In Prompt
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("safety_followup_checkin_card"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.safety_followup_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.safety_followup_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )

                Button(
                    onClick = onSelectSteadier,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("safety_followup_steadier_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_followup_yes))
                }

                Button(
                    onClick = onSelectKeep988Open,
                    colors = ButtonDefaults.buttonColors(containerColor = CrisisCoral),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("safety_followup_keep_988_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_followup_still_struggling))
                }

                FilledTonalButton(
                    onClick = { onSelectReachOutTrusted(primaryContact) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("safety_followup_trusted_contact_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.safety_followup_reach_out))
                }

                if (followUpSelection == "steadier") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safety_followup_steadier_response"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.safety_followup_yes_response),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .heightIn(min = 48.dp)
                                    .testTag("safety_followup_return_button")
                            ) {
                                Text(stringResource(R.string.safety_followup_return_cta))
                            }
                        }
                    }
                } else if (followUpSelection == "reach_out" && primaryContact != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safety_followup_reach_out_response"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = "Opening your pre-filled text to ${primaryContact.name}. You don't have to explain everything — sending one message is enough.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenEmergencyScreen,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("safety_open_full_sos_button")
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.safety_pathway_open_sos_screen))
        }
    }
}

private data class ResolvedSafetyPlanField(
    val text: String,
    val isPrefilled: Boolean
)

private data class ResolvedSafetyPlan(
    val warningSigns: ResolvedSafetyPlanField,
    val calmingSteps: ResolvedSafetyPlanField,
    val distractions: ResolvedSafetyPlanField,
    val environmentReminders: ResolvedSafetyPlanField
)

private fun resolvePrefilledSafetyPlan(
    userProfile: UserProfile?,
    contacts: List<EmergencyContact>
): ResolvedSafetyPlan {
    val primary = contacts.firstOrNull { it.primaryContact } ?: contacts.firstOrNull()
    val contactRef = primary?.let { "${it.name} (${it.relationship}, ${it.phoneNumber})" }
        ?: "my saved trusted contact or 988"
    val companionName = userProfile?.aiName?.trim()?.ifBlank { "Harbor" } ?: "Harbor"

    val rawWarning = userProfile?.safetyWarningSigns?.trim().orEmpty()
    val rawCalming = userProfile?.safetyCalmingSteps?.trim().orEmpty()
    val rawDistractions = userProfile?.safetyDistractions?.trim().orEmpty()
    val rawEnvironment = userProfile?.safetyEnvironmentReminders?.trim().orEmpty()

    return ResolvedSafetyPlan(
        warningSigns = if (rawWarning.isNotBlank()) {
            ResolvedSafetyPlanField(rawWarning, isPrefilled = false)
        } else {
            ResolvedSafetyPlanField(
                "Disrupted sleep, tight chest, pulling away from messages, or feeling overwhelmed.",
                isPrefilled = true
            )
        },
        calmingSteps = if (rawCalming.isNotBlank()) {
            ResolvedSafetyPlanField(rawCalming, isPrefilled = false)
        } else {
            ResolvedSafetyPlanField(
                "Start a 60-second Box Breathing reset in $companionName, splash cool water on wrists, and focus on 5 steady objects nearby.",
                isPrefilled = true
            )
        },
        distractions = if (rawDistractions.isNotBlank()) {
            ResolvedSafetyPlanField(rawDistractions, isPrefilled = false)
        } else {
            ResolvedSafetyPlanField(
                "Reach out to $contactRef for a low-pressure check-in, step outside for fresh air, or listen to calming audio.",
                isPrefilled = true
            )
        },
        environmentReminders = if (rawEnvironment.isNotBlank()) {
            ResolvedSafetyPlanField(rawEnvironment, isPrefilled = false)
        } else {
            ResolvedSafetyPlanField(
                "Keep phone charged with 988 and $contactRef on favorites, dim harsh lights, and step away from stressful feeds.",
                isPrefilled = true
            )
        }
    )
}

@Composable
fun PersonalSafetyPlanCard(
    userProfile: UserProfile?,
    onEditClick: () -> Unit,
    contacts: List<EmergencyContact> = emptyList(),
    isReadOnlyPreview: Boolean = false,
    compact: Boolean = false
) {
    val resolved = remember(userProfile, contacts) {
        resolvePrefilledSafetyPlan(userProfile, contacts)
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("personal_safety_plan_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.safety_plan_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!compact) {
                            Text(
                                text = stringResource(R.string.safety_plan_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = onEditClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_safety_plan_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isReadOnlyPreview) "Locked" else "Edit")
                }
            }

            // Gentle calm-time prompt so users personalize while calm & never face a blank modal
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("safety_plan_calm_prompt_banner"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.safety_plan_calm_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            SafetyPlanSectionBlock(
                icon = Icons.Filled.WarningAmber,
                title = stringResource(R.string.safety_plan_warning_signs_label),
                content = resolved.warningSigns.text,
                isPrefilled = resolved.warningSigns.isPrefilled
            )
            SafetyPlanSectionBlock(
                icon = Icons.Filled.SelfImprovement,
                title = stringResource(R.string.safety_plan_calming_steps_label),
                content = resolved.calmingSteps.text,
                isPrefilled = resolved.calmingSteps.isPrefilled
            )
            SafetyPlanSectionBlock(
                icon = Icons.Filled.Place,
                title = stringResource(R.string.safety_plan_distractions_label),
                content = resolved.distractions.text,
                isPrefilled = resolved.distractions.isPrefilled
            )
            SafetyPlanSectionBlock(
                icon = Icons.Filled.Home,
                title = stringResource(R.string.safety_plan_environment_label),
                content = resolved.environmentReminders.text,
                isPrefilled = resolved.environmentReminders.isPrefilled
            )
        }
    }
}

@Composable
private fun SafetyPlanSectionBlock(
    icon: ImageVector,
    title: String,
    content: String,
    isPrefilled: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isPrefilled) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Pre-filled",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EditSafetyPlanDialog(
    userProfile: UserProfile?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
    contacts: List<EmergencyContact> = emptyList()
) {
    val resolved = remember(userProfile, contacts) {
        resolvePrefilledSafetyPlan(userProfile, contacts)
    }
    var warningSigns by remember(resolved) { mutableStateOf(resolved.warningSigns.text) }
    var calmingSteps by remember(resolved) { mutableStateOf(resolved.calmingSteps.text) }
    var distractions by remember(resolved) { mutableStateOf(resolved.distractions.text) }
    var environmentReminders by remember(resolved) { mutableStateOf(resolved.environmentReminders.text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Favorite, contentDescription = null) },
        title = { Text(stringResource(R.string.safety_plan_edit_cta)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = warningSigns,
                    onValueChange = { if (it.length <= 1000) warningSigns = it },
                    label = { Text(stringResource(R.string.safety_plan_warning_signs_label)) },
                    placeholder = { Text(stringResource(R.string.safety_plan_warning_signs_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safety_warning_signs_input")
                )
                OutlinedTextField(
                    value = calmingSteps,
                    onValueChange = { if (it.length <= 1000) calmingSteps = it },
                    label = { Text(stringResource(R.string.safety_plan_calming_steps_label)) },
                    placeholder = { Text(stringResource(R.string.safety_plan_calming_steps_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safety_calming_steps_input")
                )
                OutlinedTextField(
                    value = distractions,
                    onValueChange = { if (it.length <= 1000) distractions = it },
                    label = { Text(stringResource(R.string.safety_plan_distractions_label)) },
                    placeholder = { Text(stringResource(R.string.safety_plan_distractions_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safety_distractions_input")
                )
                OutlinedTextField(
                    value = environmentReminders,
                    onValueChange = { if (it.length <= 1000) environmentReminders = it },
                    label = { Text(stringResource(R.string.safety_plan_environment_label)) },
                    placeholder = { Text(stringResource(R.string.safety_plan_environment_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safety_environment_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        warningSigns.trim(),
                        calmingSteps.trim(),
                        distractions.trim(),
                        environmentReminders.trim()
                    )
                },
                modifier = Modifier.testTag("save_safety_plan_button")
            ) {
                Text("Save Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
