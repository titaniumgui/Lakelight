package io.github.lakelight.future

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OutlookTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val now = today.toEpochDay()
    private val longAgo = now - 400

    private fun daysAgo(vararg ago: Int) = ago.map { now - it }

    private fun says(status: Outlook.Status, outlook: Outlook) = assertEquals(status, outlook.status)

    @Test fun nothingToGoOnYet() {
        says(Outlook.Status.NO_MILESTONES, outlook(emptyList(), 0, longAgo, null, today))
        says(Outlook.Status.TOO_NEW, outlook(daysAgo(0), 3, now - 5, null, today))
        says(Outlook.Status.NO_RECENT, outlook(daysAgo(100), 3, longAgo, null, today))
    }

    @Test fun estimateFollowsRecentPace() {
        // Two in eight weeks, three left: twelve weeks.
        assertEquals(12, outlook(daysAgo(3, 20), 5, longAgo, null, today).weeksLeft)
        // A young goal is judged over its own age, rounded up.
        assertEquals(2, outlook(daysAgo(1, 8), 3, now - 21, null, today).weeksLeft)
        // Old milestones count towards progress but not towards pace.
        assertEquals(8, outlook(daysAgo(200, 2), 3, longAgo, null, today).weeksLeft)
    }

    @Test fun comparesWithTheTargetDate() {
        says(Outlook.Status.ON_TRACK, outlook(daysAgo(3, 20), 3, longAgo, now + 28, today))
        says(Outlook.Status.LATE, outlook(daysAgo(3, 20), 3, longAgo, now + 27, today))
        says(Outlook.Status.OVERDUE, outlook(daysAgo(3), 3, longAgo, now - 1, today))
    }

    @Test fun finished() {
        val done = outlook(daysAgo(3, 20), 2, longAgo, now - 1, today)
        assertEquals(null, done.weeksLeft)
        assertEquals(1f, done.share)
        says(Outlook.Status.ALL_DONE, done)
    }
}
