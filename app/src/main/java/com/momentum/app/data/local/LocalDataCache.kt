package com.momentum.app.data.local

import android.content.Context
import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * An app-private, per-user cache so the live streak and history remain available when the device
 * is offline. Authentication tokens are stored separately in EncryptedSessionManager.
 */
class LocalDataCache(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun saveHistory(userId: String, history: StreakHistory) {
        val cached = CachedHistory(
            attempts = history.attempts.map {
                CachedAttempt(
                    id = it.id,
                    startedAt = it.startedAt.toString(),
                    startTimezone = it.startTimezone,
                    endedAt = it.endedAt?.toString(),
                    endReason = it.endReason?.name,
                    createdAt = it.createdAt?.toString(),
                    updatedAt = it.updatedAt?.toString(),
                )
            },
            relapses = history.relapseEvents.map {
                CachedRelapse(
                    id = it.id,
                    attemptId = it.attemptId,
                    occurredAt = it.occurredAt.toString(),
                    reportedAt = it.reportedAt.toString(),
                    note = it.note,
                )
            },
        )
        preferences.edit().putString(historyKey(userId), json.encodeToString(CachedHistory.serializer(), cached)).apply()
    }

    fun loadHistory(userId: String): StreakHistory? = runCatching {
        val value = preferences.getString(historyKey(userId), null) ?: return null
        val cached = json.decodeFromString(CachedHistory.serializer(), value)
        StreakHistory(
            attempts = cached.attempts.map {
                StreakAttempt(
                    id = it.id,
                    startedAt = Instant.parse(it.startedAt),
                    startTimezone = it.startTimezone,
                    endedAt = it.endedAt?.let(Instant::parse),
                    endReason = it.endReason?.let { reason -> runCatching { EndReason.valueOf(reason) }.getOrNull() },
                    createdAt = it.createdAt?.let(Instant::parse),
                    updatedAt = it.updatedAt?.let(Instant::parse),
                )
            },
            relapseEvents = cached.relapses.map {
                RelapseEvent(
                    id = it.id,
                    attemptId = it.attemptId,
                    occurredAt = Instant.parse(it.occurredAt),
                    reportedAt = Instant.parse(it.reportedAt),
                    note = it.note,
                )
            },
            isStale = true,
        )
    }.getOrNull()

    fun saveProfile(userId: String, profile: UserProfile) {
        val cached = CachedProfile(
            id = profile.id,
            email = profile.email,
            displayName = profile.displayName,
            timezone = profile.timezone,
            onboardingCompleted = profile.onboardingCompleted,
            createdAt = profile.createdAt?.toString(),
        )
        preferences.edit().putString(profileKey(userId), json.encodeToString(CachedProfile.serializer(), cached)).apply()
    }

    fun loadProfile(userId: String): UserProfile? = runCatching {
        val value = preferences.getString(profileKey(userId), null) ?: return null
        val cached = json.decodeFromString(CachedProfile.serializer(), value)
        UserProfile(
            id = cached.id,
            email = cached.email,
            displayName = cached.displayName,
            timezone = cached.timezone,
            onboardingCompleted = cached.onboardingCompleted,
            createdAt = cached.createdAt?.let(Instant::parse),
        )
    }.getOrNull()

    fun clear(userId: String) {
        preferences.edit()
            .remove(historyKey(userId))
            .remove(profileKey(userId))
            .apply()
    }

    private fun historyKey(userId: String) = "history_$userId"
    private fun profileKey(userId: String) = "profile_$userId"

    @Serializable
    private data class CachedHistory(
        val attempts: List<CachedAttempt> = emptyList(),
        val relapses: List<CachedRelapse> = emptyList(),
    )

    @Serializable
    private data class CachedAttempt(
        val id: String,
        val startedAt: String,
        val startTimezone: String,
        val endedAt: String? = null,
        val endReason: String? = null,
        val createdAt: String? = null,
        val updatedAt: String? = null,
    )

    @Serializable
    private data class CachedRelapse(
        val id: String,
        val attemptId: String,
        val occurredAt: String,
        val reportedAt: String,
        val note: String? = null,
    )

    @Serializable
    private data class CachedProfile(
        val id: String,
        val email: String? = null,
        val displayName: String,
        val timezone: String,
        val onboardingCompleted: Boolean,
        val createdAt: String? = null,
    )

    private companion object {
        const val PREFERENCES_NAME = "momentum_offline_cache"
    }
}
