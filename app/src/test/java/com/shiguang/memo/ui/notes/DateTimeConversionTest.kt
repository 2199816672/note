package com.shiguang.memo.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** DatePicker 用的是 UTC 零点，稍有不慎选完日期就会差一天 */
class DateTimeConversionTest {

    private val shanghai = TimeZone.getTimeZone("Asia/Shanghai")
    private val newYork = TimeZone.getTimeZone("America/New_York")

    private fun localMidnight(zone: TimeZone, y: Int, m: Int, d: Int): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(y, m, d)
        }.timeInMillis

    @Test
    fun `local date survives the UTC round trip`() {
        val local = localMidnight(shanghai, 2026, Calendar.NOVEMBER, 15)
        val utc = localDateToUtc(local, shanghai)
        assertEquals(Triple(2026, Calendar.NOVEMBER, 15), utcToYmd(utc))
        assertEquals(local, utcToLocalDay(utc, shanghai))
    }

    @Test
    fun `round trip also works in a daylight saving time zone`() {
        val local = localMidnight(newYork, 2026, Calendar.JULY, 4)
        val utc = localDateToUtc(local, newYork)
        assertEquals(Triple(2026, Calendar.JULY, 4), utcToYmd(utc))
        assertEquals(local, utcToLocalDay(utc, newYork))
    }

    @Test
    fun `utcMidnightOf produces a real UTC midnight`() {
        val utc = utcMidnightOf(2026, Calendar.JANUARY, 1, shanghai)
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
        assertEquals(2026, c.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, c.get(Calendar.MONTH))
        assertEquals(1, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, c.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `upcoming days are consecutive and start today`() {
        val now = localMidnight(shanghai, 2026, Calendar.JANUARY, 30) + 13 * 3_600_000L
        val days = ReminderPresets.upcomingDays(now, 7, shanghai)
        assertEquals(7, days.size)
        assertEquals(ReminderPresets.midnight(now, shanghai), days.first())
        days.zipWithNext().forEach { (a, b) -> assertTrue(b > a) }
        val last = Calendar.getInstance(shanghai).apply { timeInMillis = days.last() }
        assertEquals(Calendar.FEBRUARY, last.get(Calendar.MONTH))
        assertEquals(5, last.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `combine keeps the chosen day and hour minute`() {
        val day = localMidnight(shanghai, 2026, Calendar.MAY, 20)
        val combined = ReminderPresets.combine(day, 23, 45, shanghai)
        val c = Calendar.getInstance(shanghai).apply { timeInMillis = combined }
        assertEquals(20, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(23, c.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, c.get(Calendar.MINUTE))
        assertEquals(0, c.get(Calendar.SECOND))
    }

    @Test
    fun `all quick presets are always in the future`() {
        listOf(
            localMidnight(shanghai, 2026, Calendar.JUNE, 15) + 8 * 3_600_000L,
            localMidnight(shanghai, 2026, Calendar.DECEMBER, 31) + 23 * 3_600_000L
        ).forEach { now ->
            val presets = ReminderPresets.all(now, shanghai)
            assertEquals(4, presets.size)
            presets.forEach { assertTrue("${it.label} -> ${it.at} <= $now", it.at > now) }
        }
    }
}
