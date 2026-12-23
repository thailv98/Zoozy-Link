package com.zoozy.link

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.feature.gameplay.GameUiState
import com.zoozy.link.game.engine.model.Board
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong

/** Controllable clock for deterministic timer tests. */
class FakeTime(start: LocalDate = LocalDate.of(2026, 3, 14)) : TimeProvider {
    private val elapsed = AtomicLong(1_000_000)
    @Volatile var date: LocalDate = start
    override fun nowMillis(): Long = date.toEpochDay() * 86_400_000L + 12 * 3_600_000L + elapsed.get() % 1_000_000
    override fun elapsedRealtimeMillis(): Long = elapsed.get()
    override fun today(): LocalDate = date
    fun advance(ms: Long) {
        elapsed.addAndGet(ms)
    }
}

/** An [AppContainer] backed by an in-memory database and a throwaway settings file. */
class TestEnvironment : AutoCloseable {
    val context: Context = ApplicationProvider.getApplicationContext()
    val time = FakeTime()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settingsFile = File.createTempFile("zoozy_settings", ".preferences_pb").also { it.delete() }
    val database = ZoozyDatabase.inMemory(context)
    val settings = SettingsStore.createForFile(settingsFile, scope)
    val container = AppContainer(context, time, database, settings)

    override fun close() {
        database.close()
        scope.cancel()
        container.appScope.cancel()
        settingsFile.delete()
    }
}

/** Rebuilds the engine board from what the UI shows, to find moves the way a player would. */
fun GameUiState.toBoard(): Board {
    val cells = IntArray(rows * cols) { Board.EMPTY }
    for (t in tiles) cells[t.pos.row * cols + t.pos.col] = t.type
    return Board(rows, cols, cells)
}
