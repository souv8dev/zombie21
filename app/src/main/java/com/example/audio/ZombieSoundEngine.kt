package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    PISTOL, RIFLE, SHOTGUN, RAY_GUN, SWORD_SLASH, WUNDERWAFFE,
    KNIFE, EXPLOSION, RELOAD, PURCHASE, PERK, PACK_A_PUNCH,
    ROUND_CHANGE, ZOMBIE_HIT, PLAYER_HURT, POWER_ON, POWERUP
}

class ZombieSoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clips = mutableMapOf<SoundEffect, ShortArray>()
    @Volatile
    var muted: Boolean = false

    init {
        scope.launch {
            clips[SoundEffect.PISTOL] = synthGunshot(0.14f, 180f, 0.9f)
            clips[SoundEffect.RIFLE] = synthGunshot(0.11f, 240f, 1.0f)
            clips[SoundEffect.SHOTGUN] = synthGunshot(0.24f, 110f, 1.0f)
            clips[SoundEffect.RAY_GUN] = synthLaser(0.22f, 920f, 240f)
            clips[SoundEffect.SWORD_SLASH] = synthEnergySlash(0.26f)
            clips[SoundEffect.WUNDERWAFFE] = synthTesla(0.30f)
            clips[SoundEffect.KNIFE] = synthWhoosh(0.14f)
            clips[SoundEffect.EXPLOSION] = synthExplosion(0.55f)
            clips[SoundEffect.RELOAD] = synthClick(0.18f)
            clips[SoundEffect.PURCHASE] = synthChaChing(0.26f)
            clips[SoundEffect.PERK] = synthChord(0.45f, floatArrayOf(330f, 440f, 659f))
            clips[SoundEffect.PACK_A_PUNCH] = synthChord(0.55f, floatArrayOf(220f, 330f, 554f, 880f))
            clips[SoundEffect.ROUND_CHANGE] = synthRoundHorn(0.95f)
            clips[SoundEffect.ZOMBIE_HIT] = synthThud(0.10f, 130f)
            clips[SoundEffect.PLAYER_HURT] = synthThud(0.18f, 85f)
            clips[SoundEffect.POWER_ON] = synthLaser(0.45f, 110f, 540f)
            clips[SoundEffect.POWERUP] = synthChord(0.38f, floatArrayOf(523f, 659f, 784f))
        }
    }

    fun play(effect: SoundEffect, volume: Float = 0.65f) {
        if (muted) return
        val pcm = clips[effect] ?: return
        scope.launch {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume.coerceIn(0f, 1f))
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate + 60L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun synthGunshot(durationSec: Float, bodyFreq: Float, punch: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 22f)
            val noise = (Random.nextFloat() * 2f - 1f) * env
            val thump = sin(2.0 * PI * (bodyFreq * exp(-t * 14f)) * t).toFloat() * exp(-t * 18f)
            val sample = (noise * 0.72f + thump * 0.65f * punch).coerceIn(-1f, 1f)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthLaser(durationSec: Float, startHz: Float, endHz: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        var phase = 0.0
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val progress = t / durationSec
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - progress) * exp(-t * 4f)
            val wave = (sin(phase) * 0.7 + sin(phase * 2.0) * 0.3).toFloat() * env
            (wave.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthEnergySlash(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        var phase = 0.0
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val p = t / durationSec
            val freq = 420f - 240f * p
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(p * PI).toFloat()
            val buzz = sin(phase).toFloat() * 0.55f + (Random.nextFloat() * 2f - 1f) * 0.3f
            ((buzz * env).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthTesla(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 6f)
            val crackle = if (Random.nextFloat() < 0.25f) (Random.nextFloat() * 2f - 1f) else 0f
            val hum = sin(2.0 * PI * 320.0 * t).toFloat() * 0.5f + sin(2.0 * PI * 640.0 * t).toFloat() * 0.3f
            (((hum + crackle) * env).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthWhoosh(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val p = i.toFloat() / count
            val env = sin(p * PI).toFloat()
            val s = (Random.nextFloat() * 2f - 1f) * env * 0.65f
            (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthExplosion(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        var low = 0f
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 5.5f)
            val white = Random.nextFloat() * 2f - 1f
            low = low * 0.85f + white * 0.15f
            val boom = sin(2.0 * PI * 55.0 * t).toFloat() * exp(-t * 4.5f)
            val s = ((low * 1.6f + boom * 0.7f) * env).coerceIn(-1f, 1f)
            (s * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthClick(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val pulse1 = exp(-((t - 0.02f) * 90f).let { it * it })
            val pulse2 = exp(-((t - 0.12f) * 90f).let { it * it })
            val s = (sin(2.0 * PI * 760.0 * t).toFloat() * (pulse1 + pulse2) * 0.7f).coerceIn(-1f, 1f)
            (s * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthChaChing(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val s = if (t < 0.1f) {
                sin(2.0 * PI * 880.0 * t).toFloat() * exp(-t * 16f)
            } else {
                sin(2.0 * PI * 1318.5 * t).toFloat() * exp(-(t - 0.1f) * 10f)
            }
            (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthChord(durationSec: Float, freqs: FloatArray): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 4.5f)
            var sum = 0f
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t).toFloat()
            }
            val s = ((sum / freqs.size) * env).coerceIn(-1f, 1f)
            (s * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthRoundHorn(durationSec: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin((t / durationSec) * PI).toFloat() * exp(-t * 1.4f)
            val s = (sin(2.0 * PI * 110.0 * t).toFloat() * 0.55f +
                sin(2.0 * PI * 164.8 * t).toFloat() * 0.45f +
                sin(2.0 * PI * 220.0 * t).toFloat() * 0.25f) * env
            (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun synthThud(durationSec: Float, hz: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 25f)
            val s = sin(2.0 * PI * hz * t).toFloat() * env
            (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
