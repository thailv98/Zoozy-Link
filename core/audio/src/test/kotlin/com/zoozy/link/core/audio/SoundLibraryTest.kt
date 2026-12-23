package com.zoozy.link.core.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class SoundLibraryTest {
    @Test
    fun everySoundEffectIsShortAndAudible() {
        for (sfx in Sfx.entries) {
            val samples = SoundLibrary.render(sfx)
            val seconds = samples.size.toDouble() / Synth.SAMPLE_RATE
            assertThat(seconds).isIn(com.google.common.collect.Range.closed(0.03, 2.5))
            val peak = samples.maxOf { abs(it) }
            assertThat(peak).isGreaterThan(0.05)
            assertThat(samples.none { it.isNaN() }).isTrue()
        }
    }

    @Test
    fun musicLoopIsAudibleAndLongEnoughToLoop() {
        val music = SoundLibrary.renderMusic()
        val seconds = music.size.toDouble() / Synth.SAMPLE_RATE
        assertThat(seconds).isGreaterThan(5.0)
        assertThat(music.maxOf { abs(it) }).isGreaterThan(0.05)
    }

    @Test
    fun wavHeaderIsValidPcm() {
        val wav = Synth.toWav(SoundLibrary.render(Sfx.MATCH))
        assertThat(String(wav, 0, 4)).isEqualTo("RIFF")
        assertThat(String(wav, 8, 4)).isEqualTo("WAVE")
        val dataSize = (wav[40].toInt() and 0xFF) or ((wav[41].toInt() and 0xFF) shl 8) or
            ((wav[42].toInt() and 0xFF) shl 16) or ((wav[43].toInt() and 0xFF) shl 24)
        assertThat(wav.size).isEqualTo(44 + dataSize)
    }
}
