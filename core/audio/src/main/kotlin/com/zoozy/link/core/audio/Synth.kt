package com.zoozy.link.core.audio

import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tiny offline synthesizer that renders the game's original sound effects and music to WAV.
 * Everything is generated from code, so the app ships no third-party audio.
 */
object Synth {
    const val SAMPLE_RATE = 22_050

    enum class Wave { SINE, TRIANGLE, SOFT_SQUARE }

    data class Note(val start: Double, val duration: Double, val midi: Int, val volume: Double = 0.5, val wave: Wave = Wave.SINE)

    fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun osc(wave: Wave, phase: Double): Double = when (wave) {
        Wave.SINE -> sin(phase)
        Wave.TRIANGLE -> 2.0 / PI * kotlin.math.asin(sin(phase))
        Wave.SOFT_SQUARE -> (sin(phase) + sin(3 * phase) / 3 + sin(5 * phase) / 5) * 0.8
    }

    /** Renders notes with a percussive attack/decay envelope into normalized samples. */
    fun render(notes: List<Note>, totalSeconds: Double, release: Double = 0.08): DoubleArray {
        val buffer = DoubleArray((totalSeconds * SAMPLE_RATE).toInt())
        for (note in notes) {
            val freq = midiToHz(note.midi)
            val start = (note.start * SAMPLE_RATE).toInt()
            val length = ((note.duration + release) * SAMPLE_RATE).toInt()
            for (i in 0 until length) {
                val idx = start + i
                if (idx !in buffer.indices) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (t / 0.008).coerceAtMost(1.0)
                val decay = if (t < note.duration) exp(-t * 3.0) else exp(-note.duration * 3.0) * exp(-(t - note.duration) / release * 4)
                val vibrato = 1 + 0.003 * sin(2 * PI * 5.5 * t)
                val phase = 2 * PI * freq * vibrato * t
                buffer[idx] += osc(note.wave, phase) * note.volume * attack * decay
            }
        }
        return buffer
    }

    fun noiseSweep(seconds: Double, volume: Double, seed: Int = 3): DoubleArray {
        val random = Random(seed)
        val n = (seconds * SAMPLE_RATE).toInt()
        var last = 0.0
        return DoubleArray(n) { i ->
            val t = i.toDouble() / n
            val cutoff = 0.05 + 0.5 * sin(PI * t)
            last += (random.nextDouble(-1.0, 1.0) - last) * cutoff
            last * volume * sin(PI * t)
        }
    }

    fun mix(vararg tracks: DoubleArray): DoubleArray {
        val length = tracks.maxOf { it.size }
        return DoubleArray(length) { i -> tracks.sumOf { if (i < it.size) it[i] else 0.0 } }
    }

    /** Encodes samples as 16-bit mono PCM WAV with soft limiting. */
    fun toWav(samples: DoubleArray): ByteArray {
        val peak = samples.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1e-6) ?: 1.0
        val gain = if (peak > 0.95) 0.95 / peak else 1.0
        val data = ByteArray(samples.size * 2)
        samples.forEachIndexed { i, s ->
            val v = (kotlin.math.tanh(s * gain * 1.1) * Short.MAX_VALUE).toInt()
            data[i * 2] = (v and 0xFF).toByte()
            data[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
        val out = ByteArrayOutputStream(44 + data.size)
        fun int(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
        fun short(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
        out.write("RIFF".toByteArray()); int(36 + data.size); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); int(16); short(1); short(1); int(SAMPLE_RATE); int(SAMPLE_RATE * 2); short(2); short(16)
        out.write("data".toByteArray()); int(data.size); out.write(data)
        return out.toByteArray()
    }
}
