package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.game.PowerUpType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural PCM synthesizer for atmospheric jungle temple music and tactile SFX.
 * Uses Android AudioTrack safely on background IO threads with clean fallback in JVM unit tests.
 */
class TempleAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var musicJob: Job? = null

    @Volatile var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (value) startMusic() else stopMusic()
        }

    @Volatile var sfxEnabled: Boolean = true
    @Volatile var dangerLevel: Float = 0f // 0..1 accelerates temple drum tempo

    private val sampleRate = 22050

    fun startMusic() {
        if (!musicEnabled || musicJob?.isActive == true) return
        musicJob = scope.launch {
            val track = createStreamTrack() ?: return@launch
            try {
                track.play()
                // D-minor / Maya pentatonic marimba + jungle hand-drum loop
                val pentatonic = doubleArrayOf(293.66, 349.23, 392.00, 440.00, 523.25, 587.33, 698.46)
                val melodyPattern = intArrayOf(0, 2, 3, 5, 3, 2, 4, 1, 0, 3, 4, 6, 5, 3, 2, 1)
                var stepIdx = 0

                while (isActive && musicEnabled) {
                    val stepDurSec = (0.31 - dangerLevel.coerceIn(0f, 1f) * 0.11).coerceIn(0.18, 0.34)
                    val numSamples = (sampleRate * stepDurSec).toInt()
                    val buf = ShortArray(numSamples)

                    val noteFreq = pentatonic[melodyPattern[stepIdx % melodyPattern.size]]
                    val isDrumBeat = stepIdx % 2 == 0
                    val isAccentDrum = stepIdx % 4 == 0
                    val bassFreq = if ((stepIdx / 8) % 2 == 0) 146.83 else 130.81

                    for (i in 0 until numSamples) {
                        val t = i.toDouble() / sampleRate
                        // Wooden marimba voice (fundamental + 4th harmonic fast decay)
                        val marimbaEnv = exp(-t * 10.5)
                        val marimba = (sin(2.0 * PI * noteFreq * t) + 0.25 * sin(2.0 * PI * noteFreq * 3.0 * t)) * marimbaEnv * 0.15

                        // Soft warm temple drone
                        val drone = sin(2.0 * PI * bassFreq * t) * 0.055

                        // Jungle djembe thump
                        var drum = 0.0
                        if (isDrumBeat) {
                            val pitchDrop = (if (isAccentDrum) 115.0 else 155.0) * exp(-t * 24.0) + 52.0
                            val drumEnv = exp(-t * 18.0)
                            drum = sin(2.0 * PI * pitchDrop * t) * drumEnv * (if (isAccentDrum) 0.22 else 0.12)
                        }

                        val mixed = (marimba + drone + drum).coerceIn(-0.95, 0.95)
                        buf[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buf, 0, buf.size)
                    stepIdx++
                }
            } catch (e: Throwable) {
                Log.w("TempleAudio", "Music loop stopped: ${e.message}")
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playShoot() = playOneShot(durationMs = 85) { t ->
        val freq = 520.0 - t * 2400.0
        sin(2.0 * PI * freq.coerceAtLeast(140.0) * t) * exp(-t * 32.0) * 0.34
    }

    fun playInsert() = playOneShot(durationMs = 70) { t ->
        val click = sin(2.0 * PI * 320.0 * t) + 0.4 * sin(2.0 * PI * 690.0 * t)
        click * exp(-t * 38.0) * 0.28
    }

    fun playMatch(combo: Int) {
        val baseFreq = 440.0 * Math.pow(1.12246, (combo.coerceIn(1, 8) - 1).toDouble())
        playOneShot(durationMs = 220) { t ->
            val env = exp(-t * 11.0)
            val chord = sin(2.0 * PI * baseFreq * t) +
                0.65 * sin(2.0 * PI * baseFreq * 1.25 * t) +
                0.5 * sin(2.0 * PI * baseFreq * 1.5 * t)
            chord * env * 0.22
        }
    }

    fun playPowerUp(type: PowerUpType) {
        when (type) {
            PowerUpType.BOMB -> playOneShot(durationMs = 340) { t ->
                val noise = (Random.nextDouble() * 2.0 - 1.0) * exp(-t * 9.0) * 0.35
                val sub = sin(2.0 * PI * (95.0 * exp(-t * 6.0) + 38.0) * t) * exp(-t * 7.0) * 0.45
                (noise + sub).coerceIn(-0.95, 0.95)
            }
            PowerUpType.SLOW -> playOneShot(durationMs = 280) { t ->
                val freq = 880.0 - t * 1400.0
                sin(2.0 * PI * freq.coerceAtLeast(220.0) * t) * exp(-t * 8.0) * 0.28
            }
            PowerUpType.LASER -> playOneShot(durationMs = 240) { t ->
                val freq = 660.0 + t * 1800.0
                sin(2.0 * PI * freq * t) * exp(-t * 10.0) * 0.25
            }
            PowerUpType.REVERSE -> playOneShot(durationMs = 260) { t ->
                val freq = 300.0 + sin(t * 36.0) * 180.0
                sin(2.0 * PI * freq * t) * exp(-t * 9.0) * 0.28
            }
        }
    }

    fun playCoin() = playOneShot(durationMs = 150) { t ->
        val freq = if (t < 0.055) 1318.5 else 1760.0
        sin(2.0 * PI * freq * t) * exp(-t * 18.0) * 0.26
    }

    fun playVictory() = playOneShot(durationMs = 520) { t ->
        val freq = when {
            t < 0.12 -> 523.25
            t < 0.24 -> 659.25
            t < 0.36 -> 783.99
            else -> 1046.5
        }
        (sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * freq * 1.5 * t)) * exp(-t * 4.5) * 0.26
    }

    fun playDefeat() = playOneShot(durationMs = 480) { t ->
        val freq = 220.0 * exp(-t * 2.2) + 80.0
        (sin(2.0 * PI * freq * t) + 0.4 * sin(2.0 * PI * freq * 0.5 * t)) * exp(-t * 5.0) * 0.32
    }

    private fun playOneShot(durationMs: Int, generator: (Double) -> Double) {
        if (!sfxEnabled) return
        scope.launch {
            val numSamples = (sampleRate * durationMs) / 1000
            if (numSamples <= 0) return@launch
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val sample = generator(i.toDouble() / sampleRate).coerceIn(-0.95, 0.95)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
            val track = createStaticTrack(numSamples) ?: return@launch
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(durationMs.toLong() + 40L)
            } catch (_: Throwable) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun createStreamTrack(): AudioTrack? = try {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    } catch (_: Throwable) {
        null
    }

    private fun createStaticTrack(numSamples: Int): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(numSamples * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
    } catch (_: Throwable) {
        null
    }

    fun release() {
        stopMusic()
        scope.cancel()
    }
}
