package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ZombieSoundEngine
import com.example.data.firebase.FirebaseRepository
import com.example.data.local.ControlsDataStore
import com.example.data.model.ControlsConfig
import com.example.data.model.LobbyPlayerState
import com.example.data.model.MultiplayerLobby
import com.example.data.model.SavedMatch
import com.example.data.model.SurvivorProfile
import com.example.data.model.ZombieMapId
import com.example.engine.GameSimulation
import com.example.network.DiscoveredLanRoom
import com.example.network.LanSessionState
import com.example.network.LocalLanMultiplayer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MultiplayerTransport {
    SOLO, ONLINE_FIRESTORE, LOCAL_LAN
}

class GhostsViewModel(
    private val repository: FirebaseRepository?,
    private val controlsDataStore: ControlsDataStore,
    private val lanMultiplayer: LocalLanMultiplayer,
    val currentUserId: String
) : ViewModel() {

    val soundEngine = ZombieSoundEngine()

    val controlsConfig: StateFlow<ControlsConfig> = controlsDataStore.controlsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ControlsConfig())

    val profileState: StateFlow<UiState<SurvivorProfile?>> = if (repository != null) {
        repository.observeProfile(currentUserId)
            .map<SurvivorProfile?, UiState<SurvivorProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error) ?: throw error
                Log.w(TAG, "Profile observe error", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Error cargando perfil"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        MutableStateFlow(
            UiState.Success(
                SurvivorProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    callsign = "Ghost_Local"
                )
            )
        )
    }

    val savedMatchesState: StateFlow<UiState<List<SavedMatch>>> = if (repository != null) {
        repository.observeSavedMatches(currentUserId)
            .map<List<SavedMatch>, UiState<List<SavedMatch>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error) ?: throw error
                Log.w(TAG, "SavedMatches observe error", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Error cargando partidas guardadas"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        controlsDataStore.savedMatchesFlow
            .map<List<SavedMatch>, UiState<List<SavedMatch>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val lanRooms: StateFlow<List<DiscoveredLanRoom>> = lanMultiplayer.discoveredRooms
    val lanSession: StateFlow<LanSessionState> = lanMultiplayer.session

    private val _activeOnlineLobby = MutableStateFlow<MultiplayerLobby?>(null)
    val activeOnlineLobby: StateFlow<MultiplayerLobby?> = _activeOnlineLobby.asStateFlow()

    private val _onlinePlayers = MutableStateFlow<List<LobbyPlayerState>>(emptyList())
    val onlinePlayers: StateFlow<List<LobbyPlayerState>> = _onlinePlayers.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeSimulation = MutableStateFlow<GameSimulation?>(null)
    val activeSimulation: StateFlow<GameSimulation?> = _activeSimulation.asStateFlow()

    private val _activeTransport = MutableStateFlow(MultiplayerTransport.SOLO)
    val activeTransport: StateFlow<MultiplayerTransport> = _activeTransport.asStateFlow()

    private var activeSaveId: String? = null
    private var lobbyObserveJob: Job? = null
    private var playersObserveJob: Job? = null
    private var matchSyncJob: Job? = null

    init {
        if (repository != null) {
            viewModelScope.launch {
                val callsign = Firebase.auth.currentUser?.displayName?.ifBlank { "Ghost_01" } ?: "Ghost_01"
                val cfg = controlsConfig.value
                repository.ensureProfile(
                    callsign = callsign,
                    sensitivity = cfg.aimSensitivity.toDouble(),
                    touchScale = cfg.globalTouchScale.toDouble(),
                    invertY = cfg.invertY,
                    autoSprint = cfg.autoSprint
                )
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun startSoloMatch(mapId: ZombieMapId, resumeMatch: SavedMatch? = null) {
        stopMatchSync()
        _activeTransport.value = MultiplayerTransport.SOLO
        activeSaveId = resumeMatch?.id?.takeIf { it.isNotBlank() } ?: "save_${mapId.id}"
        val sim = GameSimulation(mapId, soundEngine, isSoloMode = true)
        sim.autoSprint = controlsConfig.value.autoSprint
        if (resumeMatch != null) {
            sim.restoreFromSavedMatch(resumeMatch)
        }
        sim.onRoundChanged = { _ ->
            autoSaveMatch(sim)
        }
        _activeSimulation.value = sim
    }

    fun startMultiplayerMatch(mapId: ZombieMapId, transport: MultiplayerTransport) {
        stopMatchSync()
        _activeTransport.value = transport
        activeSaveId = null
        val sim = GameSimulation(mapId, soundEngine, isSoloMode = false)
        sim.autoSprint = controlsConfig.value.autoSprint
        _activeSimulation.value = sim

        if (transport == MultiplayerTransport.ONLINE_FIRESTORE) {
            val repo = repository ?: return
            val lobby = _activeOnlineLobby.value ?: return
            if (lobby.hostId == currentUserId && lobby.status == "waiting") {
                viewModelScope.launch {
                    repo.updateLobbyMatchState(
                        lobbyId = lobby.id,
                        mapId = mapId,
                        status = "playing",
                        round = 1L,
                        powerOn = false,
                        openedDoors = emptyList()
                    )
                }
            }
            startOnlineGameSync(sim, lobby.id, repo)
        } else if (transport == MultiplayerTransport.LOCAL_LAN) {
            if (lanSession.value.isHosting) {
                lanMultiplayer.startLanMatch()
            }
            startLanGameSync(sim)
        }
    }

    private fun startOnlineGameSync(sim: GameSimulation, lobbyId: String, repo: FirebaseRepository) {
        matchSyncJob = viewModelScope.launch {
            launch {
                _onlinePlayers.collect { peers ->
                    sim.remotePlayers.clear()
                    sim.remotePlayers.addAll(peers.filter { it.playerId != currentUserId })
                }
            }
            launch {
                _activeOnlineLobby.collect { lobby ->
                    if (lobby != null) {
                        if (lobby.powerOn && !sim.powerOn) sim.powerOn = true
                        sim.openedDoors.addAll(lobby.openedDoors)
                    }
                }
            }
            while (isActive) {
                val lobby = _activeOnlineLobby.value
                if (lobby != null) {
                    val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Ghost"
                    val hud = sim.snapshotHud()
                    repo.pushLocalPlayerState(
                        lobbyId = lobbyId,
                        memberUids = lobby.memberUids,
                        state = LobbyPlayerState(
                            playerId = currentUserId,
                            lobbyId = lobbyId,
                            callsign = callsign,
                            memberUids = lobby.memberUids,
                            posX = sim.playerX.toDouble(),
                            posY = sim.playerY.toDouble(),
                            posZ = sim.playerZ.toDouble(),
                            yaw = sim.yawDeg.toDouble(),
                            posture = hud.posture.wireName,
                            weaponId = hud.weaponId,
                            health = hud.health.toLong(),
                            points = hud.points.toLong(),
                            kills = hud.kills.toLong(),
                            downed = hud.isDowned,
                            ready = true
                        )
                    )
                    if (lobby.hostId == currentUserId) {
                        if (lobby.round.toInt() != hud.round || lobby.powerOn != hud.powerOn || lobby.openedDoors != hud.openedDoors) {
                            repo.updateLobbyMatchState(
                                lobbyId = lobbyId,
                                mapId = hud.mapId,
                                status = if (hud.isGameOver) "finished" else "playing",
                                round = hud.round.toLong(),
                                powerOn = hud.powerOn,
                                openedDoors = hud.openedDoors
                            )
                        }
                    }
                }
                delay(450L)
            }
        }
    }

    private fun startLanGameSync(sim: GameSimulation) {
        matchSyncJob = viewModelScope.launch {
            launch {
                lanSession.collect { sess ->
                    sim.remotePlayers.clear()
                    sim.remotePlayers.addAll(sess.peers.filter { it.playerId != currentUserId })
                    if (!sess.isHosting) {
                        if (sess.powerOn && !sim.powerOn) sim.powerOn = true
                        sim.openedDoors.addAll(sess.openedDoors)
                    }
                }
            }
            while (isActive) {
                val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "LAN Ghost"
                val hud = sim.snapshotHud()
                lanMultiplayer.sendLocalPlayerUpdate(
                    LobbyPlayerState(
                        playerId = currentUserId,
                        lobbyId = lanSession.value.roomName,
                        callsign = callsign,
                        posX = sim.playerX.toDouble(),
                        posY = sim.playerY.toDouble(),
                        posZ = sim.playerZ.toDouble(),
                        yaw = sim.yawDeg.toDouble(),
                        posture = hud.posture.wireName,
                        weaponId = hud.weaponId,
                        health = hud.health.toLong(),
                        points = hud.points.toLong(),
                        kills = hud.kills.toLong(),
                        downed = hud.isDowned,
                        ready = true
                    )
                )
                if (lanSession.value.isHosting) {
                    lanMultiplayer.updateHostWorldState(
                        mapId = hud.mapId,
                        round = hud.round,
                        powerOn = hud.powerOn,
                        openedDoors = hud.openedDoors,
                        matchStarted = true
                    )
                }
                delay(120L)
            }
        }
    }

    private fun autoSaveMatch(sim: GameSimulation) {
        if (_activeTransport.value != MultiplayerTransport.SOLO) return
        viewModelScope.launch {
            val saved = sim.toSavedMatch(currentUserId)
            if (repository != null) {
                repository.saveMatchProgress(activeSaveId, saved)
            } else {
                controlsDataStore.saveMatchLocally(activeSaveId, saved)
            }
        }
    }

    fun saveCurrentMatch(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        val sim = _activeSimulation.value ?: return
        viewModelScope.launch {
            val saved = sim.toSavedMatch(currentUserId)
            if (repository != null) {
                val res = repository.saveMatchProgress(activeSaveId, saved)
                val cfg = controlsConfig.value
                repository.updateProfileStatsAndSettings(
                    roundReached = saved.round,
                    killsDelta = saved.kills,
                    matchesDelta = 1L,
                    aimSensitivity = cfg.aimSensitivity.toDouble(),
                    touchScale = cfg.globalTouchScale.toDouble(),
                    invertY = cfg.invertY,
                    autoSprint = cfg.autoSprint
                )
                if (res.isSuccess) {
                    activeSaveId = res.getOrNull()
                    _statusBanner.value = "Progreso guardado (Ronda ${saved.round})"
                    onComplete(true, "Progreso guardado en Ronda ${saved.round}")
                } else {
                    val msg = res.exceptionOrNull()?.message ?: "Error al guardar"
                    _statusBanner.value = msg
                    onComplete(false, msg)
                }
            } else {
                activeSaveId = controlsDataStore.saveMatchLocally(activeSaveId, saved)
                _statusBanner.value = "Progreso guardado en dispositivo (Ronda ${saved.round})"
                onComplete(true, "Progreso guardado en Ronda ${saved.round}")
            }
        }
    }

    fun endActiveMatch() {
        stopMatchSync()
        _activeSimulation.value = null
    }

    fun deleteSavedMatch(saveId: String) {
        viewModelScope.launch {
            if (repository != null) {
                val res = repository.deleteSavedMatch(saveId)
                if (res.isFailure) {
                    _statusBanner.value = res.exceptionOrNull()?.message ?: "Error eliminando partida"
                }
            } else {
                controlsDataStore.deleteLocalMatch(saveId)
            }
        }
    }

    // --- ONLINE LOBBIES ---
    fun createOnlineLobby(mapId: ZombieMapId) {
        val repo = repository ?: run {
            _statusBanner.value = "Modo sin Firebase: usa Multijugador Local LAN (Wi-Fi) o agrega google-services.json"
            return
        }
        viewModelScope.launch {
            val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Ghost_Host"
            val res = repo.createOnlineLobby(mapId, callsign)
            if (res.isSuccess) {
                val code = res.getOrThrow()
                attachOnlineLobbyListeners(code, repo)
                _statusBanner.value = "Sala creada: $code"
            } else {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Error creando sala"
            }
        }
    }

    fun joinOnlineLobby(code: String) {
        val repo = repository ?: run {
            _statusBanner.value = "Modo sin Firebase: usa Multijugador Local LAN (Wi-Fi) o agrega google-services.json"
            return
        }
        viewModelScope.launch {
            val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Ghost_Peer"
            val res = repo.joinOnlineLobby(code, callsign)
            if (res.isSuccess) {
                val lobby = res.getOrThrow()
                attachOnlineLobbyListeners(lobby.id, repo)
                _statusBanner.value = "Unido a sala ${lobby.id}"
            } else {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Error al unirse"
            }
        }
    }

    private fun attachOnlineLobbyListeners(lobbyId: String, repo: FirebaseRepository) {
        lobbyObserveJob?.cancel()
        playersObserveJob?.cancel()
        lobbyObserveJob = viewModelScope.launch {
            repo.observeLobby(lobbyId)
                .catch { e ->
                    val fe = unwrapFirestoreError(e) ?: throw e
                    _statusBanner.value = fe.message
                }
                .collect { lobby ->
                    _activeOnlineLobby.value = lobby
                }
        }
        playersObserveJob = viewModelScope.launch {
            repo.observeLobbyPlayers(lobbyId)
                .catch { e ->
                    val fe = unwrapFirestoreError(e) ?: throw e
                    Log.w(TAG, "Lobby players error", fe)
                }
                .collect { list ->
                    _onlinePlayers.value = list
                }
        }
    }

    fun leaveOnlineLobby() {
        val lobby = _activeOnlineLobby.value ?: return
        lobbyObserveJob?.cancel()
        playersObserveJob?.cancel()
        _activeOnlineLobby.value = null
        _onlinePlayers.value = emptyList()
        repository?.let { repo ->
            viewModelScope.launch {
                repo.leaveOrCloseLobby(lobby.id, lobby.hostId)
            }
        }
    }

    // --- LOCAL LAN ---
    fun startLanDiscovery() = lanMultiplayer.startDiscovery()
    fun stopLanDiscovery() = lanMultiplayer.stopDiscovery()

    fun hostLanRoom(mapId: ZombieMapId) {
        val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "LAN_Host"
        lanMultiplayer.hostRoom(currentUserId, callsign, mapId)
    }

    fun joinLanRoom(room: DiscoveredLanRoom) {
        val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "LAN_Peer"
        lanMultiplayer.joinRoom(room, currentUserId, callsign)
    }

    fun disconnectLan() = lanMultiplayer.disconnect()

    // --- CONTROLS ---
    fun saveControlsConfig(config: ControlsConfig) {
        viewModelScope.launch {
            controlsDataStore.saveConfig(config)
            _activeSimulation.value?.autoSprint = config.autoSprint
            repository?.updateProfileStatsAndSettings(
                roundReached = 0L,
                killsDelta = 0L,
                matchesDelta = 0L,
                aimSensitivity = config.aimSensitivity.toDouble(),
                touchScale = config.globalTouchScale.toDouble(),
                invertY = config.invertY,
                autoSprint = config.autoSprint
            )
            _statusBanner.value = "Controles guardados"
        }
    }

    fun resetControlsConfig() {
        viewModelScope.launch {
            controlsDataStore.resetDefaults()
            _statusBanner.value = "Controles restablecidos"
        }
    }

    private fun stopMatchSync() {
        matchSyncJob?.cancel()
        matchSyncJob = null
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return null
        return firestoreError ?: error
    }

    override fun onCleared() {
        super.onCleared()
        stopMatchSync()
        lanMultiplayer.stopDiscovery()
        lanMultiplayer.disconnect()
    }

    private companion object {
        const val TAG = "GhostsVM"
    }
}
