package io.github.lakelight.streak

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    // A Wednesday, so the running week is only partly over.
    private val today = LocalDate.of(2026, 12, 2)
    private val thisMonday = Streaks.monday(today)

    /** [count] practice days in the week [ago] weeks back. */
    private fun week(ago: Int, count: Int = 3) = (0 until count).map { thisMonday - 7L * ago + it }

    private fun streak(
        days: List<Long> = emptyList(),
        milestones: List<Long> = emptyList(),
        targets: List<Target> = emptyList(),
        target: Int = 3
    ) = Streaks.of(days.toSet(), milestones, targets, target, today)

    private fun weeks(vararg ago: Int) = ago.flatMap { week(it) }

    @Test fun nothingYet() = assertEquals(Streak(0, 0, 0, false), streak())

    @Test fun unfinishedWeekDoesNotBreakTheRun() =
        assertEquals(Streak(2, 2, 0, false), streak(weeks(2, 1) + week(0, 1)))

    @Test fun finishedWeekCountsStraightAway() =
        assertEquals(Streak(2, 2, 0, true), streak(weeks(1, 0)))

    @Test fun tooFewDaysBreaksTheRun() =
        assertEquals(Streak(1, 2, 0, false), streak(weeks(4, 3) + week(2, 2) + week(1)))

    @Test fun aMilestoneCountsTheWeek() =
        assertEquals(Streak(2, 2, 0, false), streak(week(2), milestones = listOf(thisMonday - 5)))

    @Test fun fourthWeekEarnsAFreezeThatCoversAMiss() =
        assertEquals(Streak(5, 5, 0, false), streak(weeks(6, 5, 4, 3, 1)))

    @Test fun secondMissWithoutAFreezeResets() =
        assertEquals(Streak(0, 4, 0, false), streak(weeks(6, 5, 4, 3)))

    @Test fun freezesStopAtTwo() =
        assertEquals(2, streak((1..13).flatMap { week(it) }).freezes)

    @Test fun raisingTheTargetLeavesPastWeeksAlone() {
        val targets = listOf(Target(0, 3), Target(thisMonday, 5))
        assertEquals(Streak(2, 2, 0, false), streak(weeks(2, 1) + week(0, 4), targets = targets, target = 5))
    }
}
