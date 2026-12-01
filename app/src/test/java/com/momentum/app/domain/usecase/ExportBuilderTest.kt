package com.momentum.app.domain.usecase

import com.momentum.app.domain.model.EndReason
import com.momentum.app.domain.model.RelapseEvent
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.domain.repository.ExportFormat
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportBuilderTest {

    private val now = Instant.parse("2026-05-20T12:34:56Z")
    private val profile = UserProfile(
        id = "user",
        email = "person@example.com",
        displayName = "Sam \"S\" Morgan",
        timezone = "Europe/London",
        onboardingCompleted = true,
        createdAt = Instant.parse("2025-01-01T00:00:00Z"),
    )
    private val attempt = StreakAttempt(
        id = "attempt-1",
        startedAt = Instant.parse("2026-05-01T08:00:00Z"),
        startTimezone = "Europe/London",
        endedAt = Instant.parse("2026-05-10T09:00:00Z"),
        endReason = EndReason.RELAPSE,
    )
    private val relapse = RelapseEvent(
        id = "relapse-1",
        attemptId = "attempt-1",
        occurredAt = Instant.parse("2026-05-10T09:00:00Z"),
        reportedAt = Instant.parse("2026-05-10T09:01:00Z"),
        note = "A, \"quoted\" note",
    )
    private val history = StreakHistory(listOf(attempt), listOf(relapse))

    @Test
    fun `json export is complete valid and includes durations`() {
        val output = ExportBuilder.build(ExportFormat.JSON, profile, history, now)
        val root = Json.parseToJsonElement(output).jsonObject

        assertEquals("MOMENTUM", root.getValue("app").jsonPrimitive.content)
        assertEquals("2026-05-20T12:34:56Z", root.getValue("exportedAt").jsonPrimitive.content)
        assertEquals(
            "Sam \"S\" Morgan",
            root.getValue("profile").jsonObject.getValue("displayName").jsonPrimitive.content,
        )
        val attempts = root.getValue("streakAttempts").jsonArray
        assertEquals(1, attempts.size)
        assertEquals("Europe/London", attempts[0].jsonObject.getValue("startTimezone").jsonPrimitive.content)
        assertEquals(781_200L, attempts[0].jsonObject.getValue("durationSeconds").jsonPrimitive.content.toLong())
        val relapses = root.getValue("relapseEvents").jsonArray
        assertEquals("A, \"quoted\" note", relapses[0].jsonObject.getValue("note").jsonPrimitive.content)
    }

    @Test
    fun `csv export quotes commas quotes and notes`() {
        val output = ExportBuilder.build(ExportFormat.CSV, profile, history, now)

        assertTrue(output.startsWith("# MOMENTUM personal data export"))
        assertTrue(output.contains("\"Sam \"\"S\"\" Morgan\""))
        assertTrue(output.contains("\"streak_attempt\""))
        assertTrue(output.contains("\"relapse_event\""))
        assertTrue(output.contains("\"A, \"\"quoted\"\" note\""))
        assertTrue(output.contains("\"781200\""))
    }

    @Test
    fun `file names are date stamped and use the expected extension`() {
        assertEquals("momentum-export-2026-05-20.json", ExportBuilder.fileName(ExportFormat.JSON, now))
        assertEquals("momentum-export-2026-05-20.csv", ExportBuilder.fileName(ExportFormat.CSV, now))
    }
}
