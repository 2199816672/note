package com.shiguang.memo.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.shiguang.memo.MainActivity
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.model.ReminderChannel

/**
 * 提醒广播：按用户在笔记里选的送达方式分发。
 *
 * - 通知栏：普通高优先级通知，点开直达笔记
 * - 闹钟：高优先级全屏通知拉起响铃页，可自定义铃声、稍后提醒
 * - 短信草稿：通知点击后打开系统短信应用并预填内容，由用户自己按发送
 *   （Android 不允许普通应用后台静默发短信，这样既符合需求又不越权、不产生资费）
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

        when (ReminderChannel.from(mode)) {
            ReminderChannel.NOTIFICATION -> showNotification(
                context, noteId, title, summary, openNotePendingIntent(context, noteId)
            )
            ReminderChannel.ALARM -> showAlarm(context, intent, noteId, title, summary, ringtoneUri)
            ReminderChannel.SMS -> showSms(context, noteId, title, summary, smsNumber)
        }

        // 重复提醒：响过之后按 Calendar 推算并登记下一次
        ReminderScheduler.scheduleNext(context, intent)
    }

    private fun openNotePendingIntent(context: Context, noteId: String): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOTE, noteId)
        }
        return PendingIntent.getActivity(
            context, noteId.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showAlarm(
        context: Context,
        source: Intent,
        noteId: String,
        title: String,
        summary: String,
        ringtoneUri: String?
    ) {
        val ringing = Intent(source).apply {
            setClass(context, AlarmRingingActivity::class.java)
            putExtra(AlarmRingingActivity.EXTRA_RINGTONE, ringtoneUri)
        }
        val fullScreen = PendingIntent.getActivity(
            context, noteId.hashCode() xor 0x51A1, ringing,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MemorandaApp.CHANNEL_ALARM_ID)
            .setSmallIcon(com.shiguang.memo.R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openNotePendingIntent(context, noteId))
            .setFullScreenIntent(fullScreen, true)
            .setAutoCancel(true)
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
