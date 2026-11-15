package com.shiguang.memo.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.shiguang.memo.MainActivity
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.model.ReminderChannel

/**
 * 提醒广播：按用户在笔记里选的送达方式分发。
 *
 * - 通知栏：高优先级通知，点开直达笔记
 * - 闹钟：高优先级全屏通知拉起响铃页，可自定义铃声、稍后提醒
 * - 短信草稿：通知点击后打开系统短信应用并预填内容，由用户自己按发送
 *
 * 关键兜底：Android 13+ 没有通知权限时 `notify()` 会被系统**静默丢弃**，
 * 这时候尽力直接拉起响铃页（AlarmManager 精确闹钟允许后台启动组件），
 * 保证「一定要提醒到用户」而不是什么都没发生。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != ReminderScheduler.ACTION) return
        val noteId = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_ID) ?: return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "拾光提醒"
        val content = intent.getStringExtra(ReminderScheduler.EXTRA_CONTENT) ?: ""
        val mode = intent.getIntExtra(ReminderScheduler.EXTRA_MODE, 0)
        val ringtoneUri = intent.getStringExtra(ReminderScheduler.EXTRA_RINGTONE)
        val smsNumber = intent.getStringExtra(ReminderScheduler.EXTRA_SMS_NUMBER)
        val summary = content.ifBlank { "有一个提醒到了" }

        // 短暂持锁，保证通知发布 / 响铃页拉起这段窗口里 CPU 不重新休眠
        val wakeLock = acquireWakeLock(context)
        try {
            val canNotify = ReminderHealth.canPostNotifications(context)
            if (!canNotify) {
                // 通知发不出去时，最后再试一次直接弹响铃页（部分 ROM 允许精确闹钟后台启动）
                runCatching {
                    context.startActivity(
                        Intent(intent).apply {
                            setClass(context, AlarmRingingActivity::class.java)
                            putExtra(AlarmRingingActivity.EXTRA_RINGTONE, ringtoneUri)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                    )
                }
            }

            when (ReminderChannel.from(mode)) {
                ReminderChannel.NOTIFICATION -> showNotification(
                    context, noteId, title, summary, openNotePendingIntent(context, noteId)
                )

                ReminderChannel.ALARM -> showAlarm(context, intent, noteId, title, summary, ringtoneUri)
                ReminderChannel.SMS -> showSms(context, noteId, title, summary, smsNumber)
            }

            // 重复提醒：响过之后按 Calendar 推算并登记下一次
            ReminderScheduler.scheduleNext(context, intent)
        } finally {
            wakeLock?.let {
                runCatching { if (it.isHeld) it.release() }
            }
        }
    }

    private fun acquireWakeLock(context: Context): PowerManager.WakeLock? {
        val pm = context.getSystemService(PowerManager::class.java) ?: return null
        return runCatching {
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Memoranda:ReminderDelivery").apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }.getOrNull()
    }

    private fun openNotePendingIntent(context: Context, noteId: String): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // 自检用的测试提醒没有真实笔记，直接回首页，别打开一个不存在的编辑器
            if (noteId != ReminderScheduler.TEST_NOTE_ID) {
                putExtra(MainActivity.EXTRA_OPEN_NOTE, noteId)
            }
        }
        return PendingIntent.getActivity(
            context, noteId.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ringingIntent(context: Context, source: Intent, ringtoneUri: String?) =
        Intent(source).apply {
            setClass(context, AlarmRingingActivity::class.java)
            putExtra(AlarmRingingActivity.EXTRA_RINGTONE, ringtoneUri)
        }

    private fun showAlarm(
        context: Context,
        source: Intent,
        noteId: String,
        title: String,
        summary: String,
        ringtoneUri: String?
    ) {
        val ringing = ringingIntent(context, source, ringtoneUri)
        val fullScreen = PendingIntent.getActivity(
            context, noteId.hashCode() xor 0x51A1, ringing,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // 全屏通知权限被关（Android 14 常见）时，系统只显示一条横幅；
        // 让点击横幅也能打开响铃页，而不是打开笔记后就没声音了。
        val tapToRing = PendingIntent.getActivity(
            context, noteId.hashCode() xor 0x51A2, ringing,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MemorandaApp.CHANNEL_ALARM_ID)
            .setSmallIcon(com.shiguang.memo.R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(tapToRing)
            .setFullScreenIntent(fullScreen, true)
            .setAutoCancel(true)
            .addAction(
                com.shiguang.memo.R.drawable.ic_launcher_foreground, "响起铃声",
                tapToRing
            )
            .addAction(
                com.shiguang.memo.R.drawable.ic_launcher_foreground, "打开笔记",
                openNotePendingIntent(context, noteId)
            )
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(noteId.hashCode(), notification)
    }

    private fun showSms(
        context: Context,
        noteId: String,
        title: String,
        summary: String,
        number: String?
    ) {
        val body = if (title.isBlank()) summary else "$title\n$summary"
        val sms = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${number.orEmpty()}")
            putExtra("sms_body", body)
        }
        val chooser = Intent.createChooser(sms, "发送提醒短信")
        val sendIntent = PendingIntent.getActivity(
            context, noteId.hashCode() xor 0x5A5A, chooser,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MemorandaApp.CHANNEL_ID)
            .setSmallIcon(com.shiguang.memo.R.drawable.ic_launcher_foreground)
            .setContentTitle("短信提醒 · $title")
            .setContentText("点这里打开短信，内容已帮你写好（不会自动发送）")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(sendIntent)
            .setAutoCancel(true)
            .addAction(
                com.shiguang.memo.R.drawable.ic_launcher_foreground, "打开笔记",
                openNotePendingIntent(context, noteId)
            )
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(noteId.hashCode(), notification)
    }

    private fun showNotification(
        context: Context,
        noteId: String,
        title: String,
        summary: String,
        contentIntent: PendingIntent
    ) {
        val notification = NotificationCompat.Builder(context, MemorandaApp.CHANNEL_ID)
            .setSmallIcon(com.shiguang.memo.R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(noteId.hashCode(), notification)
    }
}
