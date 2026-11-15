package com.shiguang.memo.reminder

import com.shiguang.memo.data.time.LunarCalendar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 农历「每年一次」的提醒重排，纯计算、可 JVM 单测。
 *
 * 公历的 Calendar.add(YEAR, 1) 对农历生日是错的：农历正月初一每年对应的公历
 * 日期能差十几天。这里把用户最初选的公历日期换算成农历月日，再逐次找出
 * 下一次对应的公历日期。用户设的「提前 N 天」与具体时分也会原样保留 ——
 * 例如提前 1 天 9:00，明年仍然落在下一个农历日子的前一天 9:00。
 */
object LunarReminderCalculator {

    private fun day(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun millis(day: LocalDate, hour: Int, minute: Int, zone: ZoneId): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    /** 响过一次之后，推到下一年的同一个农历日子；找不到的异常年份返回 null 由调用方兜底 */
    fun nextAfterFire(
        firedAt: Long,
        targetDate: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val lunar = LunarCalendar.toLunar(day(targetDate, zone)) ?: return null
        val fired = Instant.ofEpochMilli(firedAt).atZone(zone)
        val fireDay = fired.toLocalDate()

        // 这次提醒对应的农历目标日（提醒可能在目标日之前，所以从提醒当天往后找）
        val thisTarget = LunarCalendar.nextSolar(
            lunar.month, lunar.day, lunar.isLeapMonth, fireDay
        ) ?: return null
        val leadDays = ChronoUnit.DAYS.between(fireDay, thisTarget).coerceAtLeast(0)

        val nextTarget = LunarCalendar.nextSolar(
            lunar.month, lunar.day, lunar.isLeapMonth, thisTarget.plusDays(1)
        ) ?: return null
        return millis(nextTarget.minusDays(leadDays), fired.hour, fired.minute, zone)
    }

    /** 保存/开机重调度时，把已过期的农历提醒逐年推到未来（最多 12 年） */
    fun nextOccurrence(
        time: Long,
        targetDate: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (time > now) return time
        var candidate = time
        repeat(12) {
            candidate = nextAfterFire(candidate, targetDate, zone) ?: return null
            if (candidate > now) return candidate
        }
        return null
    }
}
