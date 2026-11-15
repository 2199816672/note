package com.shiguang.memo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.shiguang.memo.ui.AppRoot

class MainActivity : ComponentActivity() {

    /** 通知 / 闹钟点击后要打开的笔记 id，用 State 承载以便 onNewIntent 也能刷新界面 */
    private val pendingNoteId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MemorandaApp
        pendingNoteId.value = intent?.getStringExtra(EXTRA_OPEN_NOTE)

        setContent {
            AppRoot(app = app, openNoteId = pendingNoteId.value)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNoteId.value = intent.getStringExtra(EXTRA_OPEN_NOTE)
    }

    companion object {
        const val EXTRA_OPEN_NOTE = "openNoteId"
    }
}
