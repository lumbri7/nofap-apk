package com.momentum.app.core.common

/**
 * A small result type used at repository and use-case boundaries. UI state always receives a
 * human-readable message, never a raw backend exception.
 */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>

    val isSuccess: Boolean
        get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.value

    fun <R> map(transform: (T) -> R): Outcome<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }
}

data class AppError(
    val kind: ErrorKind,
    val message: String,
    val cause: Throwable? = null,
) {
    companion object {
        fun cloudNotConfigured() = AppError(
            ErrorKind.Configuration,
            "Cloud sync isn’t configured yet. Add your Supabase project URL and publishable key, then rebuild.",
        )

        fun network() = AppError(
            ErrorKind.Network,
            "You appear to be offline. Your saved progress is still available.",
        )

        fun unauthorized() = AppError(
            ErrorKind.Unauthorized,
            "Your session has expired. Please sign in again.",
        )

        fun validation(message: String) = AppError(ErrorKind.Validation, message)

        fun conflict(message: String) = AppError(ErrorKind.Conflict, message)

        fun unknown(cause: Throwable? = null) = AppError(
            ErrorKind.Unknown,
            "Something went wrong. Please try again.",
            cause,
        )
    }
}

enum class ErrorKind {
    Configuration,
    Network,
    Unauthorized,
    Validation,
    Conflict,
    Unavailable,
    Unknown,
}

inline fun <T> runOutcomeCatching(block: () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (error: Throwable) {
    Outcome.Failure(AppError.unknown(error))
}

suspend inline fun <T> runSuspendOutcomeCatching(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (error: Throwable) {
    Outcome.Failure(AppError.unknown(error))
}
