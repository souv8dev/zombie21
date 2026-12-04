package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.random.Random

object TextureAtlasBuilder {
    const val ATLAS_SIZE = 512
    const val TILE_SIZE = 128
    const val GRID_DIM = 4

    fun buildAtlasBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(115)

        for (tile in 0 until 16) {
            val gx = (tile % GRID_DIM) * TILE_SIZE
            val gy = (tile / GRID_DIM) * TILE_SIZE
            canvas.save()
            canvas.translate(gx.toFloat(), gy.toFloat())
            canvas.clipRect(0, 0, TILE_SIZE, TILE_SIZE)
            drawTile(canvas, paint, tile, rng)
            canvas.restore()
        }
        return bitmap
    }

    private fun drawTile(c: Canvas, p: Paint, tile: Int, rng: Random) {
        val s = TILE_SIZE.toFloat()
        when (tile) {
            TextureTiles.ASPHALT -> {
                c.drawColor(Color.rgb(34, 36, 40))
                repeat(240) {
                    val v = rng.nextInt(22, 60)
                    p.color = Color.rgb(v, v, v + 2)
                    c.drawRect(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, p)
                }
                // Cracks & oil stain
                p.color = Color.argb(120, 12, 12, 14)
                p.strokeWidth = 2f
                c.drawLine(12f, 20f, 64f, 58f, p)
                c.drawLine(64f, 58f, 110f, 44f, p)
                c.drawCircle(90f, 92f, 20f, p)
            }
            TextureTiles.CONCRETE -> {
                c.drawColor(Color.rgb(74, 78, 82))
                repeat(160) {
                    val v = rng.nextInt(58, 98)
                    p.color = Color.rgb(v, v, v)
                    c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 5f + 1f, p)
                }
                p.color = Color.argb(90, 35, 35, 35)
                p.strokeWidth = 2f
                c.drawLine(0f, 64f, s, 64f, p)
                c.drawLine(64f, 0f, 64f, s, p)
            }
            TextureTiles.RUST_METAL -> {
                c.drawColor(Color.rgb(72, 66, 62))
                for (y in 0 until TILE_SIZE step 16) {
                    p.color = if ((y / 16) % 2 == 0) Color.rgb(62, 58, 56) else Color.rgb(88, 76, 68)
                    c.drawRect(0f, y.toFloat(), s, y + 12f, p)
                }
                p.color = Color.argb(130, 125, 52, 24)
                repeat(18) {
                    c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 14f + 4f, p)
                }
            }
            TextureTiles.BRICK_BLOOD -> {
                c.drawColor(Color.rgb(86, 54, 48))
                val bw = 32f
                val bh = 16f
                for (row in 0 until 8) {
                    val offset = if (row % 2 == 0) 0f else bw / 2f
                    for (col in -1 until 5) {
                        val shade = rng.nextInt(-10, 12)
                        p.color = Color.rgb(92 + shade, 56 + shade / 2, 48 + shade / 2)
                        c.drawRect(col * bw + offset + 1.5f, row * bh + 1.5f, (col + 1) * bw + offset - 1.5f, (row + 1) * bh - 1.5f, p)
                    }
                }
                // Blood splatter
                p.color = Color.argb(170, 120, 12, 12)
                c.drawCircle(48f, 70f, 16f, p)
                c.drawRect(44f, 70f, 50f, 114f, p)
            }
            TextureTiles.HAZARD -> {
                c.drawColor(Color.rgb(28, 30, 32))
                p.color = Color.rgb(220, 168, 30)
                p.strokeWidth = 18f
                for (i in -TILE_SIZE until TILE_SIZE * 2 step 36) {
                    c.drawLine(i.toFloat(), 0f, (i - TILE_SIZE).toFloat(), s, p)
                }
            }
            TextureTiles.NEON_TECH -> {
                c.drawColor(Color.rgb(18, 28, 34))
                p.color = Color.rgb(210, 245, 255)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 5f
                c.drawRect(10f, 10f, s - 10f, s - 10f, p)
                p.strokeWidth = 3f
                c.drawCircle(64f, 64f, 30f, p)
                p.style = Paint.Style.FILL
                p.color = Color.argb(140, 255, 255, 255)
                c.drawRect(24f, 24f, s - 24f, s - 24f, p)
            }
            TextureTiles.WOOD_CRATE -> {
                c.drawColor(Color.rgb(104, 74, 44))
                p.color = Color.rgb(72, 48, 26)
                p.strokeWidth = 4f
                for (y in 16 until TILE_SIZE step 24) {
                    c.drawLine(0f, y.toFloat(), s, y.toFloat(), p)
                }
                p.style = Paint.Style.STROKE
                p.strokeWidth = 8f
                c.drawRect(4f, 4f, s - 4f, s - 4f, p)
                c.drawLine(4f, 4f, s - 4f, s - 4f, p)
                p.style = Paint.Style.FILL
            }
            TextureTiles.TOXIC_GREEN -> {
                c.drawColor(Color.rgb(24, 185, 58))
                p.color = Color.rgb(130, 255, 110)
                repeat(16) {
                    c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 14f + 4f, p)
                }
            }
            TextureTiles.SHIRT_BLOOD -> {
                // Protagonist white button-down shirt stained with blood
                c.drawColor(Color.rgb(228, 226, 222))
                // Subtle fabric folds
                p.color = Color.argb(35, 90, 95, 105)
                for (i in 0 until 8) {
                    c.drawLine(i * 18f, 0f, i * 18f + 6f, s, p)
                }
                // Center shirt placket & buttons
                p.color = Color.rgb(198, 196, 192)
                c.drawRect(58f, 0f, 70f, s, p)
                p.color = Color.rgb(65, 65, 70)
                for (y in 20 until 120 step 28) c.drawCircle(64f, y.toFloat(), 3f, p)
                // Dried & fresh bloodstains
                p.color = Color.argb(190, 128, 14, 16)
                c.drawCircle(36f, 46f, 18f, p)
                c.drawCircle(88f, 82f, 22f, p)
                c.drawCircle(44f, 96f, 11f, p)
                p.color = Color.argb(210, 82, 8, 10)
                c.drawCircle(32f, 52f, 10f, p)
                c.drawRect(82f, 82f, 88f, 120f, p)
            }
            TextureTiles.PANTS_BLACK -> {
                // Protagonist formal black trousers
                c.drawColor(Color.rgb(20, 21, 24))
                p.color = Color.rgb(34, 36, 42)
                p.strokeWidth = 2f
                c.drawLine(64f, 0f, 64f, s, p)
                repeat(40) {
                    c.drawLine(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, p)
                }
            }
            TextureTiles.SKIN_BANDAGE -> {
                // Warm skin with forearm scratches + wound gauze strips
                c.drawColor(Color.rgb(198, 152, 122))
                // Scratches / wounds
                p.color = Color.argb(195, 148, 22, 22)
                p.strokeWidth = 2.5f
                c.drawLine(24f, 22f, 54f, 42f, p)
                c.drawLine(28f, 34f, 58f, 50f, p)
                c.drawLine(76f, 82f, 104f, 94f, p)
                // White wound bandage texture band on bottom half
                p.color = Color.rgb(236, 232, 226)
                c.drawRect(0f, 76f, s, 128f, p)
                p.color = Color.argb(140, 165, 28, 28)
                c.drawCircle(46f, 102f, 10f, p)
                p.color = Color.argb(60, 110, 110, 110)
                p.strokeWidth = 2f
                c.drawLine(0f, 90f, s, 96f, p)
                c.drawLine(0f, 112f, s, 108f, p)
            }
            TextureTiles.FACE_SURVIVOR -> {
                // Protagonist face: skin + short messy dark hair + short stubble beard/mustache + nose band-aid
                c.drawColor(Color.rgb(196, 150, 120))
                // Short messy dark hair on top
                p.color = Color.rgb(30, 24, 22)
                c.drawRect(0f, 0f, s, 32f, p)
                c.drawCircle(24f, 30f, 10f, p)
                c.drawCircle(64f, 26f, 12f, p)
                c.drawCircle(104f, 30f, 10f, p)
                // Eyes
                p.color = Color.rgb(38, 34, 32)
                c.drawRect(34f, 48f, 48f, 56f, p)
                c.drawRect(80f, 48f, 94f, 56f, p)
                // Short stubble beard + short mustache
                p.color = Color.argb(145, 36, 30, 28)
                c.drawRect(22f, 86f, 106f, 128f, p) // short beard jawline
                p.color = Color.argb(185, 34, 28, 26)
                c.drawRect(44f, 78f, 84f, 88f, p) // short mustache
                // Small adhesive band-aid (curita) across the bridge of the nose
                p.color = Color.rgb(225, 192, 158)
                c.drawRect(46f, 56f, 82f, 67f, p)
                p.color = Color.rgb(242, 228, 210)
                c.drawRect(56f, 57f, 72f, 66f, p)
                // Cheek scratch
                p.color = Color.rgb(145, 24, 24)
                p.strokeWidth = 2.5f
                c.drawLine(90f, 66f, 110f, 78f, p)
            }
            TextureTiles.ZOMBIE_FLESH -> {
                c.drawColor(Color.rgb(104, 118, 92))
                p.color = Color.argb(180, 115, 16, 16)
                c.drawCircle(42f, 58f, 18f, p)
                c.drawCircle(88f, 84f, 14f, p)
                p.color = Color.rgb(255, 220, 40) // Glowing zombie eyes
                c.drawCircle(42f, 34f, 5f, p)
                c.drawCircle(86f, 34f, 5f, p)
            }
            TextureTiles.GUN_STEEL -> {
                c.drawColor(Color.rgb(42, 46, 52))
                p.color = Color.rgb(68, 74, 82)
                for (y in 0 until TILE_SIZE step 8) {
                    c.drawLine(0f, y.toFloat(), s, y.toFloat(), p)
                }
            }
            TextureTiles.GUN_GRIP -> {
                c.drawColor(Color.rgb(54, 40, 30))
                p.color = Color.rgb(34, 26, 20)
                for (x in 0 until TILE_SIZE step 8) {
                    c.drawLine(x.toFloat(), 0f, x.toFloat(), s, p)
                }
            }
            TextureTiles.PARTICLE_GLOW -> {
                p.shader = RadialGradient(64f, 64f, 60f, Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(64f, 64f, 60f, p)
                p.shader = null
            }
        }
    }
}
