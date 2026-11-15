package com.shiguang.memo.ui.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FormatTest {

    private val shanghai = TimeZone.getTimeZone("Asia/Shanghai")
    private val newYork = TimeZone.getTimeZone("America/New_York")
    private val originalZone: TimeZone = TimeZone.getDefault()

    @After
    fun restoreZone() {
        TimeZone.setDefault(originalZone)
    }

    private fun at(zone: TimeZone, y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(y, m, d, h, min, 0)
        }.timeInMillis

    private fun ymd(zone: TimeZone, millis: Long): List<Int> {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return listOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `daysBetween uses calendar dates not elapsed milliseconds`() {
        TimeZone.setDefault(shanghai)
        val day1 = at(shanghai, 2026, Calendar.JUNE, 1, 23, 30)
        val day2 = at(shanghai, 2026, Calendar.JUNE, 2, 0, 1)
        assertEquals(1L, daysBetween(day1, day2))
        assertEquals(-1L, daysBetween(day2, day1))
        assertEquals(0L, daysBetween(at(shanghai, 2026, Calendar.JUNE, 1, 1), day1))
    }

    @Test
    fun `daysBetween stays correct across daylight saving switch`() {
        TimeZone.setDefault(newYork)
        // 2026-03-08 北美进入夏令时，这两天之间只有 47 小时。
        // 旧的「毫秒差 / 86400000」实现会算成 1 天，倒数日会少一天。
        val before = at(newYork, 2026, Calendar.MARCH, 7, 12)
        val after = at(newYork, 2026, Calendar.MARCH, 9, 12)
        assertTrue(after - before < 2 * 24 * 60 * 60 * 1000L)
        assertEquals(2L, daysBetween(before, after))
        // 秋季回拨则是 49 小时，同样应按 2 天算
        val fallBefore = at(newYork, 2026, Calendar.NOVEMBER, 1, 12)
        val fallAfter = at(newYork, 2026, Calendar.NOVEMBER, 3, 12)
        assertEquals(2L, daysBetween(fallBefore, fallAfter))
    }

    @Test
    fun `relativeTime covers all boundaries`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        assertEquals("刚刚", relativeTime(now - 5_000L, now))
        assertEquals("刚刚", relativeTime(now + 60_000L, now)) // 未来时间也不显示负数
        assertEquals("5 分钟前", relativeTime(now - 5 * 60_000L, now))
        assertEquals("3 小时前", relativeTime(now - 3 * 60 * 60_000L, now))
        assertEquals("昨天", relativeTime(now - 26 * 60 * 60_000L, now))
        assertEquals("3 天前", relativeTime(now - 3 * 24 * 60 * 60_000L, now))
        assertEquals("5月1日", relativeTime(at(shanghai, 2026, Calendar.MAY, 1, 9), now))
    }

    @Test
    fun `reminderLabel uses today tomorrow and yesterday`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        assertEquals("今天 20:00", reminderLabel(at(shanghai, 2026, Calendar.JUNE, 15, 20), now))
        assertEquals("明天 09:00", reminderLabel(at(shanghai, 2026, Calendar.JUNE, 16, 9), now))
        assertEquals("后天 08:30", reminderLabel(at(shanghai, 2026, Calendar.JUNE, 17, 8, 30), now))
        assertEquals("昨天 08:30", reminderLabel(at(shanghai, 2026, Calendar.JUNE, 14, 8, 30), now))
        assertEquals("6月30日 10:00", reminderLabel(at(shanghai, 2026, Calendar.JUNE, 30, 10), now))
    }

    @Test
    fun `non repeating target keeps original date`() {
        TimeZone.setDefault(shanghai)
        val target = at(shanghai, 2026, Calendar.JUNE, 20, 18, 30)
        val now = at(shanghai, 2026, Calendar.JUNE, 15)
        assertEquals(midnight(target), nextTargetMillis(target, false, now))
        assertEquals(
            5L,
            daysUntilTarget(target, false, at(shanghai, 2026, Calendar.JUNE, 15, 23, 59))
        )
    }

    @Test
    fun `yearly target rolls to next year after the day passes`() {
        TimeZone.setDefault(shanghai)
        val target = at(shanghai, 2020, Calendar.MAY, 1)
        val before = at(shanghai, 2026, Calendar.APRIL, 30, 23, 59)
        val onTheDay = at(shanghai, 2026, Calendar.MAY, 1, 8)
        val after = at(shanghai, 2026, Calendar.MAY, 2, 8)
        assertEquals(listOf(2026, Calendar.MAY, 1), ymd(shanghai, nextTargetMillis(target, true, before)))
        assertEquals(listOf(2026, Calendar.MAY, 1), ymd(shanghai, nextTargetMillis(target, true, onTheDay)))
        assertEquals(listOf(2027, Calendar.MAY, 1), ymd(shanghai, nextTargetMillis(target, true, after)))
        assertEquals(0L, daysUntilTarget(target, true, onTheDay))
        assertEquals(364L, daysUntilTarget(target, true, after))
    }

    @Test
    fun `leap day anniversary lands on feb 28 in common years not mar 1`() {
        TimeZone.setDefault(shanghai)
        val leapDay = at(shanghai, 2024, Calendar.FEBRUARY, 29)
        val now = at(shanghai, 2026, Calendar.MARCH, 1, 9)
        val next = nextTargetMillis(leapDay, true, now)
        // Calendar 的宽松模式会把 2027/2/29 悄悄变成 3/1，旧实现就显示错日期
        assertEquals(listOf(2027, Calendar.FEBRUARY, 28), ymd(shanghai, next))
        assertTrue(next > midnight(now))
        // 再往后一年是闰年，应该回到 2/29
        val afterCommonYear = at(shanghai, 2027, Calendar.MARCH, 1, 9)
        assertEquals(
            listOf(2028, Calendar.FEBRUARY, 29),
            ymd(shanghai, nextTargetMillis(leapDay, true, afterCommonYear))
        )
    }

    @Test
    fun `midnight zeroes time but keeps local date`() {
        TimeZone.setDefault(shanghai)
        val t = at(shanghai, 2026, Calendar.JUNE, 15, 23, 59)
        assertEquals(listOf(2026, Calendar.JUNE, 15), ymd(shanghai, midnight(t)))
        assertEquals(0L, daysBetween(t, midnight(t)))
    }
}
