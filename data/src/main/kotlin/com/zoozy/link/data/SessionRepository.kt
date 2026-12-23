package com.zoozy.link.data

import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.GameSessionEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.GameSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Summary of a resumable game shown on the home screen. */
data class SavedGame(val mode: GameMode, val levelNumber: Int, val stage: Int, val progress: Float, val updatedAt: Long)

class SessionRepository(
    db: ZoozyDatabase,
    private val time: TimeProvider,
) {
    private val dao = db.gameSessionDao()

    val savedGames: Flow<List<SavedGame>> = dao.observeAll().map { list ->
        list.mapNotNull { entity ->
            val snapshot = GameSnapshot.decode(entity.snapshotJson) ?: return@mapNotNull null
            if (snapshot.status.name == "WON" || snapshot.status.name == "LOST") return@mapNotNull null
            val total = snapshot.level.tileCount.coerceAtLeast(1)
            val remaining = snapshot.cells.count { it >= 0 }
            SavedGame(snapshot.mode, snapshot.level.number, snapshot.stage, 1f - remaining.toFloat() / total, entity.updatedAt)
        }
    }

    suspend fun save(snapshot: GameSnapshot) {
        dao.upsert(GameSessionEntity(snapshot.mode.name, snapshot.encode(), time.nowMillis()))
    }

    /** Loads a snapshot; corrupt or outdated data is discarded rather than crashing the game. */
    suspend fun load(mode: GameMode): GameSnapshot? {
        val entity = dao.get(mode.name) ?: return null
        val snapshot = GameSnapshot.decode(entity.snapshotJson)
        if (snapshot == null) dao.delete(mode.name)
        return snapshot
    }

    suspend fun clear(mode: GameMode) = dao.delete(mode.name)
}
