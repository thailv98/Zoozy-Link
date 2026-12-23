package com.zoozy.link.core.common

import java.time.LocalDate
import java.time.ZoneId

/** Abstraction over wall-clock and monotonic time so game logic stays testable. */
interface TimeProvider {
    /** Wall-clock time in epoch milliseconds. */
    fun nowMillis(): Long

    /** Monotonic time in milliseconds, unaffected by wall-clock changes. */
    fun elapsedRealtimeMillis(): Long

    /** The current calendar date in the device time zone. */
    fun today(): LocalDate
}

class SystemTimeProvider(private val zone: () -> ZoneId = { ZoneId.systemDefault() }) : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMillis(): Long = System.nanoTime() / 1_000_000L
    override fun today(): LocalDate = LocalDate.now(zone())
}
