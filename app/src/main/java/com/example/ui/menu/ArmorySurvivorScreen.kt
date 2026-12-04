package com.example.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PerkType
import com.example.data.model.WeaponCatalog
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceVariant
import com.example.ui.theme.ToxicEmerald

@Composable
fun ArmorySurvivorScreen(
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
        Column(modifier = Modifier.widthIn(max = 680.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("armory_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text("ARMAMENTO Y SUPERVIVIENTE", style = MaterialTheme.typography.headlineLarge, color = ToxicEmerald)
            }
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Protagonist Dossier
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ToxicEmerald.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_survivor),
                            contentDescription = "Superviviente Ghosts Zombies",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(110.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, BrassAmber, RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PROTAGONISTA • MODELO 3D", style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                            Text("Superviviente Táctico", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "• Camisa blanca formal manchada de sangre\n" +
                                "• Pantalón negro formal de vestir\n" +
                                "• Vendajes de herida cruzando la palma y el pulgar (nudillos libres)\n" +
                                "• Curita en el puente de la nariz, pelo corto despeinado, barba/bigote muy cortos y rasguños",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Perks Section
                Text("SISTEMA DE 7 PERKS AVANZADO", style = MaterialTheme.typography.headlineMedium, color = BrassAmber)
                PerkType.entries.forEach { perk ->
                    val perkColor = Color(perk.colorHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TacticalSurface, RoundedCornerShape(8.dp))
                            .border(1.dp, perkColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .background(perkColor.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .border(1.dp, perkColor, RoundedCornerShape(6.dp))
                        ) {
                            Text(perk.shortCode, style = MaterialTheme.typography.labelLarge, color = perkColor)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${perk.title} • ${perk.cost} pts", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(perk.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Weapons & Pack-a-Punch
                Text("ARSENAL Y PACK-A-PUNCH", style = MaterialTheme.typography.headlineMedium, color = ToxicEmerald)
                WeaponCatalog.all.forEach { w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TacticalSurfaceVariant, RoundedCornerShape(8.dp))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("Pack-a-Punch: ${w.papName}", style = MaterialTheme.typography.labelLarge, color = ToxicEmerald)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("DMG ${w.damage} → ${w.papDamage}", style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                            Text("MAG ${w.magSize} → ${w.papMagSize}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
