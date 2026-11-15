package com.shiguang.memo.reminder

import android.content.Context
import com.shiguang.memo.MemorandaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 全量重新登记提醒。
 *
 * 使用场景：开机 / 应用更新 / 系统时间与时区变化 / 精确闹钟权限被重新授予 /
 * 用户从系统设置页返回 App。这些时刻之前登记的闹钟可能已被系统取消或被降级成
 * 不精确闹钟，必须重新用当前权限状态登记一次。
 *
 * 用 Application 级 appScope 而不是 BroadcastReceiver 里临时 new 出来的 Scope，
 * 配合 [goAsync] 的 PendingResult，保证接收器返回后协程不会被系统连进程一起回收。
 */
object ReminderRescheduler {

    private const val MIN_INTERVAL_MS = 20_000L

    @Volatile
    private var lastRunAt = 0L

    /**
     * @param force 忽略节流（开机、时间变化、用户手动点「重新登记」时为 true）
     * @param onDone 协程结束后的回调，BroadcastReceiver 在这里调用 PendingResult.finish()
     */
    fun rescheduleAll(context: Context, force: Boolean = false, onDone: (() -> Unit)? = null) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRunAt < MIN_INTERVAL_MS) {
            onDone?.invoke()
            return
        }
        lastRunAt = now

        val app = context.applicationContext as? MemorandaApp
        if (app == null) {
            onDone?.invoke()
            return
        }
        app.appScope.launch {
            try {
                // 用「全部提醒」而不是「未来提醒」：重复提醒首次时间可能已经过去，
                // schedule() 会自动推到下一个周期，用 upcoming 会让它们永远丢失。
                val reminders = app.container.noteRepository.allReminders.first()
                reminders.forEach { ReminderScheduler.schedule(app, it.note) }
            } catch (_: Throwable) {
                // 开机直达设备加密存储未解锁等极端情况：不崩溃，等下一次 BOOT_COMPLETED
            } finally {
                onDone?.invoke()
            }
        }
    }
}
