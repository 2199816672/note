package com.shiguang.memo.ui.me

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shiguang.memo.reminder.CheckSeverity
import com.shiguang.memo.reminder.OemGuide
import com.shiguang.memo.reminder.PermissionCheck
import com.shiguang.memo.reminder.ReminderHealth
import com.shiguang.memo.reminder.ReminderRescheduler
import com.shiguang.memo.reminder.ReminderScheduler
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor

/**
 * 「提醒自检」：把 Android 13/14 上会静默吞掉提醒的系统开关全部摆到明面上，
 * 每项都能一键跳到对应系统设置页，并提供端到端的测试提醒。
 */
@Composable
fun ReminderCheckScreen(onBack: () -> Unit, onOpenGuide: () -> Unit) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var checks by remember { mutableStateOf(ReminderHealth.checks(context)) }
    fun refresh() {
        checks = ReminderHealth.checks(context)
    }

    // 每次从系统设置页返回都重新读一遍状态，避免显示过期的「未开启」
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestNotification = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refresh()
        // 用户可能勾了「不再询问」，这时再退到系统通知设置页
        if (!ReminderHealth.canPostNotifications(context)) {
            val item = checks.firstOrNull { it.key == ReminderHealth.KEY_NOTIFICATIONS }
            if (item != null) ReminderHealth.openFix(context, item)
        }
    }

    fun fix(item: PermissionCheck) {
        if (item.key == ReminderHealth.KEY_NOTIFICATIONS &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ReminderHealth.canPostNotifications(context)
        ) {
            requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val opened = ReminderHealth.openFix(context, item)
            if (!opened) Toast.makeText(context, "没找到对应的系统设置页，请手动打开设置查找", Toast.LENGTH_SHORT).show()
        }
    }

    val blocking = checks.filter { it.severity == CheckSeverity.CRITICAL && !it.ok }
    val (ready, total) = ReminderHealth.readyCount(context)
    val brand = OemGuide.brandOf(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text("提醒自检", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("重新检测")
            }
        }

        // 总览
        Card(
            Modifier.fillMaxWidth(),
            shape = CardShape,
            colors = CardDefaults.cardColors(
                containerColor = if (blocking.isEmpty()) accent.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    if (blocking.isEmpty()) "✓ 提醒链路已就绪" else "⚠ 有 ${blocking.size} 项会让提醒收不到",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (blocking.isEmpty()) accent else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    if (blocking.isEmpty())
                        "$ready / $total 项关键权限已开启。建议再做一次「10 秒后测试闹钟」，把 App 退到后台或锁屏验证。"
                    else
                        "$ready / $total 项关键权限已开启。下面标「必须」的项请逐条开启，否则系统会静默丢弃提醒或把闹钟推迟到很久以后。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 逐项自检
        checks.forEach { item ->
            CheckCard(item = item, onFix = { fix(item) })
        }

        ThinDivider()
        Text("端到端测试", style = MaterialTheme.typography.titleSmall, color = accent)
        Text(
            "这两项走的是和真实提醒完全相同的链路。点完请按 Home 键或锁屏等待 10 秒，" +
                    "能收到就说明 App 关闭时也能提醒到你。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val ok = ReminderHealth.postTestNotification(context)
                    Toast.makeText(
                        context,
                        if (ok) "已发送测试通知，看下拉通知栏" else "通知权限还没开，请先开启上面的「通知权限」",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.weight(1f),
                shape = ChipShape,
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) { Text("立即测试通知") }
            OutlinedButton(
                onClick = {
                    ReminderHealth.scheduleTestAlarm(context, ReminderChannel.NOTIFICATION.value, 10L)
                    Toast.makeText(context, "10 秒后提醒，现在可以退出 App 或锁屏", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                shape = ChipShape
            ) { Text("10 秒后提醒") }
        }
        OutlinedButton(
            onClick = {
                ReminderHealth.scheduleTestAlarm(context, ReminderChannel.ALARM.value, 10L)
                Toast.makeText(context, "10 秒后闹钟响铃，现在可以退出 App 或锁屏", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = ChipShape
        ) {
            Icon(Icons.Filled.Notifications, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("10 秒后测试闹钟响铃")
        }
        TextButton(onClick = { ReminderScheduler.cancelTest(context) }) {
            Text("取消未触发的测试提醒", style = MaterialTheme.typography.labelSmall)
        }

        ThinDivider()
        Text("一键重新登记全部提醒", style = MaterialTheme.typography.titleSmall, color = accent)
        Text(
            "开机、更新时间、换时区、重新授予精确闹钟权限之后用一次；" +
                    "系统会按最新权限把所有提醒重新登记为系统级闹钟。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = {
                ReminderRescheduler.rescheduleAll(context, force = true)
                Toast.makeText(context, "已重新登记全部提醒", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = ChipShape
        ) { Text("重新登记全部提醒") }

        ThinDivider()
        Text(
            "为什么关掉 App 还能提醒？",
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
        Text(
            "提醒不是靠 App 常驻后台，而是到点前把一次「系统级闹钟」交给 Android 系统保管。" +
                    "到点时系统会临时唤醒设备并把广播发给本 App，进程不在也没关系。" +
                    "所以真正的风险不是「有没有关掉 App」，而是下面这些系统开关把闹钟清掉或把通知吞掉。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "${OemGuide.brandLabel(brand)} · 建议再检查一次",
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
        OemGuide.steps(brand).forEachIndexed { index, step ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("${index + 1}. ", style = MaterialTheme.typography.bodySmall, color = accent)
                Text(
                    step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ThinDivider()
        Text("收不到提醒时按顺序排查", style = MaterialTheme.typography.titleSmall, color = accent)
        listOf(
            "先看本页最上面还有没有红色「必须」项，逐条开启。",
            "点「立即测试通知」：没弹出 → 通知权限或渠道被关。",
            "能弹通知但「10 秒后提醒」不响 → 精确闹钟权限 / 电池白名单 / 自启动没开。",
            "确认没有在系统设置里点过「强行停止」，被强行停止后必须重新从桌面打开一次 App。",
            "检查是否开了勿扰模式或专注模式，它们会过滤横幅与声音。",
            "以上都正常还是不响 → 回到本页点「重新登记全部提醒」。"
        ).forEachIndexed { index, step ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("${index + 1}. ", style = MaterialTheme.typography.bodySmall, color = accent)
                Text(
                    step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedButton(
            onClick = onOpenGuide,
            modifier = Modifier.fillMaxWidth(),
            shape = ChipShape
        ) {
            Icon(Icons.Filled.Info, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("查看新手使用指南")
        }
        Spacer(Modifier.size(20.dp))
    }
}

@Composable
private fun CheckCard(item: PermissionCheck, onFix: () -> Unit) {
    val accent = LocalAccentColor.current
    val ok = item.ok
    val must = item.severity == CheckSeverity.CRITICAL
    val color = when {
        ok && item.severity != CheckSeverity.INFO -> accent
        must -> MaterialTheme.colorScheme.error
        item.severity == CheckSeverity.RECOMMEND -> MaterialTheme.colorScheme.tertiary
        else -> accent
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (ok) Icons.Filled.Check else Icons.Filled.Close,
                        null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    when {
                        item.severity == CheckSeverity.INFO -> "建议"
                        ok -> "已开启"
                        must -> "必须开启"
                        else -> "建议开启"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
            Spacer(Modifier.size(8.dp))
            Text(
                item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onFix) {
                    Text(
                        when {
                            item.severity == CheckSeverity.INFO -> item.fixLabel
                            ok -> "去检查设置"
                            else -> item.fixLabel
                        },
                        color = color
                    )
                }
            }
        }
    }
}
