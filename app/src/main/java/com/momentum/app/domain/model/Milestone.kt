package com.momentum.app.domain.model

import java.time.Duration
import java.time.Instant

/** One completed milestone day is exactly 24 hours of elapsed streak time. */
const val MILESTONE_DAY_MILLIS: Long = 86_400_000L

/**
 * The ten rank emblems, in progression order. These identifiers are stable and are stored in
 * `public.milestone_unlocks`; never rename an existing id.
 */
enum class MilestoneIcon {
    SPROUT,
    FLAME,
    SHIELD,
    MOUNTAIN,
    STAR,
    CROWN,
    ACE,
    ACE_MASTER,
    ACE_DOMINATOR,
    CONQUEROR,
}

data class MilestoneDefinition(
    val id: String,
    val displayName: String,
    val requiredDays: Int,
    val description: String,
    val icon: MilestoneIcon,
    val order: Int,
    val accentArgb: Long,
    val secondaryArgb: Long,
) {
    val condition: String
        get() = when (requiredDays) {
            1 -> "Complete 1 day"
            else -> "Complete $requiredDays days"
        }

    /** The exact instant this rank is earned inside [attempt], independent of calendar dates. */
    fun unlockAt(attempt: StreakAttempt): Instant =
        attempt.startedAt.plusMillis(requiredDays.toLong() * MILESTONE_DAY_MILLIS)
}

data class MilestoneWin(
    val definition: MilestoneDefinition,
    val attemptId: String,
    val attemptStartedAt: Instant,
    val attemptTimezone: String,
    val unlockedAt: Instant,
    val isCurrentAttempt: Boolean,
) {
    val key: String
        get() = "$attemptId:${definition.id}"
}

data class MilestoneRecord(
    val definition: MilestoneDefinition,
    val wins: List<MilestoneWin>,
    val progress: Float,
    val remaining: Duration?,
    val nextUnlockAt: Instant?,
    val isCurrentRank: Boolean,
) {
    val isUnlocked: Boolean
        get() = wins.isNotEmpty()

    val isUnlockedInCurrentAttempt: Boolean
        get() = wins.any { it.isCurrentAttempt }

    val mostRecentWin: MilestoneWin?
        get() = wins.maxByOrNull { it.unlockedAt }

    val firstUnlockedAt: Instant?
        get() = wins.minOfOrNull { it.unlockedAt }
}

/**
 * The active chapter's live rank. [definition] is null before the first completed day, so the UI
 * never invents a LEVEL 0. [nextMilestone] is null only when CONQUEROR has been reached or when
 * there is no active chapter.
 */
data class CurrentRank(
    val definition: MilestoneDefinition?,
    val completedDays: Long,
    val nextMilestone: MilestoneDefinition?,
    val progress: Float,
    val remaining: Duration?,
    val nextUnlockAt: Instant?,
    val activeAttemptId: String?,
) {
    val isFinal: Boolean
        get() = definition != null && nextMilestone == null

    val hasActiveChapter: Boolean
        get() = activeAttemptId != null

    /** Whole days remaining until the next rank, rounded up for the UI. */
    val remainingWholeDays: Long
        get() = remaining?.let { duration ->
            (duration.toMillis() + MILESTONE_DAY_MILLIS - 1) / MILESTONE_DAY_MILLIS
        }?.coerceAtLeast(0L) ?: 0L
}

data class MilestoneEvaluation(
    val records: List<MilestoneRecord>,
    val currentRank: CurrentRank,
    val unseenWins: List<MilestoneWin> = emptyList(),
) {
    /** Distinct ranks ever earned across all chapters. */
    val unlockedCount: Int
        get() = records.count { it.isUnlocked }

    /** Ranks earned in the active chapter. */
    val currentChapterUnlockedCount: Int
        get() = records.count { it.isUnlockedInCurrentAttempt }
}

/**
 * Debug/demo-only preview states. Production progression never reads this enum; it exists so the
 * rank screens can be inspected at every threshold without manipulating real history.
 */
enum class MilestonePreview(
    val milestoneId: String?,
    val label: String,
) {
    NO_RANK(null, "No rank"),
    LEVEL_1("LEVEL_1", "LEVEL 1"),
    LEVEL_2("LEVEL_2", "LEVEL 2"),
    LEVEL_3("LEVEL_3", "LEVEL 3"),
    LEVEL_4("LEVEL_4", "LEVEL 4"),
    LEVEL_5("LEVEL_5", "LEVEL 5"),
    CROWN("CROWN", "CROWN"),
    ACE("ACE", "ACE"),
    ACE_MASTER("ACE_MASTER", "ACE MASTER"),
    ACE_DOMINATOR("ACE_DOMINATOR", "ACE DOMINATOR"),
    CONQUEROR("CONQUEROR", "CONQUEROR"),
    ;

    val requiredDays: Int?
        get() = milestoneId?.let { MilestoneCatalog.definition(it)?.requiredDays }
}

/** A persisted unlock row. The unique key is ([attemptId], [milestoneId]). */
data class MilestoneUnlock(
    val id: String,
    val attemptId: String,
    val milestoneId: String,
    val unlockedAt: Instant,
    val createdAt: Instant? = null,
) {
    val key: String
        get() = "$attemptId:$milestoneId"
}

object MilestoneCatalog {
    val all: List<MilestoneDefinition> = listOf(
        MilestoneDefinition(
            id = "LEVEL_1",
            displayName = "LEVEL 1",
            requiredDays = 1,
            description = "A sprout breaks through. The first completed day is proof that a beginning is possible.",
            icon = MilestoneIcon.SPROUT,
            order = 1,
            accentArgb = 0xFF55E6BD,
            secondaryArgb = 0xFF2E9E7E,
        ),
        MilestoneDefinition(
            id = "LEVEL_2",
            displayName = "LEVEL 2",
            requiredDays = 3,
            description = "The flame catches. Three completed days turn intention into a rhythm.",
            icon = MilestoneIcon.FLAME,
            order = 2,
            accentArgb = 0xFFFF9D5C,
            secondaryArgb = 0xFFE0562A,
        ),
        MilestoneDefinition(
            id = "LEVEL_3",
            displayName = "LEVEL 3",
            requiredDays = 7,
            description = "A shield forms. One full week of discipline begins to protect what you are building.",
            icon = MilestoneIcon.SHIELD,
            order = 3,
            accentArgb = 0xFF65C9F5,
            secondaryArgb = 0xFF2E6FD8,
        ),
        MilestoneDefinition(
            id = "LEVEL_4",
            displayName = "LEVEL 4",
            requiredDays = 15,
            description = "You are climbing. Fifteen completed days of steady ground sit beneath the summit.",
            icon = MilestoneIcon.MOUNTAIN,
            order = 4,
            accentArgb = 0xFFA78BFA,
            secondaryArgb = 0xFF6D4FD8,
        ),
        MilestoneDefinition(
            id = "LEVEL_5",
            displayName = "LEVEL 5",
            requiredDays = 21,
            description = "A star of your own. Twenty-one days of momentum, gathered one ordinary moment at a time.",
            icon = MilestoneIcon.STAR,
            order = 5,
            accentArgb = 0xFFF6C95C,
            secondaryArgb = 0xFFC58A1E,
        ),
        MilestoneDefinition(
            id = "CROWN",
            displayName = "CROWN",
            requiredDays = 30,
            description = "Thirty days. A crown is not perfection. It is a promise kept long enough to change you.",
            icon = MilestoneIcon.CROWN,
            order = 6,
            accentArgb = 0xFFFFD36E,
            secondaryArgb = 0xFFC9922E,
        ),
        MilestoneDefinition(
            id = "ACE",
            displayName = "ACE",
            requiredDays = 45,
            description = "Forty-five days. The ace is the quiet card that wins by showing up again.",
            icon = MilestoneIcon.ACE,
            order = 7,
            accentArgb = 0xFFC9CEE8,
            secondaryArgb = 0xFF8B7CF6,
        ),
        MilestoneDefinition(
            id = "ACE_MASTER",
            displayName = "ACE MASTER",
            requiredDays = 60,
            description = "Sixty days. Mastery is not intensity. It is returning, again and again.",
            icon = MilestoneIcon.ACE_MASTER,
            order = 8,
            accentArgb = 0xFF7FE7D8,
            secondaryArgb = 0xFFB9C7D6,
        ),
        MilestoneDefinition(
            id = "ACE_DOMINATOR",
            displayName = "ACE DOMINATOR",
            requiredDays = 120,
            description = "One hundred and twenty days. A force that no single hard day can undo.",
            icon = MilestoneIcon.ACE_DOMINATOR,
            order = 9,
            accentArgb = 0xFFF2A06B,
            secondaryArgb = 0xFFFF6B35,
        ),
        MilestoneDefinition(
            id = "CONQUEROR",
            displayName = "CONQUEROR",
            requiredDays = 365,
            description = "Three hundred and sixty-five days. The summit. A full year of choosing forward.",
            icon = MilestoneIcon.CONQUEROR,
            order = 10,
            accentArgb = 0xFFFFE08A,
            secondaryArgb = 0xFFD99A1F,
        ),
    )

    private val byId: Map<String, MilestoneDefinition> = all.associateBy { it.id }

    fun definition(id: String?): MilestoneDefinition? = id?.let(byId::get)

    fun forCompletedDays(completedDays: Long): MilestoneDefinition? =
        all.lastOrNull { it.requiredDays.toLong() <= completedDays }

    fun nextAfterCompletedDays(completedDays: Long): MilestoneDefinition? =
        all.firstOrNull { it.requiredDays.toLong() > completedDays }
}
