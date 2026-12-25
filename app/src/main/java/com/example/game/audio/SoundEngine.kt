package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained procedural retro sound synthesizer using Android AudioTrack.
 * Zero external audio files required.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    var enabled: Boolean = true

    private val digSound by lazy { synthesizeNoiseBurst(0.065f, 420f, 0.25f) }
    private val breakSound by lazy { synthesizeNoiseBurst(0.14f, 260f, 0.42f) }
    private val placeSound by lazy { synthesizeToneSweep(0.08f, 220f, 340f, 0.30f) }
    private val pickupSound by lazy { synthesizeChime(0.11f, 660f, 990f, 0.24f) }
    private val jumpSound by lazy { synthesizeToneSweep(0.11f, 190f, 410f, 0.22f) }
    private val craftSound by lazy { synthesizeCraftChord() }
    private val eatSound by lazy { synthesizeEat() }
    private val fallSound by lazy { synthesizeToneSweep(0.32f, 420f, 95f, 0.32f) }
    private val chestSound by lazy { synthesizeToneSweep(0.14f, 150f, 240f, 0.28f) }
    private val fizzSound by lazy { synthesizeNoiseBurst(0.16f, 1400f, 0.18f) }

    fun playDig() = playAsync(digSound)
    fun playBreak() = playAsync(breakSound)
    fun playPlace() = playAsync(placeSound)
    fun playPickup() = playAsync(pickupSound)
    fun playJump() = playAsync(jumpSound)
    fun playCraft() = playAsync(craftSound)
    fun playEat() = playAsync(eatSound)
    fun playFall() = playAsync(fallSound)
    fun playChest() = playAsync(chestSound)
    fun playFizz() = playAsync(fizzSound)

    private fun playAsync(pcm: ShortArray) {
        if (!enabled) return
        executor.execute {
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((pcm.size * 1000L / sampleRate) + 30L)
                track.release()
            } catch (_: Exception) {
                // Ignore transient audio device errors
            }
        }
    }

    private fun synthesizeNoiseBurst(durationSec: Float, toneHz: Float, volume: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val data = ShortArray(count)
        val rng = Random(toneHz.toInt())
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = (1f - t) * (1f - t)
            val noise = rng.nextFloat() * 2f - 1f
            val tone = sin(2.0 * PI * toneHz * (i.toFloat() / sampleRate)).toFloat()
            val sample = (noise * 0.65f + tone * 0.35f) * env * volume
            data[i] = (sample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return data
    }

    private fun synthesizeToneSweep(durationSec: Float, startHz: Float, endHz: Float, volume: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = if (t < 0.08f) t / 0.08f else (1f - (t - 0.08f) / 0.92f)
            val sample = sin(phase).toFloat() * env * volume
            data[i] = (sample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return data
    }

    private fun synthesizeChime(durationSec: Float, f1: Float, f2: Float, volume: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val data = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = if (t < 0.45f) f1 else f2
            val env = 1f - t
            val sample = sin(2.0 * PI * freq * (i.toFloat() / sampleRate)).toFloat() * env * volume
            data[i] = (sample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return data
    }

    private fun synthesizeCraftChord(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val data = ShortArray(count)
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = (1f - t)
            var sum = 0f
            notes.forEachIndexed { idx, hz ->
                if (t >= idx * 0.16f) {
                    sum += sin(2.0 * PI * hz * (i.toFloat() / sampleRate)).toFloat() * 0.35f
                }
            }
            data[i] = (sum * env * 0.35f * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return data
    }

    private fun synthesizeEat(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val data = ShortArray(count)
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val pulse = if (t in 0.0..0.32 || t in 0.45..0.78) 1f else 0.1f
            val sample = (rng.nextFloat() * 2f - 1f) * pulse * (1f - t * 0.5f) * 0.24f
            data[i] = (sample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return data
    }

    fun release() {
        executor.shutdownNow()
    }
}
