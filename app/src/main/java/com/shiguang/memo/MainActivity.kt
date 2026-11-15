package com.shiguang.memo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.shiguang.memo.reminder.ReminderRescheduler
import com.shiguang.memo.ui.AppRoot

class MainActivity : ComponentActivity() {

    /** 通知 / 闹钟点击后要打开的笔记 id，用 State 承载以便 onNewIntent 也能刷新界面 */
    private val pendingNoteId = mutableStateOf<String?>(null)

    /** 通知 / 首次启动向导要打开的全屏子页（提醒自检 / 使用指南） */
    private val pendingScreen = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MemorandaApp
        pendingNoteId.value = intent?.getStringExtra(EXTRA_OPEN_NOTE)
        pendingScreen.value = intent?.getStringExtra(EXTRA_OPEN_SCREEN)

        setContent {
            AppRoot(
                app = app,
                openNoteId = pendingNoteId.value,
                openScreen = pendingScreen.value,
                onScreenHandled = { pendingScreen.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNoteId.value = intent.getStringExtra(EXTRA_OPEN_NOTE)
        intent.getStringExtra(EXTRA_OPEN_SCREEN)?.let { pendingScreen.value = it }
    }

    /**
     * 从系统设置页回来时（用户刚授予通知 / 精确闹钟 / 电池白名单），
     * 把之前被降级登记、或已被系统取消的闹钟重新用当前权限登记一遍。
     * ReminderRescheduler 内部有 20s 节流，切页面不会反复重排。
     */
    override fun onResume() {
        super.onResume()
        ReminderRescheduler.rescheduleAll(this)
    }

    companion object {
        const val EXTRA_OPEN_NOTE = "openNoteId"
        const val EXTRA_OPEN_SCREEN = "openScreen"
    }
}
