package com.momentum.app.data.remote.supabase

import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ProfileDto(
    val id: String,
    @SerialName("display_name") val displayName: String,
    val timezone: String,
    @SerialName("onboarding_completed") val onboardingCompleted: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
internal data class StreakAttemptDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("started_at") val startedAt: String,
    @SerialName("start_timezone") val startTimezone: String,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("end_reason") val endReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
internal data class MilestoneUnlockDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("milestone_id") val milestoneId: String,
    @SerialName("unlocked_at") val unlockedAt: String,
    @SerialName("created_at") val createdAt: String? = null,
)

/**
 * Insert shape deliberately omits `id` and `user_id` so PostgreSQL defaults
 * (`gen_random_uuid()` and `auth.uid()`) remain authoritative.
 */
@Serializable
internal data class NewMilestoneUnlockDto(
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("milestone_id") val milestoneId: String,
    @SerialName("unlocked_at") val unlockedAt: String,
)

@Serializable
internal data class RelapseEventDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("occurred_at") val occurredAt: String,
    @SerialName("reported_at") val reportedAt: String,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

internal fun parseInstant(value: String): Instant =
    runCatching { Instant.parse(value) }
        .recoverCatching { OffsetDateTime.parse(value).toInstant() }
        .getOrThrow()
