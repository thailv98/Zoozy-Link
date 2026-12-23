package com.zoozy.link.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plays synthesized effects through [SoundPool] and loops background music with [MediaPlayer].
 * Audio files are rendered once into the cache directory on a background thread.
 */
class AudioPlayer(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var soundPool: SoundPool? = null
    private val soundIds = HashMap<Sfx, Int>()
    private var music: MediaPlayer? = null
    private val mutex = Mutex()

    @Volatile private var soundEnabled = true
    @Volatile private var musicEnabled = true
    @Volatile private var soundVolume = 0.8f
    @Volatile private var musicVolume = 0.5f
    @Volatile private var foreground = false
    @Volatile private var musicWanted = false

    private val audioDir: File get() = File(context.cacheDir, "audio_v$AUDIO_VERSION")

    fun prepare() {
        scope.launch {
            mutex.withLock {
                if (soundPool != null) return@withLock
                val files = withContext(Dispatchers.Default) { renderFiles() }
                val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build()
                files.forEach { (sfx, file) -> soundIds[sfx] = pool.load(file.absolutePath, 1) }
                soundPool = pool
            }
            updateMusic()
        }
    }

    private fun renderFiles(): Map<Sfx, File> {
        val dir = audioDir
        if (!dir.exists()) {
            context.cacheDir.listFiles { f -> f.name.startsWith("audio_v") }?.forEach { it.deleteRecursively() }
            dir.mkdirs()
        }
        val sfxFiles = Sfx.entries.associateWith { sfx ->
            File(dir, "${sfx.name.lowercase()}.wav").also { f ->
                if (!f.exists() || f.length() == 0L) f.writeBytes(Synth.toWav(SoundLibrary.render(sfx)))
            }
        }
        val musicFile = File(dir, "music.wav")
        if (!musicFile.exists() || musicFile.length() == 0L) musicFile.writeBytes(Synth.toWav(SoundLibrary.renderMusic()))
        return sfxFiles
    }

    fun play(sfx: Sfx, rate: Float = 1f) {
        if (!soundEnabled || !foreground) return
        val pool = soundPool ?: return
        val id = soundIds[sfx] ?: return
        pool.play(id, soundVolume, soundVolume, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun configure(soundEnabled: Boolean, musicEnabled: Boolean, soundVolume: Float, musicVolume: Float) {
        this.soundEnabled = soundEnabled
        this.musicEnabled = musicEnabled
        this.soundVolume = soundVolume
        this.musicVolume = musicVolume
        music?.setVolume(musicVolume, musicVolume)
        scope.launch { updateMusic() }
    }

    /** Background music runs only while the app is visible. */
    fun onForegroundChanged(visible: Boolean) {
        foreground = visible
        scope.launch { updateMusic() }
    }

    fun setMusicWanted(wanted: Boolean) {
        musicWanted = wanted
        scope.launch { updateMusic() }
    }

    private suspend fun updateMusic() = mutex.withLock {
        val shouldPlay = musicEnabled && foreground && musicWanted
        if (shouldPlay) {
            val file = File(audioDir, "music.wav")
            if (!file.exists()) return@withLock
            val player = music ?: runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    setDataSource(file.absolutePath)
                    isLooping = true
                    prepare()
                }
            }.getOrNull()?.also { music = it } ?: return@withLock
            player.setVolume(musicVolume, musicVolume)
            if (!player.isPlaying) player.start()
        } else {
            music?.let { if (it.isPlaying) it.pause() }
        }
    }

    /** Frees native resources, e.g. on low memory while backgrounded. Prepared again lazily. */
    fun release() {
        scope.launch {
            mutex.withLock {
                music?.release()
                music = null
                soundPool?.release()
                soundPool = null
                soundIds.clear()
            }
        }
    }

    companion object {
        private const val AUDIO_VERSION = 1
    }
}
