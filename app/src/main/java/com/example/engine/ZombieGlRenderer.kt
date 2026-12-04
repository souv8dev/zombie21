package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.data.model.MovementPosture
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ZombieGlRenderer(
    private val simulation: GameSimulation
) : GLSurfaceView.Renderer {

    private var programId = 0
    private var textureId = 0
    private var lastFrameNanos = System.nanoTime()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    // Uniform locations
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uColorLoc = 0
    private var uEmissiveLoc = 0
    private var uAmbientLoc = 0
    private var uFogColorLoc = 0
    private var uCamPosLoc = 0
    private var uCamDirLoc = 0
    private var uFlashlightLoc = 0
    private var uLightPosLoc = 0
    private var uLightColLoc = 0
    private var uLightCountLoc = 0
    private var uTexLoc = 0

    // Cached buffers
    private val unitBoxVbo: FloatBuffer
    private val unitBoxVertCount: Int
    private val arms1HBuffer: FloatBuffer
    private val arms1HCount: Int
    private val arms2HBuffer: FloatBuffer
    private val arms2HCount: Int
    private val weaponBuffers = mutableMapOf<String, Pair<FloatBuffer, Int>>()
    private val zombieBodyBuffer: FloatBuffer
    private val zombieBodyCount: Int
    private val zombieHeadBuffer: FloatBuffer
    private val zombieHeadCount: Int
    private val survivorMeshes = mutableMapOf<MovementPosture, Pair<FloatBuffer, Int>>()

    init {
        val boxBuilder = MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, TextureTiles.CONCRETE) }
        unitBoxVertCount = boxBuilder.vertexCount()
        unitBoxVbo = toFloatBuffer(boxBuilder.toFloatArray())

        val arms1 = CharacterMeshFactory.buildFirstPersonArms(false)
        arms1HCount = arms1.size / 8
        arms1HBuffer = toFloatBuffer(arms1)

        val arms2 = CharacterMeshFactory.buildFirstPersonArms(true)
        arms2HCount = arms2.size / 8
        arms2HBuffer = toFloatBuffer(arms2)

        listOf("m1911", "olympia", "mp5", "remington", "ak47", "m4a1", "rpd", "ray_gun", "crucible_sword", "wunderwaffe", "knife", "grenade")
            .forEach { id ->
                val arr = CharacterMeshFactory.buildWeaponMesh(id)
                weaponBuffers[id] = toFloatBuffer(arr) to (arr.size / 8)
            }

        val (zb, zh) = CharacterMeshFactory.buildZombieBody()
        zombieBodyCount = zb.size / 8
        zombieBodyBuffer = toFloatBuffer(zb)
        zombieHeadCount = zh.size / 8
        zombieHeadBuffer = toFloatBuffer(zh)

        MovementPosture.entries.forEach { p ->
            val arr = CharacterMeshFactory.buildFullSurvivorBody(p)
            survivorMeshes[p] = toFloatBuffer(arr) to (arr.size / 8)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        programId = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMvp")
        uModelLoc = GLES30.glGetUniformLocation(programId, "uModel")
        uColorLoc = GLES30.glGetUniformLocation(programId, "uTint")
        uEmissiveLoc = GLES30.glGetUniformLocation(programId, "uEmissive")
        uAmbientLoc = GLES30.glGetUniformLocation(programId, "uAmbient")
        uFogColorLoc = GLES30.glGetUniformLocation(programId, "uFogColor")
        uCamPosLoc = GLES30.glGetUniformLocation(programId, "uCamPos")
        uCamDirLoc = GLES30.glGetUniformLocation(programId, "uCamDir")
        uFlashlightLoc = GLES30.glGetUniformLocation(programId, "uFlashlight")
        uLightPosLoc = GLES30.glGetUniformLocation(programId, "uLightPos")
        uLightColLoc = GLES30.glGetUniformLocation(programId, "uLightCol")
        uLightCountLoc = GLES30.glGetUniformLocation(programId, "uLightCount")
        uTexLoc = GLES30.glGetUniformLocation(programId, "uAtlas")

        textureId = uploadAtlasTexture()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.08f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        simulation.step(dt)
        val layout = simulation.layout
        val timeSec = (now / 1_000_000_000.0) % 1000.0

        // Dynamic FOV zoom for ADS
        val fov = 68f - simulation.adsBlend * 14f
        val vp = IntArray(4)
        GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, vp, 0)
        val aspect = vp[2].toFloat() / vp[3].coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.06f, 90f)

        GLES30.glClearColor(layout.fogColor[0], layout.fogColor[1], layout.fogColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glUseProgram(programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glUniform1i(uTexLoc, 0)

        // Camera view matrix
        val radYaw = simulation.yawDeg * (PI / 180.0).toFloat()
        val radPitch = simulation.pitchDeg * (PI / 180.0).toFloat()
        val bobY = sin(simulation.walkBobPhase) * 0.025f * (1f - simulation.adsBlend * 0.7f)
        val camX = simulation.playerX
        val camY = simulation.playerY + simulation.eyeHeight + bobY
        val camZ = simulation.playerZ
        val dirX = sin(radYaw) * cos(radPitch)
        val dirY = sin(radPitch)
        val dirZ = -cos(radYaw) * cos(radPitch)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, camX + dirX, camY + dirY, camZ + dirZ, 0f, 1f, 0f)

        // Upload lighting & fog uniforms
        GLES30.glUniform3fv(uAmbientLoc, 1, layout.ambientColor, 0)
        GLES30.glUniform3fv(uFogColorLoc, 1, layout.fogColor, 0)
        GLES30.glUniform3f(uCamPosLoc, camX, camY, camZ)
        GLES30.glUniform3f(uCamDirLoc, dirX, dirY, dirZ)
        GLES30.glUniform1f(uFlashlightLoc, 1.0f)

        val lPos = FloatArray(8 * 4)
        val lCol = FloatArray(8 * 3)
        var lCount = 0
        for (l in layout.lights) {
            if (lCount >= 8) break
            val flicker = if (l.flicker) (0.78f + 0.22f * sin(timeSec * 19.0 + l.x).toFloat()) else 1.0f
            lPos[lCount * 4 + 0] = l.x
            lPos[lCount * 4 + 1] = l.y
            lPos[lCount * 4 + 2] = l.z
            lPos[lCount * 4 + 3] = l.radius
            lCol[lCount * 3 + 0] = l.r * flicker
            lCol[lCount * 3 + 1] = l.g * flicker
            lCol[lCount * 3 + 2] = l.b * flicker
            lCount++
        }
        // Dynamic muzzle flash or glowing sword light!
        val activeSlot = simulation.currentSlot()
        if (lCount < 8 && (simulation.muzzleFlashTimer > 0f || activeSlot.weaponId == "crucible_sword")) {
            lPos[lCount * 4 + 0] = camX + dirX * 0.8f
            lPos[lCount * 4 + 1] = camY - 0.1f
            lPos[lCount * 4 + 2] = camZ + dirZ * 0.8f
            lPos[lCount * 4 + 3] = if (activeSlot.weaponId == "crucible_sword") 6.5f else 9.0f
            if (activeSlot.weaponId == "crucible_sword" || activeSlot.weaponId == "ray_gun") {
                lCol[lCount * 3 + 0] = 0.2f
                lCol[lCount * 3 + 1] = 1.0f
                lCol[lCount * 3 + 2] = 0.35f
            } else {
                lCol[lCount * 3 + 0] = 1.0f
                lCol[lCount * 3 + 1] = 0.78f
                lCol[lCount * 3 + 2] = 0.35f
            }
            lCount++
        }
        GLES30.glUniform1i(uLightCountLoc, lCount)
        GLES30.glUniform4fv(uLightPosLoc, 8, lPos, 0)
        GLES30.glUniform3fv(uLightColLoc, 8, lCol, 0)

        // 1. Render World Boxes
        for (box in layout.boxes) {
            if (box.doorId != null && box.doorId in simulation.openedDoors) continue
            drawBoxTile(box.x, box.y, box.z, box.w, box.h, box.d, box.texTile, box.r, box.g, box.b, box.emissive)
        }

        // 2. Render Power-Up Drops (spinning glowing boxes)
        for (drop in simulation.drops) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, drop.x, 0.75f + sin(timeSec * 3.0).toFloat() * 0.15f, drop.z)
            Matrix.rotateM(modelMatrix, 0, (timeSec * 90.0).toFloat(), 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.45f, 0.45f, 0.45f)
            drawMeshWithModel(unitBoxVbo, unitBoxVertCount, drop.type.r, drop.type.g, drop.type.b, emissive = 1.3f, tileOverride = TextureTiles.NEON_TECH)
        }

        // 3. Render Zombies
        for (zmb in simulation.zombies) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, zmb.x, zmb.y, zmb.z)
            Matrix.rotateM(modelMatrix, 0, zmb.yaw, 0f, 1f, 0f)
            if (zmb.dyingTimer >= 0f) {
                val fallAngle = ((0.65f - zmb.dyingTimer) / 0.65f).coerceIn(0f, 1f) * 88f
                Matrix.rotateM(modelMatrix, 0, fallAngle, 1f, 0f, 0f)
            } else {
                val wobble = sin(zmb.animPhase) * 6f
                Matrix.rotateM(modelMatrix, 0, wobble, 0f, 0f, 1f)
            }
            val flash = if (zmb.hitFlash > 0f) 1.5f else 1.0f
            drawMeshWithModel(zombieBodyBuffer, zombieBodyCount, flash, 1f, 1f, emissive = 0.05f)
            drawMeshWithModel(zombieHeadBuffer, zombieHeadCount, flash, 1f, 1f, emissive = 0.35f)
        }

        // 4. Render Remote Co-op Survivors (Full 3D character with white bloodstained shirt, black formal pants, nose band-aid)
        for (peer in simulation.remotePlayers) {
            val posture = MovementPosture.fromWire(peer.posture)
            val pair = survivorMeshes[posture] ?: continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, peer.posX.toFloat(), peer.posY.toFloat(), peer.posZ.toFloat())
            Matrix.rotateM(modelMatrix, 0, -peer.yaw.toFloat() + 180f, 0f, 1f, 0f)
            drawMeshWithModel(pair.first, pair.second, 1f, 1f, 1f, emissive = 0.05f)
        }

        // 5. Render Grenades
        for (g in simulation.activeGrenades) {
            drawBoxTile(g.x, g.y, g.z, 0.16f, 0.20f, 0.16f, TextureTiles.RUST_METAL, 0.4f, 0.8f, 0.4f, emissive = 0.6f)
        }

        // 6. Render Tracers & Particles
        for (tr in simulation.tracers) {
            val cx = (tr.x0 + tr.x1) * 0.5f
            val cy = (tr.y0 + tr.y1) * 0.5f
            val cz = (tr.z0 + tr.z1) * 0.5f
            val dx = tr.x1 - tr.x0
            val dy = tr.y1 - tr.y0
            val dz = tr.z1 - tr.z0
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy, cz)
            val yaw = (kotlin.math.atan2(dx, dz) * 180.0 / PI).toFloat()
            val pitch = (-kotlin.math.asin((dy / len).coerceIn(-1f, 1f)) * 180.0 / PI).toFloat()
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.035f, 0.035f, len)
            drawMeshWithModel(unitBoxVbo, unitBoxVertCount, tr.r, tr.g, tr.b, emissive = 1.8f, tileOverride = TextureTiles.PARTICLE_GLOW)
        }

        for (p in simulation.particles) {
            val fade = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawBoxTile(p.x, p.y, p.z, p.size * fade, p.size * fade, p.size * fade, TextureTiles.PARTICLE_GLOW, p.r, p.g, p.b, emissive = 1.4f)
        }

        // 7. Render First-Person Arms & Active Weapon (Camera-locked Viewmodel)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        renderViewModel(timeSec)
    }

    private fun renderViewModel(timeSec: Double) {
        val slot = simulation.currentSlot()
        val weaponId = when {
            simulation.meleeTimer > 0f && slot.weaponId != "crucible_sword" -> "knife"
            simulation.grenadeThrowTimer > 0f -> "grenade"
            else -> slot.weaponId
        }
        val (wpBuf, wpCount) = weaponBuffers[weaponId] ?: weaponBuffers["m1911"]!!
        val twoHanded = weaponId !in setOf("m1911", "knife", "grenade", "ray_gun")
        val armsBuf = if (twoHanded) arms2HBuffer else arms1HBuffer
        val armsCount = if (twoHanded) arms2HCount else arms1HCount

        val bobX = sin(simulation.walkBobPhase * 0.5f) * 0.014f * (1f - simulation.adsBlend * 0.8f)
        val bobY = cos(simulation.walkBobPhase) * 0.012f * (1f - simulation.adsBlend * 0.8f)
        val adsX = -0.145f * simulation.adsBlend
        val adsY = 0.045f * simulation.adsBlend
        val recoilZ = simulation.recoilKick * 0.055f
        val recoilPitch = simulation.recoilKick * 7.5f
        val reloadDip = if (simulation.snapshotHud().isReloading) -0.16f else 0f
        val sprintTilt = if (simulation.sprintHeld && !simulation.adsHeld && simulation.moveForwardInput > 0.3f) -18f else 0f
        val meleeThrust = if (simulation.meleeTimer > 0f) sin((simulation.meleeTimer / 0.36f) * PI).toFloat() else 0f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(
            modelMatrix, 0,
            bobX + adsX - meleeThrust * 0.08f,
            bobY + adsY + reloadDip,
            recoilZ - meleeThrust * 0.28f
        )
        Matrix.rotateM(modelMatrix, 0, recoilPitch - meleeThrust * 24f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, sprintTilt + meleeThrust * 35f, 0f, 1f, 0f)

        // Draw viewmodel directly in view space (viewMatrix = Identity)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, identityMatrix, 0)
        GLES30.glUniform3f(uCamPosLoc, 0f, 0f, 0f)
        GLES30.glUniform3f(uAmbientLoc, 0.72f, 0.72f, 0.75f)
        GLES30.glUniform3f(uColorLoc, 1f, 1f, 1f)
        GLES30.glUniform1f(uEmissiveLoc, 0.1f)
        drawVertexArray(armsBuf, armsCount)

        // Weapon tint & glow (Phosphorescent Neon Green for Crucible Sword, PaP glow for upgraded guns!)
        val (wr, wg, wb, wEmissive) = when {
            weaponId == "crucible_sword" -> {
                val pulse = 1.15f + 0.35f * sin(timeSec * 8.0).toFloat()
                QuadTint(0.32f, 1.0f, 0.38f, pulse)
            }
            slot.papped -> QuadTint(0.55f, 1.0f, 0.85f, 0.48f)
            else -> QuadTint(1f, 1f, 1f, 0.15f)
        }
        GLES30.glUniform3f(uColorLoc, wr, wg, wb)
        GLES30.glUniform1f(uEmissiveLoc, wEmissive)
        drawVertexArray(wpBuf, wpCount)
    }

    private data class QuadTint(val r: Float, val g: Float, val b: Float, val emissive: Float)

    private fun drawBoxTile(
        x: Float, y: Float, z: Float,
        w: Float, h: Float, d: Float,
        tile: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        // Reuse unit box with dynamic tile via a quick offset or pre-shifted model?
        // Actually unitBox uses CONCRETE tile; let's bind per-tile cached unit box for crisp atlas mapping!
        val buf = getUnitBoxForTile(tile)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, w, h, d)
        drawMeshWithModel(buf, unitBoxVertCount, r, g, b, emissive)
    }

    private val tileBoxCache = mutableMapOf<Int, FloatBuffer>()
    private fun getUnitBoxForTile(tile: Int): FloatBuffer {
        return tileBoxCache.getOrPut(tile) {
            val mb = MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, tile) }
            toFloatBuffer(mb.toFloatArray())
        }
    }

    private fun drawMeshWithModel(
        buf: FloatBuffer,
        vertCount: Int,
        r: Float, g: Float, b: Float,
        emissive: Float,
        tileOverride: Int? = null
    ) {
        val targetBuf = if (tileOverride != null) getUnitBoxForTile(tileOverride) else buf
        val mv = FloatArray(16)
        Matrix.multiplyMM(mv, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mv, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uColorLoc, r, g, b)
        GLES30.glUniform1f(uEmissiveLoc, emissive)
        drawVertexArray(targetBuf, vertCount)
    }

    private fun drawVertexArray(buf: FloatBuffer, vertCount: Int) {
        val stride = 8 * 4
        buf.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, buf)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertCount)
    }

    private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }

    private fun uploadAtlasTexture(): Int {
        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val bmp = TextureAtlasBuilder.buildAtlasBitmap()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texIds[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return texIds[0]
    }

    private fun compileProgram(vsCode: String, fsCode: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, code: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, code)
        GLES30.glCompileShader(s)
        return s
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aUv;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec2 vUv;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModel) * aNormal;
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;
            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec2 vUv;
            uniform sampler2D uAtlas;
            uniform vec3 uTint;
            uniform float uEmissive;
            uniform vec3 uAmbient;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform vec3 uCamDir;
            uniform float uFlashlight;
            uniform int uLightCount;
            uniform vec4 uLightPos[8];
            uniform vec3 uLightCol[8];
            out vec4 fragColor;
            void main() {
                vec4 tex = texture(uAtlas, vUv);
                vec3 albedo = tex.rgb * uTint;
                vec3 N = normalize(vNormal);
                vec3 lighting = uAmbient + vec3(uEmissive);

                // Player tactical flashlight
                vec3 toFrag = vWorldPos - uCamPos;
                float camDist = length(toFrag);
                if (uFlashlight > 0.5 && camDist > 0.05 && camDist < 19.0) {
                    vec3 L = normalize(-toFrag);
                    float spot = dot(normalize(toFrag), normalize(uCamDir));
                    float cone = smoothstep(0.74, 0.94, spot);
                    float atten = max(0.0, 1.0 - camDist / 19.0);
                    float diff = max(dot(N, L), 0.2);
                    lighting += vec3(0.95, 0.96, 0.90) * cone * atten * diff * 0.85;
                }

                // Dynamic map & weapon point lights
                for (int i = 0; i < 8; i++) {
                    if (i >= uLightCount) break;
                    vec3 lVec = uLightPos[i].xyz - vWorldPos;
                    float dist = length(lVec);
                    float radius = max(0.1, uLightPos[i].w);
                    if (dist < radius) {
                        float att = pow(1.0 - dist / radius, 1.6);
                        float ndotl = max(dot(N, normalize(lVec)), 0.25);
                        lighting += uLightCol[i] * att * ndotl;
                    }
                }

                vec3 litColor = albedo * lighting;
                float fogFactor = clamp(exp(-camDist * 0.042), 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, litColor, fogFactor);
                fragColor = vec4(finalRgb, 1.0);
            }
        """
    }
}
