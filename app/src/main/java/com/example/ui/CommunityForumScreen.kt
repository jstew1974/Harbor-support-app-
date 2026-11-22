package com.example.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.HarborRepository
import com.example.model.CommunityPost
import com.example.model.CommunityReply
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CommunityForumScreen(
    currentUserId: String,
    profileState: UiState<UserProfile?>,
    postsState: UiState<List<CommunityPost>>,
    onUpdatePrivacy: (alias: String, readOnly: Boolean, hideTw: Boolean, journalLock: Boolean, blocked: List<String>) -> Unit,
    onCreatePost: (title: String, body: String, category: String, contentWarning: String, visibility: String) -> Unit,
    onToggleSupport: (String) -> Unit,
    onObserveReplies: (String) -> Flow<List<CommunityReply>>,
    onAddReply: (postId: String, body: String) -> Unit,
    onDeletePost: (String) -> Unit,
    onBlockAlias: (String) -> Unit,
    onReportPost: (postId: String, reason: String) -> Unit,
    isReadOnlyPreview: Boolean = false,
    onReadOnlyBlocked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val hideTriggerWarnings = profile?.hideTriggerWarnings ?: true
    val isReadOnly = profile?.forumReadOnly ?: false
    val blockedAliases = profile?.blockedAliases.orEmpty()
    val currentAlias = profile?.communityAlias ?: "QuietHarbor"

    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showComposerDialog by remember { mutableStateOf(false) }
    var selectedPostForReplies by remember { mutableStateOf<CommunityPost?>(null) }
    var postToReport by remember { mutableStateOf<CommunityPost?>(null) }
    var revealedWarningPostIds by remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!isReadOnly) {
                FloatingActionButton(
                    onClick = {
                        if (isReadOnlyPreview) onReadOnlyBlocked() else showComposerDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("new_community_post_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Share anonymously")
                }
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
                        Text("Peer Support Forum", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = when {
                                isReadOnlyPreview -> "Read-only partner preview • Alias: $currentAlias"
                                isReadOnly -> "Read-only privacy mode active"
                                else -> "Anonymous alias: $currentAlias"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (isReadOnlyPreview) onReadOnlyBlocked() else showPrivacyDialog = true
                        },
                        modifier = Modifier.testTag("community_privacy_button")
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Privacy")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                    }
                    items(HarborRepository.ALLOWED_FORUM_CATEGORIES) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) }
                        )
                    }
                }

                when (postsState) {
                    is UiState.Loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }

                    is UiState.Error -> Text(
                        text = postsState.message,
                        color = MaterialTheme.colorScheme.error
                    )

                    is UiState.Success -> {
                        val visiblePosts = remember(postsState.data, selectedCategory, blockedAliases) {
                            postsState.data.filter { post ->
                                (selectedCategory == null || post.category == selectedCategory) &&
                                    post.authorAlias !in blockedAliases
                            }
                        }

                        if (visiblePosts.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PrivacyTip,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No community posts in this view", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Your identity is always shielded behind your anonymous alias ($currentAlias).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(visiblePosts, key = { it.id }) { post ->
                                    val isMasked = hideTriggerWarnings &&
                                        post.contentWarning.isNotBlank() &&
                                        post.id !in revealedWarningPostIds
                                    CommunityPostCard(
                                        post = post,
                                        isOwner = post.authorId == currentUserId,
                                        isMaskedByWarning = isMasked,
                                        onReveal = { revealedWarningPostIds = revealedWarningPostIds + post.id },
                                        onToggleSupport = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else onToggleSupport(post.id)
                                        },
                                        onOpenReplies = { selectedPostForReplies = post },
                                        onDelete = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else onDeletePost(post.id)
                                        },
                                        onBlockAlias = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else onBlockAlias(post.authorAlias)
                                        },
                                        onReport = {
                                            if (isReadOnlyPreview) onReadOnlyBlocked() else postToReport = post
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

    if (showPrivacyDialog && profile != null) {
        PrivacyControlsDialog(
            profile = profile,
            onDismiss = { showPrivacyDialog = false },
            onSave = { alias, readOnly, hideTw, journalLock, blocked ->
                onUpdatePrivacy(alias, readOnly, hideTw, journalLock, blocked)
                showPrivacyDialog = false
            }
        )
    }

    if (showComposerDialog) {
        CreateCommunityPostDialog(
            alias = currentAlias,
            onDismiss = { showComposerDialog = false },
            onSubmit = { title, body, category, cw, visibility ->
                onCreatePost(title, body, category, cw, visibility)
                showComposerDialog = false
            }
        )
    }

    selectedPostForReplies?.let { post ->
        RepliesDialog(
            post = post,
            isReadOnly = isReadOnly || isReadOnlyPreview,
            repliesFlow = onObserveReplies(post.id),
            onDismiss = { selectedPostForReplies = null },
            onSendReply = { body ->
                if (isReadOnlyPreview) onReadOnlyBlocked() else onAddReply(post.id, body)
            }
        )
    }

    postToReport?.let { post ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { postToReport = null },
            title = { Text("Report Post for Safety Review") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Reason (e.g. harmful content, spam, PII)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportPost(post.id, reason)
                        postToReport = null
                    },
                    enabled = reason.trim().length >= 3
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { postToReport = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    isOwner: Boolean,
    isMaskedByWarning: Boolean,
    onReveal: () -> Unit,
    onToggleSupport: () -> Unit,
    onOpenReplies: () -> Unit,
    onDelete: () -> Unit,
    onBlockAlias: () -> Unit,
    onReport: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()) }
    val dateText = post.createdAt?.toDate()?.let { formatter.format(it) } ?: "Just now"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
                    Text(
                        text = "${post.authorAlias} • ${post.category}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (isOwner) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete your post")
                        }
                    } else {
                        IconButton(onClick = onBlockAlias) {
                            Icon(Icons.Filled.Block, contentDescription = "Mute ${post.authorAlias}")
                        }
                        IconButton(onClick = onReport) {
                            Icon(Icons.Filled.Flag, contentDescription = "Report post")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = post.title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))

            if (isMaskedByWarning) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Content Notice: ${post.contentWarning}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(onClick = onReveal) {
                            Text("Tap to Read")
                        }
                    }
                }
            } else {
                if (post.contentWarning.isNotBlank()) {
                    Text(
                        text = "CW: ${post.contentWarning}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(text = post.body, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onToggleSupport) {
                    Icon(Icons.Filled.Favorite, contentDescription = "Send empathy", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Support (${post.supportCount})")
                }
                TextButton(onClick = onOpenReplies) {
                    Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "View replies", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Replies (${post.replyCount})")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacyControlsDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (alias: String, readOnly: Boolean, hideTw: Boolean, journalLock: Boolean, blocked: List<String>) -> Unit
) {
    var alias by remember { mutableStateOf(profile.communityAlias) }
    var readOnly by remember { mutableStateOf(profile.forumReadOnly) }
    var hideTw by remember { mutableStateOf(profile.hideTriggerWarnings) }
    var journalLock by remember { mutableStateOf(profile.journalLockEnabled) }
    var blocked by remember { mutableStateOf(profile.blockedAliases) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Strict Privacy Controls") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it.take(30) },
                    label = { Text("Anonymous Community Alias") },
                    singleLine = true,
                    supportingText = { Text("Your real name and email are never shared.") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = { alias = HarborRepository.generateAnonymousAlias() },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Generate new random alias")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Read-Only Forum Mode", style = MaterialTheme.typography.bodyMedium)
                        Text("Hide posting/reply buttons while browsing", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = readOnly, onCheckedChange = { readOnly = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Collapse Trigger Warnings", style = MaterialTheme.typography.bodyMedium)
                        Text("Require tap-to-reveal on sensitive posts", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = hideTw, onCheckedChange = { hideTw = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Biometric Lock (Journal & Mood)", style = MaterialTheme.typography.bodyMedium)
                        Text("Require fingerprint or face unlock for Journal & Mood Tracking", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = journalLock, onCheckedChange = { journalLock = it })
                }
                if (blocked.isNotEmpty()) {
                    Text("Muted Aliases (${blocked.size})", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        blocked.forEach { muted ->
                            FilterChip(
                                selected = true,
                                onClick = { blocked = blocked - muted },
                                label = { Text("$muted ×") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(alias, readOnly, hideTw, journalLock, blocked) },
                enabled = alias.trim().length >= 3
            ) { Text("Save Controls") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCommunityPostDialog(
    alias: String,
    onDismiss: () -> Unit,
    onSubmit: (title: String, body: String, category: String, cw: String, visibility: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HarborRepository.ALLOWED_FORUM_CATEGORIES.first()) }
    var contentWarning by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Anonymously") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Posting as $alias (avoid sharing names, phone numbers, or addresses).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HarborRepository.ALLOWED_FORUM_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(2000) },
                    label = { Text("Message") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contentWarning,
                    onValueChange = { contentWarning = it.take(100) },
                    label = { Text("Optional Content Warning (e.g. panic attack)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, body, category, contentWarning, "COMMUNITY") },
                enabled = title.trim().length >= 3 && body.trim().length >= 5
            ) { Text("Post") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RepliesDialog(
    post: CommunityPost,
    isReadOnly: Boolean,
    repliesFlow: Flow<List<CommunityReply>>,
    onDismiss: () -> Unit,
    onSendReply: (String) -> Unit
) {
    val replies by repliesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var replyText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(post.title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(post.body, style = MaterialTheme.typography.bodySmall)
                Text("Supportive Replies (${replies.size})", style = MaterialTheme.typography.labelLarge)
                if (replies.isEmpty()) {
                    Text(
                        "Be the first to send a kind word.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        replies.take(10).forEach { reply ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        reply.authorAlias,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(reply.body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (!isReadOnly) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it.take(1000) },
                        label = { Text("Write a gentle reply...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (!isReadOnly) {
                Button(
                    onClick = {
                        onSendReply(replyText)
                        replyText = ""
                    },
                    enabled = replyText.trim().length >= 2
                ) { Text("Send Reply") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
