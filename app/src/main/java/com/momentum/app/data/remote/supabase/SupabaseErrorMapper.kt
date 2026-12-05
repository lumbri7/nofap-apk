package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

object SupabaseErrorMapper {
    fun map(error: Throwable): AppError {
        if (isNetworkFailure(error)) {
            return AppError(
                ErrorKind.Network,
                "Network unavailable. Your saved progress is still here.",
                error,
            )
        }
        return when (error) {
            is UnauthorizedRestException -> AppError.unauthorized()
            is AuthRestException -> mapAuthFailure(error.errorCode, error.message.orEmpty())
            is PostgrestRestException -> mapPostgrestFailure(error.code, error.message.orEmpty())
            is RestException -> mapFallback(error.message.orEmpty())
            else -> mapFallback(error.message.orEmpty())
        }
    }

    private fun isNetworkFailure(error: Throwable): Boolean {
        if (error is HttpRequestException ||
            error is IOException ||
            error is HttpRequestTimeoutException
        ) {
            return true
        }
        val message = error.message.orEmpty()
        return message.contains("UnknownHost", ignoreCase = true) ||
            message.contains("Unable to resolve host", ignoreCase = true) ||
            message.contains("timeout", ignoreCase = true) ||
            message.contains("failed to connect", ignoreCase = true)
    }

    /**
     * Auth errors carry a machine-readable code. Mapping those codes keeps unrelated failures
     * (wrong password, unconfirmed email, rate limits) from being reported as timestamp errors.
     */
    internal fun mapAuthFailure(code: AuthErrorCode?, message: String): AppError = when (code) {
        AuthErrorCode.InvalidCredentials -> AppError.validation("Email or password is incorrect.")
        AuthErrorCode.EmailNotConfirmed -> AppError.validation("Confirm your email address before signing in.")
        AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists ->
            AppError.validation("An account with this email already exists.")
        AuthErrorCode.WeakPassword -> AppError.validation("Choose a stronger password.")
        AuthErrorCode.SamePassword ->
            AppError.validation("Choose a password you haven’t used here before.")
        AuthErrorCode.OverRequestRateLimit,
        AuthErrorCode.OverEmailSendRateLimit,
        AuthErrorCode.OverSmsSendRateLimit,
        -> AppError(
            ErrorKind.Unavailable,
            "Too many attempts. Wait a moment and try again.",
        )
        AuthErrorCode.SessionNotFound,
        AuthErrorCode.SessionExpired,
        AuthErrorCode.RefreshTokenNotFound,
        AuthErrorCode.RefreshTokenAlreadyUsed,
        AuthErrorCode.BadJwt,
        AuthErrorCode.NoAuthorization,
        -> AppError.unauthorized()
        AuthErrorCode.SignupDisabled,
        AuthErrorCode.EmailProviderDisabled,
        AuthErrorCode.PhoneProviderDisabled,
        AuthErrorCode.ProviderDisabled,
        -> AppError(
            ErrorKind.Unavailable,
            "That sign-in method isn’t available right now.",
        )
        AuthErrorCode.EmailAddressInvalid, AuthErrorCode.ValidationFailed ->
            AppError.validation("Check your email address and password, then try again.")
        else -> {
            val lower = message.lowercase()
            when {
                lower.contains("session") &&
                    (lower.contains("expired") || lower.contains("not found")) ->
                    AppError.unauthorized()
                lower.contains("rate limit") || lower.contains("too many") ->
                    AppError(ErrorKind.Unavailable, "Too many attempts. Wait a moment and try again.")
                lower.contains("already registered") ||
                    lower.contains("already exists") ||
                    lower.contains("user already exists") ->
                    AppError.validation("An account with this email already exists.")
                lower.contains("invalid login") || lower.contains("invalid credentials") ->
                    AppError.validation("Email or password is incorrect.")
                else -> AppError(
                    ErrorKind.Unknown,
                    "The account service couldn’t complete that request. Please try again.",
                )
            }
        }
    }

    /**
     * PostgREST maps PostgreSQL error details into its own exception. Only safe, human-readable
     * messages leave this mapper; raw SQL text is never shown in the UI.
     */
    internal fun mapPostgrestFailure(code: String?, message: String): AppError {
        val lower = message.lowercase()
        return when {
            code == "42501" || lower.contains("not authenticated") -> AppError.unauthorized()
            lower.contains("one_active_streak") ||
                lower.contains("an active streak already exists") ->
                AppError.conflict("You already have an active streak. Refresh to continue it.")
            lower.contains("one_relapse") || lower.contains("relapse_events_attempt") ->
                AppError.conflict("This chapter already has a recorded reset. Refresh to see your journey.")
            lower.contains("already ended") ->
                AppError.conflict("This chapter has already ended. Refresh to see your journey.")
            code == "23505" ->
                AppError.conflict("That record already exists. Refresh and try again.")
            lower.contains("invalid timezone") ->
                AppError.validation("This device’s timezone isn’t supported. Choose another timezone and try again.")
            lower.contains("cannot start in the future") ||
                lower.contains("cannot occur in the future") ->
                AppError.validation("That time can’t be in the future.")
            lower.contains("before the chapter began") ->
                AppError.validation("The relapse time can’t be before this streak began.")
            lower.contains("a start time is required") ||
                lower.contains("an attempt and occurrence time are required") ->
                AppError.validation("Choose a valid time for this entry.")
            lower.contains("note is too long") ->
                AppError.validation("Keep your note under 500 characters.")
            lower.contains("streak attempt not found") ->
                AppError.conflict("That chapter no longer exists. Refresh and try again.")
            lower.contains("not configured") -> AppError.cloudNotConfigured()
            else -> AppError(
                ErrorKind.Unknown,
                "The cloud service couldn’t complete that request. Please try again.",
            )
        }
    }

    /**
     * Message-only fallback for exceptions produced outside the typed SDK hierarchy, or for
     * older SDK paths. Deliberately avoids matching generic words such as "invalid".
     */
    internal fun mapFallback(message: String): AppError {
        val lower = message.lowercase()
        return when {
            lower.contains("not configured") -> AppError.cloudNotConfigured()
            lower.contains("not authenticated") || lower.contains("jwt") -> AppError.unauthorized()
            lower.contains("one_active_streak") || lower.contains("an active streak already exists") ->
                AppError.conflict("You already have an active streak. Refresh to continue it.")
            lower.contains("already ended") ->
                AppError.conflict("This chapter has already ended. Refresh to see your journey.")
            lower.contains("invalid timezone") ->
                AppError.validation("This device’s timezone isn’t supported. Choose another timezone and try again.")
            lower.contains("cannot start in the future") ||
                lower.contains("cannot occur in the future") ->
                AppError.validation("That time can’t be in the future.")
            lower.contains("before the chapter began") ->
                AppError.validation("The relapse time can’t be before this streak began.")
            lower.contains("note is too long") ->
                AppError.validation("Keep your note under 500 characters.")
            lower.contains("streak attempt not found") ->
                AppError.conflict("That chapter no longer exists. Refresh and try again.")
            lower.contains("duplicate key") || lower.contains("23505") ->
                AppError.conflict("That record already exists. Refresh and try again.")
            else -> AppError(ErrorKind.Unknown, "Something went wrong. Please try again.")
        }
    }
}
