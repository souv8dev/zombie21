package com.example.ui.menu

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SavedMatch
import com.example.data.model.SurvivorProfile
import com.example.data.model.ZombieMapId
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceVariant
import com.example.ui.theme.ToxicEmerald

@Composable
fun MainMenuScreen(
    profile: SurvivorProfile?,
    savedMatches: List<SavedMatch>,
    onQuickDeployGasStation: () -> Unit,
    onContinueLatestSave: (SavedMatch) -> Unit,
    onOpenMapSelect: () -> Unit,
    onOpenSavedGames: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenArmory: () -> Unit,
    onOpenControls: () -> Unit,
    onSignOut: () -> Unit
) {
    val latestSave = savedMatches.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_map_gas_station),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = 0.85f),
                            ObsidianBg.copy(alpha = 0.65f),
                            ObsidianBg.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 640.dp)) {
                // Header: Brand & Operator Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "GHOSTS ZOMBIES",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ToxicEmerald
                        )
                        Text(
                            text = "EDICIÓN TÁCTICA • COD BO1 / GHOSTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassAmber
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Cerrar sesión",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Survivor Dossier Summary Card
                Surface(
                    color = TacticalSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_survivor),
                            contentDescription = "Operador superviviente",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.5.dp, ToxicEmerald.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.callsign ?: "Ghost_01",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Camisa ensangrentada • Vendajes en palma",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatPill("MEJOR RONDA", "${profile?.bestRound ?: 0}", ToxicEmerald)
                                StatPill("BAJAS", "${profile?.totalKills ?: 0}", BrassAmber)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Continue Saved Match Banner if available
                if (latestSave != null) {
                    val map = ZombieMapId.fromId(latestSave.mapId)
                    Surface(
                        color = TacticalSurfaceVariant.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BrassAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CONTINUAR PARTIDA GUARDADA",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BrassAmber
                                )
                                Text(
                                    text = "${map.title} • Ronda ${latestSave.round} • ${latestSave.points} pts",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                            Button(
                                onClick = { onContinueLatestSave(latestSave) },
                                colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("continue_save_button")
                            ) {
                                Text("REANUDAR", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Primary Deploy CTA (Gas Station Principal Map)
                Button(
                    onClick = onQuickDeployGasStation,
                    colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("play_gas_station_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "DESPLEGAR: ESTACIÓN DESIERTA",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Tactical Menu Grid / List
                MenuActionCard(
                    icon = Icons.Filled.LocalGasStation,
                    title = "SELECCIONAR MAPA",
                    subtitle = "Estación Desierta (Ray Gun) • Búnker 115 (Espada Verde) • Callejón (Wunderwaffe)",
                    accent = ToxicEmerald,
                    tag = "map_select_button",
                    onClick = onOpenMapSelect
                )
                Spacer(Modifier.height(10.dp))

                MenuActionCard(
                    icon = Icons.Filled.Groups,
                    title = "MULTIJUGADOR ONLINE Y LOCAL (LAN)",
                    subtitle = "Salas cooperativas con código en la nube o partidas LAN Wi-Fi sin internet",
                    accent = BrassAmber,
                    tag = "multiplayer_button",
                    onClick = onOpenMultiplayer
                )
                Spacer(Modifier.height(10.dp))

                MenuActionCard(
                    icon = Icons.Filled.BookmarkAdded,
                    title = "PARTIDAS GUARDADAS (${savedMatches.size})",
                    subtitle = "Carga tus rondas, perks, Pack-a-Punch y puertas abiertas desde la nube",
                    accent = MaterialTheme.colorScheme.secondary,
                    tag = "saved_games_button",
                    onClick = onOpenSavedGames
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MenuCompactCard(
                        icon = Icons.Filled.Person,
                        title = "ARMAMENTO Y HÉROE",
                        subtitle = "Armas, Perks y Modelo 3D",
                        accent = BloodCrimson,
                        tag = "armory_button",
                        onClick = onOpenArmory,
                        modifier = Modifier.weight(1f)
                    )
                    MenuCompactCard(
                        icon = Icons.Filled.Gamepad,
                        title = "CONTROLES",
                        subtitle = "Táctil, Mando y Teclado",
                        accent = ToxicEmerald,
                        tag = "controls_button",
                        onClick = onOpenControls,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(ObsidianBg.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = "$label ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun MenuActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = TacticalSurface.copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MenuCompactCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TacticalSurface.copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
