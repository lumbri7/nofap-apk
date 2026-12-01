package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

object SupabaseErrorMapper {
    fun map(error: Throwable): AppError {
        val message = error.message.orEmpty()
        return when {
            error is HttpRequestException ||
                error is IOException ||
                error is HttpRequestTimeoutException ||
                message.contains("UnknownHost", ignoreCase = true) ||
                message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("timeout", ignoreCase = true) ->
                AppError(ErrorKind.Network, "Network unavailable. Your saved progress is still here.", error)

            error is UnauthorizedRestException || message.contains("JWT", ignoreCase = true) ->
                AppError.unauthorized()

            message.contains("one_active_streak") ||
                message.contains("duplicate key", ignoreCase = true) ||
                message.contains("23505") ->
                AppError.conflict("You already have an active streak. Refresh to continue it.")

            message.contains("not configured", ignoreCase = true) ->
                AppError.cloudNotConfigured()

            message.contains("future", ignoreCase = true) ||
                message.contains("before", ignoreCase = true) ||
                message.contains("invalid", ignoreCase = true) ->
                AppError.validation("That time isn’t valid for this entry. Please review and try again.")

            error is RestException -> AppError(
                ErrorKind.Unknown,
                "The cloud service couldn’t complete that request. Please try again.",
                error,
            )

            else -> AppError(ErrorKind.Unknown, "Something went wrong. Please try again.", error)
        }
    }
}
