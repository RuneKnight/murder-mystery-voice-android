package com.murdermysterymaker.app.tts

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure-Kotlin real-time PCM DSP acting filter bank for enhancing emotional presence
 * on lightweight on-device TTS voices (Supertonic 3 / VITS).
 */
object AudioDramaDsp {
    fun process(
        input: FloatArray,
        sampleRate: Int,
        profile: ActingProfile,
        gainMultiplier: Float = 1.0f,
    ): FloatArray {
        if (input.isEmpty() || sampleRate <= 0) return input

        val work = when (profile) {
            ActingProfile.NARRATOR -> processNarrator(input, sampleRate, wetMix = 0.14f, tailMs = 220)
            ActingProfile.DRAMATIC -> processNarrator(input, sampleRate, wetMix = 0.21f, tailMs = 300)
            ActingProfile.WHISPER -> processWhisper(input, sampleRate)
            ActingProfile.INTENSE -> processIntense(input, sampleRate)
            ActingProfile.NEUTRAL -> input.copyOf()
        }

        // Gentle peak normalization + soft limiter so voices stay consistent and click-free
        var peak = 0.0f
        for (sample in work) {
            val a = abs(sample)
            if (a > peak) peak = a
        }
        val targetPeak = when (profile) {
            ActingProfile.WHISPER -> 0.72f
            ActingProfile.INTENSE -> 0.94f
            else -> 0.88f
        } * gainMultiplier.coerceIn(0.6f, 1.25f)

        val normGain = if (peak > 1e-4f) min(2.2f, targetPeak / peak) else 1.0f
        for (i in work.indices) {
            work[i] = softClip(work[i] * normGain)
        }

        applyEdgeFades(work, sampleRate, fadeMs = 8)
        return work
    }

    private fun processNarrator(
        input: FloatArray,
        sampleRate: Int,
        wetMix: Float,
        tailMs: Int,
    ): FloatArray {
        val tailSamples = (sampleRate * tailMs) / 1000
        val padded = FloatArray(input.size + tailSamples)
        input.copyInto(padded)

        // 1. Subtle low-shelf warmth (+2.8 dB below 260 Hz) for theatrical narration weight
        val lowShelf = Biquad.lowShelf(sampleRate, freqHz = 260f, gainDb = 2.8f, slope = 0.8f)
        for (i in padded.indices) {
            padded[i] = lowShelf.process(padded[i])
        }

        // 2. Clean short hall/study room reverb (1 early reflection + 2 damped comb filters)
        val erDelay = max(1, (sampleRate * 0.015f).toInt())
        val comb1Delay = max(1, (sampleRate * 0.0297f).toInt())
        val comb2Delay = max(1, (sampleRate * 0.0371f).toInt())
        val comb1Buf = FloatArray(comb1Delay)
        val comb2Buf = FloatArray(comb2Delay)
        var c1Idx = 0
        var c2Idx = 0
        var c1Lp = 0f
        var c2Lp = 0f

        val out = FloatArray(padded.size)
        val dryMix = 1.0f - wetMix * 0.35f
        for (i in padded.indices) {
            val x = padded[i]
            val er = if (i >= erDelay) padded[i - erDelay] * 0.25f else 0f

            val y1 = comb1Buf[c1Idx]
            c1Lp = c1Lp * 0.45f + y1 * 0.55f
            comb1Buf[c1Idx] = x + c1Lp * 0.58f
            c1Idx = (c1Idx + 1) % comb1Delay

            val y2 = comb2Buf[c2Idx]
            c2Lp = c2Lp * 0.48f + y2 * 0.52f
            comb2Buf[c2Idx] = x + c2Lp * 0.54f
            c2Idx = (c2Idx + 1) % comb2Delay

            val wet = (y1 + y2) * 0.5f + er
            out[i] = x * dryMix + wet * wetMix
        }
        return out
    }

    private fun processWhisper(input: FloatArray, sampleRate: Int): FloatArray {
        val out = FloatArray(input.size)
        // High-pass removes chest resonance, gentle low-pass softens sharp edges
        val hpf = Biquad.highPass(sampleRate, freqHz = 250f, q = 0.72f)
        val lpf = Biquad.lowPass(sampleRate, freqHz = 4400f, q = 0.72f)
        val airPeak = Biquad.peaking(sampleRate, freqHz = 3100f, gainDb = 2.4f, q = 1.2f)

        // Envelope follower + subtle breathy air texture for secretive 1:1 whisper ambience
        var env = 0f
        var rng = 0x51A7BEEF
        var prevNoise = 0f
        for (i in input.indices) {
            val filtered = airPeak.process(lpf.process(hpf.process(input[i])))
            val absVal = abs(filtered)
            env = if (absVal > env) env * 0.90f + absVal * 0.10f else env * 0.995f + absVal * 0.005f

            rng = rng * 1664525 + 1013904223
            val white = ((rng ushr 16) and 0x7FFF) / 16384.0f - 1.0f
            // High-passed air noise
            val airyNoise = (white - prevNoise) * 0.5f
            prevNoise = white

            // Soft-knee compression for intimate close-mic effect
            val compressed = softCompress(filtered, threshold = 0.28f, ratio = 2.8f)
            out[i] = compressed * 0.88f + airyNoise * env * 0.09f
        }
        return out
    }

    private fun processIntense(input: FloatArray, sampleRate: Int): FloatArray {
        val out = FloatArray(input.size)
        // Mid-high presence boost (+3.2 dB at 2.3 kHz) + gentle punchy compression
        val presence = Biquad.peaking(sampleRate, freqHz = 2300f, gainDb = 3.2f, q = 1.05f)
        val hpf = Biquad.highPass(sampleRate, freqHz = 85f, q = 0.707f)
        for (i in input.indices) {
            val shaped = presence.process(hpf.process(input[i]))
            val driven = softCompress(shaped * 1.18f, threshold = 0.42f, ratio = 2.4f)
            out[i] = softClip(driven)
        }
        return out
    }

    fun applyEdgeFades(samples: FloatArray, sampleRate: Int, fadeMs: Int = 8) {
        if (samples.isEmpty() || sampleRate <= 0) return
        val fadeLen = min(samples.size / 2, max(1, (sampleRate * fadeMs) / 1000))
        for (i in 0 until fadeLen) {
            val g = i.toFloat() / fadeLen.toFloat()
            samples[i] *= g
            samples[samples.size - 1 - i] *= g
        }
    }

    private fun softCompress(x: Float, threshold: Float, ratio: Float): Float {
        val a = abs(x)
        if (a <= threshold) return x
        val excess = a - threshold
        val outMag = threshold + excess / ratio
        return if (x >= 0f) outMag else -outMag
    }

    private fun softClip(x: Float): Float {
        return if (abs(x) <= 0.85f) x else tanh(x.toDouble()).toFloat()
    }

    private class Biquad(
        private val b0: Float,
        private val b1: Float,
        private val b2: Float,
        private val a1: Float,
        private val a2: Float,
    ) {
        private var z1 = 0f
        private var z2 = 0f

        fun process(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        companion object {
            fun highPass(sampleRate: Int, freqHz: Float, q: Float): Biquad {
                val w0 = 2.0 * PI * (freqHz.toDouble() / sampleRate.toDouble())
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    b1 = (-(1.0 + cosW0) / a0).toFloat(),
                    b2 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    a1 = (-2.0 * cosW0 / a0).toFloat(),
                    a2 = ((1.0 - alpha) / a0).toFloat(),
                )
            }

            fun lowPass(sampleRate: Int, freqHz: Float, q: Float): Biquad {
                val w0 = 2.0 * PI * (freqHz.toDouble() / sampleRate.toDouble())
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 - cosW0) / 2.0 / a0).toFloat(),
                    b1 = ((1.0 - cosW0) / a0).toFloat(),
                    b2 = ((1.0 - cosW0) / 2.0 / a0).toFloat(),
                    a1 = (-2.0 * cosW0 / a0).toFloat(),
                    a2 = ((1.0 - alpha) / a0).toFloat(),
                )
            }

            fun peaking(sampleRate: Int, freqHz: Float, gainDb: Float, q: Float): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (freqHz.toDouble() / sampleRate.toDouble())
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha / a
                return Biquad(
                    b0 = ((1.0 + alpha * a) / a0).toFloat(),
                    b1 = (-2.0 * cosW0 / a0).toFloat(),
                    b2 = ((1.0 - alpha * a) / a0).toFloat(),
                    a1 = (-2.0 * cosW0 / a0).toFloat(),
                    a2 = ((1.0 - alpha / a) / a0).toFloat(),
                )
            }

            fun lowShelf(sampleRate: Int, freqHz: Float, gainDb: Float, slope: Float): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (freqHz.toDouble() / sampleRate.toDouble())
                val cosW0 = cos(w0)
                val sinW0 = sin(w0)
                val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                return Biquad(
                    b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha) / a0).toFloat(),
                    b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0) / a0).toFloat(),
                    b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat(),
                    a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0) / a0).toFloat(),
                    a2 = (((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat(),
                )
            }
        }
    }
}
