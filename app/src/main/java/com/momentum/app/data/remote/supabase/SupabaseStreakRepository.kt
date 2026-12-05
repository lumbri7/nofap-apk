package com.momentum.app.data.remote.supabase

import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.ServerTimeRepository
import com.momentum.app.core.time.ServerTimeSample
import com.momentum.app.core.time.TimeSource
import com.momentum.app.data.local.LocalDataCache
import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.repository.StreakRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseStreakRepository(
    private val client: SupabaseClient?,
    private val cache: LocalDataCache,
) : StreakRepository {

    override suspend fun getHistory(): Outcome<StreakHistory> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val (attempts, relapses) = coroutineScope {
                val attemptsDeferred = async {
                    supabase.from("streak_attempts")
                        .select { filter { eq("user_id", userId) }; order("started_at", Order.DESCENDING) }
                        .decodeList<StreakAttemptDto>()
                }
                val relapsesDeferred = async {
                    supabase.from("relapse_events")
                        .select { filter { eq("user_id", userId) }; order("occurred_at", Order.DESCENDING) }
                        .decodeList<RelapseEventDto>()
                }
                attemptsDeferred.await() to relapsesDeferred.await()
            }
            val history = StreakHistory(
                attempts = attempts.map { it.toDomain() }.sortedByDescending { it.startedAt },
                relapseEvents = relapses.map { it.toDomain() }.sortedByDescending { it.occurredAt },
                isStale = false,
            )
            // The cache is a convenience only; a write failure must not hide a good cloud read.
            runCatching { cache.saveHistory(userId, history) }
            Outcome.Success(history)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            val mapped = SupabaseErrorMapper.map(error)
            val cached = cache.loadHistory(userId)
            if (cached != null && mapped.kind == ErrorKind.Network) {
                Outcome.Success(cached)
            } else {
                Outcome.Failure(mapped)
            }
        }
    }

    override suspend fun getActiveAttempt(): Outcome<StreakAttempt?> =
        getHistory().map { it.activeAttempt }

    override suspend fun startStreak(startedAt: Instant, timezone: ZoneId): Outcome<StreakAttempt> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val attempt = supabase.postgrest.rpc(
                function = "start_streak",
                parameters = buildJsonObject {
                    put("p_started_at", startedAt.toString())
                    put("p_timezone", timezone.id)
                },
            ).decodeSingle<StreakAttemptDto>().toDomain()

            runCatching {
                val previous = cache.loadHistory(userId) ?: StreakHistory()
                cache.saveHistory(
                    userId,
                    previous.copy(
                        attempts = (listOf(attempt) + previous.attempts.filter { it.id != attempt.id })
                            .sortedByDescending { it.startedAt },
                        isStale = false,
                    ),
                )
            }
            Outcome.Success(attempt)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    override suspend fun recordRelapse(
        attemptId: String,
        occurredAt: Instant,
        note: String?,
    ): Outcome<RelapseEvent> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        val userId = supabase.authenticatedUserId()
            ?: return Outcome.Failure(AppError.unauthorized())
        return try {
            val event = supabase.postgrest.rpc(
                function = "record_relapse",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_occurred_at", occurredAt.toString())
                    put("p_note", note?.trim()?.takeIf { it.isNotEmpty() })
                },
            ).decodeSingle<RelapseEventDto>().toDomain()

            runCatching {
                cache.loadHistory(userId)?.let { previous ->
                    cache.saveHistory(
                        userId,
                        previous.copy(
                            attempts = previous.attempts.map {
                                if (it.id == attemptId) {
                                    it.copy(endedAt = occurredAt, endReason = EndReason.RELAPSE)
                                } else {
                                    it
                                }
                            },
                            relapseEvents = (listOf(event) + previous.relapseEvents.filterNot { it.id == event.id })
                                .sortedByDescending { it.occurredAt },
                            isStale = false,
                        ),
                    )
                }
            }
            Outcome.Success(event)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    private fun StreakAttemptDto.toDomain(): StreakAttempt = StreakAttempt(
        id = id,
        startedAt = parseInstant(startedAt),
        startTimezone = startTimezone,
        endedAt = endedAt?.let(::parseInstant),
        endReason = endReason?.let { runCatching { EndReason.valueOf(it.uppercase()) }.getOrNull() },
        createdAt = createdAt?.let { runCatching { parseInstant(it) }.getOrNull() },
        updatedAt = updatedAt?.let { runCatching { parseInstant(it) }.getOrNull() },
    )

    private fun RelapseEventDto.toDomain(): RelapseEvent = RelapseEvent(
        id = id,
        attemptId = attemptId,
        occurredAt = parseInstant(occurredAt),
        reportedAt = parseInstant(reportedAt),
        note = note,
    )
}

class SupabaseServerTimeRepository(
    private val client: SupabaseClient?,
) : ServerTimeRepository {
    override suspend fun fetchServerTime(): Outcome<ServerTimeSample> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        return try {
            val raw = supabase.postgrest.rpc("get_server_time").decodeAs<String>()
            val epochMillis = parseInstant(raw).toEpochMilli()
            Outcome.Success(ServerTimeSample(serverEpochMillis = epochMillis, roundTripMillis = 0, source = TimeSource.SERVER))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }
}
