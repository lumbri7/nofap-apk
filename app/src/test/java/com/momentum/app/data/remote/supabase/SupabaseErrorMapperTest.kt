package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.ErrorKind
import io.github.jan.supabase.auth.exception.AuthErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseErrorMapperTest {

    @Test
    fun `invalid credentials map to an email or password message`() {
        val typed = SupabaseErrorMapper.mapAuthFailure(
            AuthErrorCode.InvalidCredentials,
            "Invalid login credentials",
        )
        val untyped = SupabaseErrorMapper.mapAuthFailure(null, "Invalid login credentials")

        assertEquals(ErrorKind.Validation, typed.kind)
        assertEquals("Email or password is incorrect.", typed.message)
        assertEquals(typed, untyped)
    }

    @Test
    fun `auth failures are not mistaken for timestamp validation errors`() {
        val confirmation = SupabaseErrorMapper.mapAuthFailure(
            AuthErrorCode.EmailNotConfirmed,
            "Email not confirmed",
        )
        val rateLimit = SupabaseErrorMapper.mapAuthFailure(
            AuthErrorCode.OverRequestRateLimit,
            "Request rate limit reached",
        )

        assertEquals(ErrorKind.Validation, confirmation.kind)
        assertEquals(ErrorKind.Unavailable, rateLimit.kind)
        assertFalse(confirmation.message.contains("time", ignoreCase = true))
    }

    @Test
    fun `an already ended chapter is not reported as an active-streak conflict`() {
        val error = SupabaseErrorMapper.mapPostgrestFailure(
            code = "23505",
            message = "this chapter has already ended",
        )

        assertEquals(ErrorKind.Conflict, error.kind)
        assertEquals("This chapter has already ended. Refresh to see your journey.", error.message)
    }

    @Test
    fun `duplicate active streak index maps to the active-streak conflict`() {
        val error = SupabaseErrorMapper.mapPostgrestFailure(
            code = "23505",
            message = "duplicate key value violates unique constraint \"one_active_streak_per_user\"",
        )

        assertEquals("You already have an active streak. Refresh to continue it.", error.message)
    }

    @Test
    fun `duplicate relapse index maps to the recorded-reset conflict`() {
        val error = SupabaseErrorMapper.mapPostgrestFailure(
            code = "23505",
            message = "duplicate key value violates unique constraint \"one_relapse_per_attempt\"",
        )

        assertEquals(
            "This chapter already has a recorded reset. Refresh to see your journey.",
            error.message,
        )
    }

    @Test
    fun `an unlabelled duplicate is reported generically instead of as an active streak`() {
        val error = SupabaseErrorMapper.mapPostgrestFailure(
            code = "23505",
            message = "duplicate key value violates unique constraint",
        )

        assertEquals(ErrorKind.Conflict, error.kind)
        assertFalse(error.message.contains("active streak", ignoreCase = true))
    }

    @Test
    fun `a generic invalid word is not mapped to a timestamp error`() {
        val error = SupabaseErrorMapper.mapFallback("invalid response from the server")

        assertEquals(ErrorKind.Unknown, error.kind)
        assertFalse(error.message.contains("time isn", ignoreCase = true))
    }

    @Test
    fun `specific server messages still map to their validation errors`() {
        val timezone = SupabaseErrorMapper.mapPostgrestFailure("22023", "invalid timezone")
        val future = SupabaseErrorMapper.mapPostgrestFailure(
            "22007",
            "a reset cannot occur in the future",
        )
        val unauthenticated = SupabaseErrorMapper.mapPostgrestFailure(
            "42501",
            "not authenticated",
        )

        assertEquals(ErrorKind.Validation, timezone.kind)
        assertEquals(ErrorKind.Validation, future.kind)
        assertEquals(ErrorKind.Unauthorized, unauthenticated.kind)
        assertTrue(timezone.message.contains("timezone"))
    }
}
