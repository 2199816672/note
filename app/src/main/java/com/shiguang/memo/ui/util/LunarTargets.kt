package com.shiguang.memo.ui.util

import com.shiguang.memo.data.time.LunarCalendar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun asLocalDate(millis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

private fun asMillis(date: LocalDate, zone: ZoneId): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()

/** 某个公历日期对应的农历中文标签，例如「腊月廿三」；超出支持范围返回 null */
fun lunarLabelOf(targetDate: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
    val lunar = LunarCalendar.toLunar(asLocalDate(targetDate, zone)) ?: return null
    return LunarCalendar.label(lunar.month, lunar.day, lunar.isLeapMonth)
}

/**
 * 超出农历支持范围时回落到「公历同月日，每年一次」。
 * 全程用 java.time：java.util.Calendar 对 1900 年以前的日期使用现代 UTC+8，
 * 而 java.time 会用当时的历史偏移（上海 LMT +8:05:43），两者混用会差一天。
 */
private fun solarNext(targetDate: Long, now: Long, zone: ZoneId): Long {
    val src = asLocalDate(targetDate, zone)
    val today = asLocalDate(now, zone)

    fun inYear(year: Int): LocalDate {
        val day = if (src.monthValue == 2 && src.dayOfMonth == 29 &&
            !java.time.Year.isLeap(year.toLong())
        ) 28 else src.dayOfMonth
        return LocalDate.of(year, src.monthValue, day)
    }

    val candidate = inYear(today.year)
    val next = if (candidate < today) inYear(today.year + 1) else candidate
    return asMillis(next, zone)
}

/**
 * 农历纪念日 / 生日的下一次公历日期（本地 0 点）。
 *
 * [targetDate] 存的是用户最初选的那天的公历日期：先把它换算成农历月日，
 * 再从今天起找下一次该农历月日；今年过了就看明年，某年没有那个闰月时
 * 由 LunarCalendar 回落到普通月。超出农历算法覆盖范围时退回公历同月日，
 * 保证倒数天数和卡片永远有值，不会因为边界年份显示空白。
 */
fun nextLunarTargetMillis(
    targetDate: Long,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): Long {
    val lunar = LunarCalendar.toLunar(asLocalDate(targetDate, zone))
        ?: return solarNext(targetDate, now, zone)
    val next = LunarCalendar.nextSolar(
        lunar.month, lunar.day, lunar.isLeapMonth, asLocalDate(now, zone)
    ) ?: return solarNext(targetDate, now, zone)
    return asMillis(next, zone)
}
