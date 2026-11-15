package com.shiguang.memo.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * v1.1 的核心回归：提醒必须相对「用户选的日期」算，而不是相对今天。
 */
class ReminderAnchorTest {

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
    fun shiftDaysCrossesMonthAndYearUsingCalendar() {
        val day = at(2026, Calendar.DECEMBER, 31)
        assertEquals(listOf(2027, Calendar.JANUARY, 1, 0, 0), parts(ReminderPresets.shiftDays(day, 1, zone)))
        assertEquals(listOf(2026, Calendar.DECEMBER, 28, 0, 0), parts(ReminderPresets.shiftDays(day, -3, zone)))
    }

    @Test
    fun daysAroundTargetListsThreePriorDaysThenTheDay() {
        val anchor = at(2026, Calendar.DECEMBER, 25)
        val days = ReminderPresets.daysAround(anchor, before = 3, after = 0, zone = zone)
        assertEquals(4, days.size)
        assertEquals(listOf(2026, Calendar.DECEMBER, 22, 0, 0), parts(days[0]))
        assertEquals(listOf(2026, Calendar.DECEMBER, 25, 0, 0), parts(days[3]))
    }

    @Test
    fun targetPresetsAreRelativeToTheChosenDateNotToday() {
        // 目标日期选在 12/25，即使「今天」是 6/15，快捷项也必须落在 12/22~12/25
        val anchor = at(2026, Calendar.DECEMBER, 25)
        val presets = ReminderPresets.relativeToTarget(anchor, 9, 0, zone)
        assertEquals(listOf("当天 09:00", "提前 1 天", "提前 2 天", "提前 3 天"), presets.map { it.label })
        assertEquals(listOf(2026, Calendar.DECEMBER, 25, 9, 0), parts(presets[0].at))
        assertEquals(listOf(2026, Calendar.DECEMBER, 24, 9, 0), parts(presets[1].at))
        assertEquals(listOf(2026, Calendar.DECEMBER, 23, 9, 0), parts(presets[2].at))
        assertEquals(listOf(2026, Calendar.DECEMBER, 22, 9, 0), parts(presets[3].at))
    }

    @Test
    fun targetPresetsFollowTheDialTime() {
        val anchor = at(2026, Calendar.JULY, 1)
        val presets = ReminderPresets.relativeToTarget(anchor, 20, 30, zone)
        assertEquals("当天 20:30", presets[0].label)
        assertEquals(listOf(2026, Calendar.JULY, 1, 20, 30), parts(presets[0].at))
        assertEquals(listOf(2026, Calendar.JUNE, 28, 20, 30), parts(presets[3].at))
    }

    @Test
    fun presetsWithoutTargetFollowTheSelectedDay() {
        val day1 = at(2026, Calendar.JULY, 1)
        val day2 = at(2026, Calendar.JULY, 3)
        val p1 = ReminderPresets.forDay(day1, 9, zone)
        val p2 = ReminderPresets.forDay(day2, 9, zone)
        assertEquals(listOf(2026, Calendar.JULY, 1, 9, 0), parts(p1[0].at))
        assertEquals(listOf(2026, Calendar.JULY, 3, 9, 0), parts(p2[0].at))
        assertEquals(listOf(2026, Calendar.JULY, 2, 9, 0), parts(p1[2].at))
        assertEquals(4, p1.map { it.label }.toSet().size)
    }

    @Test
    fun defaultHourTwentyDoesNotProduceDuplicateLabels() {
        val p = ReminderPresets.forDay(at(2026, Calendar.JULY, 1), 20, zone)
        assertEquals(4, p.map { it.label }.toSet().size)
        assertTrue(p.all { it.at >= at(2026, Calendar.JULY, 1) })
    }
}
