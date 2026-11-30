package io.github.lakelight.trophy

/** What one goal has achieved, as far as trophies care. */
data class GoalHistory(
    val milestones: Int,
    val reached: Int,
    val bestStreak: Int,
    /** Epoch days with a practice mark or a milestone reached. */
    val activeDays: Set<Long>,
    val hasVoice: Boolean,
    val hasHint: Boolean
)

private const val BREAK_DAYS = 14

/**
 * Trophies are worked out from the history rather than stored, so unticking a mistake also
 * takes back whatever it earned.
 */
enum class Trophy(private val test: (List<GoalHistory>) -> Boolean) {
    FIRST_STEP({ all -> all.sumOf { it.reached } >= 1 }),
    COLLECTOR({ all -> all.sumOf { it.reached } >= 5 }),
    TRAILBLAZER({ all -> all.sumOf { it.reached } >= 25 }),
    HALFWAY({ all ->
        all.any { it.milestones >= 2 && it.reached * 2 >= it.milestones }
    }),
    FINISHER({ all ->
        all.any { it.milestones >= 3 && it.reached == it.milestones }
    }),
    WARMING_UP({ all -> all.any { it.bestStreak >= 2 } }),
    FIVE_WEEKS({ all -> all.any { it.bestStreak >= 5 } }),
    UNSTOPPABLE({ all -> all.any { it.bestStreak >= 12 } }),
    COMEBACK({ all ->
        all.any { goal -> goal.activeDays.sorted().zipWithNext().any { (a, b) -> b - a > BREAK_DAYS } }
    }),
    OUT_LOUD({ all -> all.any { it.hasVoice } }),
    WISE_WORDS({ all -> all.any { it.hasHint } });

    companion object {
        fun earned(goals: List<GoalHistory>): Set<Trophy> = entries.filter { it.test(goals) }.toSet()
    }
}
