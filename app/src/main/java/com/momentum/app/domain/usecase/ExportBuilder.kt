package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.repository.ExportFormat
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportProfile(
    val displayName: String,
    val email: String?,
    val timezone: String,
    val createdAt: String?,
)

@Serializable
data class ExportAttempt(
    val id: String,
    val startedAt: String,
    val startTimezone: String,
    val endedAt: String?,
    val endReason: String?,
    val durationSeconds: Long,
)

@Serializable
data class ExportRelapse(
    val id: String,
    val attemptId: String,
    val occurredAt: String,
    val reportedAt: String,
    val note: String?,
)

@Serializable
data class MomentumExport(
    val app: String = "MOMENTUM",
    val exportedAt: String,
    val profile: ExportProfile?,
    val streakAttempts: List<ExportAttempt>,
    val relapseEvents: List<ExportRelapse>,
) {
    companion object {
        val json = Json {
            prettyPrint = true
            encodeDefaults = true
        }
    }
}

object ExportBuilder {
    private val iso = DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC)

    fun build(
        format: ExportFormat,
        profile: UserProfile?,
        history: StreakHistory,
        now: Instant,
    ): String = when (format) {
        ExportFormat.JSON -> buildJson(profile, history, now)
        ExportFormat.CSV -> buildCsv(profile, history, now)
    }

    fun fileName(format: ExportFormat, now: Instant): String {
        val date = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC).format(now)
        return "momentum-export-$date.${format.name.lowercase()}"
    }

    private fun buildJson(profile: UserProfile?, history: StreakHistory, now: Instant): String {
        val data = MomentumExport(
            exportedAt = iso.format(now),
            profile = profile?.let {
                ExportProfile(
                    displayName = it.displayName,
                    email = it.email,
                    timezone = it.timezone,
                    createdAt = it.createdAt?.let(iso::format),
                )
            },
            streakAttempts = history.attempts.map { attempt ->
                ExportAttempt(
                    id = attempt.id,
                    startedAt = iso.format(attempt.startedAt),
                    startTimezone = attempt.startTimezone,
                    endedAt = attempt.endedAt?.let(iso::format),
                    endReason = attempt.endReason?.name,
                    durationSeconds = attempt.duration(now).seconds,
                )
            },
            relapseEvents = history.relapseEvents.map { event ->
                ExportRelapse(
                    id = event.id,
                    attemptId = event.attemptId,
                    occurredAt = iso.format(event.occurredAt),
                    reportedAt = iso.format(event.reportedAt),
                    note = event.note,
                )
            },
        )
        return MomentumExport.json.encodeToString(data)
    }

    private fun buildCsv(profile: UserProfile?, history: StreakHistory, now: Instant): String = buildString {
        appendLine("# MOMENTUM personal data export")
        appendLine("# exported_at,\"${iso.format(now)}\"")
        appendLine("# display_name,\"${profile?.displayName?.escapeCsv().orEmpty()}\"")
        appendLine("# email,\"${profile?.email?.escapeCsv().orEmpty()}\"")
        appendLine("# timezone,\"${profile?.timezone?.escapeCsv().orEmpty()}\"")
        appendLine()
        appendLine("record_type,id,attempt_id,started_at,start_timezone,ended_at,end_reason,occurred_at,reported_at,duration_seconds,note")
        history.attempts.forEach { attempt ->
            appendLine(
                listOf(
                    "streak_attempt",
                    attempt.id,
                    "",
                    iso.format(attempt.startedAt),
                    attempt.startTimezone,
                    attempt.endedAt?.let(iso::format).orEmpty(),
                    attempt.endReason?.name.orEmpty(),
                    "",
                    "",
                    attempt.duration(now).seconds.toString(),
                    "",
                ).joinToCsv()
            )
        }
        history.relapseEvents.forEach { event ->
            appendLine(
                listOf(
                    "relapse_event",
                    event.id,
                    event.attemptId,
                    "",
                    "",
                    "",
                    "RELAPSE",
                    iso.format(event.occurredAt),
                    iso.format(event.reportedAt),
                    "",
                    event.note.orEmpty(),
                ).joinToCsv()
            )
        }
    }

    private fun String.escapeCsv(): String = replace("\"", "\"\"")
    private fun List<String>.joinToCsv(): String = joinToString(",") { "\"${it.escapeCsv()}\"" }
}
