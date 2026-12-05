package com.momentum.app.core.time

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedTimeProviderTest {

    private class FakeClock(
        var wallMillis: Long,
        var elapsedNanos: Long,
    ) : MonotonicClock {
        override fun wallClockMillis(): Long = wallMillis
        override fun elapsedRealtimeNanos(): Long = elapsedNanos
    }

    private class FakeServerTimeRepository(
        var result: Outcome<ServerTimeSample>,
    ) : ServerTimeRepository {
        override suspend fun fetchServerTime(): Outcome<ServerTimeSample> = result
    }

    @Test
    fun `a server sync anchors time to elapsed realtime not the wall clock`() {
        val clock = FakeClock(wallMillis = 50_000_000L, elapsedNanos = 1_000_000_000L)
        val repository = FakeServerTimeRepository(
            Outcome.Success(
                ServerTimeSample(
                    serverEpochMillis = 1_700_000_000_000L,
                    roundTripMillis = 120L,
                    source = TimeSource.SERVER,
                )
            )
        )
        val provider = TrustedTimeProvider(clock, repository)

        val state = kotlinx.coroutines.runBlocking { provider.synchronize() }

        assertTrue(state.isSynchronized)
        assertEquals(TimeSource.SERVER, state.source)
        assertEquals(1_700_000_000_000L, provider.nowMillis())

        // The user winds the wall clock backwards by a year. The live timer must not move.
        clock.wallMillis = 1_668_000_000_000L
        clock.elapsedNanos += 5_000_000_000L
        assertEquals(1_700_000_005_000L, provider.nowMillis())

        // Nor must winding it forwards make progress jump.
        clock.wallMillis = 1_900_000_000_000L
        clock.elapsedNanos += 1_000_000_000L
        assertEquals(1_700_000_006_000L, provider.nowMillis())
    }

    @Test
    fun `a wall clock change during a sync does not distort the round trip`() {
        val clock = FakeClock(wallMillis = 100_000L, elapsedNanos = 0L)
        val repository = object : ServerTimeRepository {
            override suspend fun fetchServerTime(): Outcome<ServerTimeSample> {
                // The user changes the wall clock while the request is in flight.
                clock.wallMillis += 3_600_000L
                clock.elapsedNanos += 20_000_000L
                return Outcome.Success(
                    ServerTimeSample(
                        serverEpochMillis = 10_000L,
                        roundTripMillis = 20L,
                        source = TimeSource.SERVER,
                    )
                )
            }
        }
        val provider = TrustedTimeProvider(clock, repository)

        kotlinx.coroutines.runBlocking { provider.synchronize() }

        // Only the monotonic 20 ms round trip is compensated, not the wall-clock jump.
        assertEquals(10_010L, provider.nowMillis())
        clock.elapsedNanos += 30_000_000L
        assertEquals(10_040L, provider.nowMillis())
    }

    @Test
    fun `the provider falls back to the wall clock before the first successful sync`() {
        val clock = FakeClock(wallMillis = 912_345L, elapsedNanos = 5L)
        val repository = FakeServerTimeRepository(
            Outcome.Failure(AppError(ErrorKind.Network, "offline"))
        )
        val provider = TrustedTimeProvider(clock, repository)

        assertEquals(912_345L, provider.nowMillis())
        assertTrue(provider.isUsingLocalClock())
    }

    @Test
    fun `a failed resync keeps the previous monotonic anchor but reports unsynchronized`() {
        val clock = FakeClock(wallMillis = 0L, elapsedNanos = 0L)
        val repository = FakeServerTimeRepository(
            Outcome.Success(
                ServerTimeSample(
                    serverEpochMillis = 5_000L,
                    roundTripMillis = 0L,
                    source = TimeSource.SERVER,
                )
            )
        )
        val provider = TrustedTimeProvider(clock, repository)
        kotlinx.coroutines.runBlocking { provider.synchronize() }

        repository.result = Outcome.Failure(AppError(ErrorKind.Network, "offline"))
        clock.elapsedNanos = 2_000_000_000L
        val state = kotlinx.coroutines.runBlocking { provider.synchronize() }

        assertFalse(state.isSynchronized)
        assertEquals(TimeSource.SERVER, state.source)
        assertEquals(7_000L, provider.nowMillis())
        assertFalse(provider.isUsingLocalClock())
    }

    @Test
    fun `reset removes the server anchor so a new session starts from local time`() {
        val clock = FakeClock(wallMillis = 100L, elapsedNanos = 0L)
        val repository = FakeServerTimeRepository(
            Outcome.Success(ServerTimeSample(9_000L, 0L, TimeSource.SERVER))
        )
        val provider = TrustedTimeProvider(clock, repository)
        kotlinx.coroutines.runBlocking { provider.synchronize() }
        assertEquals(9_000L, provider.nowMillis())

        provider.reset()
        clock.wallMillis = 123_456L

        assertEquals(123_456L, provider.nowMillis())
        assertTrue(provider.isUsingLocalClock())
        assertFalse(provider.currentState().isSynchronized)
    }

    @Test
    fun `a demo time source is anchored but never presented as a cloud sync`() {
        val clock = FakeClock(wallMillis = 1_000L, elapsedNanos = 0L)
        val repository = FakeServerTimeRepository(
            Outcome.Success(ServerTimeSample(1_000L, 0L, TimeSource.DEMO))
        )
        val provider = TrustedTimeProvider(clock, repository)

        val state = kotlinx.coroutines.runBlocking { provider.synchronize() }

        assertEquals(TimeSource.DEMO, state.source)
        assertFalse(state.isSynchronized)
        assertFalse(provider.isUsingLocalClock())
        assertEquals(1_000L, provider.nowMillis())
    }
}
