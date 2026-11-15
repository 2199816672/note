package com.shiguang.memo.ui.notes

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalOnAccentColor
import com.shiguang.memo.ui.util.formatDate
import com.shiguang.memo.ui.util.reminderLabel
import java.util.Calendar
import java.util.TimeZone

/* ---------------- 纯计算（与 Android / Compose 解耦，可单元测试） ---------------- */

data class ReminderPreset(val label: String, val at: Long)

/**
 * 快捷时间预设。全部基于传入的基准值与 [zone] 计算，不读系统时间，便于测试边界情况。
 *
 * v1.1 的两条硬性规则：
 * 1. 有目标日期（倒数日 / 纪念日 / 生日）时，所有快捷项都相对**目标日期**算，
 *    而不是相对今天 —— 旧实现不管用户选了哪天，一律 `System.currentTimeMillis()` 起步。
 * 2. 没有目标日期时，快捷项相对**当前选中的日期**算，切换日期条后预设会跟着变；
 *    旧实现的预设在弹窗打开时就算死了，点它完全无视用户刚选的日期。
 */
object ReminderPresets {

    fun inOneHour(now: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, 1)
        }
        return cal.timeInMillis
    }

    /** 相对今天的第 [dayOffset] 天，[hour]:[minute] */
    fun at(now: Long, dayOffset: Int, hour: Int, minute: Int, zone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return cal.timeInMillis
    }

    /** 今天的 [hour] 点；若已过则顺延到明天 */
    fun tonightAt(now: Long, hour: Int, zone: TimeZone = TimeZone.getDefault()): Long {
        val today = at(now, 0, hour, 0, zone)
        return if (today > now) today else at(now, 1, hour, 0, zone)
    }

    /** 下一个星期 [weekday]（Calendar.MONDAY 等）；今天正好是这天则取下一周 */
    fun nextWeekday(
        now: Long,
        weekday: Int,
        hour: Int,
        minute: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val delta = ((weekday - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7).let { if (it == 0) 7 else it }
        cal.add(Calendar.DAY_OF_YEAR, delta)
        return cal.timeInMillis
    }

    /** 老版本预设，保留给回归测试与「无目标日期」的对照 */
    fun all(now: Long, zone: TimeZone = TimeZone.getDefault()): List<ReminderPreset> = listOf(
        ReminderPreset("1 小时后", inOneHour(now, zone)),
        ReminderPreset("今晚 20:00", tonightAt(now, 20, zone)),
        ReminderPreset("明早 9:00", at(now, 1, 9, 0, zone)),
        ReminderPreset("下周一 9:00", nextWeekday(now, Calendar.MONDAY, 9, 0, zone))
    )

    /** 从 [now] 起的连续 [count] 天（每天本地 0 点），用于日期快捷条 */
    fun upcomingDays(now: Long, count: Int, zone: TimeZone = TimeZone.getDefault()): List<Long> {
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return List(count) { i ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, i)
            c.timeInMillis
        }
    }

    /** 把「某天 0 点」与「时分」合成为最终提醒时间 */
    fun combine(
        dayMillis: Long,
        hour: Int,
        minute: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): Long = Calendar.getInstance(zone).apply {
        timeInMillis = dayMillis
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun midnight(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(zone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /** 按日历日平移（不能直接减 86400000，夏令时那天会偏一天） */
    fun shiftDays(
        dayMillis: Long,
        offset: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): Long = Calendar.getInstance(zone).apply {
        timeInMillis = dayMillis
        add(Calendar.DAY_OF_YEAR, offset)
    }.timeInMillis

    /** 目标日期前 [before] 天到后 [after] 天，给「提前提醒」的日期快捷条 */
    fun daysAround(
        anchorDay: Long,
        before: Int,
        after: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): List<Long> = (-before..after).map { shiftDays(anchorDay, it, zone) }

    /**
     * 有目标日期时的快捷预设：当天 / 提前 1 天 / 提前 2 天 / 提前 3 天。
     * 时分取表盘当前值，所以用户先拨了时间再点预设也会保留那个时间。
     */
    fun relativeToTarget(
        anchorDay: Long,
        hour: Int,
        minute: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): List<ReminderPreset> {
        val hm = String.format("%02d:%02d", hour, minute)
        return (0..3).map { n ->
            val day = shiftDays(anchorDay, -n, zone)
            val label = if (n == 0) "当天 $hm" else "提前 $n 天"
            ReminderPreset(label, combine(day, hour, minute, zone))
        }
    }

    /** 无目标日期时，快捷项相对当前选中的日期算，切换日期后立即跟着变 */
    fun forDay(
        selectedDay: Long,
        defaultHour: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): List<ReminderPreset> {
        val hour = defaultHour.coerceIn(0, 23)
        val evening = if (hour == 20) 12 else 20
        return listOf(
            ReminderPreset("当天 $hour:00", combine(selectedDay, hour, 0, zone)),
            ReminderPreset("当天 $evening:00", combine(selectedDay, evening, 0, zone)),
            ReminderPreset("次日 $hour:00", combine(shiftDays(selectedDay, 1, zone), hour, 0, zone)),
            ReminderPreset(
                "下周一 $hour:00",
                nextWeekday(
                    combine(selectedDay, 12, 0, zone),
                    Calendar.MONDAY, hour, 0, zone
                )
            )
        )
    }
}

/* ---------------- UTC / 本地日期互转（DatePicker 用 UTC 零点） ---------------- */

/** 把本地日期转成 DatePicker 使用的 UTC 零点，避免选完差一天 */
internal fun utcMidnightOf(
    year: Int,
    month: Int,
    day: Int,
    zone: TimeZone = TimeZone.getDefault()
): Long {
    // 先取该本地日期，再换算成 UTC 日历上的年月日
    val local = Calendar.getInstance(zone).apply {
        clear()
        set(year, month, day)
    }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}

internal fun localDateToUtc(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
    return utcMidnightOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), zone)
}

internal fun utcToYmd(utcMillis: Long): Triple<Int, Int, Int> {
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
}

/** DatePicker 回调给的是 UTC 零点，转回本地 0 点 */
internal fun utcToLocalDay(utcMillis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val (y, m, d) = utcToYmd(utcMillis)
    return Calendar.getInstance(zone).apply {
        clear()
        set(y, m, d)
    }.timeInMillis
}

/* ---------------- 通用日期对话框（倒数日 / 纪念日共用） ---------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemoDatePickerDialog(
    initialTimeMillis: Long?,
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val accent = LocalAccentColor.current
    val state = rememberDatePickerState(
        initialSelectedDateMillis = localDateToUtc(initialTimeMillis ?: System.currentTimeMillis())
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onConfirm(utcToLocalDay(it)) }
            }) { Text(confirmLabel, color = accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    ) {
        DatePicker(
            state = state,
            title = {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                )
            }
        )
    }
}

/* ---------------- 全新提醒时间选择器 ---------------- */

/**
 * 一步到位的提醒时间选择：
 * - 顶部大号时间预览，跟着底部表盘实时变化；
 * - [anchorDate] 为用户在笔记里选好的目标日期。传了它，所有快捷项都按
 *   「当天 / 提前 1~3 天」相对目标日期计算，不再以今天为基准；
 * - 没传时，快捷项相对当前选中的日期计算，切换日期条后实时更新；
 * - 表盘沿用主题强调色，选到过去的时间就地内联提示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderDateTimeDialog(
    initialTimeMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    anchorDate: Long? = null,
    defaultLeadDays: Int = 1,
    defaultHour: Int = 9
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val now = remember { System.currentTimeMillis() }

    val anchorDay = anchorDate?.let { ReminderPresets.midnight(it) }
    val today = remember { ReminderPresets.midnight(now) }
    // 默认落在「目标日期提前 N 天」，但不早于今天，避免一打开就是个过去时间
    val defaultDay = anchorDay?.let {
        maxOf(ReminderPresets.shiftDays(it, -defaultLeadDays.coerceIn(0, 7)), today)
    } ?: today
    val initialHour = defaultHour.coerceIn(0, 23)
    val initial = initialTimeMillis?.takeIf { it > now }
        ?: if (anchorDay != null) ReminderPresets.combine(defaultDay, initialHour, 0)
        else ReminderPresets.inOneHour(now)

    var selectedDay by remember { mutableStateOf(ReminderPresets.midnight(initial)) }
    var showFullCalendar by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val startCal = Calendar.getInstance().apply { timeInMillis = initial }
    val timeState = rememberTimePickerState(
        initialHour = startCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = startCal.get(Calendar.MINUTE),
        is24Hour = is24Hour
    )
    val days = if (anchorDay != null) {
        ReminderPresets.daysAround(anchorDay, before = 3, after = 0)
    } else {
        ReminderPresets.upcomingDays(now, 7)
    }
    // 每次重组都按当前选中日期重算，旧实现 remember{} 把预设钉死在弹窗打开瞬间
    val presets = if (anchorDay != null) {
        ReminderPresets.relativeToTarget(anchorDay, timeState.hour, timeState.minute)
    } else {
        ReminderPresets.forDay(selectedDay, initialHour)
    }

    val previewAt = ReminderPresets.combine(selectedDay, timeState.hour, timeState.minute)
    val timeText = String.format("%02d:%02d", timeState.hour, timeState.minute)

    fun submit(at: Long) {
        if (at <= now) error = "这个时间已经过去啦，换个未来的时间吧"
        else onConfirm(at)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 660.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 标题
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Alarm, null, tint = accent, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("设置提醒", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (anchorDay != null) "以目标日期 ${formatDate(anchorDay)} 为基准"
                            else "选个合适的时间，到点温柔提醒你",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, "关闭", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // 大号时间预览：整个对话框的视觉重心
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            timeText,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                            lineHeight = 46.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${formatDate(previewAt)} · ${reminderLabel(previewAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 一键预设
                PickerLabel(if (anchorDay != null) "提前多久提醒" else "快捷设定")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { submit(preset.at) },
                            label = { Text(preset.label) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = accent,
                                containerColor = accent.copy(alpha = 0.08f)
                            )
                        )
                    }
                }

                // 日期快捷条
                PickerLabel(if (anchorDay != null) "目标日期附近" else "日期")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    days.forEachIndexed { index, day ->
                        val label = if (anchorDay != null) {
                            val before = days.size - 1 - index
                            (if (before == 0) "当天" else "提前 $before 天") + " " + monthDay(day)
                        } else dayChipLabel(index, day)
                        FilterChip(
                            selected = selectedDay == day,
                            onClick = { selectedDay = day; error = null },
                            label = { Text(label) },
                            shape = ChipShape
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showFullCalendar = true },
                        label = { Text("其它日期") },
                        leadingIcon = {
                            Icon(Icons.Filled.Event, null, modifier = Modifier.size(15.dp))
                        },
                        shape = ChipShape
                    )
                }

                // 时间表盘：颜色由 MaterialTheme.colorScheme.primary 自动跟随主题色
                PickerLabel("时间")
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }

                if (error != null) {
                    Text(
                        error!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            submit(ReminderPresets.combine(selectedDay, timeState.hour, timeState.minute))
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = LocalOnAccentColor.current
                        )
                    ) { Text("设定提醒") }
                }
            }
        }
    }

    if (showFullCalendar) {
        MemoDatePickerDialog(
            initialTimeMillis = selectedDay,
            title = "选择提醒日期",
            confirmLabel = "选好了",
            onDismiss = { showFullCalendar = false },
            onConfirm = { day ->
                selectedDay = day
                error = null
                showFullCalendar = false
            }
        )
    }
}

@Composable
private fun PickerLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalAccentColor.current
    )
}

private fun monthDay(dayMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
    return "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
}

private fun dayChipLabel(index: Int, dayMillis: Long): String {
    val label = when (index) {
        0 -> "今天"
        1 -> "明天"
        2 -> "后天"
        else -> {
            val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
            "周" + when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "日"
                Calendar.MONDAY -> "一"
                Calendar.TUESDAY -> "二"
                Calendar.WEDNESDAY -> "三"
                Calendar.THURSDAY -> "四"
                Calendar.FRIDAY -> "五"
                else -> "六"
            }
        }
    }
    return "$label ${monthDay(dayMillis)}"
}
