package com.shiguang.memo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.data.settings.AppAppearance
import com.shiguang.memo.ui.navigation.AppNav
import com.shiguang.memo.ui.theme.AppBackground
import com.shiguang.memo.ui.theme.MemorandaTheme

@Composable
fun AppRoot(app: MemorandaApp, openNoteId: String? = null) {
    val repo: NoteRepository = remember { app.container.noteRepository }
    val appearance by app.container.userSettings.appearance
        .collectAsStateWithLifecycle(initialValue = AppAppearance())
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Android 13+ 必须运行时申请通知权限，否则提醒、闹钟都看不到
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 用户拒绝时，设置提醒的界面会给出提示 */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // 进入 / 退出 App 各触发一次静默自动备份；用 Application 级 scope 写文件，
    // Activity 销毁也不会打断正在进行的那次备份。
    DisposableEffect(lifecycleOwner, app) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> app.container.autoBackup.onEnter()
                Lifecycle.Event.ON_STOP -> app.container.autoBackup.onExit()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MemorandaTheme(appearance = appearance) {
        // 背景层在最底下；上面的导航与页面都用透明底色，照片/纹理才能透出来
        Box(Modifier.fillMaxSize()) {
            AppBackground(appearance)
            AppNav(repo = repo, openNoteId = openNoteId)
        }
    }
}
