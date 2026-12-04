package com.example.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SavedMatch
import com.example.data.model.WeaponCatalog
import com.example.data.model.ZombieMapId
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.ToxicEmerald

@Composable
fun SavedGamesScreen(
    savedMatches: List<SavedMatch>,
    onResume: (SavedMatch) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("saves_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text("PARTIDAS GUARDADAS", style = MaterialTheme.typography.headlineLarge, color = BrassAmber)
            }
            Spacer(Modifier.height(12.dp))

            if (savedMatches.isEmpty()) {
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.BookmarkRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.height(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No hay partidas guardadas todavía", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Tu progreso se guarda automáticamente al subir de ronda o al pulsar Guardar en el menú de pausa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(savedMatches, key = { it.id }) { match ->
                        val map = ZombieMapId.fromId(match.mapId)
                        val w1 = WeaponCatalog.byId(match.primaryWeaponId)
                        val w1Name = if (match.primaryPapped) w1.papName else w1.name
                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(map.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                        Text(
                                            "Ronda ${match.round} • ${match.points} pts • ${match.kills} bajas",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BrassAmber
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDelete(match.id) },
                                        modifier = Modifier.testTag("delete_save_${match.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar partida", tint = BloodCrimson)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Arma: $w1Name • Perks: ${match.perks.size} • Electricidad: ${if (match.powerOn) "ON" else "OFF"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onResume(match) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("resume_save_${match.id}")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("REANUDAR DESDE RONDA ${match.round}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
