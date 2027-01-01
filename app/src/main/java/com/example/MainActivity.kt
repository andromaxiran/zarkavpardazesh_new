package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.attemptAutoSignIn
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.isGooglePlayServicesAvailable
import com.example.core.safeCreateCredentialManager
import com.example.core.signOut
import com.example.data.ai.ZarkavAiService
import com.example.data.local.ZarkavLocalGuestStore
import com.example.data.prefs.SettingsRepository
import com.example.data.remote.TenderBackendClient
import com.example.data.repository.ZarkavFirestoreRepository
import com.example.pdf.ZarkavPdfGenerator
import com.example.ui.ZarkavViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExplorationMapScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TendersScreen
import com.example.ui.theme.ZarkavTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private enum class ZarkavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    MAP(R.string.nav_map, Icons.Filled.Map, Icons.Outlined.Map, "tab_map"),
    REPORTS(R.string.nav_reports, Icons.Filled.Description, Icons.Outlined.Description, "tab_reports"),
    TENDERS(R.string.nav_tenders, Icons.Filled.Gavel, Icons.Outlined.Gavel, "tab_tenders"),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val settingsRepo = remember { SettingsRepository(applicationContext) }
            val darkFieldPref by settingsRepo.darkFieldMode.collectAsStateWithLifecycle(initialValue = null)
            val useDarkTheme = darkFieldPref ?: isSystemInDarkTheme()

            ZarkavTheme(darkTheme = useDarkTheme) {
                ZarkavAppNavigation(
                    useDarkTheme = useDarkTheme,
                    settingsRepository = settingsRepo,
                )
            }
        }
    }
}

@Composable
private fun ZarkavAppNavigation(
    useDarkTheme: Boolean,
    settingsRepository: SettingsRepository,
) {
    val auth = remember {
        try {
            Firebase.auth
        } catch (t: Throwable) {
            Log.e("MainActivity", "Firebase.auth unavailable", t)
            null
        }
    }
    val currentUser by (auth?.authStateFlow() ?: flowOf(null))
        .collectAsStateWithLifecycle(initialValue = runCatching { auth?.currentUser }.getOrNull())
    val guestModePreferred by settingsRepository.guestModePreferred.collectAsStateWithLifecycle(initialValue = false)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasGms = remember(context) { isGooglePlayServicesAvailable(context) }
    val credentialManager = remember(context, hasGms) {
        if (hasGms) safeCreateCredentialManager(context) else null
    }
    var isGuestSession by rememberSaveable(hasGms) { mutableStateOf(!hasGms) }
    var forceAuthScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(hasGms, guestModePreferred) {
        if (hasGms && !guestModePreferred && auth?.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isGuestSession = false
                    forceAuthScreen = false
                },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    val shouldEnterGuest = !forceAuthScreen && (isGuestSession || guestModePreferred || !hasGms)

    when {
        user != null -> {
            LaunchedEffect(user.uid) {
                isGuestSession = false
                forceAuthScreen = false
                settingsRepository.setGuestModePreferred(false)
            }
            key(user.uid) {
                ZarkavMainShell(
                    user = user,
                    useDarkTheme = useDarkTheme,
                    settingsRepository = settingsRepository,
                    credentialManager = credentialManager,
                    onExitGuestMode = {
                        isGuestSession = false
                        forceAuthScreen = true
                        scope.launch { settingsRepository.setGuestModePreferred(false) }
                    },
                )
            }
        }
        shouldEnterGuest -> {
            key("guest") {
                ZarkavMainShell(
                    user = null,
                    useDarkTheme = useDarkTheme,
                    settingsRepository = settingsRepository,
                    credentialManager = credentialManager,
                    onExitGuestMode = {
                        isGuestSession = false
                        forceAuthScreen = true
                        scope.launch { settingsRepository.setGuestModePreferred(false) }
                    },
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestSession = false
                    forceAuthScreen = false
                    scope.launch { settingsRepository.setGuestModePreferred(false) }
                },
                onContinueAsGuest = {
                    isGuestSession = true
                    forceAuthScreen = false
                    scope.launch { settingsRepository.setGuestModePreferred(true) }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZarkavMainShell(
    user: FirebaseUser?,
    useDarkTheme: Boolean,
    settingsRepository: SettingsRepository,
    credentialManager: CredentialManager?,
    onExitGuestMode: () -> Unit,
) {
    val shellKey = user?.uid ?: "guest"
    val viewModel: ZarkavViewModel = viewModel(
        key = shellKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = if (user != null) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    ZarkavFirestoreRepository(db)
                } else {
                    null
                }
                ZarkavViewModel(
                    repository = repo,
                    localGuestStore = ZarkavLocalGuestStore(app.applicationContext),
                    aiService = ZarkavAiService(),
                    settingsRepository = settingsRepository,
                    tenderBackendClient = TenderBackendClient(),
                    currentUserId = user?.uid,
                )
            }
        },
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(ZarkavTab.MAP) }

    val baseMapStyle by viewModel.baseMapStyle.collectAsStateWithLifecycle()
    val selectedPolygon by viewModel.selectedPolygon.collectAsStateWithLifecycle()
    val layerConfig by viewModel.layerConfig.collectAsStateWithLifecycle()
    val regionContext by viewModel.regionContext.collectAsStateWithLifecycle()
    val explorationAiState by viewModel.explorationAiState.collectAsStateWithLifecycle()
    val geoPortalState by viewModel.geoPortalState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val tendersState by viewModel.tendersState.collectAsStateWithLifecycle()
    val tenderAiState by viewModel.tenderAiState.collectAsStateWithLifecycle()
    val backendFeedState by viewModel.backendFeedState.collectAsStateWithLifecycle()
    val backendUrl by viewModel.backendUrl.collectAsStateWithLifecycle()
    val backendToken by viewModel.backendToken.collectAsStateWithLifecycle()
    val cadastreUrl by viewModel.cadastreUrl.collectAsStateWithLifecycle()
    val gsiUrl by viewModel.gsiUrl.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "${stringResource(R.string.app_name)}  •  ${stringResource(activeTab.titleRes)}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        ZarkavTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.titleRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag),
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
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        ZarkavTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        ZarkavTab.MAP -> ExplorationMapScreen(
                            baseMapStyle = baseMapStyle,
                            selectedPolygon = selectedPolygon,
                            layerConfig = layerConfig,
                            regionContext = regionContext,
                            aiState = explorationAiState,
                            geoPortalState = geoPortalState,
                            onChangeBaseMap = viewModel::setBaseMapStyle,
                            onToggleBelts = viewModel::toggleBelts,
                            onToggleAlterations = viewModel::toggleAlterations,
                            onToggleFaults = viewModel::toggleFaults,
                            onToggleIndices = viewModel::toggleIndices,
                            onToggleCadastre = viewModel::toggleCadastre,
                            onReplacePolygon = viewModel::replacePolygon,
                            onSelectPreset = viewModel::selectPresetRegion,
                            onUndoVertex = viewModel::undoLastVertex,
                            onClearPolygon = viewModel::clearPolygon,
                            onQueryGeoPortals = viewModel::queryGeoPortalsForSelectedPolygon,
                            onAnalyzeOffline = viewModel::analyzeSelectedRegionOffline,
                            onAnalyzeRegion = viewModel::analyzeSelectedRegion,
                            onDismissAiResult = viewModel::dismissExplorationAiResult,
                            onExportPdf = { report ->
                                ZarkavPdfGenerator.generateExplorationPdf(context, report)
                                    .onSuccess { file -> ZarkavPdfGenerator.sharePdf(context, file) }
                                    .onFailure { err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: "خطا در تولید فایل PDF"
                                            )
                                        }
                                    }
                            },
                        )

                        ZarkavTab.REPORTS -> ReportsScreen(
                            reportsState = reportsState,
                            onExportPdf = { report ->
                                ZarkavPdfGenerator.generateExplorationPdf(context, report)
                                    .onSuccess { file -> ZarkavPdfGenerator.sharePdf(context, file) }
                                    .onFailure { err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: "خطا در تولید فایل PDF"
                                            )
                                        }
                                    }
                            },
                            onDeleteReport = viewModel::deleteReport,
                        )

                        ZarkavTab.TENDERS -> TendersScreen(
                            tendersState = tendersState,
                            tenderAiState = tenderAiState,
                            backendFeedState = backendFeedState,
                            backendUrl = backendUrl,
                            mapCentroid = regionContext?.center,
                            cadastreBlocks = (geoPortalState as? com.example.ui.GeoPortalState.Loaded)?.result?.cadastreBlocks.orEmpty(),
                            onRefreshBackendFeed = { viewModel.fetchTendersFromBackend() },
                            onEvaluateTenderOffline = viewModel::evaluateTenderOffline,
                            onEvaluateTender = viewModel::evaluateTender,
                            onDismissAiResult = viewModel::dismissTenderAiResult,
                            onDeleteTender = viewModel::deleteTenderEvaluation,
                            onExportTenderPdf = { eval ->
                                ZarkavPdfGenerator.generateTenderPdf(context, eval)
                                    .onSuccess { file -> ZarkavPdfGenerator.sharePdf(context, file) }
                                    .onFailure { err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: "خطا در تولید فایل PDF"
                                            )
                                        }
                                    }
                            },
                            onOpenSettings = { activeTab = ZarkavTab.SETTINGS },
                        )

                        ZarkavTab.SETTINGS -> SettingsScreen(
                            isGuestMode = user == null,
                            userEmail = user?.email,
                            userName = user?.displayName,
                            backendUrl = backendUrl,
                            backendToken = backendToken,
                            cadastreUrl = cadastreUrl,
                            gsiUrl = gsiUrl,
                            isDarkMode = useDarkTheme,
                            onSaveBackendConfig = viewModel::saveBackendConfig,
                            onSaveGeoPortalConfig = viewModel::saveGeoPortalConfig,
                            onToggleDarkMode = viewModel::toggleDarkFieldMode,
                            onSignOut = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                )
                            },
                            onExitGuestMode = onExitGuestMode,
                        )
                    }
                }
            }
        }
    }
}
