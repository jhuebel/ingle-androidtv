package io.github.jhuebel.seilf.data

import java.time.LocalDate

/** The sums behind the stats screen, kept apart from the screen so they can be tested. */
object StatsMath {
    class Day(val date: LocalDate, val minutes: Int, val today: Boolean)

    private fun seconds(days: Map<String, Double>, date: LocalDate) = days[date.toString()] ?: 0.0

    /** The last [count] days ending today, oldest first, in whole minutes (rounded). */
    fun week(days: Map<String, Double>, today: LocalDate, count: Int = 7): List<Day> =
        (count - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            Day(d, ((seconds(days, d) + 30) / 60).toInt(), back == 0)
        }

    /** Days in a row with listening, counting back from today (or from yesterday if nothing yet today). */
    fun streak(days: Map<String, Double>, today: LocalDate): Int {
        var d = if (seconds(days, today) > 0) today else today.minusDays(1)
        var n = 0
        while (seconds(days, d) > 0) { n++; d = d.minusDays(1) }
        return n
    }

    fun daysListened(days: Map<String, Double>): Int = days.values.count { it > 0 }

    /** "2 h 5 min", "45 min" or "0 min". */
    fun hoursAndMinutes(minutes: Int): String {
        val m = minutes.coerceAtLeast(0)
        return if (m >= 60) (m / 60).toString() + " h " + (m % 60) + " min" else "$m min"
    }

    /** The daily average over a week of minutes, rounded. */
    fun average(week: List<Day>): Int = (week.sumOf { it.minutes } + week.size / 2) / week.size.coerceAtLeast(1)
}
