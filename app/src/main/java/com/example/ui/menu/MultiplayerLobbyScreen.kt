package com.example.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LobbyPlayerState
import com.example.data.model.MultiplayerLobby
import com.example.data.model.ZombieMapId
import com.example.network.DiscoveredLanRoom
import com.example.network.LanSessionState
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceVariant
import com.example.ui.theme.ToxicEmerald

@Composable
fun MultiplayerLobbyScreen(
    currentUserId: String,
    onlineLobby: MultiplayerLobby?,
    onlinePlayers: List<LobbyPlayerState>,
    lanRooms: List<DiscoveredLanRoom>,
    lanSession: LanSessionState,
    onCreateOnlineLobby: (ZombieMapId) -> Unit,
    onJoinOnlineLobby: (String) -> Unit,
    onLeaveOnlineLobby: () -> Unit,
    onStartOnlineMatch: (ZombieMapId) -> Unit,
    onStartLanDiscovery: () -> Unit,
    onStopLanDiscovery: () -> Unit,
    onHostLanRoom: (ZombieMapId) -> Unit,
    onJoinLanRoom: (DiscoveredLanRoom) -> Unit,
    onStartLanMatch: (ZombieMapId) -> Unit,
    onDisconnectLan: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onLeaveOnlineLobby()
        onDisconnectLan()
        onBack()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedMap by remember { mutableStateOf(ZombieMapId.GAS_STATION) }
    var roomCodeInput by remember { mutableStateOf("") }

    // Auto-start client when host starts online or LAN match
    LaunchedEffect(onlineLobby?.status) {
        if (onlineLobby != null && onlineLobby.status == "playing" && onlineLobby.hostId != currentUserId) {
            onStartOnlineMatch(ZombieMapId.fromId(onlineLobby.mapId))
        }
    }
    LaunchedEffect(lanSession.matchStarted) {
        if (lanSession.isConnected && lanSession.matchStarted && !lanSession.isHosting) {
            onStartLanMatch(lanSession.mapId)
        }
    }

    DisposableEffect(selectedTab) {
        if (selectedTab == 1) onStartLanDiscovery()
        onDispose {
            onStopLanDiscovery()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        onLeaveOnlineLobby()
                        onDisconnectLan()
                        onBack()
                    },
                    modifier = Modifier.testTag("mp_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text("MULTIJUGADOR CO-OP", style = MaterialTheme.typography.headlineLarge, color = BrassAmber)
            }

            Spacer(Modifier.height(10.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = TacticalSurface,
                contentColor = ToxicEmerald
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("ONLINE (NUBE)") },
                    icon = { Icon(Icons.Filled.Cloud, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("LOCAL (WI-FI LAN)") },
                    icon = { Icon(Icons.Filled.Wifi, contentDescription = null) }
                )
            }

            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    if (onlineLobby == null) {
                        MapSelectorStrip(selectedMap = selectedMap, onSelect = { selectedMap = it })

                        Button(
                            onClick = { onCreateOnlineLobby(selectedMap) },
                            colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("create_online_lobby_button")
                        ) {
                            Text("CREAR SALA ONLINE (HASTA 4 JUGADORES)", fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("UNIRSE CON CÓDIGO DE SALA", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = it.uppercase().take(12) },
                                    label = { Text("Ej: GZ4821") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("room_code_input")
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { if (roomCodeInput.isNotBlank()) onJoinOnlineLobby(roomCodeInput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("join_online_lobby_button")
                                ) {
                                    Text("UNIRSE A SALA", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        val lobbyMap = ZombieMapId.fromId(onlineLobby.mapId)
                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ToxicEmerald.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("SALA ACTIVA: ${onlineLobby.id}", style = MaterialTheme.typography.headlineMedium, color = ToxicEmerald)
                                Text("Mapa: ${lobbyMap.title} • ${onlineLobby.memberUids.size}/${onlineLobby.maxPlayers} Supervivientes", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Spacer(Modifier.height(10.dp))
                                onlinePlayers.forEach { p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .background(TacticalSurfaceVariant, RoundedCornerShape(4.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(p.callsign, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(
                                            if (p.playerId == onlineLobby.hostId) "ANFITRIÓN" else "LISTO",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ToxicEmerald
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = onLeaveOnlineLobby,
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("SALIR", color = BloodCrimson)
                                    }
                                    if (onlineLobby.hostId == currentUserId) {
                                        Button(
                                            onClick = { onStartOnlineMatch(lobbyMap) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("start_online_match_button")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                            Text("INICIAR", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // LOCAL LAN WI-FI TAB
                    if (!lanSession.isConnected) {
                        MapSelectorStrip(selectedMap = selectedMap, onSelect = { selectedMap = it })
                        Button(
                            onClick = { onHostLanRoom(selectedMap) },
                            colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("host_lan_button")
                        ) {
                            Text("CREAR PARTIDA LOCAL WI-FI (LAN)", fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("PARTIDAS LOCALES EN TU RED WI-FI", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Spacer(Modifier.height(8.dp))
                                if (lanRooms.isEmpty()) {
                                    Text(
                                        "Buscando dispositivos cercanos en la misma red Wi-Fi mediante NSD...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    lanRooms.forEach { room ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .background(TacticalSurfaceVariant, RoundedCornerShape(6.dp))
                                                .clickable { onJoinLanRoom(room) }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(room.serviceName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                                Text("${room.mapId.title} • ${room.hostAddress}:${room.port}", style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                                            }
                                            Text("UNIRSE", style = MaterialTheme.typography.labelLarge, color = ToxicEmerald)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ToxicEmerald.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("SALA LAN: ${lanSession.roomName}", style = MaterialTheme.typography.titleLarge, color = ToxicEmerald)
                                Text(lanSession.statusMessage, style = MaterialTheme.typography.bodyMedium, color = BrassAmber)
                                Spacer(Modifier.height(10.dp))
                                lanSession.peers.forEach { p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .background(TacticalSurfaceVariant, RoundedCornerShape(4.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(p.callsign, color = Color.White)
                                        Text("CONECTADO", color = ToxicEmerald, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onDisconnectLan, modifier = Modifier.weight(1f).height(48.dp)) {
                                        Text("DESCONECTAR", color = BloodCrimson)
                                    }
                                    if (lanSession.isHosting) {
                                        Button(
                                            onClick = { onStartLanMatch(lanSession.mapId) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("start_lan_match_button")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                            Text("INICIAR LAN", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapSelectorStrip(
    selectedMap: ZombieMapId,
    onSelect: (ZombieMapId) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ZombieMapId.entries.forEach { map ->
            val selected = map == selectedMap
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (selected) ToxicEmerald.copy(alpha = 0.2f) else TacticalSurface, RoundedCornerShape(6.dp))
                    .border(1.5.dp, if (selected) ToxicEmerald else TacticalBorder, RoundedCornerShape(6.dp))
                    .clickable { onSelect(map) }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = map.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) ToxicEmerald else Color.White
                )
            }
        }
    }
}
