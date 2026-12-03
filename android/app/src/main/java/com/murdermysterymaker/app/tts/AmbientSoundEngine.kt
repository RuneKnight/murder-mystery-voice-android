package com.murdermysterymaker.app.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Procedural atmospheric BGM + one-shot SFX synthesizer with real-time Auto-Ducking.
 * Generates zero-asset mystery soundscapes directly in PCM so the APK stays tiny and
 * works 100% offline with zero external audio copyright dependencies.
 */
class AmbientSoundEngine {
    @Volatile
    private var currentPreset: String = PRESET_OFF

    @Volatile
    private var baseVolume: Float = 0.28f

    @Volatile
    private var isDucked: Boolean = false

    private val running = AtomicBoolean(false)
    private var ambientThread: Thread? = null
    private val sfxExecutor = Executors.newSingleThreadExecutor()

    fun getCurrentPreset(): String = currentPreset
    fun getBaseVolume(): Float = baseVolume

    @Synchronized
    fun setAmbient(preset: String, volume: Float? = null) {
        val normalized = normalizePreset(preset)
        if (volume != null) {
            baseVolume = volume.coerceIn(0.02f, 0.9f)
        }
        if (normalized == PRESET_OFF) {
            stopAmbient()
            return
        }
        currentPreset = normalized
        if (!running.get()) {
            startAmbientLoop()
        }
    }

    fun setDucked(ducked: Boolean) {
        isDucked = ducked
    }

    @Synchronized
    fun stopAmbient() {
        currentPreset = PRESET_OFF
        running.set(false)
        ambientThread?.interrupt()
        ambientThread = null
    }

    fun playSfx(sfxId: String): Int {
        val normalized = normalizeSfx(sfxId)
        if (normalized.isEmpty()) return 0
        val samples = synthesizeSfx(normalized)
        if (samples.isEmpty()) return 0
        val durationMs = ((samples.size * 1000L) / SAMPLE_RATE).toInt()
        sfxExecutor.execute {
            playOneShotSamples(samples)
        }
        return durationMs
    }

    fun destroy() {
        stopAmbient()
        sfxExecutor.shutdownNow()
    }

    private fun startAmbientLoop() {
        running.set(true)
        val worker = Thread(
            {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(max(minBuf, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                val chunkFrames = 1024
                val pcm16 = ShortArray(chunkFrames)
                var sampleIndex = 0L
                var rng = 0x13579BDF
                var b0 = 0f
                var b1 = 0f
                var b2 = 0f
                var lowWind = 0f
                var currentDuckGain = 1.0f

                try {
                    track.play()
                    while (running.get() && !Thread.currentThread().isInterrupted) {
                        val preset = currentPreset
                        if (preset == PRESET_OFF) break
                        val vol = baseVolume
                        val targetDuck = if (isDucked) 0.20f else 1.0f

                        for (i in 0 until chunkFrames) {
                            // Smooth auto-ducking ramp (faster attack ~160ms, smoother release ~450ms)
                            val duckAlpha = if (targetDuck < currentDuckGain) 0.00085f else 0.00028f
                            currentDuckGain += (targetDuck - currentDuckGain) * duckAlpha

                            val t = sampleIndex.toDouble() / SAMPLE_RATE.toDouble()
                            rng = rng * 1664525 + 1013904223
                            val white = ((rng ushr 16) and 0x7FFF) / 16384.0f - 1.0f

                            // 3-pole pink/brown rain noise approximation
                            b0 = 0.997f * b0 + white * 0.029f
                            b1 = 0.985f * b1 + white * 0.032f
                            b2 = 0.950f * b2 + white * 0.048f
                            val rainNoise = (b0 + b1 + b2 + white * 0.018f)

                            val raw = when (preset) {
                                PRESET_STORM_RAIN -> {
                                    // Gentle storm rain + slow wind gust + distant low rumble
                                    val windSwell = (0.65 + 0.35 * sin(2.0 * PI * 0.09 * t)).toFloat()
                                    lowWind = lowWind * 0.994f + white * 0.006f
                                    val distantRumble =
                                        (sin(2.0 * PI * 42.0 * t) * max(0.0, sin(2.0 * PI * 0.06 * t - 1.2))).toFloat() * 0.09f
                                    rainNoise * 0.55f * windSwell + lowWind * 1.4f + distantRumble
                                }

                                PRESET_CLOCK_MANSION -> {
                                    // Quiet warm mansion hall tone + crisp 1 Hz grandfather clock tick-tock
                                    val roomTone = rainNoise * 0.14f + (sin(2.0 * PI * 68.0 * t) * 0.025).toFloat()
                                    val secFrac = t - kotlin.math.floor(t)
                                    val isTick = (kotlin.math.floor(t).toLong() % 2L) == 0L
                                    val tickEnv = if (secFrac < 0.045) exp(-secFrac * 95.0).toFloat() else 0f
                                    val tickFreq = if (isTick) 1480.0 else 1120.0
                                    val tickWood = (sin(2.0 * PI * tickFreq * secFrac) * 0.65 + white * 0.35).toFloat() * tickEnv * 0.52f
                                    roomTone + tickWood
                                }

                                PRESET_TENSION_PULSE -> {
                                    // Dark suspense minor sub-drone + slow 58 BPM heartbeat double-thump
                                    val drone = (
                                        sin(2.0 * PI * 55.0 * t) * 0.24 +
                                            sin(2.0 * PI * 82.41 * t) * 0.14 +
                                            sin(2.0 * PI * 116.54 * t) * 0.05 * (0.5 + 0.5 * sin(2.0 * PI * 0.14 * t))
                                        ).toFloat()
                                    val cycle = t % 1.04
                                    val beat1 = if (cycle < 0.12) {
                                        (sin(2.0 * PI * 58.0 * cycle) * exp(-cycle * 24.0)).toFloat() * 0.42f
                                    } else {
                                        0f
                                    }
                                    val beat2 = if (cycle in 0.22..0.34) {
                                        val dt = cycle - 0.22
                                        (sin(2.0 * PI * 48.0 * dt) * exp(-dt * 26.0)).toFloat() * 0.28f
                                    } else {
                                        0f
                                    }
                                    drone + beat1 + beat2 + rainNoise * 0.06f
                                }

                                else -> 0f
                            }

                            val scaled = tanh((raw * vol * currentDuckGain).toDouble()).toFloat()
                            pcm16[i] = (scaled.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                            sampleIndex += 1L
                        }

                        val written = track.write(pcm16, 0, chunkFrames)
                        if (written <= 0) break
                    }
                } catch (_: Throwable) {
                    // Stop cleanly on interrupt or audio focus change
                } finally {
                    try {
                        track.pause()
                        track.flush()
                        track.stop()
                        track.release()
                    } catch (_: Throwable) {
                        // Ignore cleanup errors
                    }
                    running.set(false)
                }
            },
            "mmm-ambient-sound",
        ).apply {
            isDaemon = true
            start()
        }
        ambientThread = worker
    }

    private fun playOneShotSamples(samples: FloatArray) {
        val pcm16 = ShortArray(samples.size) { idx ->
            (samples[idx].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBuf, 4096))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        try {
            track.play()
            var offset = 0
            while (offset < pcm16.size) {
                val count = minOf(2048, pcm16.size - offset)
                val written = track.write(pcm16, offset, count)
                if (written <= 0) break
                offset += written
            }
            track.stop()
        } catch (_: Throwable) {
            // Ignore transient playback failure
        } finally {
            try {
                track.release()
            } catch (_: Throwable) {
                // Ignore release error
            }
        }
    }

    private fun synthesizeSfx(sfxId: String): FloatArray {
        var rng = 0x7A2491F3
        return when (sfxId) {
            SFX_THUNDER -> {
                val len = (SAMPLE_RATE * 1.55f).toInt()
                val out = FloatArray(len)
                var lp = 0f
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    rng = rng * 1664525 + 1013904223
                    val white = ((rng ushr 16) and 0x7FFF) / 16384.0f - 1.0f
                    lp = lp * 0.94f + white * 0.06f
                    val crack = if (t < 0.08) white * exp(-t * 35.0).toFloat() * 0.55f else 0f
                    val boom = (sin(2.0 * PI * (56.0 - t * 18.0).coerceAtLeast(28.0) * t) * exp(-t * 2.1)).toFloat() * 0.55f
                    val rumble = lp * 2.2f * exp(-t * 1.8).toFloat()
                    out[i] = tanh(((crack + boom + rumble) * 0.72f).toDouble()).toFloat()
                }
                AudioDramaDsp.applyEdgeFades(out, SAMPLE_RATE, 10)
                out
            }

            SFX_DOOR_CREAK -> {
                val len = (SAMPLE_RATE * 0.85f).toInt()
                val out = FloatArray(len)
                var phase = 0.0
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = sin(PI * (t / 0.85)).toFloat().coerceAtLeast(0f)
                    val freq = 185.0 + 95.0 * sin(2.0 * PI * 1.6 * t) + 120.0 * t
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val woody = (sin(phase) * 0.55 + sin(phase * 2.17) * 0.30 + sin(phase * 3.41) * 0.15).toFloat()
                    val stickSlip = (0.55 + 0.45 * sin(2.0 * PI * 22.0 * t)).toFloat()
                    out[i] = tanh((woody * stickSlip * env * 0.52f).toDouble()).toFloat()
                }
                AudioDramaDsp.applyEdgeFades(out, SAMPLE_RATE, 12)
                out
            }

            SFX_CLUE_CHIME -> {
                val len = (SAMPLE_RATE * 1.10f).toInt()
                val out = FloatArray(len)
                val notes = doubleArrayOf(440.0, 523.25, 659.25, 987.77) // A4, C5, E5, B5 mysterious chime
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var acc = 0.0
                    for (nIdx in notes.indices) {
                        val onset = nIdx * 0.075
                        if (t >= onset) {
                            val dt = t - onset
                            val env = exp(-dt * 4.4)
                            val f = notes[nIdx]
                            acc += (sin(2.0 * PI * f * dt) + 0.25 * sin(2.0 * PI * f * 2.0 * dt)) * env
                        }
                    }
                    out[i] = tanh((acc * 0.22).toDouble()).toFloat()
                }
                AudioDramaDsp.applyEdgeFades(out, SAMPLE_RATE, 8)
                out
            }

            SFX_CLOCK_STRIKE -> {
                val len = (SAMPLE_RATE * 1.65f).toInt()
                val out = FloatArray(len)
                val partials = doubleArrayOf(164.81, 329.63, 493.88, 698.46, 1012.0)
                val weights = doubleArrayOf(0.45, 0.30, 0.16, 0.08, 0.05)
                val decays = doubleArrayOf(1.6, 2.2, 3.0, 4.5, 6.2)
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var acc = 0.0
                    for (p in partials.indices) {
                        acc += sin(2.0 * PI * partials[p] * t) * weights[p] * exp(-t * decays[p])
                    }
                    out[i] = tanh((acc * 0.78).toDouble()).toFloat()
                }
                AudioDramaDsp.applyEdgeFades(out, SAMPLE_RATE, 6)
                out
            }

            SFX_VERDICT_HIT -> {
                val len = (SAMPLE_RATE * 1.15f).toInt()
                val out = FloatArray(len)
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    rng = rng * 1664525 + 1013904223
                    val white = ((rng ushr 16) and 0x7FFF) / 16384.0f - 1.0f
                    val impactFreq = 115.0 * exp(-t * 9.5) + 46.0
                    val drum = sin(2.0 * PI * impactFreq * t) * exp(-t * 3.1) * 0.75
                    val slap = if (t < 0.04) white * exp(-t * 60.0) * 0.45 else 0.0
                    val darkChord = (sin(2.0 * PI * 110.0 * t) + 0.6 * sin(2.0 * PI * 130.81 * t)) * exp(-t * 2.6) * 0.25
                    out[i] = tanh(((drum + slap + darkChord) * 0.82).toDouble()).toFloat()
                }
                AudioDramaDsp.applyEdgeFades(out, SAMPLE_RATE, 6)
                out
            }

            else -> FloatArray(0)
        }
    }

    companion object {
        private const val SAMPLE_RATE = 24_000

        const val PRESET_OFF = "off"
        const val PRESET_STORM_RAIN = "storm_rain"
        const val PRESET_CLOCK_MANSION = "clock_mansion"
        const val PRESET_TENSION_PULSE = "tension_pulse"

        const val SFX_THUNDER = "thunder"
        const val SFX_DOOR_CREAK = "door_creak"
        const val SFX_CLUE_CHIME = "clue_chime"
        const val SFX_CLOCK_STRIKE = "clock_strike"
        const val SFX_VERDICT_HIT = "verdict_hit"

        fun normalizePreset(raw: String?): String {
            return when (raw?.trim()?.lowercase(Locale.ROOT)) {
                "storm_rain", "rain", "storm", "폭풍", "빗소리", "폭풍_빗소리" -> PRESET_STORM_RAIN
                "clock_mansion", "clock", "mansion", "시계", "저택", "저택_시계" -> PRESET_CLOCK_MANSION
                "tension_pulse", "tension", "pulse", "heartbeat", "긴장", "심장", "긴장_드론" -> PRESET_TENSION_PULSE
                else -> PRESET_OFF
            }
        }

        fun normalizeSfx(raw: String?): String {
            return when (raw?.trim()?.lowercase(Locale.ROOT)) {
                "thunder", "천둥", "번개" -> SFX_THUNDER
                "door_creak", "door", "문", "문소리" -> SFX_DOOR_CREAK
                "clue_chime", "clue", "chime", "단서", "발견" -> SFX_CLUE_CHIME
                "clock_strike", "clock", "bell", "종소리", "시계종" -> SFX_CLOCK_STRIKE
                "verdict_hit", "verdict", "gavel", "hit", "반전", "선고" -> SFX_VERDICT_HIT
                else -> ""
            }
        }
    }
}
