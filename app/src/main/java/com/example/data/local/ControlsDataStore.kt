package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ControlAction
import com.example.data.model.ControlsConfig
import com.example.data.model.TouchButtonPlacement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.controlsDataStore by preferencesDataStore(name = "ghosts_controls_prefs")

class ControlsDataStore(private val context: Context) {
    private val keyConfigJson = stringPreferencesKey("controls_config_v1")

    val controlsFlow: Flow<ControlsConfig> = context.controlsDataStore.data.map { prefs ->
        val raw = prefs[keyConfigJson]
        if (raw.isNullOrBlank()) ControlsConfig()
        else decodeConfig(raw)
    }

    suspend fun saveConfig(config: ControlsConfig) {
        context.controlsDataStore.edit { prefs ->
            prefs[keyConfigJson] = encodeConfig(config)
        }
    }

    suspend fun resetDefaults() {
        saveConfig(ControlsConfig())
    }

    private fun encodeConfig(config: ControlsConfig): String {
        val root = JSONObject()
        root.put("aimSensitivity", config.aimSensitivity.toDouble())
        root.put("touchOpacity", config.touchOpacity.toDouble())
        root.put("globalTouchScale", config.globalTouchScale.toDouble())
        root.put("invertY", config.invertY)
        root.put("autoSprint", config.autoSprint)

        val placementsObj = JSONObject()
        config.placements.forEach { (action, p) ->
            placementsObj.put(
                action.name,
                JSONObject().apply {
                    put("x", p.xFraction.toDouble())
                    put("y", p.yFraction.toDouble())
                    put("s", p.scale.toDouble())
                }
            )
        }
        root.put("placements", placementsObj)

        val keysObj = JSONObject()
        config.keyBindings.forEach { (action, code) -> keysObj.put(action.name, code) }
        root.put("keys", keysObj)

        val padObj = JSONObject()
        config.gamepadBindings.forEach { (action, code) -> padObj.put(action.name, code) }
        root.put("pad", padObj)

        return root.toString()
    }

    private fun decodeConfig(raw: String): ControlsConfig {
        return try {
            val root = JSONObject(raw)
            val placements = ControlsConfig.defaultPlacements().toMutableMap()
            val placementsObj = root.optJSONObject("placements")
            if (placementsObj != null) {
                ControlAction.entries.forEach { action ->
                    val item = placementsObj.optJSONObject(action.name)
                    if (item != null) {
                        placements[action] = TouchButtonPlacement(
                            xFraction = item.optDouble("x", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                            yFraction = item.optDouble("y", 0.5).toFloat().coerceIn(0.10f, 0.92f),
                            scale = item.optDouble("s", 1.0).toFloat().coerceIn(0.6f, 1.7f)
                        )
                    }
                }
            }

            val keys = ControlsConfig.defaultKeyBindings().toMutableMap()
            val keysObj = root.optJSONObject("keys")
            if (keysObj != null) {
                ControlAction.entries.forEach { action ->
                    if (keysObj.has(action.name)) keys[action] = keysObj.getInt(action.name)
                }
            }

            val pad = ControlsConfig.defaultGamepadBindings().toMutableMap()
            val padObj = root.optJSONObject("pad")
            if (padObj != null) {
                ControlAction.entries.forEach { action ->
                    if (padObj.has(action.name)) pad[action] = padObj.getInt(action.name)
                }
            }

            ControlsConfig(
                aimSensitivity = root.optDouble("aimSensitivity", 1.4).toFloat().coerceIn(0.2f, 4.5f),
                touchOpacity = root.optDouble("touchOpacity", 0.78).toFloat().coerceIn(0.25f, 1.0f),
                globalTouchScale = root.optDouble("globalTouchScale", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                invertY = root.optBoolean("invertY", false),
                autoSprint = root.optBoolean("autoSprint", false),
                placements = placements,
                keyBindings = keys,
                gamepadBindings = pad
            )
        } catch (_: Exception) {
            ControlsConfig()
        }
    }
}
