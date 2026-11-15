package com.shiguang.memo.reminder

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机 / 应用更新 / 系统时间与时区变化 / 精确闹钟权限变化后，重新登记所有提醒。
 *
 * 必须有 `goAsync()`：以前在 onReceive 里临时 new 一个 CoroutineScope 读 Room，
 * 接收器一返回系统就认为广播处理完毕，刚开机内存紧张时进程可能连同协程一起被回收，
 * 结果就是「重启之后所有提醒都不响了」。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in RELEVANT_ACTIONS) return

        val pending = goAsync()
        ReminderRescheduler.rescheduleAll(context, force = true) {
            try {
                pending.finish()
            } catch (_: Throwable) {
                // 系统已经超时自动 finish 时忽略
            }
        }
    }

    private companion object {
        val RELEVANT_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            // 部分厂商快速开机不派发 BOOT_COMPLETED
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON"
        )
    }
}
