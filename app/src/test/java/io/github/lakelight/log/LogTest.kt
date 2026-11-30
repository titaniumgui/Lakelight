package io.github.lakelight.log

import io.github.lakelight.data.LogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LogTest {
    private val today = LocalDate.of(2026, 12, 2)

    private fun entry(day: LocalDate, activity: String, amount: Int, unit: String = "minutes") =
        LogEntry(goalId = 1, epochDay = day.toEpochDay(), activity = activity, amount = amount, unit = unit)

    private val log = listOf(
        entry(today, "Speaking", 20),
        entry(today.minusDays(1), "Speaking", 10),
        entry(today.minusDays(2), "Reading", 5, "pages"),
        entry(today.minusDays(3), "Chat", 0),
        entry(today.minusMonths(1), "Speaking", 60)
    )

    @Test fun periodsCoverWholeWeeksMonthsAndYears() {
        assertEquals(LocalDate.of(2026, 11, 30) to LocalDate.of(2026, 12, 6), range(Period.WEEK, 0, today))
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2026, 11, 30), range(Period.MONTH, -1, today))
        assertEquals(LocalDate.of(2025, 1, 1) to LocalDate.of(2025, 12, 31), range(Period.YEAR, -1, today))
    }

    @Test fun totalsNeverMixUnits() {
        val week = log.within(range(Period.WEEK, 0, today))
        assertEquals(30L, week.total("minutes"))
        assertEquals(5L, week.total("pages"))
        assertEquals(3L, week.total(ENTRIES))
        assertEquals(listOf("minutes", "pages", ENTRIES), log.units())
    }

    @Test fun slicesAreLargestFirstWithTheRestGathered() {
        val many = (1..6).map { entry(today, "a$it", it) }
        assertEquals(
            listOf(Slice("a6", 6), Slice("a5", 5), Slice("a4", 4), Slice("a3", 3), Slice(OTHER, 3)),
            many.slices("minutes") { it.activity }
        )
        assertEquals(listOf(Slice("Speaking", 90)), log.slices("minutes") { it.activity })
    }

    @Test fun barsPerDayOrPerMonth() {
        val week = log.bars("minutes", Period.WEEK, range(Period.WEEK, 0, today))
        assertEquals(listOf(0L, 10L, 20L, 0L, 0L, 0L, 0L), week.map { it.second })
        val year = log.bars("minutes", Period.YEAR, range(Period.YEAR, 0, today))
        assertEquals(12, year.size)
        // November holds the 60 minutes, December the 10 and 20.
        assertEquals(listOf(60L, 30L), year.takeLast(2).map { it.second })
    }

    @Test fun amountsAreFoundInArabicWithEitherKindOfDigit() {
        assertEquals(20 to "minutes", SpokenAmount.find("تحدثت 20 دقيقة مع ناطق باللغة"))
        assertEquals(15 to "minutes", SpokenAmount.find("قرأت ١٥ دقيقة"))
        assertEquals(30 to "minutes", SpokenAmount.find("تدربت نصف ساعة"))
        assertEquals(3 to "pages", SpokenAmount.find("رسمت 3 صفحات"))
    }

    @Test fun amountsAreFoundInEnglishAndGerman() {
        assertEquals(20 to "minutes", SpokenAmount.find("I spoke for 20 minutes with a native speaker"))
        assertEquals(90 to "minutes", SpokenAmount.find("one hour and 30 minutes of drawing"))
        assertEquals(30 to "minutes", SpokenAmount.find("Practised for half an hour"))
        assertEquals(15 to "minutes", SpokenAmount.find("Ich habe fünfzehn Minuten gesprochen"))
        assertEquals(60 to "minutes", SpokenAmount.find("Eine Stunde gelernt"))
        assertEquals(12 to "words", SpokenAmount.find("Heute 12 neue Vokabeln, nein: 12 Vokabeln"))
        assertEquals(3 to "pages", SpokenAmount.find("Read 3 pages"))
    }

    @Test fun sentencesWithoutAnAmountGiveNothing() {
        assertNull(SpokenAmount.find("I had a lovely chat"))
        assertNull(SpokenAmount.find("Chapter 4 was hard"))
        assertNull(SpokenAmount.find("In 2026 I will manage it"))
    }
}
