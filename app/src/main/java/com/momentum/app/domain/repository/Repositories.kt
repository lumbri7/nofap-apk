package com.momentum.app.domain.repository

import com.momentum.app.core.common.Outcome
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.AuthUser
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

data class SignUpResult(
    val user: AuthUser?,
    val requiresEmailConfirmation: Boolean,
)

interface AuthRepository {
    val isCloudConfigured: Boolean
    val isDemo: Boolean

    suspend fun restoreSession(): AuthUser?
    suspend fun signIn(email: String, password: String): Outcome<AuthUser>
    suspend fun signUp(email: String, password: String): Outcome<SignUpResult>
    suspend fun signOut(): Outcome<Unit>
    suspend fun sendPasswordReset(email: String): Outcome<Unit>
    suspend fun updatePassword(password: String): Outcome<Unit>
    suspend fun deleteAccount(): Outcome<Unit>
    suspend fun handleDeepLink(url: String): Outcome<Unit>
}

interface ProfileRepository {
    suspend fun getProfile(): Outcome<UserProfile>
    suspend fun updateDisplayName(name: String): Outcome<UserProfile>
    suspend fun updateTimezone(zoneId: ZoneId): Outcome<UserProfile>
    suspend fun markOnboardingComplete(displayName: String? = null): Outcome<UserProfile>
}

interface StreakRepository {
    suspend fun getHistory(): Outcome<StreakHistory>
    suspend fun getActiveAttempt(): Outcome<StreakAttempt?>
    suspend fun startStreak(startedAt: Instant, timezone: ZoneId): Outcome<StreakAttempt>
    suspend fun recordRelapse(
        attemptId: String,
        occurredAt: Instant,
        note: String?,
    ): Outcome<RelapseEvent>
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    val seenCelebrations: Flow<Set<String>>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    suspend fun markCelebrationSeen(key: String)
    suspend fun markCelebrationsSeen(keys: Set<String>)
}

/**
 * Persistent rank unlocks. Implementations must be idempotent for the same
 * (attemptId, milestoneId) pair and must never delete historical rows.
 */
interface MilestoneRepository {
    suspend fun getUnlocks(): Outcome<List<MilestoneUnlock>>
    suspend fun recordUnlocks(unlocks: List<MilestoneUnlock>): Outcome<Unit>
}

enum class ExportFormat {
    JSON,
    CSV,
}
