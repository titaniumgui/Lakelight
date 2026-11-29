package io.github.lakelight.trophy

import io.github.lakelight.trophy.Trophy.*
import org.junit.Assert.assertEquals
import org.junit.Test

class TrophiesTest {
    private fun goal(
        milestones: Int = 0,
        reached: Int = 0,
        best: Int = 0,
        days: Set<Long> = emptySet(),
        voice: Boolean = false,
        hint: Boolean = false
    ) = GoalHistory(milestones, reached, best, days, voice, hint)

    private fun earned(vararg goals: GoalHistory) = Trophy.earned(goals.toList())

    @Test fun aFreshStartHasNone() = assertEquals(emptySet<Trophy>(), earned(goal()))

    @Test fun oneOfOneIsAFirstStepButNotHalfwayOrFinished() =
        assertEquals(setOf(FIRST_STEP), earned(goal(milestones = 1, reached = 1)))

    @Test fun finishingAGoal() =
        assertEquals(setOf(FIRST_STEP, HALFWAY, FINISHER), earned(goal(milestones = 3, reached = 3)))

    @Test fun milestonesAddUpAcrossGoals() =
        assertEquals(setOf(FIRST_STEP, COLLECTOR), earned(goal(10, 3), goal(10, 2)))

    @Test fun streakTrophies() =
        assertEquals(setOf(WARMING_UP, FIVE_WEEKS), earned(goal(best = 5)))

    @Test fun comebackNeedsMoreThanTwoWeeksAway() {
        assertEquals(emptySet<Trophy>(), earned(goal(days = setOf(100, 114))))
        assertEquals(setOf(COMEBACK), earned(goal(days = setOf(115, 100))))
    }

    @Test fun voiceAndHint() = assertEquals(setOf(OUT_LOUD, WISE_WORDS), earned(goal(voice = true, hint = true)))
}
