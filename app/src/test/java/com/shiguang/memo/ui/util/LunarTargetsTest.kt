package com.shiguang.memo.ui.util

import com.shiguang.memo.data.time.LunarCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 农历生日：标签正确、下一次落在未来的同一个农历日子、边界不崩 */
class LunarTargetsTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun date(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    @Test
    fun springFestivalIsAlwaysTheFirstLunarDay() {
        assertEquals("正月初一", lunarLabelOf(millis(2024, 2, 10), zone))
        assertEquals("正月初一", lunarLabelOf(millis(2025, 1, 29), zone))
        assertEquals("正月初一", lunarLabelOf(millis(2026, 2, 17), zone))
    }

    @Test
    fun leapMonthIsLabelled() {
        // 2023 年闰二月初一
        assertEquals("闰二月初一", lunarLabelOf(millis(2023, 3, 22), zone))
    }

    @Test
    fun nextLunarAnniversaryKeepsTheSameLunarDateAndIsInTheFuture() {
        val target = millis(2024, 2, 10) // 农历正月初一
        val now = millis(2026, 11, 15)
        val next = date(nextLunarTargetMillis(target, now, zone))
        assertTrue("next=$next", next >= LocalDate.of(2026, 11, 15))
        assertTrue("next=$next", next <= LocalDate.of(2027, 12, 31))
        val lunar = LunarCalendar.toLunar(next)
        assertNotNull(lunar)
        assertEquals(1, lunar!!.month)
        assertEquals(1, lunar.day)
        assertFalse(lunar.isLeapMonth)
    }

    @Test
    fun nextLunarAnniversaryIncludesTodayWhenTodayIsTheDay() {
        val target = millis(2024, 2, 10)
        val thisYear = date(nextLunarTargetMillis(target, millis(2026, 1, 1), zone))
        val onTheDay = date(
            nextLunarTargetMillis(target, thisYear.atStartOfDay(zone).toInstant().toEpochMilli(), zone)
        )
        assertEquals(thisYear, onTheDay)
    }

    @Test
    fun outOfRangeTargetFallsBackToSolarAnniversary() {
        val target = millis(1890, 5, 1)
        val now = millis(2026, 11, 15)
        val next = date(nextLunarTargetMillis(target, now, zone))
        assertTrue(next > LocalDate.of(2026, 11, 15))
        assertEquals(5, next.monthValue)
        assertEquals(1, next.dayOfMonth)
    }
}
