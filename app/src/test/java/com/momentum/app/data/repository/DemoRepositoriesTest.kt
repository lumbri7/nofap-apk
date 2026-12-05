package com.momentum.app.data.repository

import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.MonotonicClock
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.MilestonePreview
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.usecase.MilestoneEngine
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRepositoriesTest {

    private class FakeClock(val fixedMillis: Long) : MonotonicClock {
        override fun wallClockMillis(): Long = fixedMillis
        override fun elapsedRealtimeNanos(): Long = fixedMillis * 1_000_000L
    }

    private val now = Instant.parse("2026-05-20T12:00:00Z")
    private val clock = FakeClock(now.toEpochMilli())
    private val world = DemoWorld(clock)
    private val streaks = DemoStreakRepository(world)
    private val profiles = DemoProfileRepository(world)
    private val auth = DemoAuthRepository(world)
    private val milestones = DemoMilestoneRepository(world)

    @Test
    fun `full demo scenario seeds a realistic active chapter and completed history`() = runTest {
        world.reset(DemoScenario.Full)
        val profile = profiles.getProfile().getOrNull()!!
        val history = streaks.getHistory().getOrNull()!!

        assertTrue(profile.onboardingCompleted)
        assertEquals("Alex", profile.displayName)
        assertEquals(5, history.attempts.size)
        assertEquals(4, history.completedAttempts.size)
        assertEquals(4, history.relapseEvents.size)
        assertNotNull(history.activeAttempt)
        assertTrue(history.activeAttempt!!.duration(now) > Duration.ofDays(20))
        assertFalse(history.isStale)
    }

    @Test
    fun `onboarding and setup scenarios are empty by design`() = runTest {
        world.reset(DemoScenario.Onboarding)
        val onboardingProfile = profiles.getProfile().getOrNull()!!
        assertFalse(onboardingProfile.onboardingCompleted)
        assertTrue(streaks.getHistory().getOrNull()!!.attempts.isEmpty())

        world.reset(DemoScenario.StreakSetup)
        val setupProfile = profiles.getProfile().getOrNull()!!
        assertTrue(setupProfile.onboardingCompleted)
        assertTrue(streaks.getHistory().getOrNull()!!.attempts.isEmpty())
    }

    @Test
    fun `starting a chapter while one is active is refused`() = runTest {
        world.reset(DemoScenario.Full)
        val result = streaks.startStreak(now.minusSeconds(10), ZoneId.of("UTC"))

        assertTrue(result is Outcome.Failure)
        assertEquals(ErrorKind.Conflict, (result as Outcome.Failure).error.kind)
        assertEquals(5, world.history.first().attempts.size)
    }

    @Test
    fun `a relapse closes the chapter without starting a new one and preserves every record`() = runTest {
        world.reset(DemoScenario.Full)
        val before = world.history.first()
        val active = before.activeAttempt!!
        val result = streaks.recordRelapse(
            attemptId = active.id,
            occurredAt = now.minusSeconds(60),
            note = "  A hard evening, but I noticed it.  ",
        )

        assertTrue(result is Outcome.Success)
        val event = (result as Outcome.Success).value
        assertEquals("A hard evening, but I noticed it.", event.note)
        val after = world.history.first()
        assertNull(after.activeAttempt)
        assertEquals(before.attempts.size, after.attempts.size)
        assertEquals(before.relapseEvents.size + 1, after.relapseEvents.size)
        assertEquals(
            EndReason.RELAPSE,
            after.attempts.first { it.id == active.id }.endReason,
        )
        assertEquals(now.minusSeconds(60), after.attempts.first { it.id == active.id }.endedAt)
    }

    @Test
    fun `a new chapter can be started after a reset and old chapters remain intact`() = runTest {
        world.reset(DemoScenario.Full)
        val before = world.history.first()
        val active = before.activeAttempt!!
        streaks.recordRelapse(active.id, now.minusSeconds(120), null)

        val newStart = now.minus(Duration.ofDays(2))
        val result = streaks.startStreak(newStart, ZoneId.of("Europe/London"))

        assertTrue(result is Outcome.Success)
        val after = world.history.first()
        assertEquals(6, after.attempts.size)
        assertEquals(newStart, after.activeAttempt!!.startedAt)
        assertEquals("Europe/London", after.activeAttempt!!.startTimezone)
        assertEquals(before.attempts.size, after.completedAttempts.size)
    }

    @Test
    fun `future starts future relapses and relapses before the start are rejected`() = runTest {
        world.reset(DemoScenario.StreakSetup)
        val futureStart = streaks.startStreak(now.plusSeconds(1), ZoneId.of("UTC"))
        assertEquals(ErrorKind.Validation, (futureStart as Outcome.Failure).error.kind)

        world.reset(DemoScenario.Full)
        val active = world.history.first().activeAttempt!!
        val future = streaks.recordRelapse(active.id, now.plusSeconds(2), null)
        assertEquals(ErrorKind.Validation, (future as Outcome.Failure).error.kind)

        val beforeStart = streaks.recordRelapse(active.id, active.startedAt.minusSeconds(1), null)
        assertEquals(ErrorKind.Validation, (beforeStart as Outcome.Failure).error.kind)

        val tooLong = streaks.recordRelapse(active.id, now.minusSeconds(60), "x".repeat(501))
        assertEquals(ErrorKind.Validation, (tooLong as Outcome.Failure).error.kind)
    }

    @Test
    fun `a relapse for a chapter that is not active is refused`() = runTest {
        world.reset(DemoScenario.Full)
        val completed = world.history.first().completedAttempts.first()
        val result = streaks.recordRelapse(completed.id, now.minusSeconds(60), null)

        assertEquals(ErrorKind.Conflict, (result as Outcome.Failure).error.kind)
    }

    @Test
    fun `profile edits are trimmed and blank names are rejected`() = runTest {
        world.reset(DemoScenario.Full)

        val updated = profiles.updateDisplayName("  Sam  ").getOrNull()!!
        assertEquals("Sam", updated.displayName)
        assertEquals("Sam", world.profile.first().displayName)

        val blank = profiles.updateDisplayName("   ")
        assertEquals(ErrorKind.Validation, (blank as Outcome.Failure).error.kind)

        val zoneChange = profiles.updateTimezone(ZoneId.of("Pacific/Auckland")).getOrNull()!!
        assertEquals("Pacific/Auckland", zoneChange.timezone)

        val completed = profiles.markOnboardingComplete("  Jordan  ").getOrNull()!!
        assertTrue(completed.onboardingCompleted)
        assertEquals("Jordan", completed.displayName)
    }

    @Test
    fun `rank previews place the demo chapter just past each threshold`() = runTest {
        MilestonePreview.entries.forEach { preview ->
            world.reset(DemoScenario.preview(preview))
            val history = streaks.getHistory().getOrNull()!!
            val rank = MilestoneEngine.currentRank(history, world.now())

            assertEquals(1, history.attempts.size)
            assertNotNull(history.activeAttempt)
            if (preview == MilestonePreview.NO_RANK) {
                assertNull(rank.definition)
                assertEquals("LEVEL_1", rank.nextMilestone?.id)
            } else {
                assertEquals(preview.milestoneId, rank.definition?.id)
            }
        }
    }

    @Test
    fun `demo rank unlocks are idempotent and scoped to known chapters`() = runTest {
        world.reset(DemoScenario.preview(MilestonePreview.LEVEL_5))
        val history = streaks.getHistory().getOrNull()!!
        val attemptId = history.activeAttempt!!.id
        val missing = MilestoneEngine.missingUnlocks(history, world.now())

        assertEquals(listOf("LEVEL_1", "LEVEL_2", "LEVEL_3", "LEVEL_4", "LEVEL_5"), missing.map { it.milestoneId })
        assertTrue(milestones.recordUnlocks(missing) is Outcome.Success)
        assertTrue(milestones.recordUnlocks(missing) is Outcome.Success)

        val stored = milestones.getUnlocks().getOrNull()!!
        assertEquals(5, stored.size)
        assertTrue(stored.all { it.attemptId == attemptId })
        assertEquals(5, stored.map { it.key }.toSet().size)

        milestones.recordUnlocks(
            listOf(MilestoneUnlock("", "missing-attempt", "LEVEL_1", now))
        )
        assertEquals(5, milestones.getUnlocks().getOrNull()!!.size)
    }

    @Test
    fun `demo auth never pretends cloud operations succeeded`() = runTest {
        world.reset(DemoScenario.Full)

        assertNotNull(auth.restoreSession())
        assertTrue(auth.isDemo)
        assertFalse(auth.isCloudConfigured)
        assertTrue(auth.signUp("a@b.com", "password1") is Outcome.Failure)
        assertTrue(auth.sendPasswordReset("a@b.com") is Outcome.Failure)
        assertTrue(auth.updatePassword("password1") is Outcome.Failure)
        assertTrue(auth.deleteAccount() is Outcome.Failure)
        assertTrue(auth.handleDeepLink("momentum://auth") is Outcome.Failure)
        assertTrue(auth.signOut() is Outcome.Success)
    }
}
