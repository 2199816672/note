package com.shiguang.memo.reminder

import com.shiguang.memo.data.model.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderTimeCalculatorExtraTest {

    private val shanghai = TimeZone.getTimeZone("Asia/Shanghai")
    private val newYork = TimeZone.getTimeZone("America/New_York")

    private fun at(zone: TimeZone, y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(y, m, d, h, min, 0)
        }.timeInMillis

    private fun parts(zone: TimeZone, millis: Long): List<Int> {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return listOf(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)
        )
    }

    @Test
    fun `weekly reminder from decades ago lands on the nearest future weekday`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 17, 12)
        val ancient = at(shanghai, 1998, Calendar.JUNE, 17, 9)
        val expectedWeekday = Calendar.getInstance(shanghai)
            .apply { timeInMillis = ancient }.get(Calendar.DAY_OF_WEEK)
        val next = ReminderTimeCalculator.nextOccurrence(
            ancient, RepeatMode.WEEKLY.value, now, shanghai
        )
        assertTrue(next > now)
        assertTrue("next=$next now=$now", next - now <= 7 * 24 * 60 * 60 * 1000L)
        assertEquals(9, parts(shanghai, next)[3])
        assertEquals(expectedWeekday, Calendar.getInstance(shanghai)
            .apply { timeInMillis = next }.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun `yearly reminder from decades ago lands within one year`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        val ancient = at(shanghai, 1990, Calendar.JUNE, 15, 9)
        val next = ReminderTimeCalculator.nextOccurrence(
            ancient, RepeatMode.YEARLY.value, now, shanghai
        )
        assertEquals(listOf(2027, Calendar.JUNE, 15, 9, 0), parts(shanghai, next))
    }

    @Test
    fun `epoch timestamp does not overflow the jump calculation`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        val next = ReminderTimeCalculator.nextOccurrence(
            0L, RepeatMode.DAILY.value, now, shanghai
        )
        assertTrue(next > now)
        assertTrue(next - now <= 24 * 60 * 60 * 1000L)
    }

    @Test
    fun `daily reminder keeps local hour across daylight saving change`() {
        val beforeDst = at(newYork, 2026, Calendar.MARCH, 7, 9)
        val now = at(newYork, 2026, Calendar.MARCH, 9, 10)
        val next = ReminderTimeCalculator.nextOccurrence(
            beforeDst, RepeatMode.DAILY.value, now, newYork
        )
        // 3/8 进入夏令时，当天只有 23 小时；毫秒估算会偏，微调循环必须补回来
        assertEquals(listOf(2026, Calendar.MARCH, 10, 9, 0), parts(newYork, next))
        assertTrue(next > now)
    }

    @Test
    fun `overdue firing reschedules to the nearest future occurrence`() {
        val firedAt = at(shanghai, 2015, Calendar.JANUARY, 1, 8)
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        val next = ReminderTimeCalculator.nextAfterFire(
            firedAt, RepeatMode.DAILY.value, now, shanghai
        )
        assertTrue(next > now)
        assertTrue(next - now <= 24 * 60 * 60 * 1000L)
        assertEquals(8, parts(shanghai, next)[3])
    }

    @Test
    fun `guard is still bounded for absurd repeat values`() {
        val now = at(shanghai, 2026, Calendar.JUNE, 15, 12)
        // 未知 repeat 值按 NONE 处理，不应触发任何循环
        val past = at(shanghai, 2020, Calendar.JUNE, 15, 8)
        assertEquals(past, ReminderTimeCalculator.nextOccurrence(past, 999, now, shanghai))
    }
}
