package com.shiguang.memo

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.shiguang.memo.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * 应用入口：初始化数据库、仓库、设置、通知渠道与自动备份协调器。
 *
 * [appScope] 独立于任何 Activity，保证「退出 App 时」那次自动备份不会因为
 * Activity 销毁而被取消。
 */
class MemorandaApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createReminderChannels()
        appScope.launch {
            container.noteRepository.ensureDefaultCategories()
        }
        // 笔记内容变化 → 自动备份协调器做一次去抖备份
        container.noteRepository.dataChanges
            .onEach { container.autoBackup.onDataChanged() }
            .launchIn(appScope)
    }

    private fun createReminderChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)

        // Android 8 起声音 / 震动由渠道决定，Builder 上设置会被忽略。
        // 普通渠道以前只给了 IMPORTANCE_HIGH 却没配声音，息屏时几乎察觉不到，
        // 这里补上默认通知音与震动，保证「通知栏提醒」也有存在感。
        val normalAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val normal = NotificationChannel(
            CHANNEL_ID, "拾光提醒", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "笔记与纪念日提醒"
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), normalAttrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 150, 250)
            setShowBadge(true)
        }
        manager.createNotificationChannel(normal)

        // 闹钟渠道：即使全屏权限被系统限制，通知本身也要能响
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val alarm = NotificationChannel(
            CHANNEL_ALARM_ID, "闹钟提醒", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "像闹钟一样响铃的提醒"
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400)
            setShowBadge(true)
        }
        manager.createNotificationChannel(alarm)
    }

    companion object {
        const val CHANNEL_ID = "memo_reminder_channel"
        const val CHANNEL_ALARM_ID = "memo_alarm_channel"
    }
}
