package com.example.ui.game

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.data.model.ControlAction
import com.example.data.model.ControlsConfig
import com.example.engine.GameSimulation
import kotlin.math.abs

class HardwareInputBridge {
    @Volatile var simulation: GameSimulation? = null
    @Volatile var config: ControlsConfig = ControlsConfig()

    private val pressedKeys = mutableSetOf<Int>()
    @Volatile var rightStickX: Float = 0f
    @Volatile var rightStickY: Float = 0f

    fun tickAnalogLook(dt: Float) {
        val sim = simulation ?: return
        if (abs(rightStickX) > 0.14f || abs(rightStickY) > 0.14f) {
            val sens = config.aimSensitivity * 145f * dt
            val dy = rightStickY * sens * (if (config.invertY) -1f else 1f)
            sim.addLookDelta(rightStickX * sens, dy)
        }
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val sim = simulation ?: return false
        val code = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false

        // Standard WASD + Arrow keys movement
        if (code == KeyEvent.KEYCODE_W || code == KeyEvent.KEYCODE_S ||
            code == KeyEvent.KEYCODE_A || code == KeyEvent.KEYCODE_D ||
            code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_LEFT ||
            code == KeyEvent.KEYCODE_DPAD_RIGHT
        ) {
            if (isDown) pressedKeys.add(code) else pressedKeys.remove(code)
            updateWasdVector(sim)
            return true
        }

        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val bindings = if (isGamepad) config.gamepadBindings else config.keyBindings
        val matchedAction = bindings.entries.firstOrNull { it.value == code }?.key

        if (matchedAction != null) {
            when (matchedAction) {
                ControlAction.FIRE -> sim.fireHeld = isDown
                ControlAction.ADS -> sim.adsHeld = isDown
                ControlAction.SPRINT -> sim.sprintHeld = isDown
                ControlAction.JUMP -> if (isDown && event.repeatCount == 0) sim.triggerJump()
                ControlAction.CROUCH -> if (isDown && event.repeatCount == 0) sim.triggerCrouchOrSlide()
                ControlAction.PRONE -> if (isDown && event.repeatCount == 0) sim.triggerProne()
                ControlAction.DIVE -> if (isDown && event.repeatCount == 0) sim.triggerDolphinDive()
                ControlAction.RELOAD -> if (isDown && event.repeatCount == 0) sim.triggerReload()
                ControlAction.MELEE -> if (isDown && event.repeatCount == 0) sim.triggerMelee()
                ControlAction.GRENADE -> if (isDown && event.repeatCount == 0) sim.triggerGrenade()
                ControlAction.INTERACT -> if (isDown && event.repeatCount == 0) sim.triggerInteract()
                ControlAction.SWITCH_WEAPON -> if (isDown && event.repeatCount == 0) sim.triggerSwitchWeapon()
                ControlAction.MOVE_JOYSTICK -> {}
            }
            return true
        }
        return false
    }

    fun handleGenericMotionEvent(event: MotionEvent): Boolean {
        val sim = simulation ?: return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == 0 &&
            (event.source and InputDevice.SOURCE_GAMEPAD) == 0
        ) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val lx = deadzone(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = deadzone(event.getAxisValue(MotionEvent.AXIS_Y))
        sim.moveRightInput = lx
        sim.moveForwardInput = -ly

        val rx = deadzone(event.getAxisValue(MotionEvent.AXIS_Z))
        val ry = deadzone(event.getAxisValue(MotionEvent.AXIS_RZ))
        rightStickX = rx
        rightStickY = -ry

        // Analog triggers (L2 = ADS, R2 = Fire)
        val rTrig = event.getAxisValue(MotionEvent.AXIS_RTRIGGER).coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
        val lTrig = event.getAxisValue(MotionEvent.AXIS_LTRIGGER).coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
        if (rTrig > 0.25f) sim.fireHeld = true else if (rTrig < 0.1f && KeyEvent.KEYCODE_BUTTON_R1 !in pressedKeys) sim.fireHeld = false
        if (lTrig > 0.25f) sim.adsHeld = true else if (lTrig < 0.1f) sim.adsHeld = false

        return true
    }

    private fun updateWasdVector(sim: GameSimulation) {
        var fwd = 0f
        var right = 0f
        if (KeyEvent.KEYCODE_W in pressedKeys || KeyEvent.KEYCODE_DPAD_UP in pressedKeys) fwd += 1f
        if (KeyEvent.KEYCODE_S in pressedKeys) fwd -= 1f
        if (KeyEvent.KEYCODE_D in pressedKeys || KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeys) right += 1f
        if (KeyEvent.KEYCODE_A in pressedKeys || KeyEvent.KEYCODE_DPAD_LEFT in pressedKeys) right -= 1f
        sim.moveForwardInput = fwd
        sim.moveRightInput = right
    }

    private fun deadzone(v: Float): Float = if (abs(v) < 0.14f) 0f else v
}
