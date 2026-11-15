package com.shiguang.memo.reminder

import com.shiguang.memo.data.model.RepeatMode
import java.util.Calendar
import java.util.TimeZone

/**
 * 提醒时间的纯计算逻辑，刻意不碰 Context / AlarmManager，方便 JVM 单元测试。
 *
 * 规则：
 * 1. 未来时间原样返回；
 * 2. 一次性提醒即使已过期也原样返回，由调用方决定要不要登记（过期的不会响）；
 * 3. 过期的重复提醒按 Calendar 推进到下一个周期，能正确处理闰年与大小月；
 * 4. 先用毫秒差「一次跳过」绝大多数周期，再逐周期微调。旧实现从原始时间
 *    一天一天往前挪，一个 10 年前的每日提醒要循环 3600 多次，还会撞上
 *    MAX_PERIODS 上限后返回一个仍然过期的时间 —— 开机重调度时可能立刻响铃。
 */
object ReminderTimeCalculator {

    /** 微调循环的安全上限；正常情况只会跑 1~2 次 */
    const val MAX_PERIODS = 2000

    /** 一次性跳跃的上限（约 270 年），防止异常时间戳撑爆 Calendar.add 的 Int 参数 */
    private const val MAX_SKIP = 100_000L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun nextOccurrence(
        time: Long,
        repeat: Int,
        now: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): Long {
        val mode = RepeatMode.from(repeat)
        if (mode == RepeatMode.NONE || time > now) return time
        val cal = Calendar.getInstance(zone).apply { timeInMillis = time }
        val skip = estimatedPeriods(cal, mode, now, zone)
        if (skip > 0) {
            when (mode) {
                RepeatMode.DAILY -> cal.add(Calendar.DAY_OF_YEAR, skip)
                RepeatMode.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, skip)
                RepeatMode.YEARLY -> cal.add(Calendar.YEAR, skip)
                RepeatMode.NONE -> Unit
            }
        }
        // 估算一律「宁可少跳一个周期」，所以这里只会补 1~2 次；
        // 夏令时造成的 23/25 小时天数也由这个循环吸收。
        var guard = 0
        while (cal.timeInMillis <= now && guard++ < MAX_PERIODS) {
            advanceOnePeriod(cal, mode)
        }
        return cal.timeInMillis
    }

    private fun estimatedPeriods(
        cal: Calendar,
        mode: RepeatMode,
        now: Long,
        zone: TimeZone
    ): Int {
        if (now <= cal.timeInMillis) return 0
        val elapsed = now - cal.timeInMillis
        val raw = when (mode) {
            RepeatMode.DAILY -> elapsed / DAY_MS - 1
            RepeatMode.WEEKLY -> elapsed / (7 * DAY_MS) - 1
            RepeatMode.YEARLY -> {
                val nowYear = Calendar.getInstance(zone)
                    .apply { timeInMillis = now }
                    .get(Calendar.YEAR)
                (nowYear - cal.get(Calendar.YEAR)).toLong() - 1
            }
            RepeatMode.NONE -> 0L
        }
        return raw.coerceIn(0L, MAX_SKIP).toInt()
    }

    fun advanceOnePeriod(cal: Calendar, mode: RepeatMode) {
        when (mode) {
            RepeatMode.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RepeatMode.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RepeatMode.YEARLY -> cal.add(Calendar.YEAR, 1)
            RepeatMode.NONE -> Unit
        }
    }

    /** 提醒响过之后的下一次：先精确推一个周期，再把已经过去的时间推到未来 */
    fun nextAfterFire(
        firedAt: Long,
        repeat: Int,
        now: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): Long {
        val mode = RepeatMode.from(repeat)
        if (mode == RepeatMode.NONE) return firedAt
        val cal = Calendar.getInstance(zone).apply { timeInMillis = firedAt }
        advanceOnePeriod(cal, mode)
        return nextOccurrence(cal.timeInMillis, repeat, now, zone)
    }

    /** 一次性提醒是否已过期（过期就不登记闹钟） */
    fun isExpiredOneShot(time: Long, repeat: Int, now: Long = System.currentTimeMillis()): Boolean =
        RepeatMode.from(repeat) == RepeatMode.NONE && time <= now
}
