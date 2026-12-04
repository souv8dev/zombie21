package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ControlAction
import com.example.data.model.ControlsConfig
import com.example.data.model.SavedMatch
import com.example.data.model.TouchButtonPlacement
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.controlsDataStore by preferencesDataStore(name = "ghosts_controls_prefs")

class ControlsDataStore(private val context: Context) {
    private val keyConfigJson = stringPreferencesKey("controls_config_v1")
    private val keyLocalSavesJson = stringPreferencesKey("local_saved_matches_v1")

    val controlsFlow: Flow<ControlsConfig> = context.controlsDataStore.data.map { prefs ->
        val raw = prefs[keyConfigJson]
        if (raw.isNullOrBlank()) ControlsConfig()
        else decodeConfig(raw)
    }

    val savedMatchesFlow: Flow<List<SavedMatch>> = context.controlsDataStore.data.map { prefs ->
        val raw = prefs[keyLocalSavesJson]
        if (raw.isNullOrBlank()) emptyList()
        else decodeSavedMatches(raw)
    }

    suspend fun saveConfig(config: ControlsConfig) {
        context.controlsDataStore.edit { prefs ->
            prefs[keyConfigJson] = encodeConfig(config)
        }
    }

    suspend fun resetDefaults() {
        saveConfig(ControlsConfig())
    }

    suspend fun saveMatchLocally(saveId: String?, match: SavedMatch): String {
        val targetId = saveId?.takeIf { it.isNotBlank() } ?: "save_${match.mapId}"
        val nowSeconds = System.currentTimeMillis() / 1000L
        val stored = match.copy(
            id = targetId,
            updatedAt = Timestamp(nowSeconds, 0)
        )
        context.controlsDataStore.edit { prefs ->
            val current = prefs[keyLocalSavesJson]?.let { decodeSavedMatches(it) }.orEmpty()
                .filterNot { it.id == targetId }
            val updated = (listOf(stored) + current).take(12)
            prefs[keyLocalSavesJson] = encodeSavedMatches(updated)
        }
        return targetId
    }

    suspend fun deleteLocalMatch(saveId: String) {
        context.controlsDataStore.edit { prefs ->
            val current = prefs[keyLocalSavesJson]?.let { decodeSavedMatches(it) }.orEmpty()
                .filterNot { it.id == saveId }
            prefs[keyLocalSavesJson] = encodeSavedMatches(current)
        }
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

    private fun encodeSavedMatches(list: List<SavedMatch>): String {
        val arr = JSONArray()
        list.forEach { m ->
            val obj = JSONObject()
            obj.put("id", m.id)
            obj.put("userId", m.userId)
            obj.put("mapId", m.mapId)
            obj.put("round", m.round)
            obj.put("points", m.points)
            obj.put("kills", m.kills)
            obj.put("headshots", m.headshots)
            obj.put("health", m.health)
            obj.put("maxHealth", m.maxHealth)
            obj.put("primaryWeaponId", m.primaryWeaponId)
            obj.put("primaryAmmoInMag", m.primaryAmmoInMag)
            obj.put("primaryReserveAmmo", m.primaryReserveAmmo)
            obj.put("primaryPapped", m.primaryPapped)
            obj.put("secondaryWeaponId", m.secondaryWeaponId)
            obj.put("secondaryAmmoInMag", m.secondaryAmmoInMag)
            obj.put("secondaryReserveAmmo", m.secondaryReserveAmmo)
            obj.put("secondaryPapped", m.secondaryPapped)
            obj.put("thirdWeaponId", m.thirdWeaponId)
            obj.put("thirdAmmoInMag", m.thirdAmmoInMag)
            obj.put("thirdReserveAmmo", m.thirdReserveAmmo)
            obj.put("thirdPapped", m.thirdPapped)
            obj.put("activeSlot", m.activeSlot)
            obj.put("grenades", m.grenades)
            obj.put("perks", JSONArray(m.perks))
            obj.put("openedDoors", JSONArray(m.openedDoors))
            obj.put("powerOn", m.powerOn)
            obj.put("mysteryBoxUses", m.mysteryBoxUses)
            obj.put("playerX", m.playerX)
            obj.put("playerZ", m.playerZ)
            obj.put("playerYaw", m.playerYaw)
            obj.put("status", m.status)
            obj.put("updatedSec", m.updatedAt?.seconds ?: (System.currentTimeMillis() / 1000L))
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeSavedMatches(raw: String): List<SavedMatch> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val perksArr = o.optJSONArray("perks")
                    val perks = buildList {
                        if (perksArr != null) {
                            for (j in 0 until perksArr.length()) add(perksArr.optString(j))
                        }
                    }.filter { it.isNotBlank() }
                    val doorsArr = o.optJSONArray("openedDoors")
                    val doors = buildList {
                        if (doorsArr != null) {
                            for (j in 0 until doorsArr.length()) add(doorsArr.optString(j))
                        }
                    }.filter { it.isNotBlank() }
                    val sec = o.optLong("updatedSec", System.currentTimeMillis() / 1000L)
                    add(
                        SavedMatch(
                            id = o.optString("id"),
                            userId = o.optString("userId"),
                            mapId = o.optString("mapId", "gas_station"),
                            round = o.optLong("round", 1L),
                            points = o.optLong("points", 500L),
                            kills = o.optLong("kills", 0L),
                            headshots = o.optLong("headshots", 0L),
                            health = o.optLong("health", 100L),
                            maxHealth = o.optLong("maxHealth", 100L),
                            primaryWeaponId = o.optString("primaryWeaponId", "m1911"),
                            primaryAmmoInMag = o.optLong("primaryAmmoInMag", 8L),
                            primaryReserveAmmo = o.optLong("primaryReserveAmmo", 80L),
                            primaryPapped = o.optBoolean("primaryPapped", false),
                            secondaryWeaponId = o.optString("secondaryWeaponId", ""),
                            secondaryAmmoInMag = o.optLong("secondaryAmmoInMag", 0L),
                            secondaryReserveAmmo = o.optLong("secondaryReserveAmmo", 0L),
                            secondaryPapped = o.optBoolean("secondaryPapped", false),
                            thirdWeaponId = o.optString("thirdWeaponId", ""),
                            thirdAmmoInMag = o.optLong("thirdAmmoInMag", 0L),
                            thirdReserveAmmo = o.optLong("thirdReserveAmmo", 0L),
                            thirdPapped = o.optBoolean("thirdPapped", false),
                            activeSlot = o.optLong("activeSlot", 0L),
                            grenades = o.optLong("grenades", 2L),
                            perks = perks,
                            openedDoors = doors,
                            powerOn = o.optBoolean("powerOn", false),
                            mysteryBoxUses = o.optLong("mysteryBoxUses", 0L),
                            playerX = o.optDouble("playerX", 0.0),
                            playerZ = o.optDouble("playerZ", 6.0),
                            playerYaw = o.optDouble("playerYaw", 0.0),
                            status = o.optString("status", "active"),
                            updatedAt = Timestamp(sec, 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
