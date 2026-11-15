package com.shiguang.memo.data.time

import com.shiguang.memo.data.time.LunarCalendar.LunarDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarCalendarTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)

    @Test
    fun `spring festivals 2020-2026 are all 正月初一`() {
        val expected = mapOf(
            2020 to date(2020, 1, 25),
            2021 to date(2021, 2, 12),
            2022 to date(2022, 2, 1),
            2023 to date(2023, 1, 22),
            2024 to date(2024, 2, 10),
            2025 to date(2025, 1, 29),
            2026 to date(2026, 2, 17)
        )
        for ((year, solar) in expected) {
            val lunar = LunarCalendar.toLunar(solar)
            assertNotNull("$solar 应能转换为农历", lunar)
            assertEquals("年份 $solar", year, lunar!!.year)
            assertEquals("月份 $solar", 1, lunar.month)
            assertEquals("日期 $solar", 1, lunar.day)
            assertFalse("正月初一不是闰月 $solar", lunar.isLeapMonth)
            assertEquals("toSolar 反查 $solar", solar, LunarCalendar.toSolar(year, 1, 1))
        }
    }

    @Test
    fun `2023 has 闰二月 and 2023-03-22 is 闰二月初一`() {
        assertEquals(date(2023, 3, 22), LunarCalendar.toSolar(2023, 2, 1, true))
        assertEquals(
            LunarDate(2023, 2, 1, true),
            LunarCalendar.toLunar(date(2023, 3, 22))
        )
        // 闰二月里的日期也能正确标注
        assertEquals(
            LunarDate(2023, 2, 29, true),
            LunarCalendar.toLunar(date(2023, 4, 19))
        )
    }

    @Test
    fun `2020 has 闰四月`() {
        assertEquals(date(2020, 5, 23), LunarCalendar.toSolar(2020, 4, 1, true))
        assertEquals(
            LunarDate(2020, 4, 1, true),
            LunarCalendar.toLunar(date(2020, 5, 23))
        )
        assertEquals(
            LunarDate(2020, 4, 29, true),
            LunarCalendar.toLunar(date(2020, 6, 20))
        )
    }

    @Test
    fun `2033 闰冬月 is handled - the classic 2033 problem`() {
        // 2033 年闰十一月（闰冬月），是经典查表法容易出错的一年
        assertEquals(
            LunarDate(2033, 11, 10, true),
            LunarCalendar.toLunar(date(2033, 12, 31))
        )
        assertEquals(date(2033, 1, 31), LunarCalendar.toSolar(2033, 1, 1))
    }

    @Test
    fun `round trip on sampled dates including leap month 腊月 and month end`() {
        val samples = listOf(
            date(1900, 1, 31),  // 起算日
            date(1900, 2, 1),
            date(1949, 10, 1),
            date(1987, 11, 1),
            date(2000, 1, 1),
            date(2020, 1, 25),  // 春节
            date(2020, 5, 23),  // 闰四月初一
            date(2020, 6, 20),  // 闰四月廿九
            date(2023, 1, 21),  // 腊月三十（月末）
            date(2023, 1, 22),  // 春节
            date(2023, 3, 22),  // 闰二月初一
            date(2023, 4, 19),  // 闰二月廿九
            date(2024, 2, 9),   // 腊月三十
            date(2025, 1, 28),  // 腊月廿九
            date(2026, 2, 16),  // 腊月廿九
            date(2033, 12, 31), // 闰冬月
            date(2099, 12, 31),
            date(2100, 12, 1)
        )
        for (solar in samples) {
            val lunar = LunarCalendar.toLunar(solar)
            assertNotNull("$solar 应能转换为农历", lunar)
            assertEquals("往返 $solar -> $lunar", solar, LunarCalendar.toSolar(lunar!!))
            assertEquals("LunarDate 重载 $solar", solar, LunarCalendar.toSolar(lunar))
        }
    }

    @Test
    fun `full range round trip for every solar day 1900-01-31 to 2100-12-31`() {
        val end = date(2100, 12, 31)
        var d = date(1900, 1, 31)
        var count = 0
        while (!d.isAfter(end)) {
            val lunar = LunarCalendar.toLunar(d)
            assertNotNull("$d 应在支持范围内", lunar)
            assertEquals("往返 $d -> $lunar", d, LunarCalendar.toSolar(lunar!!))
            count++
            d = d.plusDays(1)
        }
        assertTrue("应覆盖 7 万天以上，实际 $count", count > 70_000)
    }

    @Test
    fun `specific lunar conversions match authoritative data`() {
        assertEquals(LunarDate(1949, 8, 10, false), LunarCalendar.toLunar(date(1949, 10, 1)))
        assertEquals(LunarDate(1999, 11, 25, false), LunarCalendar.toLunar(date(2000, 1, 1)))
        assertEquals(LunarDate(2022, 12, 30, false), LunarCalendar.toLunar(date(2023, 1, 21)))
        assertEquals(LunarDate(2024, 12, 29, false), LunarCalendar.toLunar(date(2025, 1, 28)))
    }

    @Test
    fun `nextSolar does not skip the occurrence inside the same lunar year for 腊月 birthdays`() {
        // 2023-01-15 是农历 2022 年腊月廿四；腊月廿五仍在同一农历年内（公历 2023-01-16）
        val from = date(2023, 1, 15)
        assertEquals(LunarDate(2022, 12, 24, false), LunarCalendar.toLunar(from))
        val next = LunarCalendar.nextSolar(12, 25, false, from)
        assertEquals(date(2023, 1, 16), next)
        assertTrue("不能漏掉同一农历年内的那一次", next!!.isBefore(date(2023, 1, 22)))
    }

    @Test
    fun `nextSolar finds next 正月初一 after a given solar date`() {
        assertEquals(
            date(2025, 1, 29),
            LunarCalendar.nextSolar(1, 1, false, date(2024, 2, 11))
        )
        // from 当天即命中
        assertEquals(
            date(2024, 2, 10),
            LunarCalendar.nextSolar(1, 1, false, date(2024, 2, 10))
        )
    }

    @Test
    fun `nextSolar falls back to the normal month when a leap month does not exist`() {
        // 2025 年是闰六月而非闰二月，回落到普通二月初一
        val next = LunarCalendar.nextSolar(2, 1, true, date(2024, 6, 1))
        assertEquals(date(2025, 2, 28), next)
        val lunar = LunarCalendar.toLunar(next!!)
        assertEquals(2, lunar!!.month)
        assertEquals(1, lunar.day)
        assertFalse("应回落到普通月", lunar.isLeapMonth)
    }

    @Test
    fun `nextSolar uses the real leap month when the year has it`() {
        // 2023 年有闰二月，从 2023-02-20 起下一个闰二月初一就是 2023-03-22
        assertEquals(
            date(2023, 3, 22),
            LunarCalendar.nextSolar(2, 1, true, date(2023, 2, 20))
        )
    }

    @Test
    fun `out of range solar dates return null instead of throwing`() {
        assertNull(LunarCalendar.toLunar(date(1899, 12, 31)))
        assertNull(LunarCalendar.toLunar(date(1899, 1, 1)))
        assertNull(LunarCalendar.toLunar(date(1900, 1, 30)))
        assertNull(LunarCalendar.toLunar(date(2101, 1, 1)))
        assertNull(LunarCalendar.toLunar(date(2200, 6, 1)))
        assertNull(LunarCalendar.labelOf(date(1899, 12, 31)))
        assertNull(LunarCalendar.labelOf(date(2101, 1, 1)))
        // 极端的 LocalDate 也不能抛异常
        assertNull(LunarCalendar.toLunar(LocalDate.MIN))
        assertNull(LunarCalendar.toLunar(LocalDate.MAX))
        assertNull(LunarCalendar.nextSolar(1, 1, false, LocalDate.MIN))
    }

    @Test
    fun `invalid lunar dates return null`() {
        assertNull(LunarCalendar.toSolar(1899, 1, 1))
        assertNull(LunarCalendar.toSolar(2101, 1, 1))
        assertNull(LunarCalendar.toSolar(2023, 13, 1)) // month=13
        assertNull(LunarCalendar.toSolar(2023, 0, 1))  // month=0
        assertNull(LunarCalendar.toSolar(2023, 1, 31)) // day=31
        assertNull(LunarCalendar.toSolar(2023, 1, 0))  // day=0
        assertNull(LunarCalendar.toSolar(2024, 2, 1, true)) // 2024 无闰二月
        assertNull(LunarCalendar.toSolar(2023, 3, 1, true)) // 2023 无闰三月
        assertNull(LunarCalendar.toSolar(2023, 2, 30, true)) // 2023 闰二月只有 29 天
        assertNull(LunarCalendar.toSolar(LunarDate(2023, 13, 1, false)))
    }

    @Test
    fun `label produces correct chinese text`() {
        assertEquals("正月初一", LunarCalendar.label(1, 1))
        assertEquals("腊月廿三", LunarCalendar.label(12, 23))
        assertEquals("闰二月初十", LunarCalendar.label(2, 10, true))
        assertEquals("五月三十", LunarCalendar.label(5, 30))
        assertEquals("冬月初一", LunarCalendar.label(11, 1))
        assertEquals("三月二十", LunarCalendar.label(3, 20))
        assertEquals("三月廿九", LunarCalendar.label(3, 29))
        assertEquals("九月十九", LunarCalendar.label(9, 19))
        assertEquals("十月初十", LunarCalendar.label(10, 10))
    }

    @Test
    fun `labelOf shows the lunar label of a solar date`() {
        assertEquals("正月初一", LunarCalendar.labelOf(date(2024, 2, 10)))
        assertEquals("闰二月初一", LunarCalendar.labelOf(date(2023, 3, 22)))
        assertEquals("腊月三十", LunarCalendar.labelOf(date(2023, 1, 21)))
        assertNull(LunarCalendar.labelOf(date(2101, 1, 1)))
    }

    @Test
    fun `label never throws on out of range input`() {
        assertEquals("", LunarCalendar.label(13, 1))
        assertEquals("", LunarCalendar.label(1, 31))
        assertEquals("", LunarCalendar.label(0, 0))
    }
}
