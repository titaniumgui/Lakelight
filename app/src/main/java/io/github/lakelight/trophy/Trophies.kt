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
enum class Trophy(val title: String, val how: String, private val test: (List<GoalHistory>) -> Boolean) {
    FIRST_STEP("First step", "Reach your first milestone", { all -> all.sumOf { it.reached } >= 1 }),
    COLLECTOR("Collector", "Reach 5 milestones", { all -> all.sumOf { it.reached } >= 5 }),
    TRAILBLAZER("Trailblazer", "Reach 25 milestones", { all -> all.sumOf { it.reached } >= 25 }),
    HALFWAY("Halfway there", "Reach half of a goal's milestones", { all ->
        all.any { it.milestones >= 2 && it.reached * 2 >= it.milestones }
    }),
    FINISHER("Finisher", "Reach every milestone of a goal with 3 or more", { all ->
        all.any { it.milestones >= 3 && it.reached == it.milestones }
    }),
    WARMING_UP("Warming up", "Keep a streak for 2 weeks", { all -> all.any { it.bestStreak >= 2 } }),
    FIVE_WEEKS("Five week flame", "Keep a streak for 5 weeks", { all -> all.any { it.bestStreak >= 5 } }),
    UNSTOPPABLE("Unstoppable", "Keep a streak for 12 weeks", { all -> all.any { it.bestStreak >= 12 } }),
    COMEBACK("Comeback", "Return to a goal after two weeks away", { all ->
        all.any { goal -> goal.activeDays.sorted().zipWithNext().any { (a, b) -> b - a > BREAK_DAYS } }
    }),
    OUT_LOUD("Out loud", "Save something by voice", { all -> all.any { it.hasVoice } }),
    WISE_WORDS("Wise words", "Leave yourself a hint", { all -> all.any { it.hasHint } });

    companion object {
        fun earned(goals: List<GoalHistory>): Set<Trophy> = entries.filter { it.test(goals) }.toSet()
    }
}
