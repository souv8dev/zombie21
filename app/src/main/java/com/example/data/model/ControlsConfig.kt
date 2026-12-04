package com.example.data.model

import android.view.KeyEvent

enum class ControlAction(val label: String) {
    FIRE("Disparar"),
    ADS("Apuntar (ADS)"),
    RELOAD("Recargar"),
    MELEE("Acuchillar"),
    GRENADE("Granada"),
    JUMP("Saltar"),
    CROUCH("Agachar / Slide"),
    PRONE("Cuerpo a tierra"),
    DIVE("Dolphin Dive"),
    SPRINT("Correr"),
    INTERACT("Interactuar"),
    SWITCH_WEAPON("Cambiar Arma"),
    MOVE_JOYSTICK("Joystick Movimiento")
}

data class TouchButtonPlacement(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f
)

data class ControlsConfig(
    val aimSensitivity: Float = 1.4f,
    val touchOpacity: Float = 0.78f,
    val globalTouchScale: Float = 1.0f,
    val invertY: Boolean = false,
    val autoSprint: Boolean = false,
    val placements: Map<ControlAction, TouchButtonPlacement> = defaultPlacements(),
    val keyBindings: Map<ControlAction, Int> = defaultKeyBindings(),
    val gamepadBindings: Map<ControlAction, Int> = defaultGamepadBindings()
) {
    companion object {
        fun defaultPlacements(): Map<ControlAction, TouchButtonPlacement> = mapOf(
            ControlAction.MOVE_JOYSTICK to TouchButtonPlacement(0.14f, 0.76f, 1.0f),
            ControlAction.SPRINT to TouchButtonPlacement(0.14f, 0.56f, 0.9f),
            ControlAction.FIRE to TouchButtonPlacement(0.86f, 0.72f, 1.15f),
            ControlAction.ADS to TouchButtonPlacement(0.74f, 0.62f, 0.95f),
            ControlAction.MELEE to TouchButtonPlacement(0.75f, 0.82f, 0.92f),
            ControlAction.GRENADE to TouchButtonPlacement(0.64f, 0.74f, 0.9f),
            ControlAction.RELOAD to TouchButtonPlacement(0.88f, 0.50f, 0.9f),
            ControlAction.JUMP to TouchButtonPlacement(0.88f, 0.34f, 0.92f),
            ControlAction.CROUCH to TouchButtonPlacement(0.77f, 0.42f, 0.9f),
            ControlAction.PRONE to TouchButtonPlacement(0.66f, 0.48f, 0.85f),
            ControlAction.DIVE to TouchButtonPlacement(0.66f, 0.33f, 0.85f),
            ControlAction.INTERACT to TouchButtonPlacement(0.50f, 0.66f, 1.0f),
            ControlAction.SWITCH_WEAPON to TouchButtonPlacement(0.50f, 0.86f, 0.95f)
        )

        fun defaultKeyBindings(): Map<ControlAction, Int> = mapOf(
            ControlAction.FIRE to KeyEvent.KEYCODE_F,
            ControlAction.ADS to KeyEvent.KEYCODE_Q,
            ControlAction.RELOAD to KeyEvent.KEYCODE_R,
            ControlAction.MELEE to KeyEvent.KEYCODE_V,
            ControlAction.GRENADE to KeyEvent.KEYCODE_G,
            ControlAction.JUMP to KeyEvent.KEYCODE_SPACE,
            ControlAction.CROUCH to KeyEvent.KEYCODE_C,
            ControlAction.PRONE to KeyEvent.KEYCODE_Z,
            ControlAction.DIVE to KeyEvent.KEYCODE_X,
            ControlAction.SPRINT to KeyEvent.KEYCODE_SHIFT_LEFT,
            ControlAction.INTERACT to KeyEvent.KEYCODE_E,
            ControlAction.SWITCH_WEAPON to KeyEvent.KEYCODE_TAB
        )

        fun defaultGamepadBindings(): Map<ControlAction, Int> = mapOf(
            ControlAction.FIRE to KeyEvent.KEYCODE_BUTTON_R1,
            ControlAction.ADS to KeyEvent.KEYCODE_BUTTON_L1,
            ControlAction.RELOAD to KeyEvent.KEYCODE_BUTTON_X,
            ControlAction.MELEE to KeyEvent.KEYCODE_BUTTON_THUMBR,
            ControlAction.GRENADE to KeyEvent.KEYCODE_BUTTON_R2,
            ControlAction.JUMP to KeyEvent.KEYCODE_BUTTON_A,
            ControlAction.CROUCH to KeyEvent.KEYCODE_BUTTON_B,
            ControlAction.PRONE to KeyEvent.KEYCODE_DPAD_DOWN,
            ControlAction.DIVE to KeyEvent.KEYCODE_BUTTON_L2,
            ControlAction.SPRINT to KeyEvent.KEYCODE_BUTTON_THUMBL,
            ControlAction.INTERACT to KeyEvent.KEYCODE_BUTTON_X,
            ControlAction.SWITCH_WEAPON to KeyEvent.KEYCODE_BUTTON_Y
        )
    }
}
