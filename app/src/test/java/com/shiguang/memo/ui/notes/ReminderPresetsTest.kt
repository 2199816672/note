package com.shiguang.memo.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderPresetsTest {

    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis

    private fun parts(millis: Long): List<Int> {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return listOf(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)
        )
    }

    @Test
    fun oneHourPresetIsExactlySixtyMinutesLater() {
        val now = at(2026, Calendar.JUNE, 15, 10, 37)
        val preset = ReminderPresets.inOneHour(now, zone)
        assertEquals(60 * 60 * 1000L, preset - now)
        assertEquals(listOf(2026, Calendar.JUNE, 15, 11, 37), parts(preset))
    }

    @Test
    fun oneHourPresetRollsOverMidnight() {
        val now = at(2026, Calendar.JUNE, 15, 23, 45)
        val preset = ReminderPresets.inOneHour(now, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 16, 0, 45), parts(preset))
    }

    @Test
    fun tonightPresetUsesTodayWhenStillAhead() {
        val now = at(2026, Calendar.JUNE, 15, 10)
        assertEquals(
            listOf(2026, Calendar.JUNE, 15, 20, 0),
            parts(ReminderPresets.tonightAt(now, 20, zone))
        )
    }

    @Test
    fun tonightPresetRollsToTomorrowWhenAlreadyPast() {
        val now = at(2026, Calendar.JUNE, 15, 21, 30)
        assertEquals(
            listOf(2026, Calendar.JUNE, 16, 20, 0),
            parts(ReminderPresets.tonightAt(now, 20, zone))
        )
    }

    @Test
    fun tomorrowMorningPresetCrossesMonthBoundary() {
        val now = at(2026, Calendar.JUNE, 30, 23)
        assertEquals(
            listOf(2026, Calendar.JULY, 1, 9, 0),
            parts(ReminderPresets.at(now, 1, 9, 0, zone))
        )
    }

    @Test
    fun nextMondayPresetSkipsToFollowingWeekWhenTodayIsMonday() {
        val monday = at(2026, Calendar.JUNE, 15, 10)
        val preset = ReminderPresets.nextWeekday(monday, Calendar.MONDAY, 9, 0, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 22, 9, 0), parts(preset))
        assertEquals(7, (preset - at(2026, Calendar.JUNE, 15, 9)) / (24 * 60 * 60 * 1000L))
    }

    @Test
    fun nextMondayPresetFromSundayIsTomorrow() {
        val sunday = at(2026, Calendar.JUNE, 21, 18)
        val preset = ReminderPresets.nextWeekday(sunday, Calendar.MONDAY, 9, 0, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 22, 9, 0), parts(preset))
    }

    @Test
    fun allPresetsAreInTheFutureAndOrderedByLabel() {
        val now = at(2026, Calendar.JUNE, 15, 21, 30)
        val presets = ReminderPresets.all(now, zone)
        assertEquals(4, presets.size)
        assertEquals(listOf("1 小时后", "今晚 20:00", "明早 9:00", "下周一 9:00"), presets.map { it.label })
        presets.forEach { assertTrue("${it.label} 应该是未来时间", it.at > now) }
    }

    @Test
    fun upcomingDaysAreSevenConsecutiveMidnights() {
        val now = at(2026, Calendar.JUNE, 29, 14, 22)
        val days = ReminderPresets.upcomingDays(now, 7, zone)
        assertEquals(7, days.size)
        assertEquals(listOf(2026, Calendar.JUNE, 29, 0, 0), parts(days[0]))
        assertEquals(listOf(2026, Calendar.JULY, 5, 0, 0), parts(days[6]))
        for (i in 1 until days.size) {
            assertEquals(24 * 60 * 60 * 1000L, days[i] - days[i - 1])
        }
    }

    @Test
    fun combineJoinsDayAndTime() {
        val now = at(2026, Calendar.JUNE, 15, 10)
        val day = ReminderPresets.midnight(now, zone)
        val combined = ReminderPresets.combine(day, 18, 45, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 15, 18, 45), parts(combined))
        assertEquals(0, Calendar.getInstance(zone).apply { timeInMillis = combined }.get(Calendar.SECOND))
    }
}
