package com.shiguang.memo.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.model.RepeatMode

/**
 * 基于 AlarmManager 的提醒调度。
 *
 * 设计要点（v3 重写）：
 * 1. 不再用 `setRepeating`：系统会把重复闹钟打散，且「每年」按 365 天算会逐年偏移。
 *    改为每次只登记一个精确闹钟，触发后由 [ReminderReceiver] 调用 [scheduleNext]
 *    按 Calendar 推到下一次（自动处理闰年、大小月）。
 * 2. 过去的重复提醒会自动落到下一个周期，而不是永远丢失；一次性过期提醒不弹。
 * 3. 精确闹钟权限被关闭时自动降级，避免「保存笔记」直接崩溃。
 * 4. 送达方式、铃声、短信号码全部写进 Intent extras，接收端无需读数据库。
 */
object ReminderScheduler {

    const val ACTION = "com.shiguang.memo.REMINDER"

    const val EXTRA_NOTE_ID = "noteId"
    const val EXTRA_TITLE = "title"
    const val EXTRA_CONTENT = "content"
    const val EXTRA_MODE = "reminderMode"
    const val EXTRA_RINGTONE = "ringtoneUri"
    const val EXTRA_SMS_NUMBER = "smsNumber"
    const val EXTRA_REPEAT = "reminderRepeat"
    const val EXTRA_TRIGGER_AT = "triggerAt"
    const val EXTRA_LUNAR = "isLunar"
    const val EXTRA_TARGET_DATE = "targetDate"

    private val flag =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT

    private fun alarmManager(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(context: Context, source: Intent, noteId: String): PendingIntent {
        val intent = Intent(source).apply {
            setClass(context, ReminderReceiver::class.java)
            action = ACTION
        }
        return PendingIntent.getBroadcast(context, noteId.hashCode(), intent, flag)
    }

    private fun buildIntent(note: NoteEntity, triggerAt: Long) = Intent().apply {
        putExtra(EXTRA_NOTE_ID, note.id)
        putExtra(EXTRA_TITLE, note.title.ifBlank { "拾光提醒" })
        putExtra(EXTRA_CONTENT, note.content)
        putExtra(EXTRA_MODE, note.reminderMode)
        putExtra(EXTRA_RINGTONE, note.ringtoneUri)
        putExtra(EXTRA_SMS_NUMBER, note.smsNumber)
        putExtra(EXTRA_REPEAT, note.reminderRepeat)
        putExtra(EXTRA_TRIGGER_AT, triggerAt)
        // 农历每年重复需要在「响过之后」重新换算下一年的公历日期，
        // 接收器拿不到数据库里的笔记，所以这两个值必须随 Intent 一起带走。
        putExtra(EXTRA_LUNAR, note.isLunar)
        note.targetDate?.let { putExtra(EXTRA_TARGET_DATE, it) }
    }

    private fun canScheduleExact(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager(context)?.canScheduleExactAlarms() == true
        } else true

    private fun setOne(context: Context, source: Intent, noteId: String, at: Long) {
        val am = alarmManager(context) ?: return
        val pi = pendingIntent(context, source, noteId)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** 过去的时间推到下一个周期；一次性提醒原样返回。计算逻辑在 [ReminderTimeCalculator] */
    fun nextOccurrence(time: Long, repeat: Int): Long =
        ReminderTimeCalculator.nextOccurrence(time, repeat)

    fun schedule(context: Context, note: NoteEntity) {
        val time = note.reminderTime ?: return
        if (alarmManager(context) == null) return
        val repeat = RepeatMode.from(note.reminderRepeat)
        val now = System.currentTimeMillis()
        val lunarYearly = repeat == RepeatMode.YEARLY && note.isLunar && note.targetDate != null
        val triggerAt = if (lunarYearly) {
            LunarReminderCalculator.nextOccurrence(time, note.targetDate!!, now)
                ?: nextOccurrence(time, note.reminderRepeat)
        } else nextOccurrence(time, note.reminderRepeat)

        if (repeat == RepeatMode.NONE && triggerAt <= now) {
            cancel(context, note.id)
            return
        }
        setOne(context, buildIntent(note, triggerAt), note.id, triggerAt)
    }

    /** 提醒响过之后，为重复提醒登记下一次（由接收器调用） */
    fun scheduleNext(context: Context, fired: Intent) {
        val repeat = fired.getIntExtra(EXTRA_REPEAT, 0)
        if (RepeatMode.from(repeat) == RepeatMode.NONE) return
        val noteId = fired.getStringExtra(EXTRA_NOTE_ID) ?: return
        val firedAt = fired.getLongExtra(EXTRA_TRIGGER_AT, System.currentTimeMillis())

        val lunarYearly = repeat == RepeatMode.YEARLY.value &&
                fired.getBooleanExtra(EXTRA_LUNAR, false) &&
                fired.hasExtra(EXTRA_TARGET_DATE)
        val next = if (lunarYearly) {
            LunarReminderCalculator.nextAfterFire(
                firedAt, fired.getLongExtra(EXTRA_TARGET_DATE, 0L)
            ) ?: ReminderTimeCalculator.nextAfterFire(firedAt, repeat)
        } else ReminderTimeCalculator.nextAfterFire(firedAt, repeat)

        val nextIntent = Intent(fired).apply { putExtra(EXTRA_TRIGGER_AT, next) }
        setOne(context, nextIntent, noteId, next)
    }

    /** 「稍后提醒」：10 分钟后只再响一次，不影响原来的重复规则 */
    fun snooze(context: Context, fired: Intent) {
        val noteId = fired.getStringExtra(EXTRA_NOTE_ID) ?: return
        val nextIntent = Intent(fired).apply {
            putExtra(EXTRA_REPEAT, RepeatMode.NONE.value)
            putExtra(EXTRA_TRIGGER_AT, System.currentTimeMillis() + 10 * 60 * 1000L)
        }
        setOne(context, nextIntent, noteId, System.currentTimeMillis() + 10 * 60 * 1000L)
    }

    fun cancel(context: Context, noteId: String) {
        val am = alarmManager(context) ?: return
        // PendingIntent 的匹配会比对 component / action，必须与登记时完全一致，
        // 否则 cancel 静默失败，删掉笔记后闹钟还会响。
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        am.cancel(pendingIntent(context, intent, noteId))
    }
}
