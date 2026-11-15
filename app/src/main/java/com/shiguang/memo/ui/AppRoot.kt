package com.shiguang.memo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.shiguang.memo.reminder.PermissionCheck
import com.shiguang.memo.reminder.ReminderHealth
import com.shiguang.memo.ui.navigation.AppNav
import com.shiguang.memo.ui.navigation.Routes
import com.shiguang.memo.ui.theme.AppBackground
import com.shiguang.memo.ui.theme.MemorandaTheme

@Composable
fun AppRoot(
    app: MemorandaApp,
    openNoteId: String? = null,
    openScreen: String? = null,
    onScreenHandled: () -> Unit = {}
) {
    val repo: NoteRepository = remember { app.container.noteRepository }
    val appearance by app.container.userSettings.appearance
        .collectAsStateWithLifecycle(initialValue = AppAppearance())
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 首次启动的权限向导：说明「为什么要这个权限」，再弹系统授权框，接受率更高
    var gateDismissed by rememberSaveable { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(ReminderHealth.blocking(context)) }
    var showGate by remember { mutableStateOf(false) }
    // 向导 / 测试通知里主动打开子页，独立于 MainActivity 传进来的 openScreen
    var localScreen by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        blocking = ReminderHealth.blocking(context)
        showGate = blocking.isNotEmpty() && !gateDismissed
    }

    LaunchedEffect(Unit) {
        val needsRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
        if (needsRuntime) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            blocking = ReminderHealth.blocking(context)
            showGate = blocking.isNotEmpty() && !gateDismissed
        }
    }

    // 进入 / 退出 App 各触发一次静默自动备份；从系统设置页返回时刷新权限状态
    DisposableEffect(lifecycleOwner, app) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> app.container.autoBackup.onEnter()
                Lifecycle.Event.ON_STOP -> app.container.autoBackup.onExit()
                Lifecycle.Event.ON_RESUME -> {
                    val next = ReminderHealth.blocking(context)
                    blocking = next
                    if (next.isEmpty()) showGate = false
                }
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
            AppNav(
                repo = repo,
                openNoteId = openNoteId,
                openScreen = openScreen ?: localScreen,
                onScreenHandled = {
                    localScreen = null
                    onScreenHandled()
                }
            )
        }
    }

    if (showGate && blocking.isNotEmpty() && !gateDismissed) {
        PermissionGateDialog(
            items = blocking,
            onFix = {
                val first = blocking.first()
                if (first.key == ReminderHealth.KEY_NOTIFICATIONS &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ReminderHealth.openFix(context, first)
                }
            },
            onOpenCheck = {
                showGate = false
                gateDismissed = true
                localScreen = Routes.CHECK
            },
            onLater = {
                showGate = false
                gateDismissed = true
            }
        )
    }
}

@Composable
private fun PermissionGateDialog(
    items: List<PermissionCheck>,
    onFix: () -> Unit,
    onOpenCheck: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("先给拾光开个「通行证」") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    "拾光靠系统级闹钟提醒你，App 关掉也能准时响。但下面这几项没开的话，" +
                            "Android 会静默丢掉通知或在息屏时清掉闹钟，提醒就一条都收不到：",
                    style = MaterialTheme.typography.bodySmall
                )
                items.take(4).forEach { item ->
                    Text(
                        "• ${item.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    "开启一次就好，之后不会再打扰你。",
                    style = MaterialTheme.typography.labelSmall
                )
                TextButton(onClick = onOpenCheck) { Text("打开提醒自检，逐项检查并测试") }
            }
        },
        confirmButton = { TextButton(onClick = onFix) { Text("去开启") } },
        dismissButton = { TextButton(onClick = onLater) { Text("以后再说") } }
    )
}
