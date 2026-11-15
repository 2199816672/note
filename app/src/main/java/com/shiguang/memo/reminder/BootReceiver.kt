package com.shiguang.memo.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shiguang.memo.MemorandaApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 开机或应用更新后，重新调度所有未过期的提醒。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val app = context.applicationContext as? MemorandaApp ?: return
        val repo = app.container.noteRepository

        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            runCatching {
                // 用「全部提醒」而不是「未来提醒」：重复提醒的首次时间可能已经过去，
                // schedule() 会自动把它推到下一个周期；用 upcomingReminders 会让它们永远丢失。
                repo.allReminders.first().forEach {
                    ReminderScheduler.schedule(context, it.note)
                }
            }
        }
    }
}
