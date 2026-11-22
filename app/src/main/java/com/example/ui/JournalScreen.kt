package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.BuiltInCopingResources
import com.example.model.AiCompanionContext
import com.example.model.JournalEntry
import com.example.model.StructuredJournalPrompt
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun JournalScreen(
    entriesState: UiState<List<JournalEntry>>,
    aiContext: AiCompanionContext,
    isGeneratingPrompt: Boolean,
    promptStatusHint: String?,
    generatedPrompt: StructuredJournalPrompt?,
    promptError: String?,
    lockEnabled: Boolean,
    isUnlocked: Boolean,
    onUnlockChanged: (Boolean) -> Unit,
    onGenerateAiPrompt: () -> Unit,
    onClearPromptState: () -> Unit,
    onOpenCopingSkill: (String) -> Unit,
    onAddEntry: (title: String, body: String, moodTag: String, gratitude: String, promptUsed: String, promptCategory: String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showComposer by remember { mutableStateOf(false) }

    if (lockEnabled && !isUnlocked) {
        BiometricPrivacyGate(
            screenKey = "private_journal",
            title = stringResource(R.string.biometric_journal_title),
            subtitle = stringResource(R.string.biometric_journal_subtitle),
            promptDescription = "Confirm your identity to unlock your private Harbor journal entries.",
            unlockButtonTestTag = "unlock_journal_button",
            onUnlocked = { onUnlockChanged(true) },
            modifier = modifier
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (isReadOnlyPreview) onReadOnlyBlocked() else showComposer = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_journal_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New journal entry")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private Journal",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Protected reflections • Only visible to you",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (lockEnabled) {
                        OutlinedButton(
                            onClick = {
                                if (isReadOnlyPreview) onReadOnlyBlocked() else onUnlockChanged(false)
                            },
                            modifier = Modifier.testTag("lock_journal_button")
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search private entries...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                when (entriesState) {
                    is UiState.Loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }

                    is UiState.Error -> Text(
                        text = entriesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    is UiState.Success -> {
                        val filtered = remember(entriesState.data, searchQuery) {
                            val q = searchQuery.trim().lowercase()
                            if (q.isBlank()) entriesState.data
                            else entriesState.data.filter {
                                it.title.lowercase().contains(q) ||
                                    it.body.lowercase().contains(q) ||
                                    it.gratitude.lowercase().contains(q) ||
                                    it.promptCategory.lowercase().contains(q)
                            }
                        }

                        if (filtered.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_calm_sanctuary),
                                    contentDescription = "Open journal and tea cup",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(170.dp)
                                        .clip(MaterialTheme.shapes.large)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "Your safe writing space awaits" else "No matching entries",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap + to capture thoughts, gratitude, or guided reflections.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { entry ->
                                    JournalCard(
                                        entry = entry,
                                        onDelete = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else onDeleteEntry(entry.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        JournalComposerDialog(
            aiContext = aiContext,
            isGeneratingPrompt = isGeneratingPrompt,
            promptStatusHint = promptStatusHint,
            generatedPrompt = generatedPrompt,
            promptError = promptError,
            onGenerateAiPrompt = onGenerateAiPrompt,
            onOpenCopingSkill = { copingTag ->
                onClearPromptState()
                showComposer = false
                onOpenCopingSkill(copingTag)
            },
            onDismiss = {
                onClearPromptState()
                showComposer = false
            },
            onSave = { title, body, moodTag, gratitude, prompt, category ->
                onAddEntry(title, body, moodTag, gratitude, prompt, category)
                onClearPromptState()
                showComposer = false
            }
        )
    }
}

@Composable
private fun PromptCategoryBadge(
    category: String,
    modifier: Modifier = Modifier
) {
    val (containerColor, contentColor) = when (category) {
        "Self-Compassion" ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "Grounding & Calm" ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "Gratitude & Wins" ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        "Actionable Next Step" ->
            MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
        else ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun JournalCard(entry: JournalEntry, onDelete: () -> Unit) {
    val formatter = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()) }
    val dateText = entry.createdAt?.toDate()?.let { formatter.format(it) } ?: "Just now"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = dateText + if (entry.moodTag.isNotBlank()) " • ${entry.moodTag}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete journal entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (entry.promptCategory.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                PromptCategoryBadge(
                    category = entry.promptCategory,
                    modifier = Modifier.testTag("journal_card_category_${entry.id}")
                )
            }
            if (entry.promptUsed.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Prompt: ${entry.promptUsed}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.gratitude.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Gratitude: ${entry.gratitude}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalComposerDialog(
    aiContext: AiCompanionContext,
    isGeneratingPrompt: Boolean,
    promptStatusHint: String?,
    generatedPrompt: StructuredJournalPrompt?,
    promptError: String?,
    onGenerateAiPrompt: () -> Unit,
    onOpenCopingSkill: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, moodTag: String, gratitude: String, promptUsed: String, promptCategory: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var gratitude by remember { mutableStateOf("") }
    var selectedMoodTag by remember { mutableStateOf("Steady") }
    var activePrompt by remember { mutableStateOf<StructuredJournalPrompt?>(null) }
    var starterInserted by remember { mutableStateOf(false) }

    LaunchedEffect(generatedPrompt) {
        if (generatedPrompt != null) {
            activePrompt = generatedPrompt
            starterInserted = false
            if (title.isBlank()) title = generatedPrompt.category
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Private Entry") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Synced mood: ${aiContext.currentMood} • ${aiContext.aiName} (${aiContext.interactionStyle.headline})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = onGenerateAiPrompt,
                    enabled = !isGeneratingPrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_ai_journal_prompt_button")
                ) {
                    if (isGeneratingPrompt) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(promptStatusHint ?: "Crafting a tailored prompt...")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.journal_ai_prompt_cta))
                    }
                }

                TextButton(
                    onClick = {
                        val builtIn = BuiltInCopingResources.structuredJournalPrompts.random()
                        activePrompt = builtIn
                        starterInserted = false
                        if (title.isBlank()) title = builtIn.category
                    },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.testTag("builtin_journal_prompt_button")
                ) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_builtin_prompt_cta))
                }

                if (promptError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = promptError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onGenerateAiPrompt,
                                enabled = !isGeneratingPrompt,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("journal_prompt_retry_button")
                            ) {
                                Text(stringResource(R.string.ai_retry_button))
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = activePrompt != null) {
                    activePrompt?.let { prompt ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("selected_journal_prompt_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PromptCategoryBadge(
                                    category = prompt.category,
                                    modifier = Modifier.testTag("prompt_card_category_badge")
                                )

                                Text(
                                    text = prompt.promptText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                if (prompt.gentleStarter.isNotBlank()) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Gentle starter: \"${prompt.gentleStarter}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                val prefix = prompt.gentleStarter.trimEnd()
                                                body = if (body.isBlank()) {
                                                    "$prefix "
                                                } else {
                                                    "${body.trimEnd()}\n\n$prefix "
                                                }.take(10000)
                                                starterInserted = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("insert_gentle_starter_button")
                                        ) {
                                            Icon(
                                                imageVector = if (starterInserted) Icons.Filled.Check else Icons.Filled.EditNote,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                stringResource(
                                                    if (starterInserted) R.string.journal_starter_inserted
                                                    else R.string.journal_insert_starter
                                                )
                                            )
                                        }
                                    }
                                }

                                if (prompt.recommendedCopingTag.isNotBlank()) {
                                    AssistChip(
                                        onClick = { onOpenCopingSkill(prompt.recommendedCopingTag) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Spa,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                "${stringResource(R.string.journal_try_coping_prefix)} ${prompt.recommendedCopingTag}"
                                            )
                                        },
                                        modifier = Modifier.testTag("recommended_coping_tag_chip")
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(10000) },
                    label = { Text("Write freely...") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_body_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Struggling", "Anxious", "Steady", "Hopeful", "Peaceful").forEach { tag ->
                        FilterChip(
                            selected = selectedMoodTag == tag,
                            onClick = { selectedMoodTag = tag },
                            label = { Text(tag) }
                        )
                    }
                }
                OutlinedTextField(
                    value = gratitude,
                    onValueChange = { gratitude = it.take(500) },
                    label = { Text("One small thing I'm grateful for (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        body,
                        selectedMoodTag,
                        gratitude,
                        activePrompt?.promptText.orEmpty(),
                        activePrompt?.category.orEmpty()
                    )
                },
                enabled = title.isNotBlank() && body.isNotBlank(),
                modifier = Modifier.testTag("save_journal_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
