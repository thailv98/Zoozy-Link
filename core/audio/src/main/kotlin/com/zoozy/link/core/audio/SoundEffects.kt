package com.zoozy.link.core.audio

/** Minimal sound interface so view models can be tested without audio hardware. */
fun interface SoundEffects {
    fun play(sfx: Sfx)

    companion object {
        val Silent = SoundEffects { }
    }
}
