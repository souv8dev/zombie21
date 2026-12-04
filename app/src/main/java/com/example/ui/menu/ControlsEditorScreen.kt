package com.example.ui.menu

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.ControlAction
import com.example.data.model.ControlsConfig
import com.example.data.model.TouchButtonPlacement
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceVariant
import com.example.ui.theme.ToxicEmerald
import kotlin.math.roundToInt

@Composable
fun ControlsEditorScreen(
    initialConfig: ControlsConfig,
    onSave: (ControlsConfig) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedTouchAction by remember { mutableStateOf(ControlAction.FIRE) }
    var waitingRebindAction by remember { mutableStateOf<ControlAction?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(waitingRebindAction) {
        if (waitingRebindAction != null) {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { keyEv ->
                val target = waitingRebindAction ?: return@onKeyEvent false
                val nativeCode = keyEv.nativeKeyEvent.keyCode
                if (nativeCode != KeyEvent.KEYCODE_UNKNOWN) {
                    if (selectedTab == 1) {
                        draft = draft.copy(keyBindings = draft.keyBindings + (target to nativeCode))
                    } else if (selectedTab == 2) {
                        draft = draft.copy(gamepadBindings = draft.gamepadBindings + (target to nativeCode))
                    }
                    waitingRebindAction = null
                    true
                } else false
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("controls_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Text("PERSONALIZAR CONTROLES", style = MaterialTheme.typography.headlineMedium, color = ToxicEmerald)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = {
                    draft = ControlsConfig()
                    onReset()
                }) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Restablecer", tint = BrassAmber)
                }
                Button(
                    onClick = { onSave(draft) },
                    colors = ButtonDefaults.buttonColors(containerColor = ToxicEmerald, contentColor = ObsidianBg),
                    modifier = Modifier.testTag("save_controls_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("GUARDAR", fontWeight = FontWeight.Bold)
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = TacticalSurface, contentColor = ToxicEmerald) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("TÁCTIL") }, icon = { Icon(Icons.Filled.TouchApp, null) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("TECLADO") }, icon = { Icon(Icons.Filled.Keyboard, null) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("MANDO") }, icon = { Icon(Icons.Filled.Gamepad, null) })
        }

        when (selectedTab) {
            0 -> {
                // Visual Touch Layout Drag & Resize Editor + Sensitivity
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Text(
                        "Arrastra cualquier botón o el joystick para moverlo. Seleccionado: ${selectedTouchAction.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrassAmber
                    )
                    Spacer(Modifier.height(6.dp))
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(TacticalSurfaceVariant, RoundedCornerShape(10.dp))
                            .border(1.5.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    ) {
                        val density = LocalDensity.current
                        val widthPx = with(density) { maxWidth.toPx() }
                        val heightPx = with(density) { maxHeight.toPx() }

                        draft.placements.forEach { (action, placement) ->
                            val isSelected = action == selectedTouchAction
                            val btnSize = (if (action == ControlAction.MOVE_JOYSTICK) 76.dp else 46.dp) * placement.scale * draft.globalTouchScale
                            val btnPx = with(density) { btnSize.toPx() }
                            val offsetX = (placement.xFraction * widthPx - btnPx * 0.5f).roundToInt()
                            val offsetY = (placement.yFraction * heightPx - btnPx * 0.5f).roundToInt()

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .offset { IntOffset(offsetX, offsetY) }
                                    .size(btnSize)
                                    .background(
                                        if (isSelected) ToxicEmerald.copy(alpha = 0.42f) else TacticalSurface.copy(alpha = draft.touchOpacity),
                                        CircleShape
                                    )
                                    .border(
                                        if (isSelected) 2.5.dp else 1.5.dp,
                                        if (isSelected) ToxicEmerald else BrassAmber.copy(alpha = 0.7f),
                                        CircleShape
                                    )
                                    .pointerInput(action, widthPx, heightPx) {
                                        detectDragGestures(
                                            onDragStart = { selectedTouchAction = action },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val current = draft.placements[action] ?: TouchButtonPlacement(0.5f, 0.5f)
                                                val nx = (current.xFraction + dragAmount.x / widthPx).coerceIn(0.06f, 0.94f)
                                                val ny = (current.yFraction + dragAmount.y / heightPx).coerceIn(0.10f, 0.90f)
                                                draft = draft.copy(
                                                    placements = draft.placements + (action to current.copy(xFraction = nx, yFraction = ny))
                                                )
                                            }
                                        )
                                    }
                                    .clickable { selectedTouchAction = action }
                            ) {
                                Text(
                                    text = shortActionTag(action),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    val selectedPlacement = draft.placements[selectedTouchAction] ?: TouchButtonPlacement(0.5f, 0.5f)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Tamaño (${shortActionTag(selectedTouchAction)})", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(120.dp))
                        Slider(
                            value = selectedPlacement.scale,
                            onValueChange = { s ->
                                draft = draft.copy(placements = draft.placements + (selectedTouchAction to selectedPlacement.copy(scale = s)))
                            },
                            valueRange = 0.65f..1.65f,
                            colors = SliderDefaults.colors(thumbColor = ToxicEmerald, activeTrackColor = ToxicEmerald),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Sensibilidad ${String.format("%.1f", draft.aimSensitivity)}", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(120.dp))
                        Slider(
                            value = draft.aimSensitivity,
                            onValueChange = { draft = draft.copy(aimSensitivity = it) },
                            valueRange = 0.4f..3.5f,
                            colors = SliderDefaults.colors(thumbColor = BrassAmber, activeTrackColor = BrassAmber),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Invertir Y", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = draft.invertY, onCheckedChange = { draft = draft.copy(invertY = it) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Sprint", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = draft.autoSprint, onCheckedChange = { draft = draft.copy(autoSprint = it) })
                        }
                    }
                }
            }
            1, 2 -> {
                val isKeyboard = selectedTab == 1
                val map = if (isKeyboard) draft.keyBindings else draft.gamepadBindings
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (isKeyboard) "Teclado físico (WASD para moverse + teclas asignadas). Toca una acción y pulsa una tecla para reasignar."
                        else "Mando / Gamepad (Sticks analógicos + L2/R2 + botones). Toca una acción y pulsa un botón del mando.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrassAmber
                    )
                    if (waitingRebindAction != null) {
                        Text(
                            "PULSA UNA TECLA O BOTÓN PARA: ${waitingRebindAction!!.label.uppercase()}...",
                            style = MaterialTheme.typography.titleMedium,
                            color = ToxicEmerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ToxicEmerald.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .padding(10.dp)
                        )
                    }
                    ControlAction.entries.filter { it != ControlAction.MOVE_JOYSTICK }.forEach { action ->
                        val code = map[action] ?: KeyEvent.KEYCODE_UNKNOWN
                        val waiting = waitingRebindAction == action
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TacticalSurface, RoundedCornerShape(6.dp))
                                .border(1.dp, if (waiting) ToxicEmerald else TacticalBorder, RoundedCornerShape(6.dp))
                                .clickable { waitingRebindAction = action }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(action.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            OutlinedButton(onClick = { waitingRebindAction = action }) {
                                Text(
                                    if (waiting) "ESPERANDO..." else KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (waiting) ToxicEmerald else BrassAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortActionTag(action: ControlAction): String = when (action) {
    ControlAction.MOVE_JOYSTICK -> "MOVE"
    ControlAction.FIRE -> "FIRE"
    ControlAction.ADS -> "ADS"
    ControlAction.RELOAD -> "RELOAD"
    ControlAction.MELEE -> "KNIFE"
    ControlAction.GRENADE -> "FRAG"
    ControlAction.JUMP -> "JUMP"
    ControlAction.CROUCH -> "SLIDE"
    ControlAction.PRONE -> "PRONE"
    ControlAction.DIVE -> "DIVE"
    ControlAction.SPRINT -> "RUN"
    ControlAction.INTERACT -> "USE"
    ControlAction.SWITCH_WEAPON -> "SWAP"
}
