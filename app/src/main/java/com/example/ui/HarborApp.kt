package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.net.Uri
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.model.CopingSkillFilterMapper
import com.example.core.ReviewModeConfig
import com.example.core.UiState
import com.example.core.authStateFlow
import com.example.core.signOut
import com.example.data.AiSupportRepository
import com.example.data.HarborRepository
import com.example.data.LocalReviewHarborRepository
import com.example.ui.theme.CrisisCoral
import com.example.ui.theme.CrisisCoralContainer
import com.example.ui.theme.OnCrisisCoralContainer
import com.example.viewmodel.HarborViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

object HarborRoutes {
    const val HOME = "home"
    const val JOURNAL = "journal"
    const val MEDICATIONS = "medications"
    const val CARE = "care"
    const val COMMUNITY = "community"
    const val AI_CHAT = "ai_chat"
    const val COPING = "coping"
    const val COPING_ROUTE_PATTERN = "coping?category={category}"
    const val REPORTS = "reports"
    const val EMERGENCY = "emergency"
    const val PROFILE = "profile"
    const val CLINICAL_CHECKINS = "clinical_checkins"

    fun copingRoute(category: String? = null): String {
        val resolved = CopingSkillFilterMapper.resolveToolkitCategory(category)
        return if (resolved == CopingSkillFilterMapper.FILTER_ALL) {
            COPING
        } else {
            "$COPING?category=${Uri.encode(resolved)}"
        }
    }
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(HarborRoutes.HOME, "Today", Icons.Filled.Home, Icons.Outlined.Home, "nav_today"),
    TopDestination(HarborRoutes.JOURNAL, "Journal", Icons.Filled.Book, Icons.Outlined.Book, "nav_journal"),
    TopDestination(HarborRoutes.MEDICATIONS, "Meds", Icons.Filled.Medication, Icons.Outlined.Medication, "nav_meds"),
    TopDestination(HarborRoutes.CARE, "Care", Icons.Filled.Spa, Icons.Outlined.Spa, "nav_care"),
    TopDestination(HarborRoutes.COMMUNITY, "Community", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community")
)

@Composable
fun AppNavigation(
    initialTab: String? = null,
    auth: FirebaseAuth? = null
) {
    var hasLaunchedPartnerDemo by rememberSaveable { mutableStateOf(false) }

    if (ReviewModeConfig.PARTNER_READ_ONLY_MODE) {
        if (!hasLaunchedPartnerDemo) {
            PartnerLandingScreen(
                onLaunchDemo = { hasLaunchedPartnerDemo = true }
            )
        } else {
            key("partner_preview_${ReviewModeConfig.REVIEW_USER_ID}") {
                HarborAuthenticatedShell(
                    currentUserId = ReviewModeConfig.REVIEW_USER_ID,
                    initialTab = initialTab,
                    isReviewMode = true,
                    isReadOnlyPreview = true,
                    onExitReviewMode = { hasLaunchedPartnerDemo = false }
                )
            }
        }
        return
    }

    val resolvedAuth = remember(auth) { auth ?: Firebase.auth }
    val authStateFlow = remember(resolvedAuth) { resolvedAuth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(
        initialValue = resolvedAuth.currentUser
    )
    var isReviewMode by rememberSaveable { mutableStateOf(false) }

    val user = currentUser
    when {
        user != null -> {
            key("auth_${user.uid}") {
                HarborAuthenticatedShell(
                    currentUserId = user.uid,
                    initialTab = initialTab,
                    isReviewMode = false,
                    isReadOnlyPreview = false,
                    onExitReviewMode = {}
                )
            }
        }
        ReviewModeConfig.ALLOW_REVIEW_BYPASS && isReviewMode -> {
            key("review_${ReviewModeConfig.REVIEW_USER_ID}") {
                HarborAuthenticatedShell(
                    currentUserId = ReviewModeConfig.REVIEW_USER_ID,
                    initialTab = initialTab,
                    isReviewMode = true,
                    isReadOnlyPreview = false,
                    onExitReviewMode = { isReviewMode = false }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = { isReviewMode = false },
                onEnterReviewMode = {
                    if (ReviewModeConfig.ALLOW_REVIEW_BYPASS) {
                        isReviewMode = true
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HarborAuthenticatedShell(
    currentUserId: String,
    initialTab: String?,
    isReviewMode: Boolean,
    isReadOnlyPreview: Boolean,
    onExitReviewMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context, isReviewMode) {
        if (isReviewMode) null else CredentialManager.create(context)
    }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: HarborViewModel = viewModel(
        key = "${if (isReadOnlyPreview) "partner_ro" else if (isReviewMode) "review" else "live"}_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val dataStore = if (isReviewMode) {
                    LocalReviewHarborRepository()
                } else {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    HarborRepository(db)
                }
                HarborViewModel(
                    repository = dataStore,
                    aiRepository = AiSupportRepository(),
                    currentUserId = currentUserId,
                    startUnlockedForReview = isReviewMode,
                    isReadOnlyPreview = isReadOnlyPreview
                )
            }
        }
    )

    LaunchedEffect(viewModel) {
        viewModel.statusMessages.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            withTimeoutOrNull(2500L) {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short
                )
            }
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    val navController = rememberNavController()

    LaunchedEffect(initialTab) {
        if (initialTab == HarborRoutes.MEDICATIONS) {
            navController.navigate(HarborRoutes.MEDICATIONS) {
                launchSingleTop = true
            }
        }
    }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val moodsState by viewModel.moodEntries.collectAsStateWithLifecycle()
    val journalState by viewModel.journalEntries.collectAsStateWithLifecycle()
    val medsState by viewModel.medications.collectAsStateWithLifecycle()
    val doseLogsState by viewModel.doseLogs.collectAsStateWithLifecycle()
    val contactsState by viewModel.emergencyContacts.collectAsStateWithLifecycle()
    val copingFavoritesState by viewModel.copingFavorites.collectAsStateWithLifecycle()
    val copingSessionsState by viewModel.copingSessions.collectAsStateWithLifecycle()
    val clinicalAssessmentsState by viewModel.clinicalAssessments.collectAsStateWithLifecycle()
    val communityPostsState by viewModel.communityPosts.collectAsStateWithLifecycle()

    val aiCompanionContext by viewModel.aiCompanionContext.collectAsStateWithLifecycle()
    val activeAiModelLabel by viewModel.activeAiModelLabel.collectAsStateWithLifecycle()
    val aiStatusHint by viewModel.aiStatusHint.collectAsStateWithLifecycle()
    val lastFailedAiMessage by viewModel.lastFailedAiMessage.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAiStreaming by viewModel.isAiStreaming.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val isGeneratingJournalPrompt by viewModel.isGeneratingJournalPrompt.collectAsStateWithLifecycle()
    val journalPromptStatusHint by viewModel.journalPromptStatusHint.collectAsStateWithLifecycle()
    val generatedJournalPrompt by viewModel.generatedJournalPrompt.collectAsStateWithLifecycle()
    val journalPromptError by viewModel.journalPromptError.collectAsStateWithLifecycle()
    val isGeneratingClinicalReport by viewModel.isGeneratingClinicalReport.collectAsStateWithLifecycle()
    val clinicalReportStatusHint by viewModel.clinicalReportStatusHint.collectAsStateWithLifecycle()
    val structuredClinicalReport by viewModel.structuredClinicalReport.collectAsStateWithLifecycle()
    val clinicalReportError by viewModel.clinicalReportError.collectAsStateWithLifecycle()
    val journalUnlocked by viewModel.journalUnlocked.collectAsStateWithLifecycle()
    val moodUnlocked by viewModel.moodUnlocked.collectAsStateWithLifecycle()
    val showSafetyPathway by viewModel.showSafetyPathway.collectAsStateWithLifecycle()
    val safetyPathwayTrigger by viewModel.safetyPathwayTrigger.collectAsStateWithLifecycle()
    val biometricLockEnabled = (profileState as? UiState.Success)?.data?.journalLockEnabled ?: true

    // Automatically re-lock sensitive Mood Tracking & Journal screens when app moves to background
    // (disabled during Review Mode so switching apps to preview PDFs doesn't interrupt the walkthrough;
    // users can still tap the Lock button anytime to test biometric unlock).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, isReviewMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (!isReviewMode && event == Lifecycle.Event.ON_STOP) {
                viewModel.lockAllSensitiveScreens()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val showTopChrome = currentRoute in topDestinations.map { it.route }

    fun navigateTop(route: String) {
        snackbarHostState.currentSnackbarData?.dismiss()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (showTopChrome) {
                    TopAppBar(
                        title = { Text("Harbor", style = MaterialTheme.typography.titleLarge) },
                        actions = {
                            FilledTonalButton(
                                onClick = { navController.navigate(HarborRoutes.EMERGENCY) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = CrisisCoralContainer,
                                    contentColor = OnCrisisCoralContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("sos_top_button")
                            ) {
                                Icon(
                                    Icons.Filled.Emergency,
                                    contentDescription = "Emergency SOS",
                                    tint = CrisisCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SOS", style = MaterialTheme.typography.labelLarge)
                            }
                            if (!isReadOnlyPreview) {
                                IconButton(
                                    onClick = {
                                        if (isReviewMode) {
                                            onExitReviewMode()
                                        } else {
                                            credentialManager?.let { signOut(it, scope) }
                                        }
                                    },
                                    modifier = Modifier.testTag("sign_out_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = if (isReviewMode) "Exit review mode" else "Sign out"
                                    )
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (showTopChrome && !useRail) {
                    NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        topDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isReviewMode && showTopChrome) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (isReadOnlyPreview) "partner_preview_banner" else "review_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isReadOnlyPreview) Icons.Outlined.Lock else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (isReadOnlyPreview) R.string.partner_preview_banner
                                        else R.string.review_mode_banner
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (isReadOnlyPreview) {
                                TextButton(
                                    onClick = onExitReviewMode,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("partner_preview_overview_button")
                                ) {
                                    Text(stringResource(R.string.partner_preview_overview))
                                }
                            } else {
                                TextButton(
                                    onClick = onExitReviewMode,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("exit_review_mode_button")
                                ) {
                                    Text(stringResource(R.string.review_mode_exit))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (showTopChrome && useRail) {
                        NavigationRail {
                            topDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTop(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HarborRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                    composable(HarborRoutes.HOME) {
                        HomeDashboardScreen(
                            moodsState = moodsState,
                            medicationsState = medsState,
                            doseLogsState = doseLogsState,
                            lockEnabled = biometricLockEnabled,
                            isUnlocked = moodUnlocked,
                            onUnlockChanged = viewModel::setMoodUnlocked,
                            onLogMood = viewModel::logMood,
                            onDeleteMood = viewModel::deleteMood,
                            onLogDose = { med, status -> viewModel.logMedicationDose(med, status) },
                            onOpenAiSupport = { navController.navigate(HarborRoutes.AI_CHAT) },
                            onOpenCoping = { navController.navigate(HarborRoutes.COPING) },
                            onOpenReports = { navController.navigate(HarborRoutes.REPORTS) },
                            onOpenMedications = { navigateTop(HarborRoutes.MEDICATIONS) },
                            onOpenSafetyPathway = { viewModel.openSafetyPathway("checkin") },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.JOURNAL) {
                        JournalScreen(
                            entriesState = journalState,
                            aiContext = aiCompanionContext,
                            isGeneratingPrompt = isGeneratingJournalPrompt,
                            promptStatusHint = journalPromptStatusHint,
                            generatedPrompt = generatedJournalPrompt,
                            promptError = journalPromptError,
                            lockEnabled = biometricLockEnabled,
                            isUnlocked = journalUnlocked,
                            onUnlockChanged = viewModel::setJournalUnlocked,
                            onGenerateAiPrompt = viewModel::generateAiJournalPrompt,
                            onClearPromptState = viewModel::clearGeneratedJournalPrompt,
                            onOpenCopingSkill = { copingTag ->
                                navController.navigate(HarborRoutes.copingRoute(copingTag))
                            },
                            onAddEntry = viewModel::addJournalEntry,
                            onDeleteEntry = viewModel::deleteJournalEntry,
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.MEDICATIONS) {
                        MedicationsScreen(
                            medicationsState = medsState,
                            doseLogsState = doseLogsState,
                            onAddMedication = { name, dosage, hr, min, freq, instr ->
                                viewModel.addMedication(context, name, dosage, hr, min, freq, instr)
                            },
                            onToggleActive = { med, active ->
                                viewModel.toggleMedicationActive(context, med, active)
                            },
                            onDeleteMedication = { id ->
                                viewModel.deleteMedication(context, id)
                            },
                            onTestReminder = { med ->
                                viewModel.sendTestMedicationNotification(context, med)
                            },
                            onLogDose = viewModel::logMedicationDose,
                            onDeleteDoseLog = viewModel::deleteDoseLog,
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.CARE) {
                        CareHubScreen(
                            onOpenProfile = { navController.navigate(HarborRoutes.PROFILE) },
                            onOpenClinicalCheckIns = { navController.navigate(HarborRoutes.CLINICAL_CHECKINS) },
                            onOpenAiSupport = { navController.navigate(HarborRoutes.AI_CHAT) },
                            onOpenCoping = { navController.navigate(HarborRoutes.COPING) },
                            onOpenReports = { navController.navigate(HarborRoutes.REPORTS) },
                            onOpenEmergency = { navController.navigate(HarborRoutes.EMERGENCY) },
                            clinicalAssessments = (clinicalAssessmentsState as? UiState.Success)?.data.orEmpty()
                        )
                    }

                    composable(HarborRoutes.COMMUNITY) {
                        CommunityForumScreen(
                            currentUserId = currentUserId,
                            profileState = profileState,
                            postsState = communityPostsState,
                            onUpdatePrivacy = viewModel::updatePrivacySettings,
                            onCreatePost = viewModel::createCommunityPost,
                            onToggleSupport = viewModel::toggleSupport,
                            onObserveReplies = viewModel::observePostReplies,
                            onAddReply = viewModel::addReply,
                            onDeletePost = viewModel::deleteCommunityPost,
                            onBlockAlias = viewModel::blockAlias,
                            onReportPost = viewModel::reportCommunityPost,
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.AI_CHAT) {
                        AiSupportChatScreen(
                            aiContext = aiCompanionContext,
                            activeModelLabel = activeAiModelLabel,
                            statusHint = aiStatusHint,
                            messages = chatMessages,
                            isStreaming = isAiStreaming,
                            errorMessage = aiError,
                            canRetry = lastFailedAiMessage != null,
                            onSendMessage = viewModel::sendAiMessage,
                            onRetryLastMessage = viewModel::retryLastAiMessage,
                            onResetChat = viewModel::resetAiChat,
                            onUpdateAiPreferences = viewModel::updateAiPreferences,
                            onOpenEmergencyContacts = { navController.navigate(HarborRoutes.EMERGENCY) },
                            onNavigateBack = { navController.popBackStack() },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(
                        route = HarborRoutes.COPING_ROUTE_PATTERN,
                        arguments = listOf(
                            navArgument("category") {
                                type = NavType.StringType
                                defaultValue = CopingSkillFilterMapper.FILTER_ALL
                            }
                        )
                    ) { backStackEntry ->
                        val categoryArg = backStackEntry.arguments?.getString("category")
                            ?: CopingSkillFilterMapper.FILTER_ALL
                        CopingToolkitScreen(
                            favoritesState = copingFavoritesState,
                            onSaveCustomStrategy = viewModel::saveCopingStrategy,
                            onDeleteCustomStrategy = viewModel::deleteCopingStrategy,
                            onLogCopingSession = { id, title, category, durationMin ->
                                viewModel.logCopingSession(
                                    strategyId = id,
                                    strategyTitle = title,
                                    category = category,
                                    durationMinutes = durationMin
                                )
                            },
                            onNavigateBack = { navController.popBackStack() },
                            initialCategoryFilter = categoryArg,
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.EMERGENCY) {
                        EmergencyContactsScreen(
                            contactsState = contactsState,
                            userProfile = (profileState as? UiState.Success)?.data,
                            onAddContact = viewModel::addEmergencyContact,
                            onDeleteContact = viewModel::deleteEmergencyContact,
                            onUpdateSafetyPlan = viewModel::updateSafetyPlan,
                            onOpenSafetyPathway = { viewModel.openSafetyPathway("sos") },
                            onNavigateBack = { navController.popBackStack() },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.REPORTS) {
                        ClinicalReportsScreen(
                            moods = (moodsState as? UiState.Success)?.data.orEmpty(),
                            medications = (medsState as? UiState.Success)?.data.orEmpty(),
                            doseLogs = (doseLogsState as? UiState.Success)?.data.orEmpty(),
                            journalEntries = (journalState as? UiState.Success)?.data.orEmpty(),
                            clinicalAssessments = (clinicalAssessmentsState as? UiState.Success)?.data.orEmpty(),
                            structuredClinicalReport = structuredClinicalReport,
                            isGeneratingClinicalReport = isGeneratingClinicalReport,
                            clinicalReportStatusHint = clinicalReportStatusHint,
                            clinicalReportError = clinicalReportError,
                            onGenerateClinicalReport = viewModel::generateClinicalProgressReport,
                            onOpenClinicalCheckIns = { navController.navigate(HarborRoutes.CLINICAL_CHECKINS) },
                            onOpenSafetyPathway = { viewModel.openSafetyPathway("phq9_item9") },
                            onNavigateBack = { navController.popBackStack() },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.CLINICAL_CHECKINS) {
                        ClinicalCheckInsScreen(
                            assessmentsState = clinicalAssessmentsState,
                            onSubmitAssessment = viewModel::submitClinicalAssessment,
                            onSubmitWeeklyPulse = viewModel::submitWeeklyQuickPulse,
                            onDeleteAssessment = viewModel::deleteClinicalAssessment,
                            onItem9SafetyTriggered = { viewModel.openSafetyPathway("phq9_item9") },
                            onOpenReports = { navController.navigate(HarborRoutes.REPORTS) },
                            onNavigateBack = { navController.popBackStack() },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }

                    composable(HarborRoutes.PROFILE) {
                        ProfileDashboardScreen(
                            profile = (profileState as? UiState.Success)?.data,
                            aiContext = aiCompanionContext,
                            copingSessions = (copingSessionsState as? UiState.Success)?.data.orEmpty(),
                            copingFavorites = (copingFavoritesState as? UiState.Success)?.data.orEmpty(),
                            moodEntries = (moodsState as? UiState.Success)?.data.orEmpty(),
                            journalEntries = (journalState as? UiState.Success)?.data.orEmpty(),
                            doseLogs = (doseLogsState as? UiState.Success)?.data.orEmpty(),
                            clinicalAssessments = (clinicalAssessmentsState as? UiState.Success)?.data.orEmpty(),
                            onDeleteCopingSession = viewModel::deleteCopingSession,
                            onUpdateAiPreferences = viewModel::updateAiPreferences,
                            onOpenClinicalCheckIns = { navController.navigate(HarborRoutes.CLINICAL_CHECKINS) },
                            onOpenAiChat = { navController.navigate(HarborRoutes.AI_CHAT) },
                            onOpenCopingToolkit = { navController.navigate(HarborRoutes.COPING) },
                            onNavigateBack = { navController.popBackStack() },
                            isReadOnlyPreview = isReadOnlyPreview,
                            onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
                        )
                    }
                }
                }
            }
        }

        if (showSafetyPathway) {
            SafetyPathwayDialog(
                trigger = safetyPathwayTrigger,
                userProfile = (profileState as? UiState.Success)?.data,
                contacts = (contactsState as? UiState.Success)?.data.orEmpty(),
                onLaunchGrounding = { category ->
                    viewModel.dismissSafetyPathway()
                    navController.navigate(HarborRoutes.copingRoute(category))
                },
                onUpdateSafetyPlan = viewModel::updateSafetyPlan,
                onOpenEmergencyScreen = {
                    viewModel.dismissSafetyPathway()
                    navController.navigate(HarborRoutes.EMERGENCY)
                },
                onDismiss = viewModel::dismissSafetyPathway,
                isReadOnlyPreview = isReadOnlyPreview,
                onReadOnlyBlocked = viewModel::notifyReadOnlyBlocked
            )
        }
    }
}
