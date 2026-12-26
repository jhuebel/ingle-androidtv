package io.github.jhuebel.ingle.data

import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.assertEquals

class StatsMathTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test fun weekIsSevenDaysOldestFirstWithMinutesRounded() {
        val w = StatsMath.week(mapOf("2026-12-26" to 90.0, "2026-12-20" to 29.0, "2026-12-25" to 3600.0), today)
        assertEquals(7, w.size)
        assertEquals(LocalDate.of(2026, 12, 20), w.first().date)
        assertEquals(0, w.first().minutes)          // 29 s rounds down to nothing
        assertEquals(60, w[5].minutes)
        assertEquals(2, w.last().minutes)           // 90 s rounds to 2 min
        assertEquals(true, w.last().today)
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        val days = mapOf("2026-12-26" to 10.0, "2026-12-25" to 10.0, "2026-12-24" to 10.0, "2026-12-22" to 10.0)
        assertEquals(3, StatsMath.streak(days, today))
        assertEquals(2, StatsMath.streak(mapOf("2026-12-25" to 5.0, "2026-12-24" to 5.0), today))   // nothing yet today
        assertEquals(0, StatsMath.streak(mapOf("2026-12-20" to 5.0), today))
    }

    @Test fun textAndCounts() {
        assertEquals("0 min", StatsMath.hoursAndMinutes(0))
        assertEquals("45 min", StatsMath.hoursAndMinutes(45))
        assertEquals("2 h 5 min", StatsMath.hoursAndMinutes(125))
        assertEquals(2, StatsMath.daysListened(mapOf("a" to 1.0, "b" to 0.0, "c" to 4.0)))
        assertEquals(10, StatsMath.average(StatsMath.week(mapOf("2026-12-26" to 4200.0), today)))
    }
}
