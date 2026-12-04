package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.example.data.model.LobbyPlayerState
import com.example.data.model.ZombieMapId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredLanRoom(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val mapId: ZombieMapId
)

data class LanSessionState(
    val isHosting: Boolean = false,
    val isConnected: Boolean = false,
    val roomName: String = "",
    val mapId: ZombieMapId = ZombieMapId.GAS_STATION,
    val matchStarted: Boolean = false,
    val round: Int = 1,
    val powerOn: Boolean = false,
    val openedDoors: List<String> = emptyList(),
    val peers: List<LobbyPlayerState> = emptyList(),
    val statusMessage: String = ""
)

class LocalLanMultiplayer(private val context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredLanRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredLanRoom>> = _discoveredRooms.asStateFlow()

    private val _session = MutableStateFlow(LanSessionState())
    val session: StateFlow<LanSessionState> = _session.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private val connectedClients = ConcurrentHashMap<String, BufferedWriter>()
    private val peerStates = ConcurrentHashMap<String, LobbyPlayerState>()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var acceptJob: Job? = null
    private var clientReadJob: Job? = null
    private var localPlayerId: String = "local_player"

    fun startDiscovery() {
        stopDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                Log.d(TAG, "LAN discovery started")
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType != SERVICE_TYPE) return
                @Suppress("DEPRECATION")
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        Log.w(TAG, "Resolve failed: $errorCode")
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val host = serviceInfo.host?.hostAddress ?: return
                        val port = serviceInfo.port
                        val mapId = if (serviceInfo.serviceName.contains("bunker")) ZombieMapId.BUNKER_LAB
                        else if (serviceInfo.serviceName.contains("alley")) ZombieMapId.ASYLUM_ALLEY
                        else ZombieMapId.GAS_STATION
                        val room = DiscoveredLanRoom(serviceInfo.serviceName, host, port, mapId)
                        _discoveredRooms.value = (_discoveredRooms.value.filterNot { it.serviceName == room.serviceName } + room)
                    }
                })
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredRooms.value = _discoveredRooms.value.filterNot { it.serviceName == service.serviceName }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                stopDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListener = listener
        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start NSD discovery", e)
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
            } catch (_: Exception) {
            }
        }
        discoveryListener = null
    }

    fun hostRoom(playerId: String, callsign: String, mapId: ZombieMapId) {
        disconnect()
        localPlayerId = playerId
        scope.launch {
            try {
                val srv = ServerSocket(0)
                serverSocket = srv
                val port = srv.localPort
                val serviceName = "GhostsZ_${mapId.id}_${(100..999).random()}"

                val info = NsdServiceInfo().apply {
                    this.serviceName = serviceName
                    this.serviceType = SERVICE_TYPE
                    this.port = port
                }
                val regListener = object : NsdManager.RegistrationListener {
                    override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                        _session.value = _session.value.copy(
                            isHosting = true,
                            isConnected = true,
                            roomName = nsdServiceInfo.serviceName,
                            mapId = mapId,
                            statusMessage = "Sala LAN activa en puerto $port"
                        )
                    }

                    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        _session.value = _session.value.copy(statusMessage = "Error registro NSD ($errorCode)")
                    }

                    override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
                    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                }
                registrationListener = regListener
                nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, regListener)

                peerStates[playerId] = LobbyPlayerState(
                    playerId = playerId,
                    lobbyId = serviceName,
                    callsign = callsign,
                    memberUids = listOf(playerId),
                    ready = true
                )
                refreshPeers()

                acceptJob = scope.launch {
                    while (isActive && !srv.isClosed) {
                        val socket = try { srv.accept() } catch (_: Exception) { break }
                        handleClientConnection(socket)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "LAN host failed", e)
                _session.value = _session.value.copy(statusMessage = "Error creando sala LAN: ${e.message}")
            }
        }
    }

    fun joinRoom(room: DiscoveredLanRoom, playerId: String, callsign: String) {
        disconnect()
        localPlayerId = playerId
        scope.launch {
            try {
                val socket = Socket(InetAddress.getByName(room.hostAddress), room.port)
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                _session.value = LanSessionState(
                    isHosting = false,
                    isConnected = true,
                    roomName = room.serviceName,
                    mapId = room.mapId,
                    statusMessage = "Conectado a ${room.serviceName}"
                )
                sendLine(
                    writer,
                    encodePlayerPacket(
                        LobbyPlayerState(
                            playerId = playerId,
                            lobbyId = room.serviceName,
                            callsign = callsign,
                            ready = true
                        )
                    )
                )

                clientReadJob = scope.launch {
                    while (isActive && !socket.isClosed) {
                        val line = try { reader.readLine() } catch (_: Exception) { null } ?: break
                        processIncomingJson(line)
                    }
                    _session.value = _session.value.copy(isConnected = false, statusMessage = "Desconectado de sala LAN")
                }
            } catch (e: Exception) {
                Log.e(TAG, "LAN join failed", e)
                _session.value = _session.value.copy(statusMessage = "No se pudo conectar: ${e.message}")
            }
        }
    }

    fun startLanMatch() {
        val current = _session.value
        if (!current.isHosting) return
        _session.value = current.copy(matchStarted = true)
        broadcastWorldState()
    }

    fun updateHostWorldState(mapId: ZombieMapId, round: Int, powerOn: Boolean, openedDoors: List<String>, matchStarted: Boolean) {
        if (!_session.value.isHosting) return
        _session.value = _session.value.copy(
            mapId = mapId,
            round = round,
            powerOn = powerOn,
            openedDoors = openedDoors,
            matchStarted = matchStarted
        )
        broadcastWorldState()
    }

    fun sendLocalPlayerUpdate(state: LobbyPlayerState) {
        peerStates[state.playerId] = state
        refreshPeers()
        val packet = encodePlayerPacket(state)
        if (_session.value.isHosting) {
            broadcastRaw(packet)
        } else {
            val sock = clientSocket ?: return
            scope.launch {
                try {
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
                    sendLine(writer, packet)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun handleClientConnection(socket: Socket) {
        scope.launch {
            val key = "${socket.inetAddress.hostAddress}:${socket.port}"
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                connectedClients[key] = writer
                sendLine(writer, encodeWorldPacket(_session.value))
                while (isActive && !socket.isClosed) {
                    val line = try { reader.readLine() } catch (_: Exception) { null } ?: break
                    processIncomingJson(line)
                    broadcastRaw(line, excludeKey = key)
                }
            } finally {
                connectedClients.remove(key)
                try { socket.close() } catch (_: Exception) {}
            }
        }
    }

    private fun broadcastWorldState() {
        broadcastRaw(encodeWorldPacket(_session.value))
    }

    private fun broadcastRaw(raw: String, excludeKey: String? = null) {
        scope.launch {
            connectedClients.forEach { (k, writer) ->
                if (k != excludeKey) {
                    try {
                        sendLine(writer, raw)
                    } catch (_: Exception) {
                        connectedClients.remove(k)
                    }
                }
            }
        }
    }

    private fun sendLine(writer: BufferedWriter, line: String) {
        synchronized(writer) {
            writer.write(line)
            writer.newLine()
            writer.flush()
        }
    }

    private fun processIncomingJson(raw: String) {
        try {
            val obj = JSONObject(raw)
            when (obj.optString("type")) {
                "world" -> {
                    val map = ZombieMapId.fromId(obj.optString("mapId"))
                    val doorsArr = obj.optJSONArray("doors") ?: JSONArray()
                    val doors = (0 until doorsArr.length()).map { doorsArr.getString(it) }
                    _session.value = _session.value.copy(
                        mapId = map,
                        matchStarted = obj.optBoolean("started", false),
                        round = obj.optInt("round", 1),
                        powerOn = obj.optBoolean("powerOn", false),
                        openedDoors = doors
                    )
                }
                "player" -> {
                    val pid = obj.optString("playerId")
                    if (pid.isNotBlank()) {
                        peerStates[pid] = LobbyPlayerState(
                            playerId = pid,
                            lobbyId = _session.value.roomName,
                            callsign = obj.optString("callsign", "LAN Survivor"),
                            posX = obj.optDouble("x", 0.0),
                            posY = obj.optDouble("y", 0.0),
                            posZ = obj.optDouble("z", 6.0),
                            yaw = obj.optDouble("yaw", 0.0),
                            posture = obj.optString("posture", "stand"),
                            weaponId = obj.optString("weaponId", "m1911"),
                            health = obj.optLong("hp", 100L),
                            points = obj.optLong("pts", 500L),
                            kills = obj.optLong("kills", 0L),
                            downed = obj.optBoolean("downed", false),
                            ready = obj.optBoolean("ready", true)
                        )
                        refreshPeers()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun refreshPeers() {
        _session.value = _session.value.copy(peers = peerStates.values.toList())
    }

    private fun encodeWorldPacket(s: LanSessionState): String = JSONObject().apply {
        put("type", "world")
        put("mapId", s.mapId.id)
        put("started", s.matchStarted)
        put("round", s.round)
        put("powerOn", s.powerOn)
        put("doors", JSONArray(s.openedDoors))
    }.toString()

    private fun encodePlayerPacket(p: LobbyPlayerState): String = JSONObject().apply {
        put("type", "player")
        put("playerId", p.playerId)
        put("callsign", p.callsign)
        put("x", p.posX)
        put("y", p.posY)
        put("z", p.posZ)
        put("yaw", p.yaw)
        put("posture", p.posture)
        put("weaponId", p.weaponId)
        put("hp", p.health)
        put("pts", p.points)
        put("kills", p.kills)
        put("downed", p.downed)
        put("ready", p.ready)
    }.toString()

    fun disconnect() {
        acceptJob?.cancel()
        clientReadJob?.cancel()
        registrationListener?.let {
            try { nsdManager.unregisterService(it) } catch (_: Exception) {}
        }
        registrationListener = null
        connectedClients.clear()
        peerStates.clear()
        try { serverSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        clientSocket = null
        _session.value = LanSessionState()
    }

    companion object {
        private const val TAG = "LocalLanMultiplayer"
        private const val SERVICE_TYPE = "_ghostszombies._tcp."
    }
}
