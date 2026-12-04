package com.example.engine

import com.example.data.model.MovementPosture
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vertex stride: 8 floats -> x, y, z, nx, ny, nz, u, v
 */
class MeshBuilder {
    private val data = ArrayList<Float>(1024)

    fun vertexCount(): Int = data.size / 8

    fun toFloatArray(): FloatArray = data.toFloatArray()

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        tile: Int,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        val col = tile % TextureAtlasBuilder.GRID_DIM
        val row = tile / TextureAtlasBuilder.GRID_DIM
        val pad = 0.004f
        val uMin = col * 0.25f + pad
        val vMin = row * 0.25f + pad
        val uMax = (col + 1) * 0.25f - pad
        val vMax = (row + 1) * 0.25f - pad
        val uEnd = uMin + (uMax - uMin) * uScale.coerceIn(0.1f, 1f)
        val vEnd = vMin + (vMax - vMin) * vScale.coerceIn(0.1f, 1f)

        push(x0, y0, z0, nx, ny, nz, uMin, vEnd)
        push(x1, y1, z1, nx, ny, nz, uEnd, vEnd)
        push(x2, y2, z2, nx, ny, nz, uEnd, vMin)

        push(x0, y0, z0, nx, ny, nz, uMin, vEnd)
        push(x2, y2, z2, nx, ny, nz, uEnd, vMin)
        push(x3, y3, z3, nx, ny, nz, uMin, vMin)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float, tile: Int) {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        // Front (+Z)
        addQuad(cx - hx, cy - hy, cz + hz, cx + hx, cy - hy, cz + hz, cx + hx, cy + hy, cz + hz, cx - hx, cy + hy, cz + hz, 0f, 0f, 1f, tile)
        // Back (-Z)
        addQuad(cx + hx, cy - hy, cz - hz, cx - hx, cy - hy, cz - hz, cx - hx, cy + hy, cz - hz, cx + hx, cy + hy, cz - hz, 0f, 0f, -1f, tile)
        // Left (-X)
        addQuad(cx - hx, cy - hy, cz - hz, cx - hx, cy - hy, cz + hz, cx - hx, cy + hy, cz + hz, cx - hx, cy + hy, cz - hz, -1f, 0f, 0f, tile)
        // Right (+X)
        addQuad(cx + hx, cy - hy, cz + hz, cx + hx, cy - hy, cz - hz, cx + hx, cy + hy, cz - hz, cx + hx, cy + hy, cz + hz, 1f, 0f, 0f, tile)
        // Top (+Y)
        addQuad(cx - hx, cy + hy, cz + hz, cx + hx, cy + hy, cz + hz, cx + hx, cy + hy, cz - hz, cx - hx, cy + hy, cz - hz, 0f, 1f, 0f, tile)
        // Bottom (-Y)
        addQuad(cx - hx, cy - hy, cz - hz, cx + hx, cy - hy, cz - hz, cx + hx, cy - hy, cz + hz, cx - hx, cy - hy, cz + hz, 0f, -1f, 0f, tile)
    }

    fun addCylinderZ(cx: Float, cy: Float, zStart: Float, zEnd: Float, radius: Float, tile: Int, segs: Int = 10) {
        for (i in 0 until segs) {
            val a0 = (2.0 * PI * i / segs).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segs).toFloat()
            val x0 = cx + cos(a0) * radius
            val y0 = cy + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val y1 = cy + sin(a1) * radius
            val nx = cos((a0 + a1) * 0.5f)
            val ny = sin((a0 + a1) * 0.5f)
            addQuad(x0, y0, zStart, x1, y1, zStart, x1, y1, zEnd, x0, y0, zEnd, nx, ny, 0f, tile)
        }
    }

    private fun push(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        data.add(x)
        data.add(y)
        data.add(z)
        data.add(nx)
        data.add(ny)
        data.add(nz)
        data.add(u)
        data.add(v)
    }
}

object CharacterMeshFactory {

    /**
     * Builds the custom protagonist's first-person arms + hands:
     * - Bloodstained white rolled-up shirt sleeves (SHIRT_BLOOD)
     * - Forearms with scratches (SKIN_BANDAGE)
     * - Wound gauze bandages crossing the PALM and wrapping around the base of the THUMB,
     *   explicitly leaving the outer knuckles exposed!
     */
    fun buildFirstPersonArms(isDualOrTwoHanded: Boolean): FloatArray {
        val mb = MeshBuilder()

        // Right arm (supporting grip / trigger)
        // Rolled white bloodstained sleeve
        mb.addBox(0.24f, -0.25f, -0.14f, 0.11f, 0.10f, 0.28f, TextureTiles.SHIRT_BLOOD)
        // Scratched forearm
        mb.addBox(0.21f, -0.21f, -0.34f, 0.085f, 0.085f, 0.20f, TextureTiles.SKIN_BANDAGE)
        // Bare exposed knuckles & back of fingers
        mb.addBox(0.185f, -0.185f, -0.47f, 0.065f, 0.068f, 0.085f, TextureTiles.SKIN_BANDAGE)
        // Wound bandage crossing the PALM (underside/inner side) and wrapping around the THUMB base (NOT over knuckles!)
        mb.addBox(0.165f, -0.205f, -0.455f, 0.045f, 0.045f, 0.07f, TextureTiles.SHIRT_BLOOD) // Palm wrap
        mb.addBox(0.155f, -0.17f, -0.44f, 0.032f, 0.04f, 0.045f, TextureTiles.SHIRT_BLOOD) // Thumb base loop

        // Left arm (foregrip / support hand)
        val lx = if (isDualOrTwoHanded) -0.18f else -0.22f
        val lz = if (isDualOrTwoHanded) -0.42f else -0.34f
        mb.addBox(lx - 0.05f, -0.27f, -0.14f, 0.11f, 0.10f, 0.28f, TextureTiles.SHIRT_BLOOD)
        mb.addBox(lx, -0.22f, lz + 0.10f, 0.085f, 0.085f, 0.22f, TextureTiles.SKIN_BANDAGE)
        // Left bare knuckles
        mb.addBox(lx + 0.06f, -0.185f, lz - 0.04f, 0.075f, 0.068f, 0.085f, TextureTiles.SKIN_BANDAGE)
        // Left palm & thumb wound bandage (under palm + inner thumb, leaving knuckles bare)
        mb.addBox(lx + 0.065f, -0.21f, lz - 0.035f, 0.06f, 0.038f, 0.07f, TextureTiles.SHIRT_BLOOD)
        mb.addBox(lx + 0.085f, -0.175f, lz - 0.02f, 0.035f, 0.042f, 0.045f, TextureTiles.SHIRT_BLOOD)

        return mb.toFloatArray()
    }

    /**
     * Builds detailed 3D first-person weapon model in camera-local view space (-Z forward).
     */
    fun buildWeaponMesh(weaponId: String, isSword: Boolean = false): FloatArray {
        val mb = MeshBuilder()
        when (weaponId) {
            "m1911" -> {
                mb.addBox(0.16f, -0.12f, -0.46f, 0.036f, 0.044f, 0.24f, TextureTiles.GUN_STEEL) // Slide
                mb.addBox(0.16f, -0.18f, -0.39f, 0.034f, 0.10f, 0.055f, TextureTiles.GUN_GRIP) // Grip
                mb.addBox(0.16f, -0.092f, -0.56f, 0.01f, 0.014f, 0.016f, TextureTiles.NEON_TECH) // Front sight dot
            }
            "olympia", "remington" -> {
                mb.addBox(0.14f, -0.14f, -0.45f, 0.06f, 0.07f, 0.36f, TextureTiles.GUN_GRIP) // Stock & forend
                mb.addCylinderZ(0.14f, -0.10f, -0.82f, -0.36f, 0.018f, TextureTiles.GUN_STEEL) // Barrel
                if (weaponId == "olympia") {
                    mb.addCylinderZ(0.14f, -0.125f, -0.82f, -0.36f, 0.018f, TextureTiles.GUN_STEEL)
                }
            }
            "mp5", "ak47", "m4a1", "rpd" -> {
                mb.addBox(0.14f, -0.13f, -0.46f, 0.055f, 0.075f, 0.34f, TextureTiles.GUN_STEEL) // Receiver
                mb.addCylinderZ(0.14f, -0.115f, -0.82f, -0.58f, 0.015f, TextureTiles.GUN_STEEL) // Barrel
                val magTile = if (weaponId == "ak47") TextureTiles.GUN_GRIP else TextureTiles.GUN_STEEL
                mb.addBox(0.14f, -0.22f, -0.46f, 0.036f, 0.12f, 0.06f, magTile) // Magazine
                mb.addBox(0.14f, -0.08f, -0.42f, 0.028f, 0.028f, 0.06f, TextureTiles.NEON_TECH) // Reflex optic glow
            }
            "ray_gun" -> {
                mb.addBox(0.15f, -0.13f, -0.48f, 0.065f, 0.075f, 0.32f, TextureTiles.BRICK_BLOOD) // Red body
                mb.addCylinderZ(0.15f, -0.12f, -0.74f, -0.54f, 0.028f, TextureTiles.GUN_STEEL) // Barrel
                mb.addBox(0.15f, -0.11f, -0.44f, 0.074f, 0.045f, 0.09f, TextureTiles.TOXIC_GREEN) // Glowing Element 115 core
                mb.addBox(0.15f, -0.075f, -0.58f, 0.042f, 0.025f, 0.025f, TextureTiles.TOXIC_GREEN) // Sight
            }
            "crucible_sword" -> {
                // DOOM-style glowing phosphorescent green Crucible energy sword!
                mb.addBox(0.18f, -0.22f, -0.36f, 0.035f, 0.14f, 0.045f, TextureTiles.GUN_STEEL) // Hilt
                mb.addBox(0.18f, -0.14f, -0.38f, 0.14f, 0.035f, 0.055f, TextureTiles.GUN_STEEL) // Crossguard
                // Glowing neon green wide energy blade
                mb.addBox(0.18f, 0.04f, -0.62f, 0.022f, 0.11f, 0.56f, TextureTiles.TOXIC_GREEN)
                mb.addBox(0.18f, 0.04f, -0.65f, 0.042f, 0.06f, 0.48f, TextureTiles.TOXIC_GREEN)
                mb.addBox(0.18f, 0.04f, -0.92f, 0.015f, 0.06f, 0.10f, TextureTiles.TOXIC_GREEN) // Tip
            }
            "wunderwaffe" -> {
                mb.addBox(0.14f, -0.14f, -0.46f, 0.07f, 0.085f, 0.36f, TextureTiles.GUN_GRIP)
                mb.addCylinderZ(0.14f, -0.11f, -0.84f, -0.52f, 0.024f, TextureTiles.NEON_TECH)
                // 3 glowing vacuum bulbs
                mb.addBox(0.11f, -0.07f, -0.44f, 0.025f, 0.06f, 0.025f, TextureTiles.NEON_TECH)
                mb.addBox(0.14f, -0.07f, -0.49f, 0.025f, 0.06f, 0.025f, TextureTiles.NEON_TECH)
                mb.addBox(0.17f, -0.07f, -0.44f, 0.025f, 0.06f, 0.025f, TextureTiles.NEON_TECH)
            }
            "knife" -> {
                mb.addBox(0.14f, -0.16f, -0.34f, 0.028f, 0.032f, 0.12f, TextureTiles.GUN_GRIP) // Handle
                mb.addBox(0.14f, -0.15f, -0.52f, 0.012f, 0.038f, 0.24f, TextureTiles.GUN_STEEL) // Combat blade
            }
            "grenade" -> {
                mb.addBox(0.14f, -0.16f, -0.38f, 0.075f, 0.095f, 0.075f, TextureTiles.RUST_METAL)
                mb.addBox(0.14f, -0.10f, -0.38f, 0.03f, 0.03f, 0.03f, TextureTiles.HAZARD)
            }
        }
        return mb.toFloatArray()
    }

    /**
     * Full 3D Survivor model (for Multiplayer teammates & Armory 3D inspect):
     * - Formal black pants
     * - Bloodstained white shirt
     * - Wound bandages on palms/thumbs + scratches on arms
     * - Head with messy hair, short beard/mustache, and curita (band-aid) on nose!
     */
    fun buildFullSurvivorBody(posture: MovementPosture): FloatArray {
        val mb = MeshBuilder()
        val yOffset = when (posture) {
            MovementPosture.CROUCH, MovementPosture.SLIDE -> -0.38f
            MovementPosture.PRONE, MovementPosture.DIVE -> -0.82f
            MovementPosture.STAND -> 0f
        }
        // Formal black trousers (legs)
        mb.addBox(-0.14f, 0.42f + yOffset * 0.4f, 0f, 0.20f, 0.84f, 0.22f, TextureTiles.PANTS_BLACK)
        mb.addBox(0.14f, 0.42f + yOffset * 0.4f, 0f, 0.20f, 0.84f, 0.22f, TextureTiles.PANTS_BLACK)
        // Bloodstained white button-down shirt torso
        mb.addBox(0f, 1.15f + yOffset, 0f, 0.52f, 0.68f, 0.28f, TextureTiles.SHIRT_BLOOD)
        // Scratched arms + palm/thumb wound bandages
        mb.addBox(-0.34f, 1.12f + yOffset, 0.12f, 0.15f, 0.56f, 0.16f, TextureTiles.SKIN_BANDAGE)
        mb.addBox(0.34f, 1.12f + yOffset, 0.12f, 0.15f, 0.56f, 0.16f, TextureTiles.SKIN_BANDAGE)
        // Palm-thumb wound bandages
        mb.addBox(-0.34f, 0.86f + yOffset, 0.18f, 0.13f, 0.11f, 0.12f, TextureTiles.SHIRT_BLOOD)
        mb.addBox(0.34f, 0.86f + yOffset, 0.18f, 0.13f, 0.11f, 0.12f, TextureTiles.SHIRT_BLOOD)
        // Head with short messy hair, short stubble beard & mustache, nose band-aid
        mb.addBox(0f, 1.68f + yOffset, 0f, 0.34f, 0.38f, 0.34f, TextureTiles.FACE_SURVIVOR)
        return mb.toFloatArray()
    }

    /**
     * Articulated Zombie mesh (body + outstretched arms + glowing eyes head).
     */
    fun buildZombieBody(): Pair<FloatArray, FloatArray> {
        val body = MeshBuilder()
        // Tattered legs
        body.addBox(-0.14f, 0.40f, 0f, 0.19f, 0.80f, 0.20f, TextureTiles.PANTS_BLACK)
        body.addBox(0.14f, 0.40f, 0f, 0.19f, 0.80f, 0.20f, TextureTiles.PANTS_BLACK)
        // Bloodied torso
        body.addBox(0f, 1.12f, 0f, 0.50f, 0.66f, 0.26f, TextureTiles.BRICK_BLOOD)
        // Outstretched zombie arms
        body.addBox(-0.32f, 1.24f, 0.28f, 0.14f, 0.15f, 0.55f, TextureTiles.ZOMBIE_FLESH)
        body.addBox(0.32f, 1.24f, 0.28f, 0.14f, 0.15f, 0.55f, TextureTiles.ZOMBIE_FLESH)

        val head = MeshBuilder()
        head.addBox(0f, 1.64f, 0.04f, 0.32f, 0.34f, 0.32f, TextureTiles.ZOMBIE_FLESH)
        return body.toFloatArray() to head.toFloatArray()
    }
}
