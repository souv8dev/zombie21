package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.ControlAction
import com.example.data.model.ControlsConfig
import com.example.data.model.MovementPosture
import com.example.data.model.TouchButtonPlacement
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.ZombieGameSurface
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.ToxicEmerald
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameScreen(
    simulation: GameSimulation,
    controlsConfig: ControlsConfig,
    inputBridge: HardwareInputBridge,
    isSolo: Boolean,
    onSaveProgress: () -> Unit,
    onSaveAndExit: () -> Unit,
    onExitWithoutSaving: () -> Unit,
    onRetryMatch: () -> Unit,
    onOpenControls: () -> Unit
) {
    var hud by remember(simulation) { mutableStateOf(simulation.snapshotHud()) }
    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    BackHandler {
        isPaused = !isPaused
        simulation.setPaused(isPaused)
    }

    DisposableEffect(simulation, controlsConfig) {
        inputBridge.simulation = simulation
        inputBridge.config = controlsConfig
        onDispose {
            if (inputBridge.simulation === simulation) {
                inputBridge.simulation = null
            }
        }
    }

    LaunchedEffect(simulation, isPaused) {
        simulation.setPaused(isPaused)
        while (true) {
            inputBridge.tickAnalogLook(0.033f)
            hud = simulation.snapshotHud()
            delay(33L)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val density = LocalDensity.current
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }

        // 1. 3D OpenGL ES 3.0 FPS World
        ZombieGameSurface(
            simulation = simulation,
            aimSensitivity = controlsConfig.aimSensitivity,
            invertY = controlsConfig.invertY,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Blood Damage Vignette
        if (hud.damageFlash > 0.01f || hud.health < 45) {
            val alpha = (hud.damageFlash * 0.6f + if (hud.health < 45) 0.22f else 0f).coerceIn(0f, 0.72f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, BloodCrimson.copy(alpha = alpha)),
                            radius = maxOf(screenWidthPx, screenHeightPx) * 0.72f
                        )
                    )
            )
        }

        // 3. Round Transition / Nuke Flash
        if (hud.roundTransitionFlash > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ToxicEmerald.copy(alpha = hud.roundTransitionFlash * 0.14f))
            )
        }

        // 4. Center Crosshair & Hitmarker
        if (!isPaused && !hud.isGameOver) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                if (!hud.isAds) {
                    val gap = if (hud.posture == MovementPosture.STAND) 10f else 6f
                    val len = 14f
                    val cColor = when {
                        hud.weaponId == "ray_gun" || hud.weaponId == "crucible_sword" -> ToxicEmerald
                        hud.isPapped -> ElectricCyan
                        else -> Color.White.copy(alpha = 0.85f)
                    }
                    drawLine(cColor, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.5f)
                    drawLine(cColor, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.5f)
                    drawLine(cColor, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.5f)
                    drawLine(cColor, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.5f)
                } else {
                    drawCircle(ToxicEmerald, radius = 3f, center = Offset(cx, cy))
                }

                if (hud.hitMarkerTimer > 0f) {
                    val hmColor = if (hud.headshotHit) BloodCrimson else Color.White
                    val d1 = 7f
                    val d2 = 17f
                    drawLine(hmColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), strokeWidth = 3.2f)
                    drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), strokeWidth = 3.2f)
                    drawLine(hmColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), strokeWidth = 3.2f)
                    drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), strokeWidth = 3.2f)
                }
            }
        }

        // 5. COD Zombies Tactical HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Round + Active Powerups + Points + Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${hud.round}",
                            style = MaterialTheme.typography.displayLarge,
                            color = BloodCrimson
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("RONDA", style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                            Text("ZOMBIES: ${hud.zombiesRemaining}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Text(
                                if (hud.powerOn) "ENERGÍA: ON" else "ENERGÍA: OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.powerOn) ToxicEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hud.instaKillTimer > 0f) {
                            PowerUpChip("INSTA-KILL ${hud.instaKillTimer.toInt()}s", BloodCrimson)
                        }
                        if (hud.doublePointsTimer > 0f) {
                            PowerUpChip("x2 PTS ${hud.doublePointsTimer.toInt()}s", BrassAmber)
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = TacticalSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, BrassAmber.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.End) {
                                Text("${hud.points} PTS", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                                Text("${hud.kills} BAJAS • ${hud.headshots} HS", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                simulation.soundEngine.muted = isMuted
                            }
                        ) {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Sonido",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                isPaused = true
                                simulation.setPaused(true)
                            },
                            modifier = Modifier.testTag("pause_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pausar", tint = Color.White)
                        }
                    }
                }
            }

            // Center Banners & Interact Prompt
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hud.bannerText != null) {
                    Text(
                        text = hud.bannerText!!,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ToxicEmerald,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(ObsidianBg.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (hud.mysteryBoxSpinningWeapon != null) {
                    Text(
                        text = "CAJA MISTERIOSA: ${hud.mysteryBoxSpinningWeapon}",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrassAmber,
                        modifier = Modifier
                            .background(ObsidianBg.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (hud.interactPrompt != null && !isPaused && !hud.isGameOver) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .border(
                                1.5.dp,
                                if (hud.canAffordInteract) ToxicEmerald else BloodCrimson,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { simulation.triggerInteract() }
                            .testTag("hud_interact_prompt")
                    ) {
                        Text(
                            text = hud.interactPrompt!!,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hud.canAffordInteract) ToxicEmerald else Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Bottom HUD Strip: Perks + Health (Left) | Weapon + Ammo (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.widthIn(max = 200.dp)) {
                    if (hud.perks.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            hud.perks.forEach { perk ->
                                val c = Color(perk.colorHex)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(c.copy(alpha = 0.28f), RoundedCornerShape(4.dp))
                                        .border(1.dp, c, RoundedCornerShape(4.dp))
                                ) {
                                    Text(perk.shortCode, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Text("SALUD ${hud.health}/${hud.maxHealth} • ${hud.posture.wireName.uppercase()}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    LinearProgressIndicator(
                        progress = { (hud.health.toFloat() / hud.maxHealth.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = if (hud.health > 75) ToxicEmerald else BloodCrimson,
                        trackColor = TacticalSurface,
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = hud.weaponName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hud.isPapped) ElectricCyan else if (hud.weaponId == "crucible_sword" || hud.weaponId == "ray_gun") ToxicEmerald else Color.White
                    )
                    Text(
                        text = if (hud.isReloading) "RECARGANDO..." else "${hud.ammoInMag} / ${hud.reserveAmmo}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (hud.ammoInMag <= 3) BloodCrimson else BrassAmber
                    )
                    Text(
                        text = "GRANADAS: ${hud.grenades} • ARMA ${hud.activeSlot + 1}/${hud.slotCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        // 6. Customizable Touch Controls Overlay
        if (!isPaused && !hud.isGameOver) {
            TouchControlsLayer(
                config = controlsConfig,
                simulation = simulation,
                hud = hud,
                widthPx = screenWidthPx,
                heightPx = screenHeightPx
            )
        }

        // 7. Pause / Save / GameOver Overlay
        if (isPaused || hud.isGameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(0.9f)
                        .border(1.5.dp, if (hud.isGameOver) BloodCrimson else ToxicEmerald, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (hud.isGameOver) "FIN DE LA PARTIDA" else "MENÚ DE PAUSA",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (hud.isGameOver) BloodCrimson else ToxicEmerald
                        )
                        Text(
                            text = "${hud.mapId.title} • Ronda ${hud.round} • ${hud.kills} bajas",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrassAmber
                        )
                        if (saveFeedback != null) {
                            Text(saveFeedback!!, style = MaterialTheme.typography.bodyMedium, color = ToxicEmerald)
                        }

                        if (!hud.isGameOver) {
                            Button(
                                onClick = {
                                    isPaused = false
                                    simulation.setPaused(false)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_game_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text("REANUDAR COMBATE", fontWeight = FontWeight.Bold)
                            }
                            if (isSolo) {
                                Button(
                                    onClick = {
                                        onSaveProgress()
                                        saveFeedback = "Progreso guardado en la nube"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = ObsidianBg),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_progress_button")
                                ) {
                                    Icon(Icons.Filled.BookmarkAdded, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("GUARDAR PROGRESO", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onSaveAndExit,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_and_exit_button")
                                ) {
                                    Text("GUARDAR Y SALIR AL MENÚ", color = Color.White)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenControls,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Tune, null, tint = ToxicEmerald)
                                Spacer(Modifier.width(6.dp))
                                Text("PERSONALIZAR CONTROLES", color = ToxicEmerald)
                            }
                        } else {
                            Button(
                                onClick = onRetryMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retry_match_button")
                            ) {
                                Icon(Icons.Filled.Refresh, null)
                                Spacer(Modifier.width(6.dp))
                                Text("REINTENTAR", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = onExitWithoutSaving,
                            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("exit_match_button")
                        ) {
                            Text("SALIR AL MENÚ PRINCIPAL", color = BloodCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerUpChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun TouchControlsLayer(
    config: ControlsConfig,
    simulation: GameSimulation,
    hud: HudSnapshot,
    widthPx: Float,
    heightPx: Float
) {
    val density = LocalDensity.current
    val alpha = config.touchOpacity

    // Virtual Analog Move Joystick
    val joyPlace = config.placements[ControlAction.MOVE_JOYSTICK] ?: TouchButtonPlacement(0.14f, 0.76f)
    val joySize = 96.dp * joyPlace.scale * config.globalTouchScale
    val joySizePx = with(density) { joySize.toPx() }
    val joyX = (joyPlace.xFraction * widthPx - joySizePx * 0.5f).roundToInt()
    val joyY = (joyPlace.yFraction * heightPx - joySizePx * 0.5f).roundToInt()

    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(joyX, joyY) }
            .size(joySize)
            .alpha(alpha)
            .background(TacticalSurface.copy(alpha = 0.55f), CircleShape)
            .border(1.5.dp, ToxicEmerald.copy(alpha = 0.75f), CircleShape)
            .pointerInput(joySizePx) {
                val maxRadius = joySizePx * 0.42f
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        simulation.moveRightInput = 0f
                        simulation.moveForwardInput = 0f
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        simulation.moveRightInput = 0f
                        simulation.moveForwardInput = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var nx = knobX + dragAmount.x
                        var ny = knobY + dragAmount.y
                        val dist = sqrt(nx * nx + ny * ny)
                        if (dist > maxRadius && dist > 0.01f) {
                            nx = (nx / dist) * maxRadius
                            ny = (ny / dist) * maxRadius
                        }
                        knobX = nx
                        knobY = ny
                        simulation.moveRightInput = (nx / maxRadius).coerceIn(-1f, 1f)
                        simulation.moveForwardInput = (-ny / maxRadius).coerceIn(-1f, 1f)
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(joySize * 0.42f)
                .background(ToxicEmerald.copy(alpha = 0.75f), CircleShape)
        )
    }

    // Action Touch Buttons
    fun placeBtn(action: ControlAction): Triple<Int, Int, androidx.compose.ui.unit.Dp> {
        val p = config.placements[action] ?: TouchButtonPlacement(0.8f, 0.7f)
        val size = 50.dp * p.scale * config.globalTouchScale
        val px = with(density) { size.toPx() }
        return Triple((p.xFraction * widthPx - px * 0.5f).roundToInt(), (p.yFraction * heightPx - px * 0.5f).roundToInt(), size)
    }

    // FIRE (Hold)
    val (fx, fy, fs) = placeBtn(ControlAction.FIRE)
    HoldTouchButton("FIRE", BloodCrimson, fx, fy, fs, alpha, "touch_fire") { held -> simulation.fireHeld = held }

    // ADS (Hold)
    val (ax, ay, `as`) = placeBtn(ControlAction.ADS)
    HoldTouchButton("ADS", ElectricCyan, ax, ay, `as`, alpha, "touch_ads") { held -> simulation.adsHeld = held }

    // SPRINT (Hold)
    val (sx, sy, ss) = placeBtn(ControlAction.SPRINT)
    HoldTouchButton("RUN", BrassAmber, sx, sy, ss, alpha, "touch_sprint") { held -> simulation.sprintHeld = held }

    // Tap Buttons
    val tapButtons = listOf(
        Triple(ControlAction.RELOAD, "R", ToxicEmerald) to { simulation.triggerReload() },
        Triple(ControlAction.MELEE, "KNIFE", BloodCrimson) to { simulation.triggerMelee() },
        Triple(ControlAction.GRENADE, "FRAG", BrassAmber) to { simulation.triggerGrenade() },
        Triple(ControlAction.JUMP, "JUMP", Color.White) to { simulation.triggerJump() },
        Triple(ControlAction.CROUCH, "SLIDE", BrassAmber) to { simulation.triggerCrouchOrSlide() },
        Triple(ControlAction.PRONE, "PRONE", Color.White) to { simulation.triggerProne() },
        Triple(ControlAction.DIVE, "DIVE", ElectricCyan) to { simulation.triggerDolphinDive() },
        Triple(ControlAction.SWITCH_WEAPON, "SWAP", ToxicEmerald) to { simulation.triggerSwitchWeapon() }
    )

    tapButtons.forEach { (meta, onTap) ->
        val (action, label, color) = meta
        val (bx, by, bs) = placeBtn(action)
        TapTouchButton(label, color, bx, by, bs, alpha, "touch_${action.name.lowercase()}", onTap)
    }

    if (hud.interactPrompt != null) {
        val (ix, iy, isize) = placeBtn(ControlAction.INTERACT)
        TapTouchButton("USE", ToxicEmerald, ix, iy, isize, alpha, "touch_interact") {
            simulation.triggerInteract()
        }
    }
}

@Composable
private fun HoldTouchButton(
    label: String,
    accent: Color,
    x: Int,
    y: Int,
    size: androidx.compose.ui.unit.Dp,
    alpha: Float,
    tag: String,
    onHoldChange: (Boolean) -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(x, y) }
            .size(size)
            .alpha(alpha)
            .background(accent.copy(alpha = 0.28f), CircleShape)
            .border(1.5.dp, accent, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHoldChange(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            onHoldChange(false)
                        }
                    }
                )
            }
            .testTag(tag)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun TapTouchButton(
    label: String,
    accent: Color,
    x: Int,
    y: Int,
    size: androidx.compose.ui.unit.Dp,
    alpha: Float,
    tag: String,
    onTap: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(x, y) }
            .size(size)
            .alpha(alpha)
            .background(TacticalSurface.copy(alpha = 0.72f), CircleShape)
            .border(1.5.dp, accent, CircleShape)
            .clickable(onClick = onTap)
            .testTag(tag)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
