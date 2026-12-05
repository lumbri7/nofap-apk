package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.Outcome
import com.momentum.app.domain.model.MilestoneUnlock
import com.momentum.app.domain.repository.MilestoneRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException

/**
 * Cloud-backed rank unlock history. Writes are insert-only and idempotent: the database enforces a
 * unique (attempt_id, milestone_id) pair, and the client never updates or deletes an unlock.
 */
class SupabaseMilestoneRepository(
    private val client: SupabaseClient?,
) : MilestoneRepository {

    override suspend fun getUnlocks(): Outcome<List<MilestoneUnlock>> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val rows = supabase.from(TABLE)
                .select {
                    filter { eq("user_id", userId) }
                    order("unlocked_at", Order.ASCENDING)
                }
                .decodeList<MilestoneUnlockDto>()
            Outcome.Success(rows.map { it.toDomain() })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    override suspend fun recordUnlocks(unlocks: List<MilestoneUnlock>): Outcome<Unit> {
        if (unlocks.isEmpty()) return Outcome.Success(Unit)
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        supabase.authenticatedUserId() ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val rows = unlocks
                .distinctBy { it.key }
                .map { unlock ->
                    NewMilestoneUnlockDto(
                        attemptId = unlock.attemptId,
                        milestoneId = unlock.milestoneId,
                        unlockedAt = unlock.unlockedAt.toString(),
                    )
                }
            supabase.from(TABLE).upsert(rows) {
                onConflict = "attempt_id,milestone_id"
                ignoreDuplicates = true
            }
            Outcome.Success(Unit)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    private fun MilestoneUnlockDto.toDomain(): MilestoneUnlock = MilestoneUnlock(
        id = id,
        attemptId = attemptId,
        milestoneId = milestoneId,
        unlockedAt = parseInstant(unlockedAt),
        createdAt = createdAt?.let { runCatching { parseInstant(it) }.getOrNull() },
    )

    private companion object {
        const val TABLE = "milestone_unlocks"
    }
}
