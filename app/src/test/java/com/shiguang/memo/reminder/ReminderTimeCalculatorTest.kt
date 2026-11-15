package com.shiguang.memo.reminder

import com.shiguang.memo.data.model.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderTimeCalculatorTest {

    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    /** 月份用 Calendar 常量，避免 0-based 月份写错 */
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
    fun futureTimeIsReturnedUnchangedForEveryRepeatMode() {
        val now = at(2026, Calendar.JUNE, 15, 12)
        val future = at(2026, Calendar.JUNE, 20, 9)
        RepeatMode.entries.forEach { mode ->
            assertEquals(
                "mode=$mode",
                future,
                ReminderTimeCalculator.nextOccurrence(future, mode.value, now, zone)
            )
        }
    }

    @Test
    fun expiredOneShotIsReturnedUnchangedSoCallerCanDropIt() {
        val now = at(2026, Calendar.JUNE, 15, 12)
        val past = at(2026, Calendar.JUNE, 10, 9)
        assertEquals(past, ReminderTimeCalculator.nextOccurrence(past, RepeatMode.NONE.value, now, zone))
        assertTrue(ReminderTimeCalculator.isExpiredOneShot(past, RepeatMode.NONE.value, now))
        assertFalse(ReminderTimeCalculator.isExpiredOneShot(now + 1000L, RepeatMode.NONE.value, now))
        assertFalse(ReminderTimeCalculator.isExpiredOneShot(past, RepeatMode.DAILY.value, now))
    }

    @Test
    fun dailyPastReminderLandsOnNextFutureDay() {
        val now = at(2026, Calendar.JUNE, 15, 12)
        val past = at(2026, Calendar.JUNE, 10, 9)
        val next = ReminderTimeCalculator.nextOccurrence(past, RepeatMode.DAILY.value, now, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 16, 9, 0), parts(next))
        assertTrue(next > now)
        assertTrue(next - now < 24 * 60 * 60 * 1000L)
    }

    @Test
    fun weeklyPastReminderKeepsWeekdayAndCrossesMonth() {
        val now = at(2026, Calendar.JULY, 2, 12)
        val past = at(2026, Calendar.JUNE, 4, 9)
        val next = ReminderTimeCalculator.nextOccurrence(past, RepeatMode.WEEKLY.value, now, zone)
        assertEquals(listOf(2026, Calendar.JULY, 9, 9, 0), parts(next))
        assertTrue(next > now)
        assertTrue(next - now <= 7 * 24 * 60 * 60 * 1000L)
    }

    @Test
    fun yearlyReminderFromLeapDayDoesNotDriftIntoWrongDate() {
        val now = at(2026, Calendar.MARCH, 1, 0)
        val leap = at(2024, Calendar.FEBRUARY, 29, 8)
        val next = ReminderTimeCalculator.nextOccurrence(leap, RepeatMode.YEARLY.value, now, zone)
        // Calendar.add(YEAR, 1) 会把 2/29 规范成 2/28，而不是简单加 365 天
        assertEquals(listOf(2027, Calendar.FEBRUARY, 28, 8, 0), parts(next))
        assertTrue(next > now)
    }

    @Test
    fun extremelyOldRepeatingReminderStillLandsInFuture() {
        val now = at(2026, Calendar.JANUARY, 1, 0)
        val ancient = at(2000, Calendar.JANUARY, 1, 8)
        val next = ReminderTimeCalculator.nextOccurrence(ancient, RepeatMode.DAILY.value, now, zone)
        // 旧实现逐天循环，撞到 2000 次上限后返回一个「仍然过期」的时间，
        // 开机重调度会立刻响铃。现在先一次跳过绝大部分周期再微调。
        assertTrue(next > now)
        assertTrue(next - now <= 24 * 60 * 60 * 1000L)
        assertEquals(listOf(2026, Calendar.JANUARY, 1, 8, 0), parts(next))
    }

    @Test
    fun nextAfterFireAddsExactlyOnePeriod() {
        val firedAt = at(2026, Calendar.JUNE, 15, 9)
        val now = firedAt + 3 * 60 * 60 * 1000L
        val next = ReminderTimeCalculator.nextAfterFire(firedAt, RepeatMode.WEEKLY.value, now, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 22, 9, 0), parts(next))
    }

    @Test
    fun nextAfterFireAlsoRepairsOverdueRepeatingReminder() {
        val firedAt = at(2026, Calendar.JUNE, 1, 9)
        val now = at(2026, Calendar.JUNE, 15, 12)
        val next = ReminderTimeCalculator.nextAfterFire(firedAt, RepeatMode.WEEKLY.value, now, zone)
        assertEquals(listOf(2026, Calendar.JUNE, 22, 9, 0), parts(next))
        assertTrue(next > now)
    }

    @Test
    fun noneRepeatNeverReschedulesAfterFire() {
        val firedAt = at(2026, Calendar.JUNE, 1, 9)
        assertEquals(
            firedAt,
            ReminderTimeCalculator.nextAfterFire(firedAt, RepeatMode.NONE.value, at(2026, Calendar.JUNE, 15), zone = zone)
        )
    }
}
