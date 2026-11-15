package com.shiguang.memo.data.time

import java.time.LocalDate

/**
 * 纯 Kotlin 农历 / 公历互转（公历 1900-01-31 ~ 2100-12-31，支持闰月）。
 *
 * 采用经典的 1900-2100 `lunarInfo` 查表法，共 201 项，覆盖农历 1900~2100 年。
 * 该表经 calendar.js 整理，原始数据来源于香港天文台公历农历对照表；
 * 起算日为公历 1900-01-31（农历 1900 年正月初一）。
 *
 * `lunarInfo` 每一项的位布局：
 *  - bit16 (0x10000)：该年闰月是否为大月（30 天）；无闰月时无意义
 *  - bit15..bit4 (0x8000..0x10)：正月~腊月的大小月，1 为大月 30 天，0 为小月 29 天
 *  - bit3..bit0 (0xf)：闰月月份（0 表示无闰月）
 *
 * 所有对外的查询在越界或参数非法时一律返回 null，绝不抛出异常。
 * 不依赖 Android Context 或任何第三方库，可直接用于本地 JVM 单元测试。
 */
object LunarCalendar {

    data class LunarDate(
        val year: Int,          // 农历年
        val month: Int,         // 1..12
        val day: Int,           // 1..30
        val isLeapMonth: Boolean
    )

    private const val MIN_YEAR = 1900
    private const val MAX_YEAR = 2100

    /** 农历 1900 年正月初一，也是查表起算日。 */
    private val BASE_DATE: LocalDate = LocalDate.of(1900, 1, 31)

    /** 对外支持的公历上界；2101-01-01 起一律返回 null。 */
    private val MAX_SOLAR_DATE: LocalDate = LocalDate.of(2100, 12, 31)

    /**
     * 1900-2100 共 201 项。已核对 jjonline/calendar.js（注明源自香港天文台）
     * 与 avuejs 内嵌的同一份表，并用春节、闰月等权威日期做过交叉验证。
     */
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2, // 1900-1909
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977, // 1910-1919
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970, // 1920-1929
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950, // 1930-1939
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557, // 1940-1949
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0, // 1950-1959
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0, // 1960-1969
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6, // 1970-1979
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570, // 1980-1989
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0, // 1990-1999
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5, // 2000-2009
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0, // 2050-2059
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4, // 2060-2069
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0, // 2070-2079
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160, // 2080-2089
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252, // 2090-2099
        0x0d520                                                                                          // 2100
    )

    private fun info(year: Int): Int = LUNAR_INFO[year - MIN_YEAR]

    /** 该农历年闰哪个月，0 表示无闰月。 */
    private fun leapMonthOf(year: Int): Int = (info(year) and 0xf)

    /** 该农历年闰月的天数（29/30），无闰月返回 0。 */
    private fun leapDays(year: Int): Int {
        if (leapMonthOf(year) == 0) return 0
        return if ((info(year) and 0x10000) != 0) 30 else 29
    }

    /** 该农历年某个普通月（1..12）的天数。 */
    private fun monthDays(year: Int, month: Int): Int =
        if ((info(year) and (0x10000 shr month)) != 0) 30 else 29

    /** 该农历年一整年的天数（353~385）。 */
    private fun yearDays(year: Int): Int {
        var sum = 348 // 12 个月按 29 天计
        for (i in 0 until 12) {
            if ((info(year) and (0x8000 shr i)) != 0) sum++
        }
        return sum + leapDays(year)
    }

    /** 公历 -> 农历；超出范围返回 null */
    fun toLunar(solar: LocalDate): LunarDate? {
        if (solar.isBefore(BASE_DATE) || solar.isAfter(MAX_SOLAR_DATE)) return null
        var offset = (solar.toEpochDay() - BASE_DATE.toEpochDay()).toInt()

        var year = MIN_YEAR
        while (year <= MAX_YEAR) {
            val days = yearDays(year)
            if (offset < days) break
            offset -= days
            year++
        }
        if (year > MAX_YEAR) return null

        // 依次遍历普通月；闰月紧跟在与其同号的普通月之后
        for (month in 1..12) {
            val normalDays = monthDays(year, month)
            if (offset < normalDays) return LunarDate(year, month, offset + 1, false)
            offset -= normalDays

            if (month == leapMonthOf(year)) {
                val leap = leapDays(year)
                if (offset < leap) return LunarDate(year, month, offset + 1, true)
                offset -= leap
            }
        }
        return null
    }

    /** 农历 -> 公历；该年没有指定闰月、日期非法、超出范围时返回 null */
    fun toSolar(lunar: LunarDate): LocalDate? =
        toSolar(lunar.year, lunar.month, lunar.day, lunar.isLeapMonth)

    /** 便捷重载 */
    fun toSolar(year: Int, month: Int, day: Int, isLeapMonth: Boolean = false): LocalDate? {
        if (year !in MIN_YEAR..MAX_YEAR) return null
        if (month !in 1..12) return null
        if (day !in 1..30) return null
        if (isLeapMonth && leapMonthOf(year) != month) return null

        var offset = 0L
        for (y in MIN_YEAR until year) offset += yearDays(y).toLong()

        for (m in 1..12) {
            // 普通月
            if (m == month && !isLeapMonth) {
                if (day > monthDays(year, m)) return null
                return solarFromOffset(offset + day - 1)
            }
            offset += monthDays(year, m).toLong()

            // 闰月（紧跟在同号普通月之后）
            if (m == leapMonthOf(year)) {
                if (m == month && isLeapMonth) {
                    if (day > leapDays(year)) return null
                    return solarFromOffset(offset + day - 1)
                }
                offset += leapDays(year).toLong()
            }
        }
        return null
    }

    private fun solarFromOffset(days: Long): LocalDate? {
        val solar = BASE_DATE.plusDays(days)
        return if (solar.isAfter(MAX_SOLAR_DATE)) null else solar
    }

    /**
     * 从 from（含当天）起，下一个「农历月日」对应的公历日期。
     * 依次尝试 from 所在农历年及其后几年（最多 8 年）。
     * isLeapMonth=true 但某年无该闰月时，回落到该年的普通月。
     * 找不到返回 null。
     */
    fun nextSolar(month: Int, day: Int, isLeapMonth: Boolean, from: LocalDate): LocalDate? {
        val start = toLunar(from) ?: return null
        for (k in 0 until 8) {
            val year = start.year + k
            if (year > MAX_YEAR) break
            val useLeap = isLeapMonth && leapMonthOf(year) == month
            val candidate = toSolar(year, month, day, useLeap)
            if (candidate != null && !candidate.isBefore(from)) return candidate
        }
        return null
    }

    private val MONTH_NAMES = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")
    private val DAY_TENS = arrayOf("初", "十", "廿", "卅")
    private val DAY_DIGITS = arrayOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")

    /**
     * 中文标签，如 "正月初一"、"腊月廿三"、"闰二月初十"、"五月三十"。
     * 十日/二十日/三十日按民间习惯分别写作 初十/二十/三十（DAY_TENS 中的 卅 保留自经典速查表）。
     * 参数越界时返回空串，不抛异常。
     */
    fun label(month: Int, day: Int, isLeapMonth: Boolean = false): String {
        if (month !in 1..12 || day !in 1..30) return ""
        val text = StringBuilder()
        if (isLeapMonth) text.append('闰')
        text.append(MONTH_NAMES[month - 1]).append('月')
        when (day) {
            10 -> text.append("初十")
            20 -> text.append("二十")
            30 -> text.append("三十")
            else -> text.append(DAY_TENS[day / 10]).append(DAY_DIGITS[day % 10])
        }
        return text.toString()
    }

    /** 供 UI 展示：公历日期对应的农历中文标签，超范围返回 null */
    fun labelOf(solar: LocalDate): String? {
        val lunar = toLunar(solar) ?: return null
        return label(lunar.month, lunar.day, lunar.isLeapMonth)
    }
}
