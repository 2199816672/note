package com.shiguang.memo.reminder

import com.shiguang.memo.data.time.LunarCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 农历每年提醒：不能按公历 +1 年，必须保持同一个农历日子 / 提前量 / 时分 */
class LunarReminderCalculatorTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun date(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun zoned(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)

    @Test
    fun nextLunarYearlyLandsOnTheSameLunarDayAndKeepsTheHour() {
        val target = millis(2024, 2, 10)          // 农历正月初一
        val firedAt = millis(2026, 2, 17, 9, 30) // 2026 年春节当天 9:30 响过
        val next = LunarReminderCalculator.nextAfterFire(firedAt, target, zone)
        assertTrue(next != null)
        val nextDate = date(next!!)
        assertTrue("next=$nextDate", nextDate.isAfter(LocalDate.of(2026, 2, 17)))
        val lunar = LunarCalendar.toLunar(nextDate)!!
        assertEquals(1, lunar.month)
        assertEquals(1, lunar.day)
        assertEquals(9, zoned(next).hour)
        assertEquals(30, zoned(next).minute)
    }

    @Test
    fun leadingDaysArePreservedAcrossYears() {
        val target = millis(2024, 2, 10)          // 农历正月初一
        val firedAt = millis(2026, 2, 16, 9, 0)  // 提前 1 天提醒
        val next = LunarReminderCalculator.nextAfterFire(firedAt, target, zone)!!
        val nextDate = date(next)
        val nextLunarNewYear = LunarCalendar.nextSolar(1, 1, false, nextDate)!!
        assertEquals(1L, ChronoUnit.DAYS.between(nextDate, nextLunarNewYear))
        assertEquals(9, zoned(next).hour)
    }

    @Test
    fun staleLunarReminderIsPushedIntoTheFuture() {
        val target = millis(2024, 2, 10)
        val stale = millis(2024, 2, 10, 9, 0)
        val now = millis(2026, 11, 15)
        val next = LunarReminderCalculator.nextOccurrence(stale, target, now, zone)
        assertTrue(next != null && next > now)
        val lunar = LunarCalendar.toLunar(date(next!!))!!
        assertEquals(1, lunar.month)
        assertEquals(1, lunar.day)
    }

    @Test
    fun futureLunarReminderIsUnchanged() {
        val target = millis(2024, 2, 10)
        val future = millis(2027, 5, 1, 9, 0)
        assertEquals(
            future,
            LunarReminderCalculator.nextOccurrence(future, target, millis(2026, 11, 15), zone)
        )
    }

    @Test
    fun outOfRangeTargetReturnsNullSoCallerCanFallBackToSolar() {
        assertNull(
            LunarReminderCalculator.nextAfterFire(
                millis(2026, 2, 17), millis(1890, 1, 1), zone
            )
        )
    }
}
