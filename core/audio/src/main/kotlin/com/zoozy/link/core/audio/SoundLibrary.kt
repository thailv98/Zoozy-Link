package com.zoozy.link.core.audio

import com.zoozy.link.core.audio.Synth.Note
import com.zoozy.link.core.audio.Synth.Wave

enum class Sfx { TAP, SELECT, MATCH, COMBO, MISMATCH, HINT, SHUFFLE, WIN, LOSE, COIN, UNLOCK }

/** Note-level definitions of every sound in the game. */
object SoundLibrary {

    fun render(sfx: Sfx): DoubleArray = when (sfx) {
        Sfx.TAP -> Synth.render(listOf(Note(0.0, 0.04, 84, 0.35, Wave.TRIANGLE)), 0.12)
        Sfx.SELECT -> Synth.render(listOf(Note(0.0, 0.06, 79, 0.4), Note(0.03, 0.06, 86, 0.25)), 0.18)
        Sfx.MATCH -> Synth.render(
            listOf(Note(0.0, 0.08, 76, 0.45), Note(0.06, 0.08, 81, 0.4), Note(0.12, 0.14, 88, 0.35, Wave.TRIANGLE)),
            0.4,
        )
        Sfx.COMBO -> Synth.render(
            listOf(Note(0.0, 0.06, 81, 0.4), Note(0.05, 0.06, 85, 0.4), Note(0.1, 0.06, 88, 0.4), Note(0.15, 0.2, 93, 0.35, Wave.TRIANGLE)),
            0.5,
        )
        Sfx.MISMATCH -> Synth.render(listOf(Note(0.0, 0.08, 55, 0.4, Wave.SOFT_SQUARE), Note(0.09, 0.12, 52, 0.35, Wave.SOFT_SQUARE)), 0.35)
        Sfx.HINT -> Synth.render(
            listOf(Note(0.0, 0.1, 88, 0.3), Note(0.08, 0.1, 91, 0.3), Note(0.16, 0.1, 96, 0.25), Note(0.24, 0.2, 100, 0.2)),
            0.6,
        )
        Sfx.SHUFFLE -> Synth.mix(Synth.noiseSweep(0.45, 0.35), Synth.render(listOf(Note(0.3, 0.1, 84, 0.25)), 0.5))
        Sfx.WIN -> Synth.render(
            listOf(
                Note(0.0, 0.12, 72, 0.4), Note(0.12, 0.12, 76, 0.4), Note(0.24, 0.12, 79, 0.4),
                Note(0.36, 0.5, 84, 0.45, Wave.TRIANGLE), Note(0.36, 0.5, 76, 0.25), Note(0.36, 0.5, 79, 0.25),
            ),
            1.2,
        )
        Sfx.LOSE -> Synth.render(
            listOf(Note(0.0, 0.18, 67, 0.35, Wave.TRIANGLE), Note(0.18, 0.18, 63, 0.35, Wave.TRIANGLE), Note(0.36, 0.45, 60, 0.35, Wave.TRIANGLE)),
            1.1,
        )
        Sfx.COIN -> Synth.render(listOf(Note(0.0, 0.05, 88, 0.35, Wave.SOFT_SQUARE), Note(0.05, 0.18, 95, 0.3)), 0.35)
        Sfx.UNLOCK -> Synth.render(
            listOf(Note(0.0, 0.1, 79, 0.35), Note(0.1, 0.1, 83, 0.35), Note(0.2, 0.1, 86, 0.35), Note(0.3, 0.35, 91, 0.35, Wave.TRIANGLE)),
            0.9,
        )
    }

    /**
     * A gentle 16-bar loop in C major pentatonic: bass, chord stabs and a playful lead.
     * 104 BPM, about 37 seconds, designed to loop seamlessly.
     */
    fun renderMusic(): DoubleArray {
        val beat = 60.0 / 104
        val bars = 16
        val total = bars * 4 * beat
        val chords = listOf(
            listOf(48, 60, 64, 67), listOf(45, 57, 60, 64), listOf(41, 57, 60, 65), listOf(43, 55, 59, 62),
        )
        val notes = mutableListOf<Note>()
        for (bar in 0 until bars) {
            val chord = chords[bar % chords.size]
            val t0 = bar * 4 * beat
            notes += Note(t0, beat * 1.6, chord[0], 0.32, Wave.TRIANGLE)
            notes += Note(t0 + beat * 2, beat * 1.4, chord[0] + 7, 0.24, Wave.TRIANGLE)
            for (stab in listOf(1, 3)) for (n in chord.drop(1)) notes += Note(t0 + stab * beat, beat * 0.4, n, 0.07)
        }
        val scale = listOf(72, 74, 76, 79, 81, 84)
        val pattern = listOf(0, 2, 3, 2, 4, 3, 2, 1, 2, 3, 5, 4, 3, 2, 1, 0)
        var random = 17
        for (bar in 0 until bars) {
            if (bar % 4 == 3) continue // breathing room every fourth bar
            for (step in 0 until 4) {
                random = (random * 1103515245 + 12345) and 0x7fffffff
                if (random % 5 == 0) continue
                val idx = pattern[(bar * 4 + step) % pattern.size]
                val start = (bar * 4 + step) * beat + if (step % 2 == 1) beat * 0.5 else 0.0
                notes += Note(start, beat * 0.45, scale[idx], 0.16, Wave.TRIANGLE)
            }
        }
        val rendered = Synth.render(notes, total + 0.5, release = 0.12)
        // Fold the tail into the start so the loop point is seamless.
        val loopLength = (total * Synth.SAMPLE_RATE).toInt()
        val looped = DoubleArray(loopLength) { rendered[it] }
        for (i in loopLength until rendered.size) looped[i - loopLength] += rendered[i]
        return looped
    }
}
