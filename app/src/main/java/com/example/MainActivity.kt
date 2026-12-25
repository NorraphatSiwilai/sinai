package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.performSignOut
import com.example.core.configureAppCheck
import com.example.data.AppTab
import com.example.data.GeminiPathwayEngine
import com.example.data.SynapseRepository
import com.example.ui.SynapseViewModel
import com.example.ui.screens.AtlasScreen
import com.example.ui.screens.BridgeScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.RecallScreen
import com.example.ui.theme.SynapseTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge display
        enableEdgeToEdge()

        setContent {
            SynapseTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SynapseAppRoot()
                }
            }
        }
    }
}

@Composable
private fun SynapseAppRoot(
    auth: FirebaseAuth = Firebase.auth,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var autoCheckAttempted by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!autoCheckAttempted && currentUser == null) {
            autoCheckAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = auth.currentUser },
                onUnauthenticated = { },
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            val vm: SynapseViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        SynapseViewModel(
                            repository = SynapseRepository(db, auth),
                            aiEngine = GeminiPathwayEngine(),
                            currentUserId = user.uid,
                        )
                    }
                },
            )
            AuthenticatedSynapseShell(
                viewModel = vm,
                userEmail = user.email,
                onSignOut = {
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onComplete = { currentUser = null },
                    )
                },
            )
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_ITEMS = listOf(
    NavItem(AppTab.ATLAS, Icons.Rounded.Hub, Icons.Outlined.Hub),
    NavItem(AppTab.BRIDGE, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavItem(AppTab.RECALL, Icons.Rounded.Psychology, Icons.Outlined.Psychology),
    NavItem(AppTab.GUIDE, Icons.Rounded.Forum, Icons.Outlined.Forum),
)

@Composable
private fun AuthenticatedSynapseShell(
    viewModel: SynapseViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val conceptsState by viewModel.conceptsState.collectAsStateWithLifecycle()
    val connectionsState by viewModel.connectionsState.collectAsStateWithLifecycle()
    val coachMessagesState by viewModel.coachMessagesState.collectAsStateWithLifecycle()
    val stats by viewModel.graphStats.collectAsStateWithLifecycle()
    val selectedTopic by viewModel.selectedTopic.collectAsStateWithLifecycle()
    val selectedConceptId by viewModel.selectedConceptId.collectAsStateWithLifecycle()
    val bridgePrefillFromId by viewModel.bridgePrefillFromId.collectAsStateWithLifecycle()
    val bridgeSubTab by viewModel.bridgeSubTab.collectAsStateWithLifecycle()
    val bridgeState by viewModel.bridgeState.collectAsStateWithLifecycle()
    val anchorState by viewModel.anchorState.collectAsStateWithLifecycle()
    val clusterState by viewModel.clusterState.collectAsStateWithLifecycle()
    val feynmanHint by viewModel.feynmanHint.collectAsStateWithLifecycle()
    val feynmanLoading by viewModel.feynmanLoading.collectAsStateWithLifecycle()
    val feynmanError by viewModel.feynmanError.collectAsStateWithLifecycle()
    val coachStreaming by viewModel.coachStreaming.collectAsStateWithLifecycle()
    val coachSending by viewModel.coachSending.collectAsStateWithLifecycle()
    val coachError by viewModel.coachError.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to Atlas when pressing back from secondary tabs
    BackHandler(enabled = selectedTab != AppTab.ATLAS) {
        viewModel.selectTab(AppTab.ATLAS)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = selectedTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label,
                                    )
                                },
                                label = { Text(item.tab.label) },
                                modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = selectedTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label,
                                    )
                                },
                                label = { Text(item.tab.label) },
                                modifier = Modifier.testTag("nav_rail_${item.tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        AppTab.ATLAS -> AtlasScreen(
                            conceptsState = conceptsState,
                            connectionsState = connectionsState,
                            stats = stats,
                            selectedTopic = selectedTopic,
                            selectedConceptId = selectedConceptId,
                            onSelectTopic = viewModel::selectTopic,
                            onSelectConcept = viewModel::selectConcept,
                            onAddConcept = viewModel::addConcept,
                            onUpdateConcept = viewModel::updateConcept,
                            onMoveConceptEnd = viewModel::saveConceptPosition,
                            onDeleteConcept = viewModel::deleteConcept,
                            onOpenBridgeForConcept = viewModel::openBridgeForConcept,
                            onOpenTopicWebBuilder = viewModel::openTopicWebBuilder,
                        )

                        AppTab.BRIDGE -> BridgeScreen(
                            conceptsState = conceptsState,
                            subTab = bridgeSubTab,
                            prefillFromId = bridgePrefillFromId,
                            bridgeState = bridgeState,
                            anchorState = anchorState,
                            clusterState = clusterState,
                            isSaving = isSaving,
                            onSelectSubTab = viewModel::setBridgeSubTab,
                            onForgeBridge = viewModel::forgeBridge,
                            onSaveBridge = viewModel::saveGeneratedBridge,
                            onClearBridge = viewModel::clearBridgeResult,
                            onSuggestAnchors = viewModel::suggestAnchorsForFact,
                            onAcceptAnchor = viewModel::acceptAnchorSuggestion,
                            onClearAnchors = viewModel::clearAnchorResult,
                            onGenerateCluster = viewModel::generateTopicCluster,
                            onSaveCluster = viewModel::saveCluster,
                            onClearCluster = viewModel::clearClusterResult,
                        )

                        AppTab.RECALL -> RecallScreen(
                            conceptsState = conceptsState,
                            connectionsState = connectionsState,
                            feynmanHint = feynmanHint,
                            feynmanLoading = feynmanLoading,
                            feynmanError = feynmanError,
                            onRatePathway = viewModel::ratePathwayRecall,
                            onRequestFeynman = viewModel::requestFeynmanCoaching,
                            onClearFeynman = viewModel::clearFeynmanHint,
                            onOpenBridgeBuilder = { viewModel.selectTab(AppTab.BRIDGE) },
                        )

                        AppTab.GUIDE -> GuideScreen(
                            userEmail = userEmail,
                            conceptsState = conceptsState,
                            connectionsState = connectionsState,
                            coachMessagesState = coachMessagesState,
                            coachStreaming = coachStreaming,
                            coachSending = coachSending,
                            coachError = coachError,
                            onSendCoachMessage = viewModel::sendCoachMessage,
                            onClearCoachHistory = viewModel::clearCoachHistory,
                            onUpdateConcept = viewModel::updateConcept,
                            onUpdateConnection = viewModel::updateConnection,
                            onDeleteConnection = viewModel::deleteConnection,
                            onJumpToBridge = viewModel::openBridgeForConcept,
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
        }
    }
}
