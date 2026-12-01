package com.momentum.app.domain.usecase

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakTimeValidatorTest {

    private val now = Instant.parse("2026-06-15T12:00:00Z")

    @Test
    fun `a start in the future is rejected`() {
        val result = StreakTimeValidator.validateStart(now.plusSeconds(30), now)

        assertTrue(result is StreakTimeValidation.Invalid)
        assertEquals(
            StreakTimeError.FUTURE_START,
            (result as StreakTimeValidation.Invalid).error,
        )
    }

    @Test
    fun `a small clock skew allowance permits an honest just-now start`() {
        assertTrue(
            StreakTimeValidator.validateStart(now.plusSeconds(3), now) is StreakTimeValidation.Valid
        )
        assertTrue(
            StreakTimeValidator.validateStart(now.plusSeconds(6), now) is StreakTimeValidation.Invalid
        )
        assertTrue(
            StreakTimeValidator.validateStart(now.plusSeconds(3), now, allowClockSkew = false)
                is StreakTimeValidation.Invalid
        )
    }

    @Test
    fun `backdated starts are valid and never rewritten`() {
        val backdated = now.minusSeconds(60 * 60 * 24 * 120L)
        assertTrue(StreakTimeValidator.validateStart(backdated, now) is StreakTimeValidation.Valid)
    }

    @Test
    fun `a relapse before the chapter began is rejected`() {
        val start = now.minusSeconds(3_600)
        val result = StreakTimeValidator.validateRelapse(start, start.minusSeconds(1), now)

        assertEquals(
            StreakTimeError.RELAPSE_BEFORE_START,
            (result as StreakTimeValidation.Invalid).error,
        )
    }

    @Test
    fun `a relapse cannot be in the future`() {
        val start = now.minusSeconds(3_600)
        val result = StreakTimeValidator.validateRelapse(start, now.plusSeconds(12), now)

        assertEquals(
            StreakTimeError.FUTURE_RELAPSE,
            (result as StreakTimeValidation.Invalid).error,
        )
    }

    @Test
    fun `a relapse exactly at the start is valid`() {
        val start = now.minusSeconds(3_600)
        assertTrue(
            StreakTimeValidator.validateRelapse(start, start, now) is StreakTimeValidation.Valid
        )
    }

    @Test
    fun `notes longer than five hundred characters are rejected`() {
        val start = now.minusSeconds(3_600)
        val tooLong = "x".repeat(StreakTimeValidator.MAX_NOTE_LENGTH + 1)
        val result = StreakTimeValidator.validateRelapse(start, now.minusSeconds(60), now, tooLong)

        assertEquals(
            StreakTimeError.NOTE_TOO_LONG,
            (result as StreakTimeValidation.Invalid).error,
        )
        assertTrue(
            StreakTimeValidator.validateRelapse(
                start,
                now.minusSeconds(60),
                now,
                "x".repeat(StreakTimeValidator.MAX_NOTE_LENGTH),
            ) is StreakTimeValidation.Valid
        )
    }

    @Test
    fun `email and password validation is explicit`() {
        assertTrue(InputValidation.email("person@example.com") == null)
        assertTrue(InputValidation.email("not-an-email") != null)
        assertTrue(InputValidation.password("short1") != null)
        assertTrue(InputValidation.password("abcdefgh") != null)
        assertTrue(InputValidation.password("abcd1234") == null)
        assertTrue(InputValidation.confirmPassword("abcd1234", "different") != null)
    }
}
