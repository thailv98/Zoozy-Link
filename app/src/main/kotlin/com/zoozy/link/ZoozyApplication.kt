package com.zoozy.link

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.zoozy.link.core.designsystem.AnimalBitmapCache
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class ZoozyApplication : Application() {

    lateinit var container: AppContainer
        private set

    @Volatile private var inForeground = false

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.audio.prepare()

        container.appScope.launch {
            container.settings.settings
                .distinctUntilChanged()
                .collect { s -> container.audio.configure(s.soundEnabled, s.musicEnabled, s.soundVolume, s.musicVolume) }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                inForeground = true
                container.audio.prepare()
                container.audio.onForegroundChanged(true)
                // Retry unfinished purchases and refresh entitlements whenever the game returns.
                container.appScope.launch { container.store.sync() }
            }

            override fun onStop(owner: LifecycleOwner) {
                inForeground = false
                container.audio.onForegroundChanged(false)
            }
        })
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            AnimalBitmapCache.clear()
        }
        if (!inForeground && level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            // Native audio buffers are rebuilt from the on-disk cache when the game returns.
            container.audio.release()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AnimalBitmapCache.clear()
    }
}
