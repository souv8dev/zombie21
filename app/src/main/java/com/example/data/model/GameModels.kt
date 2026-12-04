package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ZombieMapId(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val wonderWeaponId: String,
    val wonderWeaponName: String
) {
    GAS_STATION(
        id = "gas_station",
        title = "Estación Desierta",
        subtitle = "Ruta 66 • Mapa Principal",
        description = "Gasolinera aislada en mitad del desierto. Surtidores oxidados, tienda interior, taller mecánico, Caja Misteriosa, Perks y Pack-a-Punch.",
        wonderWeaponId = "ray_gun",
        wonderWeaponName = "Ray Gun"
    ),
    BUNKER_LAB(
        id = "bunker_lab",
        title = "Búnker Reactor 115",
        subtitle = "Sector Subterráneo • Contención",
        description = "Complejo militar subterráneo inundado de energía verde fosforescente. Pasillos cerrados, reactor central y armas experimentales.",
        wonderWeaponId = "crucible_sword",
        wonderWeaponName = "Espada Espectral"
    ),
    ASYLUM_ALLEY(
        id = "asylum_alley",
        title = "Callejón del Teatro",
        subtitle = "Distrito Kino • Zona Cero",
        description = "Callejón europeo bajo reflectores antiaéreos, patio en llamas, vestíbulo del teatro y escenario con Pack-a-Punch oculto.",
        wonderWeaponId = "wunderwaffe",
        wonderWeaponName = "Wunderwaffe DG-2"
    );

    companion object {
        fun fromId(raw: String): ZombieMapId =
            entries.firstOrNull { it.id == raw } ?: GAS_STATION
    }
}

enum class WeaponCategory {
    PISTOL, SHOTGUN, SMG, RIFLE, LMG, WONDER_GUN, WONDER_SWORD
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val papName: String,
    val category: WeaponCategory,
    val damage: Int,
    val papDamage: Int,
    val fireRateMs: Long,
    val reloadMs: Long,
    val magSize: Int,
    val papMagSize: Int,
    val reserveMax: Int,
    val papReserveMax: Int,
    val pellets: Int = 1,
    val spread: Float = 0.02f,
    val automatic: Boolean = false,
    val wallCost: Int = 0,
    val ammoCost: Int = 500,
    val isMeleeSpecial: Boolean = false,
    val isChainLightning: Boolean = false,
    val isExplosivePlasma: Boolean = false,
    val tracerColorHex: Long = 0xFFFFD166
)

object WeaponCatalog {
    val all: List<WeaponSpec> = listOf(
        WeaponSpec(
            id = "m1911",
            name = "M1911",
            papName = "Mustang & Sally",
            category = WeaponCategory.PISTOL,
            damage = 28,
            papDamage = 190,
            fireRateMs = 190L,
            reloadMs = 1350L,
            magSize = 8,
            papMagSize = 12,
            reserveMax = 80,
            papReserveMax = 120,
            spread = 0.018f,
            automatic = false,
            isExplosivePlasma = false,
            tracerColorHex = 0xFFFFD166
        ),
        WeaponSpec(
            id = "olympia",
            name = "Olympia",
            papName = "Hades",
            category = WeaponCategory.SHOTGUN,
            damage = 34,
            papDamage = 78,
            fireRateMs = 340L,
            reloadMs = 1800L,
            magSize = 2,
            papMagSize = 4,
            reserveMax = 38,
            papReserveMax = 64,
            pellets = 7,
            spread = 0.085f,
            wallCost = 500,
            ammoCost = 250
        ),
        WeaponSpec(
            id = "mp5",
            name = "MP5K",
            papName = "MP115 Kollider",
            category = WeaponCategory.SMG,
            damage = 32,
            papDamage = 68,
            fireRateMs = 88L,
            reloadMs = 1550L,
            magSize = 30,
            papMagSize = 45,
            reserveMax = 150,
            papReserveMax = 270,
            spread = 0.032f,
            automatic = true,
            wallCost = 1000,
            ammoCost = 500
        ),
        WeaponSpec(
            id = "remington",
            name = "R870 MCS",
            papName = "Refinisher",
            category = WeaponCategory.SHOTGUN,
            damage = 42,
            papDamage = 95,
            fireRateMs = 620L,
            reloadMs = 2000L,
            magSize = 6,
            papMagSize = 10,
            reserveMax = 48,
            papReserveMax = 80,
            pellets = 8,
            spread = 0.075f,
            wallCost = 1200,
            ammoCost = 600
        ),
        WeaponSpec(
            id = "ak47",
            name = "AK-47",
            papName = "Reznov's Revenge",
            category = WeaponCategory.RIFLE,
            damage = 48,
            papDamage = 105,
            fireRateMs = 105L,
            reloadMs = 1750L,
            magSize = 30,
            papMagSize = 45,
            reserveMax = 180,
            papReserveMax = 315,
            spread = 0.025f,
            automatic = true,
            wallCost = 1500,
            ammoCost = 750
        ),
        WeaponSpec(
            id = "m4a1",
            name = "M4A1 Ghosts",
            papName = "Xeno Striker",
            category = WeaponCategory.RIFLE,
            damage = 44,
            papDamage = 98,
            fireRateMs = 85L,
            reloadMs = 1600L,
            magSize = 32,
            papMagSize = 50,
            reserveMax = 192,
            papReserveMax = 350,
            spread = 0.019f,
            automatic = true,
            wallCost = 1600,
            ammoCost = 800
        ),
        WeaponSpec(
            id = "rpd",
            name = "RPD",
            papName = "Relativistic Punishment",
            category = WeaponCategory.LMG,
            damage = 54,
            papDamage = 115,
            fireRateMs = 95L,
            reloadMs = 2600L,
            magSize = 100,
            papMagSize = 150,
            reserveMax = 300,
            papReserveMax = 600,
            spread = 0.030f,
            automatic = true
        ),
        WeaponSpec(
            id = "ray_gun",
            name = "Ray Gun",
            papName = "Porter's X2 Ray Gun",
            category = WeaponCategory.WONDER_GUN,
            damage = 320,
            papDamage = 650,
            fireRateMs = 260L,
            reloadMs = 1750L,
            magSize = 20,
            papMagSize = 40,
            reserveMax = 160,
            papReserveMax = 240,
            spread = 0.008f,
            automatic = true,
            isExplosivePlasma = true,
            tracerColorHex = 0xFF2FE86B
        ),
        WeaponSpec(
            id = "crucible_sword",
            name = "Espada Espectral",
            papName = "Filo Verde del Abismo",
            category = WeaponCategory.WONDER_SWORD,
            damage = 500,
            papDamage = 1100,
            fireRateMs = 420L,
            reloadMs = 600L,
            magSize = 25,
            papMagSize = 50,
            reserveMax = 50,
            papReserveMax = 100,
            spread = 0.0f,
            automatic = false,
            isMeleeSpecial = true,
            tracerColorHex = 0xFF39FF14
        ),
        WeaponSpec(
            id = "wunderwaffe",
            name = "Wunderwaffe DG-2",
            papName = "Wunderwaffe DG-3 JZ",
            category = WeaponCategory.WONDER_GUN,
            damage = 420,
            papDamage = 880,
            fireRateMs = 520L,
            reloadMs = 2200L,
            magSize = 3,
            papMagSize = 6,
            reserveMax = 18,
            papReserveMax = 30,
            spread = 0.006f,
            automatic = false,
            isChainLightning = true,
            tracerColorHex = 0xFF38BDF8
        )
    )

    fun byId(id: String): WeaponSpec = all.firstOrNull { it.id == id } ?: all.first()

    fun mysteryBoxPool(mapId: ZombieMapId): List<WeaponSpec> {
        val base = listOf("mp5", "remington", "ak47", "m4a1", "rpd", "ray_gun")
        val ids = when (mapId) {
            ZombieMapId.GAS_STATION -> base
            ZombieMapId.BUNKER_LAB -> base + "crucible_sword"
            ZombieMapId.ASYLUM_ALLEY -> base + "wunderwaffe"
        }
        return ids.distinct().map { byId(it) }
    }
}

enum class PerkType(
    val id: String,
    val title: String,
    val cost: Int,
    val colorHex: Long,
    val shortCode: String,
    val description: String
) {
    JUGGERNOG("juggernog", "Juggernog", 2500, 0xFFD62828, "JUG", "Aumenta la salud máxima a 250 HP"),
    SPEED_COLA("speed_cola", "Speed Cola", 3000, 0xFF2FE86B, "SPD", "Recarga x2 más rápida y cambio veloz"),
    QUICK_REVIVE("quick_revive", "Quick Revive", 1500, 0xFF38BDF8, "REV", "Autorreanimación en solo y curación rápida"),
    DOUBLE_TAP("double_tap", "Double Tap II", 2000, 0xFFE5A93B, "DBL", "+35% cadencia y doble impacto por bala"),
    STAMIN_UP("stamin_up", "Stamin-Up", 2000, 0xFFF59E0B, "STM", "+25% velocidad de sprint y slide extendido"),
    PHD_FLOPPER("phd_flopper", "PHD Flopper", 2000, 0xFFA855F7, "PHD", "Cero daño explosivo y onda expansiva al hacer Dive"),
    MULE_KICK("mule_kick", "Mule Kick", 4000, 0xFF10B981, "MUL", "Lleva hasta 3 armas simultáneas");

    companion object {
        fun fromId(raw: String): PerkType? = entries.firstOrNull { it.id == raw }
    }
}

enum class MovementPosture(val wireName: String) {
    STAND("stand"),
    CROUCH("crouch"),
    PRONE("prone"),
    SLIDE("slide"),
    DIVE("dive");

    companion object {
        fun fromWire(raw: String): MovementPosture =
            entries.firstOrNull { it.wireName == raw } ?: STAND
    }
}

@Keep
@IgnoreExtraProperties
data class SurvivorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Ghost_01",
    val bestRound: Long = 0L,
    val totalKills: Long = 0L,
    val matchesPlayed: Long = 0L,
    val aimSensitivity: Double = 1.4,
    val touchScale: Double = 1.0,
    val invertY: Boolean = false,
    val autoSprint: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedMatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mapId: String = ZombieMapId.GAS_STATION.id,
    val round: Long = 1L,
    val points: Long = 500L,
    val kills: Long = 0L,
    val headshots: Long = 0L,
    val health: Long = 100L,
    val maxHealth: Long = 100L,
    val primaryWeaponId: String = "m1911",
    val primaryAmmoInMag: Long = 8L,
    val primaryReserveAmmo: Long = 80L,
    val primaryPapped: Boolean = false,
    val secondaryWeaponId: String = "",
    val secondaryAmmoInMag: Long = 0L,
    val secondaryReserveAmmo: Long = 0L,
    val secondaryPapped: Boolean = false,
    val thirdWeaponId: String = "",
    val thirdAmmoInMag: Long = 0L,
    val thirdReserveAmmo: Long = 0L,
    val thirdPapped: Boolean = false,
    val activeSlot: Long = 0L,
    val grenades: Long = 2L,
    val perks: List<String> = emptyList(),
    val openedDoors: List<String> = emptyList(),
    val powerOn: Boolean = false,
    val mysteryBoxUses: Long = 0L,
    val playerX: Double = 0.0,
    val playerZ: Double = 6.0,
    val playerYaw: Double = 0.0,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MultiplayerLobby(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val mapId: String = ZombieMapId.GAS_STATION.id,
    val status: String = "waiting",
    val round: Long = 1L,
    val powerOn: Boolean = false,
    val openedDoors: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LobbyPlayerState(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val lobbyId: String = "",
    val callsign: String = "Survivor",
    val memberUids: List<String> = emptyList(),
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 6.0,
    val yaw: Double = 0.0,
    val posture: String = "stand",
    val weaponId: String = "m1911",
    val health: Long = 100L,
    val points: Long = 500L,
    val kills: Long = 0L,
    val downed: Boolean = false,
    val ready: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
