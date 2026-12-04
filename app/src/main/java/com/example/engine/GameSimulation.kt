package com.example.engine

import com.example.audio.SoundEffect
import com.example.audio.ZombieSoundEngine
import com.example.data.model.LobbyPlayerState
import com.example.data.model.MovementPosture
import com.example.data.model.PerkType
import com.example.data.model.SavedMatch
import com.example.data.model.WeaponCatalog
import com.example.data.model.WeaponSpec
import com.example.data.model.ZombieMapId
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class WeaponSlotState(
    val weaponId: String,
    var ammoInMag: Int,
    var reserveAmmo: Int,
    var papped: Boolean = false
) {
    fun spec(): WeaponSpec = WeaponCatalog.byId(weaponId)
    fun displayName(): String = if (papped) spec().papName else spec().name
    fun maxMag(): Int = if (papped) spec().papMagSize else spec().magSize
    fun maxReserve(): Int = if (papped) spec().papReserveMax else spec().reserveMax
}

data class ZombieEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var hp: Float,
    var maxHp: Float,
    var speed: Float,
    var animPhase: Float,
    var attackCooldown: Float = 0f,
    var hitFlash: Float = 0f,
    var dyingTimer: Float = -1f
)

data class GrenadeEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var fuse: Float = 1.6f
)

data class TracerEntity(
    val x0: Float, val y0: Float, val z0: Float,
    val x1: Float, val y1: Float, val z1: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float = 0.14f
)

data class ParticleBurst(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val r: Float, val g: Float, val b: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float
)

enum class PowerUpType(val label: String, val r: Float, val g: Float, val b: Float) {
    MAX_AMMO("MAX AMMO", 0.25f, 1.0f, 0.45f),
    INSTA_KILL("INSTA-KILL", 1.0f, 0.2f, 0.2f),
    DOUBLE_POINTS("DOBLE PUNTOS", 1.0f, 0.8f, 0.2f),
    NUKE("KA-BOOM!", 0.25f, 0.9f, 1.0f)
}

data class PowerUpDrop(
    val id: Int,
    val type: PowerUpType,
    val x: Float,
    val z: Float,
    var life: Float = 22f
)

data class HudSnapshot(
    val mapId: ZombieMapId = ZombieMapId.GAS_STATION,
    val round: Int = 1,
    val points: Int = 500,
    val kills: Int = 0,
    val headshots: Int = 0,
    val health: Int = 100,
    val maxHealth: Int = 100,
    val weaponName: String = "M1911",
    val weaponId: String = "m1911",
    val isPapped: Boolean = false,
    val ammoInMag: Int = 8,
    val reserveAmmo: Int = 80,
    val slotCount: Int = 1,
    val activeSlot: Int = 0,
    val grenades: Int = 2,
    val perks: List<PerkType> = emptyList(),
    val powerOn: Boolean = false,
    val posture: MovementPosture = MovementPosture.STAND,
    val isAds: Boolean = false,
    val isReloading: Boolean = false,
    val isDowned: Boolean = false,
    val isGameOver: Boolean = false,
    val instaKillTimer: Float = 0f,
    val doublePointsTimer: Float = 0f,
    val damageFlash: Float = 0f,
    val hitMarkerTimer: Float = 0f,
    val headshotHit: Boolean = false,
    val interactPrompt: String? = null,
    val interactCost: Int = 0,
    val canAffordInteract: Boolean = false,
    val bannerText: String? = null,
    val roundTransitionFlash: Float = 0f,
    val mysteryBoxSpinningWeapon: String? = null,
    val zombiesRemaining: Int = 0,
    val openedDoors: List<String> = emptyList()
)

class GameSimulation(
    initialMap: ZombieMapId,
    val soundEngine: ZombieSoundEngine,
    private val isSoloMode: Boolean = true
) {
    var layout: ZombieMapLayout = MapDefinitions.getLayout(initialMap)
        private set

    // Player Transform & Kinematics
    var playerX: Float = layout.spawnX
    var playerY: Float = 0f
    var playerZ: Float = layout.spawnZ
    var velY: Float = 0f
    var yawDeg: Float = 180f // Facing -Z (towards the gas station pumps & building)
    var pitchDeg: Float = 0f
    var eyeHeight: Float = 1.65f
    var posture: MovementPosture = MovementPosture.STAND
    var isGrounded: Boolean = true

    // Slide & Dive timers
    private var slideTimer: Float = 0f
    private var slideDirX: Float = 0f
    private var slideDirZ: Float = 0f
    private var diveActive: Boolean = false
    private var diveDirX: Float = 0f
    private var diveDirZ: Float = 0f
    private var phdExplosionFlash: Float = 0f

    // Continuous inputs (from touch/gamepad/keyboard)
    @Volatile var moveForwardInput: Float = 0f
    @Volatile var moveRightInput: Float = 0f
    @Volatile var sprintHeld: Boolean = false
    @Volatile var autoSprint: Boolean = false
    @Volatile var fireHeld: Boolean = false
    @Volatile var adsHeld: Boolean = false

    // Combat & progression
    var round: Int = 1
    var points: Int = 500
    var kills: Int = 0
    var headshots: Int = 0
    var health: Float = 100f
    var maxHealth: Float = 100f
    private var healthRegenDelay: Float = 0f

    val slots = mutableListOf(
        WeaponSlotState("m1911", 8, 80, false)
    )
    var activeSlot: Int = 0
    var grenades: Int = 2
    val perks = mutableListOf<PerkType>()
    val openedDoors = mutableSetOf<String>()
    var powerOn: Boolean = false
    var mysteryBoxUses: Int = 0

    // Weapon animation & timers
    private var fireCooldown: Float = 0f
    private var reloadTimer: Float = 0f
    private var reloadTotal: Float = 1.4f
    var recoilKick: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var meleeTimer: Float = 0f
    var grenadeThrowTimer: Float = 0f
    var walkBobPhase: Float = 0f
    var adsBlend: Float = 0f
    var hitMarkerTimer: Float = 0f
    var headshotHit: Boolean = false
    var damageFlash: Float = 0f
    var swordGlowPulse: Float = 0f

    // Round & Spawner
    private var zombiesToSpawn: Int = 6
    private var spawnTimer: Float = 1.5f
    private var roundBreakTimer: Float = 0f
    private var nextZombieId: Int = 1
    private var nextDropId: Int = 1
    var instaKillTimer: Float = 0f
    var doublePointsTimer: Float = 0f
    private var bannerText: String? = "RONDA 1 — SOBREVIVE"
    private var bannerTimer: Float = 3.0f
    private var roundTransitionFlash: Float = 1.0f
    private var mysteryBoxTimer: Float = 0f
    private var mysteryBoxCandidate: WeaponSpec? = null
    private var isGameOver: Boolean = false
    private var isPaused: Boolean = false

    // Active entities
    val zombies = CopyOnWriteArrayList<ZombieEntity>()
    val activeGrenades = CopyOnWriteArrayList<GrenadeEntity>()
    val tracers = CopyOnWriteArrayList<TracerEntity>()
    val particles = CopyOnWriteArrayList<ParticleBurst>()
    val drops = CopyOnWriteArrayList<PowerUpDrop>()
    val remotePlayers = CopyOnWriteArrayList<LobbyPlayerState>()

    private var lastTriggerPressed = false
    var onRoundChanged: ((Int) -> Unit)? = null

    fun setPaused(paused: Boolean) {
        isPaused = paused
    }

    fun addLookDelta(dYawDeg: Float, dPitchDeg: Float) {
        if (isPaused || isGameOver) return
        yawDeg = (yawDeg + dYawDeg) % 360f
        pitchDeg = (pitchDeg + dPitchDeg).coerceIn(-78f, 78f)
    }

    fun triggerJump() {
        if (isPaused || isGameOver) return
        if (posture == MovementPosture.PRONE || posture == MovementPosture.CROUCH) {
            posture = MovementPosture.STAND
            return
        }
        if (isGrounded && !diveActive) {
            velY = 6.2f
            isGrounded = false
            slideTimer = 0f
        }
    }

    fun triggerCrouchOrSlide() {
        if (isPaused || isGameOver) return
        val movingFast = (sprintHeld || autoSprint) && abs(moveForwardInput) > 0.35f && isGrounded && slideTimer <= 0f
        if (movingFast && posture == MovementPosture.STAND) {
            // Slide!
            posture = MovementPosture.SLIDE
            slideTimer = if (PerkType.STAMIN_UP in perks) 0.72f else 0.52f
            val rad = yawDeg * (PI / 180.0).toFloat()
            slideDirX = sin(rad)
            slideDirZ = -cos(rad)
            soundEngine.play(SoundEffect.KNIFE, 0.35f)
            return
        }
        posture = when (posture) {
            MovementPosture.STAND -> MovementPosture.CROUCH
            MovementPosture.CROUCH, MovementPosture.PRONE -> MovementPosture.STAND
            MovementPosture.SLIDE, MovementPosture.DIVE -> MovementPosture.CROUCH
        }
    }

    fun triggerProne() {
        if (isPaused || isGameOver) return
        posture = if (posture == MovementPosture.PRONE) MovementPosture.STAND else MovementPosture.PRONE
        slideTimer = 0f
    }

    fun triggerDolphinDive() {
        if (isPaused || isGameOver || diveActive) return
        val rad = yawDeg * (PI / 180.0).toFloat()
        diveDirX = sin(rad)
        diveDirZ = -cos(rad)
        velY = 5.4f
        isGrounded = false
        diveActive = true
        slideTimer = 0f
        posture = MovementPosture.DIVE
        soundEngine.play(SoundEffect.KNIFE, 0.45f)
    }

    fun triggerReload() {
        if (isPaused || isGameOver) return
        val slot = currentSlot()
        if (slot.spec().isMeleeSpecial) return
        if (reloadTimer > 0f || slot.ammoInMag >= slot.maxMag() || slot.reserveAmmo <= 0) return
        val speedMult = if (PerkType.SPEED_COLA in perks) 0.5f else 1.0f
        reloadTotal = (slot.spec().reloadMs / 1000f) * speedMult
        reloadTimer = reloadTotal
        soundEngine.play(SoundEffect.RELOAD, 0.65f)
    }

    fun triggerMelee() {
        if (isPaused || isGameOver || meleeTimer > 0f) return
        meleeTimer = 0.36f
        reloadTimer = 0f
        val activeSpec = currentSlot().spec()
        if (activeSpec.isMeleeSpecial) {
            performSwordSlash(currentSlot())
            return
        }
        soundEngine.play(SoundEffect.KNIFE, 0.7f)
        val rad = yawDeg * (PI / 180.0).toFloat()
        val fx = sin(rad)
        val fz = -cos(rad)
        val dmg = if (instaKillTimer > 0f) 99999f else 160f
        var hitAny = false
        for (zmb in zombies) {
            if (zmb.dyingTimer >= 0f) continue
            val dx = zmb.x - playerX
            val dz = zmb.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 2.65f) {
                val dot = (dx * fx + dz * fz) / max(0.001f, dist)
                if (dot > 0.35f || dist < 1.2f) {
                    damageZombie(zmb, dmg, isHeadshot = false, isKnife = true)
                    hitAny = true
                    break
                }
            }
        }
        if (hitAny) {
            hitMarkerTimer = 0.16f
            headshotHit = false
        }
    }

    fun triggerGrenade() {
        if (isPaused || isGameOver || grenades <= 0 || grenadeThrowTimer > 0f) return
        grenades -= 1
        grenadeThrowTimer = 0.38f
        val radYaw = yawDeg * (PI / 180.0).toFloat()
        val radPitch = pitchDeg * (PI / 180.0).toFloat()
        val dirX = sin(radYaw) * cos(radPitch)
        val dirY = sin(radPitch) + 0.25f
        val dirZ = -cos(radYaw) * cos(radPitch)
        activeGrenades += GrenadeEntity(
            x = playerX + dirX * 0.5f,
            y = playerY + eyeHeight - 0.15f,
            z = playerZ + dirZ * 0.5f,
            vx = dirX * 14f,
            vy = dirY * 11f,
            vz = dirZ * 14f,
            fuse = 1.65f
        )
        soundEngine.play(SoundEffect.KNIFE, 0.45f)
    }

    fun triggerSwitchWeapon() {
        if (isPaused || isGameOver || slots.size <= 1) return
        activeSlot = (activeSlot + 1) % slots.size
        reloadTimer = 0f
        soundEngine.play(SoundEffect.RELOAD, 0.35f)
    }

    fun triggerInteract() {
        if (isPaused || isGameOver) return
        // Collect ready mystery box weapon if hovering
        if (mysteryBoxTimer > 0f && mysteryBoxTimer < 1.4f && mysteryBoxCandidate != null) {
            giveWeapon(mysteryBoxCandidate!!)
            mysteryBoxCandidate = null
            mysteryBoxTimer = 0f
            soundEngine.play(SoundEffect.PURCHASE)
            return
        }

        val node = findNearestInteractable() ?: return
        when (node.type) {
            InteractType.DOOR -> {
                val doorId = node.doorId ?: return
                if (doorId in openedDoors) return
                if (points < node.cost) return
                points -= node.cost
                openedDoors += doorId
                bannerText = "${node.label.uppercase()} DESBLOQUEADA"
                bannerTimer = 2.0f
                soundEngine.play(SoundEffect.PURCHASE)
            }
            InteractType.POWER_SWITCH -> {
                if (powerOn) return
                powerOn = true
                bannerText = "ELECTRICIDAD ACTIVADA • PERKS Y PACK-A-PUNCH LISTOS"
                bannerTimer = 3.0f
                soundEngine.play(SoundEffect.POWER_ON)
            }
            InteractType.WALL_WEAPON -> {
                val wid = node.weaponId ?: return
                val existingIdx = slots.indexOfFirst { it.weaponId == wid }
                val spec = WeaponCatalog.byId(wid)
                if (existingIdx >= 0) {
                    val slot = slots[existingIdx]
                    val cost = if (slot.papped) 4500 else spec.ammoCost
                    if (points < cost) return
                    points -= cost
                    slot.ammoInMag = slot.maxMag()
                    slot.reserveAmmo = slot.maxReserve()
                    soundEngine.play(SoundEffect.PURCHASE)
                } else {
                    if (points < node.cost) return
                    points -= node.cost
                    giveWeapon(spec)
                    soundEngine.play(SoundEffect.PURCHASE)
                }
            }
            InteractType.MYSTERY_BOX -> {
                if (mysteryBoxTimer > 0f || points < node.cost) return
                points -= node.cost
                mysteryBoxUses += 1
                val pool = WeaponCatalog.mysteryBoxPool(layout.mapId)
                mysteryBoxCandidate = pool.random()
                mysteryBoxTimer = 2.6f
                soundEngine.play(SoundEffect.PURCHASE)
            }
            InteractType.PERK_MACHINE -> {
                val perk = node.perkType ?: return
                if (perk in perks) return
                val requiresPower = !(isSoloMode && perk == PerkType.QUICK_REVIVE)
                if (requiresPower && !powerOn) {
                    bannerText = "REQUIERE ACTIVAR LA ELECTRICIDAD"
                    bannerTimer = 2.0f
                    return
                }
                if (points < node.cost) return
                points -= node.cost
                perks += perk
                if (perk == PerkType.JUGGERNOG) {
                    maxHealth = 250f
                    health = 250f
                }
                bannerText = "PERK OBTENIDO: ${perk.title.uppercase()}"
                bannerTimer = 2.5f
                soundEngine.play(SoundEffect.PERK)
            }
            InteractType.PACK_A_PUNCH -> {
                if (!powerOn) {
                    bannerText = "ACTIVA LA ELECTRICIDAD PRIMERO"
                    bannerTimer = 2.0f
                    return
                }
                val slot = currentSlot()
                if (slot.papped || points < node.cost) return
                points -= node.cost
                slot.papped = true
                slot.ammoInMag = slot.maxMag()
                slot.reserveAmmo = slot.maxReserve()
                bannerText = "PACK-A-PUNCH: ${slot.displayName().uppercase()}"
                bannerTimer = 2.8f
                soundEngine.play(SoundEffect.PACK_A_PUNCH)
            }
        }
    }

    private fun giveWeapon(spec: WeaponSpec) {
        val existingIdx = slots.indexOfFirst { it.weaponId == spec.id }
        if (existingIdx >= 0) {
            slots[existingIdx].ammoInMag = slots[existingIdx].maxMag()
            slots[existingIdx].reserveAmmo = slots[existingIdx].maxReserve()
            activeSlot = existingIdx
            return
        }
        val maxSlots = if (PerkType.MULE_KICK in perks) 3 else 2
        val newSlot = WeaponSlotState(spec.id, spec.magSize, spec.reserveMax, false)
        if (slots.size < maxSlots) {
            slots += newSlot
            activeSlot = slots.lastIndex
        } else {
            slots[activeSlot] = newSlot
        }
        reloadTimer = 0f
    }

    fun currentSlot(): WeaponSlotState = slots.getOrElse(activeSlot) { slots.first() }

    fun step(dtRaw: Float) {
        if (isPaused || isGameOver) return
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        swordGlowPulse += dt * 4.5f
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
        if (roundTransitionFlash > 0f) roundTransitionFlash = max(0f, roundTransitionFlash - dt * 1.1f)
        if (damageFlash > 0f) damageFlash = max(0f, damageFlash - dt * 2.2f)
        if (hitMarkerTimer > 0f) hitMarkerTimer = max(0f, hitMarkerTimer - dt)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = max(0f, muzzleFlashTimer - dt)
        if (recoilKick > 0f) recoilKick = max(0f, recoilKick - dt * 6.5f)
        if (meleeTimer > 0f) meleeTimer = max(0f, meleeTimer - dt)
        if (grenadeThrowTimer > 0f) grenadeThrowTimer = max(0f, grenadeThrowTimer - dt)
        if (phdExplosionFlash > 0f) phdExplosionFlash = max(0f, phdExplosionFlash - dt * 2f)
        if (instaKillTimer > 0f) instaKillTimer = max(0f, instaKillTimer - dt)
        if (doublePointsTimer > 0f) doublePointsTimer = max(0f, doublePointsTimer - dt)
        if (fireCooldown > 0f) fireCooldown = max(0f, fireCooldown - dt)

        // Mystery Box timer
        if (mysteryBoxTimer > 0f) {
            mysteryBoxTimer -= dt
            if (mysteryBoxTimer <= 0f) {
                mysteryBoxCandidate = null
            }
        }

        // Health regen
        if (healthRegenDelay > 0f) {
            healthRegenDelay -= dt
        } else if (health < maxHealth) {
            val regenRate = if (PerkType.QUICK_REVIVE in perks) 42f else 24f
            health = min(maxHealth, health + regenRate * dt)
        }

        // Reload completion
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                val slot = currentSlot()
                val needed = slot.maxMag() - slot.ammoInMag
                val take = min(needed, slot.reserveAmmo)
                slot.ammoInMag += take
                slot.reserveAmmo -= take
            }
        }

        // ADS smoothing
        val targetAds = if (adsHeld && reloadTimer <= 0f && !diveActive) 1f else 0f
        adsBlend += (targetAds - adsBlend) * min(1f, dt * 14f)

        // Player Horizontal Movement
        updatePlayerMovement(dt)

        // Weapon Fire
        val slot = currentSlot()
        val spec = slot.spec()
        val triggerPressed = fireHeld
        val canShoot = if (spec.automatic) triggerPressed else (triggerPressed && !lastTriggerPressed)
        lastTriggerPressed = triggerPressed
        if (canShoot && fireCooldown <= 0f && reloadTimer <= 0f && meleeTimer <= 0f) {
            performFire(slot, spec)
        }

        // Update Grenades
        updateGrenades(dt)

        // Update Zombies & Spawner
        updateRoundsAndZombies(dt)

        // Powerups
        updateDrops(dt)

        // Tracers & Particles
        tracers.forEach { it.life -= dt }
        tracers.removeAll { it.life <= 0f }

        for (p in particles) {
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 9.5f * dt
            p.life -= dt
        }
        particles.removeAll { it.life <= 0f }
    }

    private fun updatePlayerMovement(dt: Float) {
        val rad = yawDeg * (PI / 180.0).toFloat()
        val forwardX = sin(rad)
        val forwardZ = -cos(rad)
        val rightX = cos(rad)
        val rightZ = sin(rad)

        var vx = 0f
        var vz = 0f

        if (diveActive) {
            vx = diveDirX * 8.6f
            vz = diveDirZ * 8.6f
        } else if (slideTimer > 0f) {
            slideTimer -= dt
            val slideSpeed = if (PerkType.STAMIN_UP in perks) 9.8f else 8.2f
            vx = slideDirX * slideSpeed
            vz = slideDirZ * slideSpeed
            if (slideTimer <= 0f) {
                posture = MovementPosture.CROUCH
            }
        } else {
            val isSprinting = (sprintHeld || (autoSprint && moveForwardInput > 0.6f)) &&
                posture == MovementPosture.STAND && !adsHeld && moveForwardInput > 0.1f
            val baseSpeed = when (posture) {
                MovementPosture.PRONE -> 1.85f
                MovementPosture.CROUCH -> 3.0f
                else -> if (isSprinting) {
                    if (PerkType.STAMIN_UP in perks) 7.4f else 6.1f
                } else 4.4f
            }
            val moveSpeed = if (adsHeld) baseSpeed * 0.68f else baseSpeed
            val mx = forwardX * moveForwardInput + rightX * moveRightInput
            val mz = forwardZ * moveForwardInput + rightZ * moveRightInput
            val len = sqrt(mx * mx + mz * mz)
            if (len > 0.01f) {
                val norm = min(1f, len)
                vx = (mx / len) * moveSpeed * norm
                vz = (mz / len) * moveSpeed * norm
                walkBobPhase += dt * moveSpeed * 2.1f
            }
        }

        // Horizontal movement + collision sliding
        val radius = 0.42f
        val nextX = playerX + vx * dt
        if (!collidesWorld(nextX, playerZ, radius)) {
            playerX = nextX
        }
        val nextZ = playerZ + vz * dt
        if (!collidesWorld(playerX, nextZ, radius)) {
            playerZ = nextZ
        }

        // Vertical gravity
        velY -= 16.5f * dt
        playerY += velY * dt
        if (playerY <= 0f) {
            if (diveActive) {
                diveActive = false
                posture = MovementPosture.PRONE
                if (PerkType.PHD_FLOPPER in perks) {
                    // PHD Flopper impact nuke!
                    triggerExplosion(playerX, 0.4f, playerZ, radius = 6.5f, damage = 900f, hurtPlayer = false, isGreen = true)
                    phdExplosionFlash = 1f
                }
            }
            playerY = 0f
            velY = 0f
            isGrounded = true
        }

        val targetEye = when (posture) {
            MovementPosture.STAND -> 1.65f
            MovementPosture.CROUCH, MovementPosture.SLIDE -> 1.05f
            MovementPosture.PRONE, MovementPosture.DIVE -> 0.52f
        }
        eyeHeight += (targetEye - eyeHeight) * min(1f, dt * 12f)
    }

    private fun collidesWorld(x: Float, z: Float, radius: Float): Boolean {
        if (abs(x) > 16.8f || abs(z) > 16.8f) return true
        for (box in layout.boxes) {
            if (!box.collidable) continue
            if (box.doorId != null && box.doorId in openedDoors) continue
            if (box.y - box.h * 0.5f > 2.2f) continue // Roofs / high ceilings don't block feet
            val minX = box.x - box.w * 0.5f - radius
            val maxX = box.x + box.w * 0.5f + radius
            val minZ = box.z - box.d * 0.5f - radius
            val maxZ = box.z + box.d * 0.5f + radius
            if (x in minX..maxX && z in minZ..maxZ) return true
        }
        return false
    }

    private fun performFire(slot: WeaponSlotState, spec: WeaponSpec) {
        if (spec.isMeleeSpecial) {
            performSwordSlash(slot)
            return
        }
        if (slot.ammoInMag <= 0) {
            triggerReload()
            return
        }
        slot.ammoInMag -= 1
        val doubleTapMult = if (PerkType.DOUBLE_TAP in perks) 0.72f else 1.0f
        fireCooldown = (spec.fireRateMs / 1000f) * doubleTapMult
        recoilKick = min(1f, recoilKick + 0.45f)
        muzzleFlashTimer = 0.065f

        val sound = when {
            spec.id == "ray_gun" -> SoundEffect.RAY_GUN
            spec.id == "wunderwaffe" -> SoundEffect.WUNDERWAFFE
            spec.pellets > 1 -> SoundEffect.SHOTGUN
            spec.automatic -> SoundEffect.RIFLE
            else -> SoundEffect.PISTOL
        }
        soundEngine.play(sound, 0.72f)

        val radYaw = yawDeg * (PI / 180.0).toFloat()
        val radPitch = pitchDeg * (PI / 180.0).toFloat()
        val baseDirX = sin(radYaw) * cos(radPitch)
        val baseDirY = sin(radPitch)
        val baseDirZ = -cos(radYaw) * cos(radPitch)

        val originX = playerX
        val originY = playerY + eyeHeight
        val originZ = playerZ

        val baseDmg = (if (slot.papped) spec.papDamage else spec.damage).toFloat() *
            (if (PerkType.DOUBLE_TAP in perks) 1.5f else 1.0f)

        val tColor = spec.tracerColorHex
        val tr = ((tColor shr 16) and 0xFF) / 255f
        val tg = ((tColor shr 8) and 0xFF) / 255f
        val tb = (tColor and 0xFF) / 255f

        repeat(spec.pellets) {
            val spreadAmt = if (adsHeld) spec.spread * 0.35f else spec.spread
            val dx = baseDirX + (Random.nextFloat() - 0.5f) * spreadAmt
            val dy = baseDirY + (Random.nextFloat() - 0.5f) * spreadAmt
            val dz = baseDirZ + (Random.nextFloat() - 0.5f) * spreadAmt
            val invLen = 1f / max(0.001f, sqrt(dx * dx + dy * dy + dz * dz))
            val ndx = dx * invLen
            val ndy = dy * invLen
            val ndz = dz * invLen

            val hit = raycastZombies(originX, originY, originZ, ndx, ndy, ndz, maxDist = 42f)
            val endX = originX + ndx * (hit?.second ?: 26f)
            val endY = originY + ndy * (hit?.second ?: 26f)
            val endZ = originZ + ndz * (hit?.second ?: 26f)

            tracers += TracerEntity(
                originX + ndx * 0.6f, originY - 0.08f, originZ + ndz * 0.6f,
                endX, endY, endZ,
                if (slot.papped) 0.25f else tr,
                if (slot.papped) 1.0f else tg,
                if (slot.papped) 0.55f else tb,
                life = if (spec.id == "ray_gun" || spec.id == "wunderwaffe") 0.20f else 0.08f
            )

            if (hit != null) {
                val (zmb, _, isHead) = hit
                if (spec.isExplosivePlasma || (spec.id == "m1911" && slot.papped)) {
                    triggerExplosion(endX, endY, endZ, radius = 3.2f, damage = baseDmg, hurtPlayer = false, isGreen = spec.id == "ray_gun")
                } else if (spec.isChainLightning) {
                    triggerChainLightning(zmb, baseDmg)
                } else {
                    val dmg = if (instaKillTimer > 0f) 99999f else if (isHead) baseDmg * 2.2f else baseDmg
                    damageZombie(zmb, dmg, isHeadshot = isHead, isKnife = false)
                }
                hitMarkerTimer = 0.14f
                headshotHit = isHead
            } else if (spec.isExplosivePlasma || (spec.id == "m1911" && slot.papped)) {
                // Ray Gun splash on floor/wall impact
                val wallDist = raycastWallDist(originX, originY, originZ, ndx, ndy, ndz, 22f)
                if (wallDist < 22f) {
                    val ix = originX + ndx * wallDist
                    val iy = originY + ndy * wallDist
                    val iz = originZ + ndz * wallDist
                    triggerExplosion(ix, iy, iz, radius = 3.0f, damage = baseDmg * 0.85f, hurtPlayer = false, isGreen = spec.id == "ray_gun")
                }
            }
        }
    }

    private fun performSwordSlash(slot: WeaponSlotState) {
        if (slot.ammoInMag <= 0) {
            slot.ammoInMag = slot.maxMag()
        } else {
            slot.ammoInMag = max(0, slot.ammoInMag - 1)
        }
        fireCooldown = slot.spec().fireRateMs / 1000f
        meleeTimer = 0.34f
        recoilKick = 0.7f
        soundEngine.play(SoundEffect.SWORD_SLASH, 0.85f)

        val rad = yawDeg * (PI / 180.0).toFloat()
        val fx = sin(rad)
        val fz = -cos(rad)
        val dmg = (if (slot.papped) slot.spec().papDamage else slot.spec().damage).toFloat()

        // Glowing green shockwave arc particles
        repeat(16) { i ->
            val ang = rad + (i - 8) * 0.11f
            particles += ParticleBurst(
                playerX + sin(ang) * 1.4f, playerY + 1.15f, playerZ - cos(ang) * 1.4f,
                sin(ang) * 7f, (Random.nextFloat() - 0.3f) * 2f, -cos(ang) * 7f,
                0.2f, 1.0f, 0.35f, size = 0.25f, life = 0.35f, maxLife = 0.35f
            )
        }

        var hitAny = false
        for (zmb in zombies) {
            if (zmb.dyingTimer >= 0f) continue
            val dx = zmb.x - playerX
            val dz = zmb.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 4.5f) {
                val dot = (dx * fx + dz * fz) / max(0.001f, dist)
                if (dot > 0.15f || dist < 1.5f) {
                    damageZombie(zmb, if (instaKillTimer > 0f) 99999f else dmg, isHeadshot = true, isKnife = false)
                    hitAny = true
                }
            }
        }
        if (hitAny) {
            hitMarkerTimer = 0.18f
            headshotHit = true
        }
    }

    private fun triggerChainLightning(primary: ZombieEntity, baseDmg: Float) {
        val hitSet = mutableSetOf<Int>()
        var current: ZombieEntity? = primary
        repeat(5) {
            val zmb = current ?: return
            hitSet += zmb.id
            damageZombie(zmb, baseDmg, isHeadshot = false, isKnife = false)
            val next = zombies.filter { it.dyingTimer < 0f && it.id !in hitSet }
                .minByOrNull {
                    val dx = it.x - zmb.x
                    val dz = it.z - zmb.z
                    dx * dx + dz * dz
                }
            if (next != null) {
                val dx = next.x - zmb.x
                val dz = next.z - zmb.z
                if (dx * dx + dz * dz < 36f) {
                    tracers += TracerEntity(zmb.x, 1.2f, zmb.z, next.x, 1.2f, next.z, 0.25f, 0.85f, 1.0f, life = 0.28f)
                    current = next
                } else {
                    current = null
                }
            } else {
                current = null
            }
        }
    }

    private fun raycastWallDist(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxDist: Float): Float {
        var t = 0.5f
        while (t < maxDist) {
            val px = ox + dx * t
            val py = oy + dy * t
            val pz = oz + dz * t
            if (py <= 0.05f || collidesWorld(px, pz, 0.1f)) return t
            t += 0.45f
        }
        return maxDist
    }

    private fun raycastZombies(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Triple<ZombieEntity, Float, Boolean>? {
        var best: Triple<ZombieEntity, Float, Boolean>? = null
        var bestDist = maxDist
        for (zmb in zombies) {
            if (zmb.dyingTimer >= 0f) continue
            val toX = zmb.x - ox
            val toZ = zmb.z - oz
            val proj = toX * dx + toZ * dz
            if (proj <= 0.2f || proj >= bestDist) continue
            val closestX = ox + dx * proj
            val closestY = oy + dy * proj
            val closestZ = oz + dz * proj
            val rx = closestX - zmb.x
            val rz = closestZ - zmb.z
            if (rx * rx + rz * rz <= 0.45f * 0.45f && closestY in 0.0f..1.98f) {
                val isHead = closestY >= 1.42f
                bestDist = proj
                best = Triple(zmb, proj, isHead)
            }
        }
        return best
    }

    private fun damageZombie(zmb: ZombieEntity, dmg: Float, isHeadshot: Boolean, isKnife: Boolean) {
        if (zmb.dyingTimer >= 0f) return
        zmb.hp -= dmg
        zmb.hitFlash = 0.14f
        val mult = if (doublePointsTimer > 0f) 2 else 1

        repeat(6) {
            particles += ParticleBurst(
                zmb.x, 1.25f, zmb.z,
                (Random.nextFloat() - 0.5f) * 4f, Random.nextFloat() * 3f, (Random.nextFloat() - 0.5f) * 4f,
                0.78f, 0.08f, 0.08f, size = 0.12f, life = 0.35f, maxLife = 0.35f
            )
        }

        if (zmb.hp <= 0f) {
            zmb.dyingTimer = 0.65f
            kills += 1
            if (isHeadshot) headshots += 1
            val killPts = when {
                isKnife -> 130
                isHeadshot -> 100
                else -> 60
            }
            points += killPts * mult
            soundEngine.play(SoundEffect.ZOMBIE_HIT, 0.55f)

            // Random Power-Up Drop (~12% chance)
            if (Random.nextFloat() < 0.12f) {
                val type = PowerUpType.entries.random()
                drops += PowerUpDrop(nextDropId++, type, zmb.x, zmb.z)
            }
        } else {
            points += 10 * mult
        }
    }

    private fun updateGrenades(dt: Float) {
        val detonated = mutableListOf<GrenadeEntity>()
        for (g in activeGrenades) {
            g.vy -= 18f * dt
            g.x += g.vx * dt
            g.y += g.vy * dt
            g.z += g.vz * dt
            if (g.y < 0.12f) {
                g.y = 0.12f
                g.vy = -g.vy * 0.42f
                g.vx *= 0.65f
                g.vz *= 0.65f
            }
            if (collidesWorld(g.x, g.z, 0.15f)) {
                g.vx = -g.vx * 0.4f
                g.vz = -g.vz * 0.4f
            }
            g.fuse -= dt
            if (g.fuse <= 0f) detonated += g
        }
        for (g in detonated) {
            activeGrenades.remove(g)
            triggerExplosion(g.x, g.y, g.z, radius = 5.5f, damage = 650f, hurtPlayer = true, isGreen = false)
        }
    }

    private fun triggerExplosion(cx: Float, cy: Float, cz: Float, radius: Float, damage: Float, hurtPlayer: Boolean, isGreen: Boolean) {
        soundEngine.play(SoundEffect.EXPLOSION, 0.85f)
        repeat(24) {
            particles += ParticleBurst(
                cx, cy + 0.2f, cz,
                (Random.nextFloat() - 0.5f) * 9f, Random.nextFloat() * 7f + 1f, (Random.nextFloat() - 0.5f) * 9f,
                if (isGreen) 0.2f else 1.0f,
                if (isGreen) 1.0f else 0.5f,
                if (isGreen) 0.35f else 0.15f,
                size = 0.28f, life = 0.55f, maxLife = 0.55f
            )
        }
        for (zmb in zombies) {
            if (zmb.dyingTimer >= 0f) continue
            val dx = zmb.x - cx
            val dz = zmb.z - cz
            val dist = sqrt(dx * dx + dz * dz)
            if (dist <= radius) {
                val falloff = 1f - (dist / radius) * 0.55f
                damageZombie(zmb, damage * falloff, isHeadshot = false, isKnife = false)
            }
        }
        if (hurtPlayer && PerkType.PHD_FLOPPER !in perks) {
            val dx = playerX - cx
            val dz = playerZ - cz
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < radius * 0.65f) {
                applyPlayerDamage(35f)
            }
        }
    }

    private fun updateRoundsAndZombies(dt: Float) {
        // Remove finished dying zombies
        for (zmb in zombies) {
            if (zmb.hitFlash > 0f) zmb.hitFlash = max(0f, zmb.hitFlash - dt)
            if (zmb.dyingTimer >= 0f) {
                zmb.dyingTimer -= dt
            }
        }
        zombies.removeAll { it.dyingTimer in -0.001f..0.01f }

        // Check round end
        if (zombiesToSpawn <= 0 && zombies.none { it.dyingTimer < 0f }) {
            if (roundBreakTimer <= 0f) {
                roundBreakTimer = 3.2f
                round += 1
                grenades = min(4, grenades + 2)
                bannerText = "RONDA $round"
                bannerTimer = 3.0f
                roundTransitionFlash = 1.0f
                soundEngine.play(SoundEffect.ROUND_CHANGE, 0.85f)
                onRoundChanged?.invoke(round)
            } else {
                roundBreakTimer -= dt
                if (roundBreakTimer <= 0f) {
                    zombiesToSpawn = 5 + round * 3
                    spawnTimer = 0.8f
                }
            }
        }

        // Spawn active zombies
        val aliveCount = zombies.count { it.dyingTimer < 0f }
        if (zombiesToSpawn > 0 && aliveCount < 18) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                val eligible = layout.zombieSpawns.filter { it.requiredDoorId == null || it.requiredDoorId in openedDoors }
                val sp = eligible.randomOrNull() ?: layout.zombieSpawns.first()
                val hp = (110f + round * 48f + (round * round * 4.5f)).coerceAtMost(2400f)
                val spd = (1.95f + round * 0.14f).coerceAtMost(4.4f)
                zombies += ZombieEntity(
                    id = nextZombieId++,
                    x = sp.x + (Random.nextFloat() - 0.5f) * 1.2f,
                    y = 0f,
                    z = sp.z + (Random.nextFloat() - 0.5f) * 1.2f,
                    yaw = 0f,
                    hp = hp,
                    maxHp = hp,
                    speed = spd,
                    animPhase = Random.nextFloat() * 6.28f
                )
                zombiesToSpawn -= 1
                spawnTimer = max(0.55f, 2.0f - round * 0.1f)
            }
        }

        // Move zombies towards player
        for (zmb in zombies) {
            if (zmb.dyingTimer >= 0f) continue
            zmb.animPhase += dt * zmb.speed * 3.1f
            if (zmb.attackCooldown > 0f) zmb.attackCooldown -= dt

            val dx = playerX - zmb.x
            val dz = playerZ - zmb.z
            val dist = sqrt(dx * dx + dz * dz)
            zmb.yaw = (atan2(dx, dz) * (180.0 / PI)).toFloat()

            if (dist > 1.15f) {
                val stepDist = zmb.speed * dt
                val nx = (dx / dist) * stepDist
                val nz = (dz / dist) * stepDist
                if (!collidesWorld(zmb.x + nx, zmb.z, 0.34f)) {
                    zmb.x += nx
                } else {
                    // Strafe around obstacles
                    val altZ = if (dz >= 0) stepDist else -stepDist
                    if (!collidesWorld(zmb.x, zmb.z + altZ, 0.34f)) zmb.z += altZ
                }
                if (!collidesWorld(zmb.x, zmb.z + nz, 0.34f)) {
                    zmb.z += nz
                } else {
                    val altX = if (dx >= 0) stepDist else -stepDist
                    if (!collidesWorld(zmb.x + altX, zmb.z, 0.34f)) zmb.x += altX
                }
            } else if (zmb.attackCooldown <= 0f) {
                zmb.attackCooldown = 1.05f
                applyPlayerDamage(38f)
            }
        }
    }

    private fun applyPlayerDamage(amount: Float) {
        health -= amount
        healthRegenDelay = 3.2f
        damageFlash = 1.0f
        soundEngine.play(SoundEffect.PLAYER_HURT, 0.8f)

        if (health <= 0f) {
            if (isSoloMode && PerkType.QUICK_REVIVE in perks) {
                perks.remove(PerkType.QUICK_REVIVE)
                health = maxHealth
                bannerText = "QUICK REVIVE ACTIVADO"
                bannerTimer = 2.8f
                triggerExplosion(playerX, 0.4f, playerZ, radius = 8f, damage = 9999f, hurtPlayer = false, isGreen = true)
            } else {
                health = 0f
                isGameOver = true
                bannerText = "HAS CAÍDO EN LA RONDA $round"
                bannerTimer = 10f
            }
        }
    }

    private fun updateDrops(dt: Float) {
        val picked = mutableListOf<PowerUpDrop>()
        for (d in drops) {
            d.life -= dt
            val dx = d.x - playerX
            val dz = d.z - playerZ
            if (dx * dx + dz * dz < 1.8f * 1.8f) {
                picked += d
                applyPowerUp(d.type)
            }
        }
        drops.removeAll(picked)
        drops.removeAll { it.life <= 0f }
    }

    private fun applyPowerUp(type: PowerUpType) {
        soundEngine.play(SoundEffect.POWERUP, 0.85f)
        bannerText = type.label
        bannerTimer = 2.4f
        when (type) {
            PowerUpType.MAX_AMMO -> {
                for (s in slots) {
                    s.ammoInMag = s.maxMag()
                    s.reserveAmmo = s.maxReserve()
                }
                grenades = 4
            }
            PowerUpType.INSTA_KILL -> instaKillTimer = 25f
            PowerUpType.DOUBLE_POINTS -> doublePointsTimer = 25f
            PowerUpType.NUKE -> {
                points += 400 * (if (doublePointsTimer > 0f) 2 else 1)
                roundTransitionFlash = 0.85f
                for (zmb in zombies) {
                    if (zmb.dyingTimer < 0f) zmb.dyingTimer = 0.5f
                }
            }
        }
    }

    fun findNearestInteractable(): InteractableNode? {
        if (mysteryBoxTimer > 0f && mysteryBoxTimer < 1.4f && mysteryBoxCandidate != null) {
            return InteractableNode("box_take", InteractType.MYSTERY_BOX, "Tomar ${mysteryBoxCandidate!!.name}", 0, playerX, playerY, playerZ)
        }
        var best: InteractableNode? = null
        var bestDistSq = 2.8f * 2.8f
        for (node in layout.interactables) {
            if (node.doorId != null && node.doorId in openedDoors) continue
            if (node.requiredDoorId != null && node.requiredDoorId !in openedDoors) continue
            if (node.type == InteractType.PERK_MACHINE && node.perkType in perks) continue
            if (node.type == InteractType.POWER_SWITCH && powerOn) continue
            val dx = node.x - playerX
            val dz = node.z - playerZ
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = node
            }
        }
        return best
    }

    fun snapshotHud(): HudSnapshot {
        val slot = currentSlot()
        val near = findNearestInteractable()
        val prompt: String?
        val cost: Int
        if (near != null) {
            when (near.type) {
                InteractType.WALL_WEAPON -> {
                    val existing = slots.firstOrNull { it.weaponId == near.weaponId }
                    if (existing != null) {
                        cost = if (existing.papped) 4500 else existing.spec().ammoCost
                        prompt = "Munición ${existing.displayName()} ($cost pts)"
                    } else {
                        cost = near.cost
                        prompt = "Comprar ${near.label} ($cost pts)"
                    }
                }
                InteractType.PACK_A_PUNCH -> {
                    cost = near.cost
                    prompt = if (!powerOn) "Pack-a-Punch (Electricidad requerida)"
                    else if (slot.papped) "${slot.displayName()} ya mejorada"
                    else "Pack-a-Punch ${slot.displayName()} ($cost pts)"
                }
                InteractType.PERK_MACHINE -> {
                    cost = near.cost
                    val needsPower = !(isSoloMode && near.perkType == PerkType.QUICK_REVIVE)
                    prompt = if (needsPower && !powerOn) "${near.label} (Requiere Electricidad)"
                    else "Beber ${near.label} ($cost pts)"
                }
                InteractType.POWER_SWITCH -> {
                    cost = 0
                    prompt = near.label
                }
                else -> {
                    cost = near.cost
                    prompt = if (cost > 0) "${near.label} ($cost pts)" else near.label
                }
            }
        } else {
            cost = 0
            prompt = null
        }

        return HudSnapshot(
            mapId = layout.mapId,
            round = round,
            points = points,
            kills = kills,
            headshots = headshots,
            health = health.toInt(),
            maxHealth = maxHealth.toInt(),
            weaponName = slot.displayName(),
            weaponId = slot.weaponId,
            isPapped = slot.papped,
            ammoInMag = slot.ammoInMag,
            reserveAmmo = slot.reserveAmmo,
            slotCount = slots.size,
            activeSlot = activeSlot,
            grenades = grenades,
            perks = perks.toList(),
            powerOn = powerOn,
            posture = posture,
            isAds = adsBlend > 0.4f,
            isReloading = reloadTimer > 0f,
            isDowned = health <= 0f,
            isGameOver = isGameOver,
            instaKillTimer = instaKillTimer,
            doublePointsTimer = doublePointsTimer,
            damageFlash = damageFlash,
            hitMarkerTimer = hitMarkerTimer,
            headshotHit = headshotHit,
            interactPrompt = prompt,
            interactCost = cost,
            canAffordInteract = points >= cost,
            bannerText = bannerText,
            roundTransitionFlash = roundTransitionFlash,
            mysteryBoxSpinningWeapon = if (mysteryBoxTimer > 0f) mysteryBoxCandidate?.name else null,
            zombiesRemaining = zombies.count { it.dyingTimer < 0f } + zombiesToSpawn,
            openedDoors = openedDoors.toList()
        )
    }

    fun toSavedMatch(userId: String): SavedMatch {
        val s0 = slots.getOrNull(0)
        val s1 = slots.getOrNull(1)
        val s2 = slots.getOrNull(2)
        return SavedMatch(
            userId = userId,
            mapId = layout.mapId.id,
            round = round.toLong(),
            points = points.toLong(),
            kills = kills.toLong(),
            headshots = headshots.toLong(),
            health = health.toLong().coerceAtLeast(1L),
            maxHealth = maxHealth.toLong(),
            primaryWeaponId = s0?.weaponId ?: "m1911",
            primaryAmmoInMag = (s0?.ammoInMag ?: 8).toLong(),
            primaryReserveAmmo = (s0?.reserveAmmo ?: 80).toLong(),
            primaryPapped = s0?.papped ?: false,
            secondaryWeaponId = s1?.weaponId ?: "",
            secondaryAmmoInMag = (s1?.ammoInMag ?: 0).toLong(),
            secondaryReserveAmmo = (s1?.reserveAmmo ?: 0).toLong(),
            secondaryPapped = s1?.papped ?: false,
            thirdWeaponId = s2?.weaponId ?: "",
            thirdAmmoInMag = (s2?.ammoInMag ?: 0).toLong(),
            thirdReserveAmmo = (s2?.reserveAmmo ?: 0).toLong(),
            thirdPapped = s2?.papped ?: false,
            activeSlot = activeSlot.toLong(),
            grenades = grenades.toLong(),
            perks = perks.map { it.id },
            openedDoors = openedDoors.toList(),
            powerOn = powerOn,
            mysteryBoxUses = mysteryBoxUses.toLong(),
            playerX = playerX.toDouble(),
            playerZ = playerZ.toDouble(),
            playerYaw = yawDeg.toDouble(),
            status = if (isGameOver) "finished" else "active"
        )
    }

    fun restoreFromSavedMatch(saved: SavedMatch) {
        layout = MapDefinitions.getLayout(ZombieMapId.fromId(saved.mapId))
        round = saved.round.toInt().coerceAtLeast(1)
        points = saved.points.toInt().coerceAtLeast(0)
        kills = saved.kills.toInt()
        headshots = saved.headshots.toInt()
        maxHealth = saved.maxHealth.toFloat().coerceAtLeast(100f)
        health = saved.health.toFloat().coerceIn(25f, maxHealth)
        grenades = saved.grenades.toInt().coerceIn(0, 6)
        powerOn = saved.powerOn
        mysteryBoxUses = saved.mysteryBoxUses.toInt()
        playerX = saved.playerX.toFloat().coerceIn(-15f, 15f)
        playerZ = saved.playerZ.toFloat().coerceIn(-15f, 15f)
        yawDeg = saved.playerYaw.toFloat()

        perks.clear()
        saved.perks.mapNotNull { PerkType.fromId(it) }.forEach { perks += it }
        openedDoors.clear()
        openedDoors.addAll(saved.openedDoors)

        slots.clear()
        slots += WeaponSlotState(saved.primaryWeaponId.ifBlank { "m1911" }, saved.primaryAmmoInMag.toInt(), saved.primaryReserveAmmo.toInt(), saved.primaryPapped)
        if (saved.secondaryWeaponId.isNotBlank()) {
            slots += WeaponSlotState(saved.secondaryWeaponId, saved.secondaryAmmoInMag.toInt(), saved.secondaryReserveAmmo.toInt(), saved.secondaryPapped)
        }
        if (saved.thirdWeaponId.isNotBlank()) {
            slots += WeaponSlotState(saved.thirdWeaponId, saved.thirdAmmoInMag.toInt(), saved.thirdReserveAmmo.toInt(), saved.thirdPapped)
        }
        activeSlot = saved.activeSlot.toInt().coerceIn(0, slots.lastIndex)

        zombies.clear()
        zombiesToSpawn = 5 + round * 3
        spawnTimer = 1.5f
        bannerText = "PARTIDA CARGADA • RONDA $round"
        bannerTimer = 2.8f
    }
}
