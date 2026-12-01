package com.momentum.app.domain.usecase

import java.time.Duration
import java.time.Instant

data class FieldValidation(
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
) {
    val hasErrors: Boolean
        get() = listOfNotNull(emailError, passwordError, confirmPasswordError).isNotEmpty()
}

object InputValidation {
    private val emailRegex = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun email(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "Enter your email address."
            !emailRegex.matches(trimmed) -> "Enter a valid email address."
            else -> null
        }
    }

    fun password(value: String): String? = when {
        value.length < 8 -> "Use at least 8 characters."
        value.none { it.isLetter() } || value.none { it.isDigit() } ->
            "Include at least one letter and one number."
        else -> null
    }

    fun confirmPassword(password: String, confirmation: String): String? = when {
        confirmation.isEmpty() -> "Confirm your password."
        password != confirmation -> "Passwords don’t match."
        else -> null
    }

    fun login(email: String, password: String): FieldValidation = FieldValidation(
        emailError = email(email),
        passwordError = if (password.isEmpty()) "Enter your password." else null,
    )

    fun signUp(email: String, password: String, confirmation: String): FieldValidation = FieldValidation(
        emailError = email(email),
        passwordError = password(password),
        confirmPasswordError = confirmPassword(password, confirmation),
    )
}

enum class StreakTimeError {
    FUTURE_START,
    FUTURE_RELAPSE,
    RELAPSE_BEFORE_START,
    NOTE_TOO_LONG,
}

sealed interface StreakTimeValidation {
    data object Valid : StreakTimeValidation
    data class Invalid(val error: StreakTimeError, val message: String) : StreakTimeValidation
}

object StreakTimeValidator {
    const val MAX_NOTE_LENGTH = 500
    private val allowedClockSkew = Duration.ofSeconds(5)

    fun validateStart(startedAt: Instant, trustedNow: Instant, allowClockSkew: Boolean = true): StreakTimeValidation {
        val limit = if (allowClockSkew) trustedNow.plus(allowedClockSkew) else trustedNow
        return if (startedAt.isAfter(limit)) {
            StreakTimeValidation.Invalid(
                StreakTimeError.FUTURE_START,
                "A streak can’t start in the future.",
            )
        } else {
            StreakTimeValidation.Valid
        }
    }

    fun validateRelapse(
        startedAt: Instant,
        occurredAt: Instant,
        trustedNow: Instant,
        note: String? = null,
    ): StreakTimeValidation {
        if (occurredAt.isBefore(startedAt)) {
            return StreakTimeValidation.Invalid(
                StreakTimeError.RELAPSE_BEFORE_START,
                "The relapse time can’t be before this streak began.",
            )
        }
        if (occurredAt.isAfter(trustedNow.plus(allowedClockSkew))) {
            return StreakTimeValidation.Invalid(
                StreakTimeError.FUTURE_RELAPSE,
                "The relapse time can’t be in the future.",
            )
        }
        if ((note?.length ?: 0) > MAX_NOTE_LENGTH) {
            return StreakTimeValidation.Invalid(
                StreakTimeError.NOTE_TOO_LONG,
                "Keep your note under $MAX_NOTE_LENGTH characters.",
            )
        }
        return StreakTimeValidation.Valid
    }
}
