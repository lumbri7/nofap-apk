package com.momentum.app.ui

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.momentum.app.core.design.LiveStreakTimer
import com.momentum.app.core.design.MomentumTheme
import com.momentum.app.core.time.TimeSource
import com.momentum.app.core.time.TimeSyncState
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.model.StreakHistory
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.feature.achievements.AchievementsScreen
import com.momentum.app.feature.app.AppPhase
import com.momentum.app.feature.app.AppUiState
import com.momentum.app.feature.home.HomeScreen
import com.momentum.app.feature.journey.JourneyScreen
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test

class MomentumScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-06-15T12:00:00Z")
    private val profile = UserProfile(
        id = "test-user",
        email = "sam@example.com",
        displayName = "Sam",
        timezone = "UTC",
        onboardingCompleted = true,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    private fun state(history: StreakHistory = StreakHistory()) = AppUiState(
        phase = AppPhase.READY,
        settings = AppSettings.Default,
        profile = profile,
        history = history,
        isDemo = false,
        cloudConfigured = false,
        timeSync = TimeSyncState(
            source = TimeSource.SERVER,
            lastSyncedAtMillis = now.toEpochMilli(),
            isSynchronized = true,
        ),
    )

    @Test
    fun emptyHomeOffersAnHonestBeginning() {
        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                HomeScreen(
                    state = state(),
                    now = now,
                    onRelapse = {},
                    onStartNew = {},
                    onOpenJourney = {},
                    onOpenAchievements = {},
                    onOpenProfile = {},
                )
            }
        }

        compose.onNodeWithTag("screen.home").assertExists()
        compose.onNodeWithText("Begin a new chapter").assertExists()
        compose.onNodeWithTag("home.start").assertExists()
        compose.onNodeWithText("No streak is running yet. Begin when you’re ready — not because a counter is shouting at you.")
            .assertExists()
    }

    @Test
    fun liveTimerRendersTimestampDerivedTime() {
        val start = now.minus(Duration.ofDays(2).plusHours(3).plusMinutes(4).plusSeconds(5))

        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                LiveStreakTimer(startedAt = start, now = now)
            }
        }

        compose.onNodeWithContentDescription("Current streak: 2 days, 03:04:05").assertExists()
        compose.onNodeWithText("2").assertExists()
        compose.onNodeWithText("days").assertExists()
        compose.onNodeWithText("03:04:05").assertExists()
    }

    @Test
    fun journeyShowsCalendarAndInsights() {
        val history = StreakHistory(
            attempts = listOf(
                StreakAttempt(
                    id = "active",
                    startedAt = now.minus(Duration.ofDays(5)),
                    startTimezone = "UTC",
                )
            )
        )

        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                JourneyScreen(
                    history = history,
                    now = now,
                    zone = ZoneId.of("UTC"),
                    onViewAchievements = {},
                )
            }
        }

        compose.onNodeWithTag("screen.journey").assertExists()
        compose.onNodeWithText("Journey").assertExists()
        compose.onNodeWithText("Insights").assertExists()
        compose.onNodeWithText("Current").assertExists()
        compose.onNodeWithText("Chapters").assertExists()
    }

    @Test
    fun achievementsShowTheCurrentRankAndTheTenRankProgression() {
        val history = StreakHistory(
            attempts = listOf(
                StreakAttempt(
                    id = "active",
                    startedAt = now.minus(Duration.ofDays(3)),
                    startTimezone = "UTC",
                )
            )
        )

        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                AchievementsScreen(
                    history = history,
                    now = now,
                    zone = ZoneId.of("UTC"),
                )
            }
        }

        compose.onNodeWithTag("screen.achievements").assertExists()
        compose.onNodeWithTag("achievements.summary").assertTextEquals("2 of 10")
        compose.onNodeWithTag("achievements.rank-name").assertTextEquals("LEVEL 2")
        compose.onNodeWithTag("screen.achievements")
            .performScrollToNode(hasTestTag("achievement.LEVEL_1"))
        compose.onNodeWithTag("achievement.LEVEL_1").assertExists()
        compose.onNodeWithTag("screen.achievements")
            .performScrollToNode(hasTestTag("achievement.CONQUEROR"))
        compose.onNodeWithTag("achievement.CONQUEROR").assertExists()
        compose.onNodeWithText("Daily").assertDoesNotExist()
        compose.onNodeWithText("Monthly").assertDoesNotExist()
    }

    @Test
    fun achievementsEmptyStateShowsHonestFirstRankProgress() {
        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                AchievementsScreen(
                    history = StreakHistory(),
                    now = now,
                    zone = ZoneId.of("UTC"),
                )
            }
        }

        compose.onNodeWithTag("achievements.empty").assertExists()
        compose.onNodeWithTag("achievements.summary").assertTextEquals("0 of 10")
        compose.onNodeWithTag("screen.achievements")
            .performScrollToNode(hasTestTag("achievement.LEVEL_1"))
        compose.onNodeWithTag("achievement.LEVEL_1").assertExists()
    }

    @Test
    fun achievementsDebugPreviewPanelIsOnlyShownWhenEnabled() {
        compose.setContent {
            MomentumTheme(AppSettings.Default) {
                AchievementsScreen(
                    history = StreakHistory(),
                    now = now,
                    zone = ZoneId.of("UTC"),
                    previewEnabled = true,
                )
            }
        }

        compose.onNodeWithTag("achievements.preview-panel").assertExists()
        compose.onNodeWithTag("achievement.preview.conqueror").assertExists()
    }
}
