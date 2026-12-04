package com.example.engine

import com.example.data.model.PerkType
import com.example.data.model.ZombieMapId

enum class InteractType {
    DOOR, WALL_WEAPON, MYSTERY_BOX, PERK_MACHINE, PACK_A_PUNCH, POWER_SWITCH
}

data class WorldBox(
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float,
    val h: Float,
    val d: Float,
    val texTile: Int,
    val r: Float = 1f,
    val g: Float = 1f,
    val b: Float = 1f,
    val collidable: Boolean = true,
    val doorId: String? = null,
    val emissive: Float = 0f
)

data class InteractableNode(
    val id: String,
    val type: InteractType,
    val label: String,
    val cost: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val weaponId: String? = null,
    val perkType: PerkType? = null,
    val doorId: String? = null,
    val requiredDoorId: String? = null
)

data class PointLightSpec(
    val x: Float,
    val y: Float,
    val z: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val radius: Float,
    val flicker: Boolean = false
)

data class ZombieSpawnPoint(
    val x: Float,
    val z: Float,
    val requiredDoorId: String? = null
)

data class ZombieMapLayout(
    val mapId: ZombieMapId,
    val spawnX: Float,
    val spawnZ: Float,
    val fogColor: FloatArray,
    val ambientColor: FloatArray,
    val boxes: List<WorldBox>,
    val interactables: List<InteractableNode>,
    val lights: List<PointLightSpec>,
    val zombieSpawns: List<ZombieSpawnPoint>
)

object TextureTiles {
    const val ASPHALT = 0
    const val CONCRETE = 1
    const val RUST_METAL = 2
    const val BRICK_BLOOD = 3
    const val HAZARD = 4
    const val NEON_TECH = 5
    const val WOOD_CRATE = 6
    const val TOXIC_GREEN = 7
    const val SHIRT_BLOOD = 8
    const val PANTS_BLACK = 9
    const val SKIN_BANDAGE = 10
    const val FACE_SURVIVOR = 11
    const val ZOMBIE_FLESH = 12
    const val GUN_STEEL = 13
    const val GUN_GRIP = 14
    const val PARTICLE_GLOW = 15
}

object MapDefinitions {
    fun getLayout(mapId: ZombieMapId): ZombieMapLayout = when (mapId) {
        ZombieMapId.GAS_STATION -> buildGasStation()
        ZombieMapId.BUNKER_LAB -> buildBunkerLab()
        ZombieMapId.ASYLUM_ALLEY -> buildAsylumAlley()
    }

    private fun buildGasStation(): ZombieMapLayout {
        val boxes = mutableListOf<WorldBox>()
        val interactables = mutableListOf<InteractableNode>()
        val lights = mutableListOf<PointLightSpec>()

        // Desert asphalt ground (34x34)
        boxes += WorldBox(0f, -0.25f, 0f, 34f, 0.5f, 34f, TextureTiles.ASPHALT, 0.82f, 0.80f, 0.78f, collidable = false)
        // Store & garage interior concrete slab
        boxes += WorldBox(1.5f, -0.22f, -8.5f, 22f, 0.48f, 9f, TextureTiles.CONCRETE, 0.9f, 0.88f, 0.85f, collidable = false)

        // Outer desert perimeter walls / Jersey barriers
        boxes += WorldBox(0f, 1.5f, 16.5f, 34f, 3.0f, 1f, TextureTiles.CONCRETE, 0.55f, 0.52f, 0.50f)
        boxes += WorldBox(0f, 1.5f, -16.5f, 34f, 3.0f, 1f, TextureTiles.CONCRETE, 0.55f, 0.52f, 0.50f)
        boxes += WorldBox(-16.5f, 1.5f, 0f, 1f, 3.0f, 34f, TextureTiles.CONCRETE, 0.55f, 0.52f, 0.50f)
        boxes += WorldBox(16.5f, 1.5f, 0f, 1f, 3.0f, 34f, TextureTiles.CONCRETE, 0.55f, 0.52f, 0.50f)

        // Gas station canopy roof & pillars over the 2 fuel pumps
        boxes += WorldBox(0f, 3.7f, 2.0f, 10.5f, 0.45f, 6.0f, TextureTiles.RUST_METAL, 0.75f, 0.38f, 0.34f, collidable = false)
        boxes += WorldBox(-4.2f, 1.8f, 2.0f, 0.4f, 3.6f, 0.4f, TextureTiles.RUST_METAL, 0.65f, 0.65f, 0.65f)
        boxes += WorldBox(4.2f, 1.8f, 2.0f, 0.4f, 3.6f, 0.4f, TextureTiles.RUST_METAL, 0.65f, 0.65f, 0.65f)

        // Two vintage fuel pumps
        boxes += WorldBox(-2.0f, 0.9f, 2.0f, 1.1f, 1.8f, 0.9f, TextureTiles.RUST_METAL, 0.88f, 0.32f, 0.25f)
        boxes += WorldBox(2.0f, 0.9f, 2.0f, 1.1f, 1.8f, 0.9f, TextureTiles.RUST_METAL, 0.88f, 0.32f, 0.25f)
        // Glowing fuel pump displays
        boxes += WorldBox(-2.0f, 1.35f, 2.48f, 0.55f, 0.38f, 0.08f, TextureTiles.NEON_TECH, 1f, 0.8f, 0.3f, collidable = false, emissive = 1.0f)
        boxes += WorldBox(2.0f, 1.35f, 2.48f, 0.55f, 0.38f, 0.08f, TextureTiles.NEON_TECH, 1f, 0.8f, 0.3f, collidable = false, emissive = 1.0f)

        // Iconic Neon "GAS / OPEN" Pylon Sign
        boxes += WorldBox(-8.5f, 2.5f, 5.0f, 0.35f, 5.0f, 0.35f, TextureTiles.RUST_METAL, 0.6f, 0.6f, 0.6f)
        boxes += WorldBox(-8.5f, 4.6f, 5.0f, 2.4f, 1.0f, 0.4f, TextureTiles.NEON_TECH, 1.0f, 0.25f, 0.25f, collidable = false, emissive = 1.2f)
        boxes += WorldBox(-8.5f, 3.5f, 5.0f, 1.8f, 0.6f, 0.35f, TextureTiles.NEON_TECH, 0.2f, 1.0f, 0.45f, collidable = false, emissive = 1.2f)

        // Abandoned rusted truck / barricade cover
        boxes += WorldBox(8.5f, 0.8f, 7.5f, 3.2f, 1.6f, 1.7f, TextureTiles.RUST_METAL, 0.45f, 0.55f, 0.48f)
        boxes += WorldBox(-10.0f, 0.6f, -1.5f, 1.5f, 1.2f, 1.5f, TextureTiles.WOOD_CRATE, 0.85f, 0.78f, 0.68f)

        // Convenience Store & Mechanic Garage building (z = -4 to -13)
        // Store roof
        boxes += WorldBox(1.5f, 3.9f, -8.5f, 22.5f, 0.45f, 9.5f, TextureTiles.CONCRETE, 0.48f, 0.48f, 0.50f, collidable = false)
        // Back wall
        boxes += WorldBox(1.5f, 1.9f, -13.0f, 22f, 3.8f, 0.6f, TextureTiles.BRICK_BLOOD, 0.85f, 0.80f, 0.78f)
        // Left wall
        boxes += WorldBox(-9.5f, 1.9f, -8.5f, 0.6f, 3.8f, 9f, TextureTiles.BRICK_BLOOD, 0.85f, 0.80f, 0.78f)
        // Right wall (garage) with openable side door/breach
        boxes += WorldBox(12.5f, 1.9f, -10.5f, 0.6f, 3.8f, 5.0f, TextureTiles.BRICK_BLOOD, 0.85f, 0.80f, 0.78f)
        boxes += WorldBox(12.5f, 1.9f, -5.0f, 0.6f, 3.8f, 2.2f, TextureTiles.BRICK_BLOOD, 0.85f, 0.80f, 0.78f)

        // Front wall of store with doorway at x = -3.0
        boxes += WorldBox(-6.7f, 1.9f, -4.0f, 5.4f, 3.8f, 0.6f, TextureTiles.BRICK_BLOOD, 0.88f, 0.84f, 0.80f)
        boxes += WorldBox(5.5f, 1.9f, -4.0f, 14.0f, 3.8f, 0.6f, TextureTiles.BRICK_BLOOD, 0.88f, 0.84f, 0.80f)
        // Store Door (Buyable: door_store)
        boxes += WorldBox(-2.7f, 1.6f, -4.0f, 2.6f, 3.2f, 0.45f, TextureTiles.WOOD_CRATE, 0.9f, 0.75f, 0.55f, collidable = true, doorId = "door_store")

        // Interior divider between Store and Mechanic Garage with doorway at z = -8.5
        boxes += WorldBox(3.0f, 1.9f, -5.5f, 0.5f, 3.8f, 3.0f, TextureTiles.BRICK_BLOOD, 0.8f, 0.8f, 0.8f)
        boxes += WorldBox(3.0f, 1.9f, -11.5f, 0.5f, 3.8f, 3.0f, TextureTiles.BRICK_BLOOD, 0.8f, 0.8f, 0.8f)
        // Garage Door (Buyable: door_garage)
        boxes += WorldBox(3.0f, 1.6f, -8.5f, 0.45f, 3.2f, 3.0f, TextureTiles.HAZARD, 0.95f, 0.85f, 0.35f, collidable = true, doorId = "door_garage")

        // Store counter
        boxes += WorldBox(-6.0f, 0.6f, -10.5f, 4.5f, 1.2f, 1.1f, TextureTiles.WOOD_CRATE, 0.7f, 0.65f, 0.6f)

        // Machines visual pillars (Perks, Mystery Box, Pack-a-Punch, Power Switch)
        // Quick Revive (Spawn exterior)
        boxes += WorldBox(-12.5f, 1.1f, 9.5f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.25f, 0.75f, 1.0f, emissive = 0.85f)
        // Juggernog (Inside Store)
        boxes += WorldBox(-8.2f, 1.1f, -6.5f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.2f, 0.2f, emissive = 0.85f)
        // Speed Cola (Inside Store)
        boxes += WorldBox(-0.5f, 1.1f, -11.8f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.2f, 0.95f, 0.45f, emissive = 0.85f)
        // Double Tap (Garage)
        boxes += WorldBox(6.0f, 1.1f, -11.8f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.72f, 0.2f, emissive = 0.85f)
        // PHD Flopper (Garage)
        boxes += WorldBox(11.0f, 1.1f, -11.8f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.75f, 0.3f, 1.0f, emissive = 0.85f)
        // Stamin-Up (Exterior East Alley)
        boxes += WorldBox(13.8f, 1.1f, 3.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.85f, 0.25f, emissive = 0.85f)
        // Mule Kick (Garage)
        boxes += WorldBox(11.0f, 1.1f, -5.5f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.15f, 0.9f, 0.65f, emissive = 0.85f)

        // Mystery Box (Inside Store near window)
        boxes += WorldBox(1.2f, 0.5f, -5.5f, 2.0f, 0.9f, 1.0f, TextureTiles.WOOD_CRATE, 1.0f, 0.85f, 0.45f, emissive = 0.45f)
        // Pack-a-Punch (Inside Garage bay)
        boxes += WorldBox(8.5f, 1.15f, -11.8f, 1.6f, 2.3f, 1.2f, TextureTiles.NEON_TECH, 0.25f, 1.0f, 0.65f, emissive = 1.0f)
        // Power Switch Panel (Garage Wall)
        boxes += WorldBox(4.2f, 1.4f, -4.6f, 0.7f, 1.1f, 0.4f, TextureTiles.HAZARD, 1.0f, 0.9f, 0.3f, emissive = 0.6f)

        // Interactables
        interactables += InteractableNode("int_door_store", InteractType.DOOR, "Abrir Puerta Tienda", 750, -2.7f, 1.2f, -4.0f, doorId = "door_store")
        interactables += InteractableNode("int_door_garage", InteractType.DOOR, "Abrir Taller Mecánico", 1000, 3.0f, 1.2f, -8.5f, doorId = "door_garage", requiredDoorId = "door_store")

        interactables += InteractableNode("int_wall_olympia", InteractType.WALL_WEAPON, "Olympia", 500, -6.5f, 1.2f, -3.4f, weaponId = "olympia")
        interactables += InteractableNode("int_wall_mp5", InteractType.WALL_WEAPON, "MP5K", 1000, 6.2f, 1.2f, -3.4f, weaponId = "mp5")
        interactables += InteractableNode("int_wall_ak47", InteractType.WALL_WEAPON, "AK-47", 1500, -4.2f, 1.2f, -12.2f, weaponId = "ak47", requiredDoorId = "door_store")
        interactables += InteractableNode("int_wall_m4a1", InteractType.WALL_WEAPON, "M4A1 Ghosts", 1600, 5.5f, 1.2f, -5.0f, weaponId = "m4a1", requiredDoorId = "door_garage")

        interactables += InteractableNode("int_box", InteractType.MYSTERY_BOX, "Caja Misteriosa", 950, 1.2f, 1.0f, -5.5f, requiredDoorId = "door_store")
        interactables += InteractableNode("int_pap", InteractType.PACK_A_PUNCH, "Pack-a-Punch", 5000, 8.5f, 1.2f, -11.4f, requiredDoorId = "door_garage")
        interactables += InteractableNode("int_power", InteractType.POWER_SWITCH, "Activar Electricidad", 0, 4.2f, 1.3f, -4.8f, requiredDoorId = "door_garage")

        interactables += InteractableNode("int_perk_revive", InteractType.PERK_MACHINE, PerkType.QUICK_REVIVE.title, PerkType.QUICK_REVIVE.cost, -12.0f, 1.2f, 9.5f, perkType = PerkType.QUICK_REVIVE)
        interactables += InteractableNode("int_perk_jug", InteractType.PERK_MACHINE, PerkType.JUGGERNOG.title, PerkType.JUGGERNOG.cost, -7.8f, 1.2f, -6.5f, perkType = PerkType.JUGGERNOG, requiredDoorId = "door_store")
        interactables += InteractableNode("int_perk_speed", InteractType.PERK_MACHINE, PerkType.SPEED_COLA.title, PerkType.SPEED_COLA.cost, -0.5f, 1.2f, -11.3f, perkType = PerkType.SPEED_COLA, requiredDoorId = "door_store")
        interactables += InteractableNode("int_perk_double", InteractType.PERK_MACHINE, PerkType.DOUBLE_TAP.title, PerkType.DOUBLE_TAP.cost, 6.0f, 1.2f, -11.3f, perkType = PerkType.DOUBLE_TAP, requiredDoorId = "door_garage")
        interactables += InteractableNode("int_perk_phd", InteractType.PERK_MACHINE, PerkType.PHD_FLOPPER.title, PerkType.PHD_FLOPPER.cost, 11.0f, 1.2f, -11.3f, perkType = PerkType.PHD_FLOPPER, requiredDoorId = "door_garage")
        interactables += InteractableNode("int_perk_stamin", InteractType.PERK_MACHINE, PerkType.STAMIN_UP.title, PerkType.STAMIN_UP.cost, 13.4f, 1.2f, 3.0f, perkType = PerkType.STAMIN_UP)
        interactables += InteractableNode("int_perk_mule", InteractType.PERK_MACHINE, PerkType.MULE_KICK.title, PerkType.MULE_KICK.cost, 11.0f, 1.2f, -5.8f, perkType = PerkType.MULE_KICK, requiredDoorId = "door_garage")

        // Atmospheric Point Lights
        lights += PointLightSpec(-8.5f, 4.2f, 5.2f, 1.0f, 0.25f, 0.20f, 13f, flicker = true) // Red neon GAS sign
        lights += PointLightSpec(-8.5f, 3.3f, 5.2f, 0.20f, 1.0f, 0.45f, 11f, flicker = true) // Green OPEN neon
        lights += PointLightSpec(0f, 3.2f, 2.0f, 0.95f, 0.78f, 0.48f, 12f) // Canopy overhead warm lamp
        lights += PointLightSpec(-3.0f, 3.1f, -8.5f, 0.75f, 0.95f, 0.85f, 11f, flicker = true) // Store fluorescent
        lights += PointLightSpec(8.5f, 2.8f, -10.5f, 0.25f, 1.0f, 0.55f, 12f) // PaP toxic glow
        lights += PointLightSpec(-12.0f, 2.2f, 9.5f, 0.2f, 0.7f, 1.0f, 7f) // Quick Revive blue

        val spawns = listOf(
            ZombieSpawnPoint(-14.5f, 13.5f),
            ZombieSpawnPoint(14.5f, 13.5f),
            ZombieSpawnPoint(0f, 14.5f),
            ZombieSpawnPoint(-14.5f, -2.0f),
            ZombieSpawnPoint(14.5f, -8.0f, requiredDoorId = "door_garage"),
            ZombieSpawnPoint(-5.0f, -11.5f, requiredDoorId = "door_store")
        )

        return ZombieMapLayout(
            mapId = ZombieMapId.GAS_STATION,
            spawnX = 0f,
            spawnZ = 10.5f,
            fogColor = floatArrayOf(0.04f, 0.055f, 0.065f),
            ambientColor = floatArrayOf(0.18f, 0.20f, 0.23f),
            boxes = boxes,
            interactables = interactables,
            lights = lights,
            zombieSpawns = spawns
        )
    }

    private fun buildBunkerLab(): ZombieMapLayout {
        val boxes = mutableListOf<WorldBox>()
        val interactables = mutableListOf<InteractableNode>()
        val lights = mutableListOf<PointLightSpec>()

        // Metallic bunker floor & ceiling
        boxes += WorldBox(0f, -0.25f, 0f, 36f, 0.5f, 36f, TextureTiles.CONCRETE, 0.75f, 0.80f, 0.78f, collidable = false)
        boxes += WorldBox(0f, 4.3f, 0f, 36f, 0.5f, 36f, TextureTiles.RUST_METAL, 0.45f, 0.50f, 0.48f, collidable = false)

        // Perimeter reinforced walls
        boxes += WorldBox(0f, 2.0f, 17.5f, 36f, 4.2f, 1f, TextureTiles.HAZARD, 0.75f, 0.75f, 0.75f)
        boxes += WorldBox(0f, 2.0f, -17.5f, 36f, 4.2f, 1f, TextureTiles.HAZARD, 0.75f, 0.75f, 0.75f)
        boxes += WorldBox(-17.5f, 2.0f, 0f, 1f, 4.2f, 36f, TextureTiles.CONCRETE, 0.7f, 0.75f, 0.7f)
        boxes += WorldBox(17.5f, 2.0f, 0f, 1f, 4.2f, 36f, TextureTiles.CONCRETE, 0.7f, 0.75f, 0.7f)

        // Glowing Green Reactor 115 Tanks in Central Chamber
        boxes += WorldBox(0f, 1.8f, -1.0f, 2.4f, 3.6f, 2.4f, TextureTiles.TOXIC_GREEN, 0.35f, 1.0f, 0.45f, emissive = 1.25f)
        boxes += WorldBox(-7.5f, 1.3f, 3.0f, 1.8f, 2.6f, 1.8f, TextureTiles.TOXIC_GREEN, 0.35f, 1.0f, 0.45f, emissive = 1.0f)
        boxes += WorldBox(7.5f, 1.3f, 3.0f, 1.8f, 2.6f, 1.8f, TextureTiles.TOXIC_GREEN, 0.35f, 1.0f, 0.45f, emissive = 1.0f)

        // Blast Door separating North Lab (z = -6)
        boxes += WorldBox(-10.5f, 2.0f, -6.0f, 13f, 4.0f, 0.8f, TextureTiles.RUST_METAL, 0.65f, 0.7f, 0.68f)
        boxes += WorldBox(10.5f, 2.0f, -6.0f, 13f, 4.0f, 0.8f, TextureTiles.RUST_METAL, 0.65f, 0.7f, 0.68f)
        boxes += WorldBox(0f, 1.8f, -6.0f, 8.0f, 3.6f, 0.6f, TextureTiles.HAZARD, 0.95f, 0.8f, 0.25f, collidable = true, doorId = "door_blast")

        // Perk & PaP & Mystery Box pillars
        boxes += WorldBox(-13.5f, 1.1f, 12.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.25f, 0.75f, 1.0f, emissive = 0.85f)
        boxes += WorldBox(-13.5f, 1.1f, -11.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.2f, 0.2f, emissive = 0.85f)
        boxes += WorldBox(13.5f, 1.1f, -11.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.2f, 0.95f, 0.45f, emissive = 0.85f)
        boxes += WorldBox(13.5f, 1.1f, 11.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.7f, 0.2f, emissive = 0.85f)
        boxes += WorldBox(0f, 1.15f, -15.5f, 1.8f, 2.3f, 1.2f, TextureTiles.NEON_TECH, 0.3f, 1.0f, 0.55f, emissive = 1.1f)
        boxes += WorldBox(5.5f, 0.5f, -12.0f, 2.0f, 0.9f, 1.0f, TextureTiles.WOOD_CRATE, 1.0f, 0.85f, 0.45f, emissive = 0.45f)
        boxes += WorldBox(-5.5f, 1.4f, -7.2f, 0.8f, 1.2f, 0.4f, TextureTiles.HAZARD, 1.0f, 0.9f, 0.3f, emissive = 0.7f)

        interactables += InteractableNode("int_door_blast", InteractType.DOOR, "Abrir Compuerta Reactor", 1000, 0f, 1.2f, -6.0f, doorId = "door_blast")
        interactables += InteractableNode("int_wall_mp5_b", InteractType.WALL_WEAPON, "MP5K", 1000, -4.5f, 1.2f, 15.5f, weaponId = "mp5")
        interactables += InteractableNode("int_wall_rem_b", InteractType.WALL_WEAPON, "R870 MCS", 1200, 4.5f, 1.2f, 15.5f, weaponId = "remington")
        interactables += InteractableNode("int_wall_m4_b", InteractType.WALL_WEAPON, "M4A1 Ghosts", 1600, -8.5f, 1.2f, -15.5f, weaponId = "m4a1", requiredDoorId = "door_blast")

        interactables += InteractableNode("int_box_b", InteractType.MYSTERY_BOX, "Caja Misteriosa (Espada Espectral)", 950, 5.5f, 1.0f, -12.0f, requiredDoorId = "door_blast")
        interactables += InteractableNode("int_pap_b", InteractType.PACK_A_PUNCH, "Pack-a-Punch", 5000, 0f, 1.2f, -14.8f, requiredDoorId = "door_blast")
        interactables += InteractableNode("int_power_b", InteractType.POWER_SWITCH, "Activar Reactor 115", 0, -5.5f, 1.3f, -7.2f, requiredDoorId = "door_blast")

        interactables += InteractableNode("int_perk_rev_b", InteractType.PERK_MACHINE, PerkType.QUICK_REVIVE.title, PerkType.QUICK_REVIVE.cost, -13.0f, 1.2f, 12.0f, perkType = PerkType.QUICK_REVIVE)
        interactables += InteractableNode("int_perk_jug_b", InteractType.PERK_MACHINE, PerkType.JUGGERNOG.title, PerkType.JUGGERNOG.cost, -13.0f, 1.2f, -11.0f, perkType = PerkType.JUGGERNOG, requiredDoorId = "door_blast")
        interactables += InteractableNode("int_perk_spd_b", InteractType.PERK_MACHINE, PerkType.SPEED_COLA.title, PerkType.SPEED_COLA.cost, 13.0f, 1.2f, -11.0f, perkType = PerkType.SPEED_COLA, requiredDoorId = "door_blast")
        interactables += InteractableNode("int_perk_dbl_b", InteractType.PERK_MACHINE, PerkType.DOUBLE_TAP.title, PerkType.DOUBLE_TAP.cost, 13.0f, 1.2f, 11.0f, perkType = PerkType.DOUBLE_TAP)

        lights += PointLightSpec(0f, 2.5f, -1.0f, 0.25f, 1.0f, 0.42f, 16f, flicker = true)
        lights += PointLightSpec(-7.5f, 2.0f, 3.0f, 0.25f, 1.0f, 0.42f, 11f)
        lights += PointLightSpec(7.5f, 2.0f, 3.0f, 0.25f, 1.0f, 0.42f, 11f)
        lights += PointLightSpec(0f, 2.5f, -14.5f, 0.3f, 0.95f, 0.65f, 13f)

        val spawns = listOf(
            ZombieSpawnPoint(-15f, 15f),
            ZombieSpawnPoint(15f, 15f),
            ZombieSpawnPoint(-15f, 0f),
            ZombieSpawnPoint(15f, 0f),
            ZombieSpawnPoint(-14f, -14f, requiredDoorId = "door_blast"),
            ZombieSpawnPoint(14f, -14f, requiredDoorId = "door_blast")
        )

        return ZombieMapLayout(
            mapId = ZombieMapId.BUNKER_LAB,
            spawnX = 0f,
            spawnZ = 12f,
            fogColor = floatArrayOf(0.02f, 0.06f, 0.04f),
            ambientColor = floatArrayOf(0.14f, 0.22f, 0.16f),
            boxes = boxes,
            interactables = interactables,
            lights = lights,
            zombieSpawns = spawns
        )
    }

    private fun buildAsylumAlley(): ZombieMapLayout {
        val boxes = mutableListOf<WorldBox>()
        val interactables = mutableListOf<InteractableNode>()
        val lights = mutableListOf<PointLightSpec>()

        // Cobblestone / wet asphalt courtyard & theater floor
        boxes += WorldBox(0f, -0.25f, 0f, 36f, 0.5f, 36f, TextureTiles.ASPHALT, 0.72f, 0.74f, 0.78f, collidable = false)
        boxes += WorldBox(0f, -0.22f, -11.0f, 24f, 0.48f, 12f, TextureTiles.BRICK_BLOOD, 0.7f, 0.5f, 0.45f, collidable = false)

        // Ruined street facades
        boxes += WorldBox(0f, 2.5f, 17.5f, 36f, 5.0f, 1f, TextureTiles.BRICK_BLOOD, 0.75f, 0.72f, 0.70f)
        boxes += WorldBox(0f, 2.5f, -17.5f, 36f, 5.0f, 1f, TextureTiles.BRICK_BLOOD, 0.75f, 0.72f, 0.70f)
        boxes += WorldBox(-17.5f, 2.5f, 0f, 1f, 5.0f, 36f, TextureTiles.BRICK_BLOOD, 0.75f, 0.72f, 0.70f)
        boxes += WorldBox(17.5f, 2.5f, 0f, 1f, 5.0f, 36f, TextureTiles.BRICK_BLOOD, 0.75f, 0.72f, 0.70f)

        // Burning oil barrel in alley center
        boxes += WorldBox(-3.5f, 0.65f, 4.5f, 0.9f, 1.3f, 0.9f, TextureTiles.RUST_METAL, 0.4f, 0.35f, 0.32f)
        boxes += WorldBox(-3.5f, 1.6f, 4.5f, 0.55f, 0.65f, 0.55f, TextureTiles.NEON_TECH, 1.0f, 0.5f, 0.15f, collidable = false, emissive = 1.4f)

        // Theater front wall with buyable lobby doors
        boxes += WorldBox(-10.5f, 2.5f, -4.5f, 13f, 5.0f, 0.8f, TextureTiles.BRICK_BLOOD, 0.8f, 0.75f, 0.75f)
        boxes += WorldBox(10.5f, 2.5f, -4.5f, 13f, 5.0f, 0.8f, TextureTiles.BRICK_BLOOD, 0.8f, 0.75f, 0.75f)
        boxes += WorldBox(0f, 1.8f, -4.5f, 8.0f, 3.6f, 0.6f, TextureTiles.WOOD_CRATE, 0.8f, 0.6f, 0.45f, collidable = true, doorId = "door_theater")

        // Theater roof
        boxes += WorldBox(0f, 4.8f, -11.0f, 24f, 0.5f, 13f, TextureTiles.RUST_METAL, 0.4f, 0.38f, 0.38f, collidable = false)

        // Perks, Box, PaP, Power
        boxes += WorldBox(13.0f, 1.1f, 10.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.25f, 0.75f, 1.0f, emissive = 0.85f)
        boxes += WorldBox(-11.0f, 1.1f, -12.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 1.0f, 0.2f, 0.2f, emissive = 0.85f)
        boxes += WorldBox(11.0f, 1.1f, -12.0f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.2f, 0.95f, 0.45f, emissive = 0.85f)
        boxes += WorldBox(-13.0f, 1.1f, 9.5f, 1.2f, 2.2f, 1.0f, TextureTiles.NEON_TECH, 0.15f, 0.9f, 0.65f, emissive = 0.85f)
        boxes += WorldBox(0f, 1.15f, -15.2f, 1.8f, 2.3f, 1.2f, TextureTiles.NEON_TECH, 0.35f, 0.85f, 1.0f, emissive = 1.0f)
        boxes += WorldBox(-6.0f, 0.5f, -10.0f, 2.0f, 0.9f, 1.0f, TextureTiles.WOOD_CRATE, 1.0f, 0.85f, 0.45f, emissive = 0.45f)
        boxes += WorldBox(5.5f, 1.4f, -6.0f, 0.8f, 1.2f, 0.4f, TextureTiles.HAZARD, 1.0f, 0.9f, 0.3f, emissive = 0.7f)

        interactables += InteractableNode("int_door_theater", InteractType.DOOR, "Abrir Puerta del Teatro", 1000, 0f, 1.2f, -4.5f, doorId = "door_theater")
        interactables += InteractableNode("int_wall_oly_a", InteractType.WALL_WEAPON, "Olympia", 500, -7.0f, 1.2f, -3.5f, weaponId = "olympia")
        interactables += InteractableNode("int_wall_ak_a", InteractType.WALL_WEAPON, "AK-47", 1500, 7.0f, 1.2f, -3.5f, weaponId = "ak47")
        interactables += InteractableNode("int_box_a", InteractType.MYSTERY_BOX, "Caja Misteriosa (Wunderwaffe)", 950, -6.0f, 1.0f, -10.0f, requiredDoorId = "door_theater")
        interactables += InteractableNode("int_pap_a", InteractType.PACK_A_PUNCH, "Pack-a-Punch", 5000, 0f, 1.2f, -14.6f, requiredDoorId = "door_theater")
        interactables += InteractableNode("int_power_a", InteractType.POWER_SWITCH, "Activar Electricidad", 0, 5.5f, 1.3f, -6.0f, requiredDoorId = "door_theater")

        interactables += InteractableNode("int_perk_rev_a", InteractType.PERK_MACHINE, PerkType.QUICK_REVIVE.title, PerkType.QUICK_REVIVE.cost, 12.6f, 1.2f, 10.0f, perkType = PerkType.QUICK_REVIVE)
        interactables += InteractableNode("int_perk_jug_a", InteractType.PERK_MACHINE, PerkType.JUGGERNOG.title, PerkType.JUGGERNOG.cost, -10.6f, 1.2f, -12.0f, perkType = PerkType.JUGGERNOG, requiredDoorId = "door_theater")
        interactables += InteractableNode("int_perk_spd_a", InteractType.PERK_MACHINE, PerkType.SPEED_COLA.title, PerkType.SPEED_COLA.cost, 10.6f, 1.2f, -12.0f, perkType = PerkType.SPEED_COLA, requiredDoorId = "door_theater")
        interactables += InteractableNode("int_perk_mule_a", InteractType.PERK_MACHINE, PerkType.MULE_KICK.title, PerkType.MULE_KICK.cost, -12.6f, 1.2f, 9.5f, perkType = PerkType.MULE_KICK)

        lights += PointLightSpec(-3.5f, 2.2f, 4.5f, 1.0f, 0.55f, 0.18f, 15f, flicker = true)
        lights += PointLightSpec(0f, 4.2f, 8.0f, 0.65f, 0.80f, 1.0f, 16f)
        lights += PointLightSpec(0f, 2.5f, -14.5f, 0.35f, 0.85f, 1.0f, 14f)

        val spawns = listOf(
            ZombieSpawnPoint(-15f, 15f),
            ZombieSpawnPoint(15f, 15f),
            ZombieSpawnPoint(-15f, 2f),
            ZombieSpawnPoint(15f, 2f),
            ZombieSpawnPoint(-14f, -14f, requiredDoorId = "door_theater"),
            ZombieSpawnPoint(14f, -14f, requiredDoorId = "door_theater")
        )

        return ZombieMapLayout(
            mapId = ZombieMapId.ASYLUM_ALLEY,
            spawnX = 0f,
            spawnZ = 12f,
            fogColor = floatArrayOf(0.05f, 0.055f, 0.075f),
            ambientColor = floatArrayOf(0.17f, 0.19f, 0.24f),
            boxes = boxes,
            interactables = interactables,
            lights = lights,
            zombieSpawns = spawns
        )
    }
}
