package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.repository.ProfileRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException

class SupabaseProfileRepository(
    private val client: SupabaseClient?,
    private val cache: com.momentum.app.data.local.LocalDataCache,
) : ProfileRepository {

    override suspend fun getProfile(): Outcome<UserProfile> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val existing = supabase.from("profiles")
                .select { filter { eq("id", userId) } }
                .decodeList<ProfileDto>()
                .firstOrNull()

            val dto = existing ?: createProfile(supabase, userId)
            val profile = dto.toDomain(email = supabase.auth.currentUserOrNull()?.email)
            runCatching { cache.saveProfile(userId, profile) }
            Outcome.Success(profile)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            val mapped = SupabaseErrorMapper.map(error)
            val cached = cache.loadProfile(userId)
            if (cached != null && mapped.kind == ErrorKind.Network) {
                Outcome.Success(cached)
            } else {
                Outcome.Failure(mapped)
            }
        }
    }

    override suspend fun updateDisplayName(name: String): Outcome<UserProfile> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return Outcome.Failure(AppError.validation("Enter a display name."))
        return patchProfile(displayName = trimmed.take(50))
    }

    override suspend fun updateTimezone(zoneId: ZoneId): Outcome<UserProfile> =
        patchProfile(timezone = zoneId.id)

    override suspend fun markOnboardingComplete(displayName: String?): Outcome<UserProfile> =
        patchProfile(
            onboardingCompleted = true,
            displayName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(50),
        )

    private suspend fun patchProfile(
        displayName: String? = null,
        timezone: String? = null,
        onboardingCompleted: Boolean? = null,
    ): Outcome<UserProfile> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            // Ensure a row exists (normally created by an auth trigger).
            var current = supabase.from("profiles")
                .select { filter { eq("id", userId) } }
                .decodeList<ProfileDto>()
                .firstOrNull()
            if (current == null) {
                current = createProfile(supabase, userId)
            }

            val resolvedName = displayName ?: current.displayName
            val resolvedZone = timezone ?: current.timezone
            val resolvedOnboarding = onboardingCompleted ?: current.onboardingCompleted

            val rows = supabase.from("profiles")
                .update({
                    set("display_name", resolvedName)
                    set("timezone", resolvedZone)
                    set("onboarding_completed", resolvedOnboarding)
                }) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeList<ProfileDto>()

            val profile = (rows.firstOrNull() ?: current.copy(
                displayName = resolvedName,
                timezone = resolvedZone,
                onboardingCompleted = resolvedOnboarding,
            )).toDomain(email = supabase.auth.currentUserOrNull()?.email)
            runCatching { cache.saveProfile(userId, profile) }
            Outcome.Success(profile)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    private suspend fun createProfile(supabase: SupabaseClient, userId: String): ProfileDto {
        val email = supabase.auth.currentUserOrNull()?.email
        val defaultName = email
            ?.substringBefore('@')
            ?.replace('.', ' ')
            ?.replaceFirstChar { it.titlecase() }
            ?.takeIf { it.isNotBlank() }
            ?: "Friend"
        val profile = ProfileDto(
            id = userId,
            displayName = defaultName,
            timezone = ZoneId.systemDefault().id,
            onboardingCompleted = false,
        )
        val created = supabase.from("profiles")
            .upsert(profile) {
                onConflict = "id"
                select()
            }
            .decodeList<ProfileDto>()
            .firstOrNull()
        return created ?: profile
    }

    private fun ProfileDto.toDomain(email: String?): UserProfile = UserProfile(
        id = id,
        email = email,
        displayName = displayName,
        timezone = timezone,
        onboardingCompleted = onboardingCompleted,
        createdAt = createdAt?.let { runCatching { parseInstant(it) }.getOrNull() } ?: Instant.now(),
    )
}
