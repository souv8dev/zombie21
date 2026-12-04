package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.FirebaseRepository
import com.example.data.local.ControlsDataStore
import com.example.data.model.ZombieMapId
import com.example.network.LocalLanMultiplayer
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.game.GameScreen
import com.example.ui.game.HardwareInputBridge
import com.example.ui.menu.ArmorySurvivorScreen
import com.example.ui.menu.ControlsEditorScreen
import com.example.ui.menu.MainMenuScreen
import com.example.ui.menu.MapSelectScreen
import com.example.ui.menu.MultiplayerLobbyScreen
import com.example.ui.menu.SavedGamesScreen
import com.example.ui.theme.GhostsZombiesTheme
import com.example.ui.viewmodel.GhostsViewModel
import com.example.ui.viewmodel.MultiplayerTransport
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

sealed interface GhostsRoute {
    data object MainMenu : GhostsRoute
    data object MapSelect : GhostsRoute
    data object SavedGames : GhostsRoute
    data object Multiplayer : GhostsRoute
    data object Armory : GhostsRoute
    data object Controls : GhostsRoute
    data object InGame : GhostsRoute
}

class MainActivity : ComponentActivity() {
    private val hardwareInputBridge = HardwareInputBridge()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GhostsZombiesTheme {
                AppNavigation(inputBridge = hardwareInputBridge)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (hardwareInputBridge.simulation != null && hardwareInputBridge.handleKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (hardwareInputBridge.simulation != null && hardwareInputBridge.handleGenericMotionEvent(event)) {
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}

@Composable
fun AppNavigation(inputBridge: HardwareInputBridge) {
    val context = LocalContext.current
    val firebaseReady = remember(context) {
        runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    if (!firebaseReady) {
        key("local_ghost_player") {
            AuthenticatedGhostsApp(
                currentUserId = "local_ghost_player",
                firebaseEnabled = false,
                inputBridge = inputBridge,
                onSignedOut = {}
            )
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedGhostsApp(
                currentUserId = uid,
                firebaseEnabled = true,
                inputBridge = inputBridge,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedGhostsApp(
    currentUserId: String,
    firebaseEnabled: Boolean,
    inputBridge: HardwareInputBridge,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: GhostsViewModel = viewModel(
        key = "$currentUserId:$firebaseEnabled",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = if (firebaseEnabled) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FirebaseRepository(db)
                } else {
                    null
                }
                val store = ControlsDataStore(app)
                val lan = LocalLanMultiplayer(app)
                GhostsViewModel(repo, store, lan, currentUserId)
            }
        }
    )

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val savesUi by viewModel.savedMatchesState.collectAsStateWithLifecycle()
    val controlsConfig by viewModel.controlsConfig.collectAsStateWithLifecycle()
    val onlineLobby by viewModel.activeOnlineLobby.collectAsStateWithLifecycle()
    val onlinePlayers by viewModel.onlinePlayers.collectAsStateWithLifecycle()
    val lanRooms by viewModel.lanRooms.collectAsStateWithLifecycle()
    val lanSession by viewModel.lanSession.collectAsStateWithLifecycle()
    val activeSim by viewModel.activeSimulation.collectAsStateWithLifecycle()
    val transport by viewModel.activeTransport.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var route by remember { mutableStateOf<GhostsRoute>(GhostsRoute.MainMenu) }
    var previousRouteBeforeControls by remember { mutableStateOf<GhostsRoute>(GhostsRoute.MainMenu) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val profile = (profileUi as? UiState.Success)?.data
    val savedMatches = (savesUi as? UiState.Success)?.data ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        when (route) {
            GhostsRoute.MainMenu -> {
                MainMenuScreen(
                    profile = profile,
                    savedMatches = savedMatches,
                    onQuickDeployGasStation = {
                        viewModel.startSoloMatch(ZombieMapId.GAS_STATION)
                        route = GhostsRoute.InGame
                    },
                    onContinueLatestSave = { match ->
                        viewModel.startSoloMatch(ZombieMapId.fromId(match.mapId), resumeMatch = match)
                        route = GhostsRoute.InGame
                    },
                    onOpenMapSelect = { route = GhostsRoute.MapSelect },
                    onOpenSavedGames = { route = GhostsRoute.SavedGames },
                    onOpenMultiplayer = { route = GhostsRoute.Multiplayer },
                    onOpenArmory = { route = GhostsRoute.Armory },
                    onOpenControls = {
                        previousRouteBeforeControls = GhostsRoute.MainMenu
                        route = GhostsRoute.Controls
                    },
                    onSignOut = {
                        viewModel.endActiveMatch()
                        if (firebaseEnabled) {
                            signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                        }
                    }
                )
            }
            GhostsRoute.MapSelect -> {
                MapSelectScreen(
                    onSelectMap = { map ->
                        viewModel.startSoloMatch(map)
                        route = GhostsRoute.InGame
                    },
                    onBack = { route = GhostsRoute.MainMenu }
                )
            }
            GhostsRoute.SavedGames -> {
                SavedGamesScreen(
                    savedMatches = savedMatches,
                    onResume = { match ->
                        viewModel.startSoloMatch(ZombieMapId.fromId(match.mapId), resumeMatch = match)
                        route = GhostsRoute.InGame
                    },
                    onDelete = { saveId -> viewModel.deleteSavedMatch(saveId) },
                    onBack = { route = GhostsRoute.MainMenu }
                )
            }
            GhostsRoute.Multiplayer -> {
                MultiplayerLobbyScreen(
                    currentUserId = currentUserId,
                    onlineLobby = onlineLobby,
                    onlinePlayers = onlinePlayers,
                    lanRooms = lanRooms,
                    lanSession = lanSession,
                    onCreateOnlineLobby = { map -> viewModel.createOnlineLobby(map) },
                    onJoinOnlineLobby = { code -> viewModel.joinOnlineLobby(code) },
                    onLeaveOnlineLobby = { viewModel.leaveOnlineLobby() },
                    onStartOnlineMatch = { map ->
                        viewModel.startMultiplayerMatch(map, MultiplayerTransport.ONLINE_FIRESTORE)
                        route = GhostsRoute.InGame
                    },
                    onStartLanDiscovery = { viewModel.startLanDiscovery() },
                    onStopLanDiscovery = { viewModel.stopLanDiscovery() },
                    onHostLanRoom = { map -> viewModel.hostLanRoom(map) },
                    onJoinLanRoom = { room -> viewModel.joinLanRoom(room) },
                    onStartLanMatch = { map ->
                        viewModel.startMultiplayerMatch(map, MultiplayerTransport.LOCAL_LAN)
                        route = GhostsRoute.InGame
                    },
                    onDisconnectLan = { viewModel.disconnectLan() },
                    onBack = { route = GhostsRoute.MainMenu }
                )
            }
            GhostsRoute.Armory -> {
                ArmorySurvivorScreen(onBack = { route = GhostsRoute.MainMenu })
            }
            GhostsRoute.Controls -> {
                ControlsEditorScreen(
                    initialConfig = controlsConfig,
                    onSave = { cfg ->
                        viewModel.saveControlsConfig(cfg)
                        route = previousRouteBeforeControls
                    },
                    onReset = { viewModel.resetControlsConfig() },
                    onBack = { route = previousRouteBeforeControls }
                )
            }
            GhostsRoute.InGame -> {
                val sim = activeSim
                if (sim != null) {
                    GameScreen(
                        simulation = sim,
                        controlsConfig = controlsConfig,
                        inputBridge = inputBridge,
                        isSolo = transport == MultiplayerTransport.SOLO,
                        onSaveProgress = { viewModel.saveCurrentMatch() },
                        onSaveAndExit = {
                            viewModel.saveCurrentMatch { _, _ ->
                                viewModel.endActiveMatch()
                                route = GhostsRoute.MainMenu
                            }
                        },
                        onExitWithoutSaving = {
                            viewModel.endActiveMatch()
                            viewModel.leaveOnlineLobby()
                            viewModel.disconnectLan()
                            route = GhostsRoute.MainMenu
                        },
                        onRetryMatch = {
                            val currentMap = sim.layout.mapId
                            viewModel.startSoloMatch(currentMap)
                        },
                        onOpenControls = {
                            previousRouteBeforeControls = GhostsRoute.InGame
                            route = GhostsRoute.Controls
                        }
                    )
                } else {
                    route = GhostsRoute.MainMenu
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(12.dp)
        )
    }
}
