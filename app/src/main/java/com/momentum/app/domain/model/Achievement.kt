package com.momentum.app.domain.model

import java.time.Duration
import java.time.Instant

enum class AchievementCategory(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
}

/**
 * Achievement definitions are intentionally data-only. Visuals are derived from [artSeed] so the
 * domain layer never depends on Compose.
 */
data class AchievementDefinition(
    val id: String,
    val name: String,
    val description: String,
    val condition: String,
    val category: AchievementCategory,
    val threshold: Int,
    val artSeed: Int,
) {
    /**
     * Daily milestones are completed 24-hour periods. Monthly and yearly milestones are calendar
     * anniversaries evaluated in the attempt's original timezone.
     */
    fun unlockInstant(attempt: StreakAttempt): Instant = when (category) {
        AchievementCategory.DAILY -> attempt.startedAt.plus(Duration.ofDays(threshold.toLong()))
        AchievementCategory.MONTHLY -> attempt.startedAt
            .atZone(attempt.startZone)
            .plusMonths(threshold.toLong())
            .toInstant()
        AchievementCategory.YEARLY -> attempt.startedAt
            .atZone(attempt.startZone)
            .plusYears(threshold.toLong())
            .toInstant()
    }
}

data class AchievementWin(
    val attemptId: String,
    val attemptStartedAt: Instant,
    val unlockedAt: Instant,
    val attemptTimezone: String,
)

data class AchievementRecord(
    val definition: AchievementDefinition,
    val wins: List<AchievementWin>,
    val progress: Float,
    val remaining: Duration?,
    val progressAttemptId: String?,
) {
    val isUnlocked: Boolean
        get() = wins.isNotEmpty()

    val mostRecentWin: AchievementWin?
        get() = wins.maxByOrNull { it.unlockedAt }
}

object AchievementCatalog {
    private var allCount = 0

    val daily = listOf(
        definition("day_1", "First Light", "The first day is a declaration. You showed up.", "Reach 1 completed day", AchievementCategory.DAILY, 1),
        definition("day_2", "Kindling", "A rhythm begins to form.", "Reach 2 completed days", AchievementCategory.DAILY, 2),
        definition("day_3", "Steady Ground", "Three days of choosing yourself.", "Reach 3 completed days", AchievementCategory.DAILY, 3),
        definition("day_7", "One Clear Week", "Seven sunrises, one direction.", "Reach 7 completed days", AchievementCategory.DAILY, 7),
        definition("day_10", "Deepening", "The ordinary days are building something.", "Reach 10 completed days", AchievementCategory.DAILY, 10),
        definition("day_14", "Twofold", "Two weeks of quiet strength.", "Reach 14 completed days", AchievementCategory.DAILY, 14),
        definition("day_21", "The Current", "Momentum is no longer an idea. It is your pattern.", "Reach 21 completed days", AchievementCategory.DAILY, 21),
        definition("day_30", "Thirty Mornings", "A month of moments, gathered one by one.", "Reach 30 completed days", AchievementCategory.DAILY, 30),
    )

    val monthly = listOf(
        definition("month_1", "New Moon", "One calendar month, marked by your own rhythm.", "Reach 1 calendar month", AchievementCategory.MONTHLY, 1),
        definition("month_2", "Two Moons", "The distance between who you were and who you are.", "Reach 2 calendar months", AchievementCategory.MONTHLY, 2),
        definition("month_3", "Season Shift", "A full season of choosing forward.", "Reach 3 calendar months", AchievementCategory.MONTHLY, 3),
        definition("month_4", "Fourfold", "Four months of steady intention.", "Reach 4 calendar months", AchievementCategory.MONTHLY, 4),
        definition("month_6", "Half a Year", "A half-year of accumulated moments.", "Reach 6 calendar months", AchievementCategory.MONTHLY, 6),
        definition("month_9", "High Tide", "Nine months of returning to yourself.", "Reach 9 calendar months", AchievementCategory.MONTHLY, 9),
        definition("month_11", "Almost Orbit", "The year is nearly complete.", "Reach 11 calendar months", AchievementCategory.MONTHLY, 11),
        definition("month_12", "Full Circle", "One complete orbit. A new chapter begins.", "Reach 12 calendar months", AchievementCategory.MONTHLY, 12),
    )

    val yearly = listOf(
        definition("year_1", "Year of Momentum", "A full year of one moment at a time.", "Reach 1 calendar year", AchievementCategory.YEARLY, 1),
        definition("year_2", "Enduring", "Two years. Not perfection — persistence.", "Reach 2 calendar years", AchievementCategory.YEARLY, 2),
        definition("year_3", "Legacy", "Three years of a life you chose to build.", "Reach 3 calendar years", AchievementCategory.YEARLY, 3),
    )

    val all: List<AchievementDefinition> = daily + monthly + yearly

    fun byId(id: String): AchievementDefinition? = all.firstOrNull { it.id == id }

    fun inCategory(category: AchievementCategory): List<AchievementDefinition> = when (category) {
        AchievementCategory.DAILY -> daily
        AchievementCategory.MONTHLY -> monthly
        AchievementCategory.YEARLY -> yearly
    }

    private fun definition(
        id: String,
        name: String,
        description: String,
        condition: String,
        category: AchievementCategory,
        threshold: Int,
    ) = AchievementDefinition(
        id = id,
        name = name,
        description = description,
        condition = condition,
        category = category,
        threshold = threshold,
        artSeed = allCount++,
    )
}
