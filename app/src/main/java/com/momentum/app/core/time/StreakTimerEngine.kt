package com.momentum.app.core.time

import java.time.Duration
import java.time.Instant

/**
 * A pure, testable elapsed-time breakdown. All values are derived from timestamps; no mutable
 * counters are involved.
 */
data class ElapsedTime(
    val totalMillis: Long,
    val days: Long,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val milliseconds: Int,
) {
    val completedDays: Long
        get() = totalMillis / StreakTimerEngine.MILLIS_PER_DAY
}

object StreakTimerEngine {
    const val MILLIS_PER_SECOND = 1_000L
    const val MILLIS_PER_MINUTE = 60_000L
    const val MILLIS_PER_HOUR = 3_600_000L
    const val MILLIS_PER_DAY = 86_400_000L

    fun elapsed(startedAt: Instant, now: Instant): ElapsedTime =
        fromMillis(Duration.between(startedAt, now).toMillis())

    fun fromMillis(rawMillis: Long): ElapsedTime {
        val safeMillis = rawMillis.coerceAtLeast(0L)
        var remaining = safeMillis

        val days = remaining / MILLIS_PER_DAY
        remaining %= MILLIS_PER_DAY

        val hours = (remaining / MILLIS_PER_HOUR).toInt()
        remaining %= MILLIS_PER_HOUR

        val minutes = (remaining / MILLIS_PER_MINUTE).toInt()
        remaining %= MILLIS_PER_MINUTE

        val seconds = (remaining / MILLIS_PER_SECOND).toInt()
        val milliseconds = (remaining % MILLIS_PER_SECOND).toInt()

        return ElapsedTime(
            totalMillis = safeMillis,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            milliseconds = milliseconds,
        )
    }
}

/**
 * A monotonic clock used for the live display. The anchor is refreshed from the server; the
 * monotonically increasing source means changing the device wall clock cannot move a running timer.
 */
interface MonotonicClock {
    fun wallClockMillis(): Long
    fun elapsedRealtimeNanos(): Long
}

enum class TimeSource {
    SERVER,
    LOCAL,
    DEMO,
}

data class TimeSyncState(
    val source: TimeSource = TimeSource.LOCAL,
    val lastSyncedAtMillis: Long? = null,
    val isSynchronized: Boolean = false,
)

data class ServerTimeSample(
    val serverEpochMillis: Long,
    val roundTripMillis: Long,
    val source: TimeSource,
)

class TrustedTimeProvider(
    private val clock: MonotonicClock,
    private val serverTimeRepository: ServerTimeRepository,
) {
    private val lock = Any()
    private var anchorServerMillis: Long? = null
    private var anchorElapsedNanos: Long? = null
    private var state = TimeSyncState()

    fun nowMillis(): Long = synchronized(lock) {
        val serverAnchor = anchorServerMillis
        val elapsedAnchor = anchorElapsedNanos
        if (serverAnchor != null && elapsedAnchor != null) {
            val elapsedNanos = (clock.elapsedRealtimeNanos() - elapsedAnchor).coerceAtLeast(0L)
            serverAnchor + elapsedNanos / 1_000_000L
        } else {
            clock.wallClockMillis()
        }
    }

    fun now(): Instant = Instant.ofEpochMilli(nowMillis())

    fun currentState(): TimeSyncState = synchronized(lock) { state }

    fun isUsingLocalClock(): Boolean = synchronized(lock) {
        // True only when no monotonic anchor exists at all. A stale (unsynchronized) server
        // anchor is still advanced monotonically; it is not the device wall clock.
        anchorServerMillis == null
    }

    suspend fun synchronize(): TimeSyncState {
        // Measure the round trip with the monotonic clock. Using the wall clock here would let a
        // device clock change during the request distort the server anchor by up to that change.
        val requestStartNanos = clock.elapsedRealtimeNanos()
        val result = serverTimeRepository.fetchServerTime()
        val responseNanos = clock.elapsedRealtimeNanos()

        return when (result) {
            is com.momentum.app.core.common.Outcome.Success -> {
                val sample = result.value
                val roundTrip = ((responseNanos - requestStartNanos) / 1_000_000L)
                    .coerceAtLeast(0L)
                // The server timestamp is observed at approximately the midpoint of the request.
                val estimatedServerNow = sample.serverEpochMillis + roundTrip / 2
                synchronized(lock) {
                    anchorServerMillis = estimatedServerNow
                    anchorElapsedNanos = clock.elapsedRealtimeNanos()
                    state = TimeSyncState(
                        source = sample.source,
                        lastSyncedAtMillis = estimatedServerNow,
                        isSynchronized = sample.source == TimeSource.SERVER,
                    )
                    state
                }
            }

            is com.momentum.app.core.common.Outcome.Failure -> synchronized(lock) {
                // Keep an existing monotonic anchor if one exists; otherwise fall back to local time.
                state = state.copy(isSynchronized = false)
                state
            }
        }
    }

    /** Used after leaving demo mode or signing out so no stale anchor leaks between sessions. */
    fun reset() = synchronized(lock) {
        anchorServerMillis = null
        anchorElapsedNanos = null
        state = TimeSyncState()
    }
}
