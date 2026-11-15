package com.shiguang.memo.ui.util

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

/**
 * SimpleDateFormat 不是线程安全的。之前用顶层单例，备份/提醒在 IO 线程并发调用时
 * 可能串出错误日期；改成每次新建（这些函数只在渲染时调用，开销可忽略）。
 */
private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.CHINA)

fun formatDateTime(millis: Long): String = fmt("M月d日 HH:mm").format(millis)
fun formatDate(millis: Long): String = fmt("yyyy年M月d日").format(millis)
fun formatTime(millis: Long): String = fmt("HH:mm").format(millis)
fun formatShortDate(millis: Long): String = fmt("M月d日").format(millis)
fun todayLabel(): String = fmt("M月d日 EEEE").format(System.currentTimeMillis())

/** 按当前时段给出温柔的问候 */
fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..10 -> "早上好，今天想记点什么？"
    in 11..13 -> "中午好，歇一会儿吧"
    in 14..17 -> "午后好，灵感正当时"
    in 18..22 -> "晚上好，聊聊今天"
    else -> "夜深了，别熬太晚"
}

/** 相对时间：卡片底部显示更自然。拆出 [now] 形参，便于单元测试边界值 */
fun relativeTime(millis: Long): String = relativeTime(millis, System.currentTimeMillis())

fun relativeTime(millis: Long, now: Long): String {
    val diff = now - millis
    return when {
        diff < 60_000L -> "刚刚"
        diff < 60 * 60_000L -> "${diff / 60_000L} 分钟前"
        diff < 24 * 60 * 60_000L -> "${diff / (60 * 60_000L)} 小时前"
        diff < 48 * 60 * 60_000L -> "昨天"
        diff < 7 * 24 * 60 * 60_000L -> "${diff / (24 * 60 * 60_000L)} 天前"
        else -> fmt("M月d日").format(millis)
    }
}

/** 提醒时间：今天 / 明天 / 后天 + 时分，比纯日期更好读 */
fun reminderLabel(millis: Long): String = reminderLabel(millis, System.currentTimeMillis())

fun reminderLabel(millis: Long, now: Long): String {
    val diff = daysBetween(now, millis)
    val hm = formatTime(millis)
    return when (diff) {
        0L -> "今天 $hm"
        1L -> "明天 $hm"
        2L -> "后天 $hm"
        -1L -> "昨天 $hm"
        else -> formatDateTime(millis)
    }
}

/**
 * 两个时间点之间的「日历天数」差：to 的本地日期 - from 的本地日期。
 *
 * 旧实现是 `(midnight(to) - midnight(from)) / 86_400_000`，在夏令时切换的那两天
 * 会少算/多算一天（本地午夜之间只隔 23 或 25 小时），导致倒数日、提醒标签全部偏移。
 * 现在按本地日历日期相减，任意时区都稳定。
 */
fun daysBetween(fromMillis: Long, toMillis: Long): Long {
    val zone = ZoneId.systemDefault()
    val from = Instant.ofEpochMilli(fromMillis).atZone(zone).toLocalDate()
    val to = Instant.ofEpochMilli(toMillis).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(from, to)
}

fun midnight(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun isLeapYear(year: Int): Boolean =
    year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

/**
 * 把「月 / 日」放进指定年份，保留原本的时分秒。
 * 2 月 29 日遇到平年固定落到 2 月 28 日 —— Calendar 默认的宽松模式会悄悄
 * 变成 3 月 1 日，纪念日就平白晚了一天。
 */
private fun inYear(targetDate: Long, year: Int): Long {
    val src = Calendar.getInstance().apply { timeInMillis = midnight(targetDate) }
    val month = src.get(Calendar.MONTH)
    val day = src.get(Calendar.DAY_OF_MONTH)
    val safeDay = if (month == Calendar.FEBRUARY && day == 29 && !isLeapYear(year)) 28 else day
    return Calendar.getInstance().apply {
        clear()
        set(year, month, safeDay)
    }.timeInMillis
}

/**
 * 纪念日「每年重复」时，返回下一次到来的日期（本地 0 点）。
 * [now] 可注入，便于测试跨年、闰年等边界。
 */
fun nextTargetMillis(
    targetDate: Long,
    yearly: Boolean,
    now: Long = System.currentTimeMillis(),
    isLunar: Boolean = false
): Long {
    if (!yearly) return midnight(targetDate)
    // 农历生日每年对应的公历日期都不同，不能简单地把月日搬到下一年
    if (isLunar) return nextLunarTargetMillis(targetDate, now)
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val thisYear = today.get(Calendar.YEAR)
    val todayMidnight = midnight(now)
    val candidate = inYear(targetDate, thisYear)
    return if (candidate < todayMidnight) inYear(targetDate, thisYear + 1) else candidate
}

/** 距离目标日还有几天（每年重复时按今年/明年计算） */
fun daysUntilTarget(
    targetDate: Long,
    yearly: Boolean,
    now: Long = System.currentTimeMillis(),
    isLunar: Boolean = false
): Long = daysBetween(now, nextTargetMillis(targetDate, yearly, now, isLunar))
