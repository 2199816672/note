package com.shiguang.memo.ui.guide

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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shiguang.memo.reminder.ReminderHealth
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor

/** 新手使用指南：从「写第一条」到「让提醒准时响」的完整上手路径 */
@Composable
fun GuideScreen(
    onBack: () -> Unit,
    onOpenCheck: () -> Unit,
    onOpenEditor: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val blocking = ReminderHealth.blocking(context)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text("使用指南", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }
        Text(
            "三分钟上手拾光。先做第 0 步，不然后面的提醒可能一条都收不到。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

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
                    if (blocking.isEmpty()) "第 0 步 · 提醒权限已就绪 ✓"
                    else "第 0 步 · 先开启 ${blocking.size} 项必要权限",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (blocking.isEmpty()) accent else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "拾光用的是系统级闹钟，App 关掉也能准时叫醒你。但 Android 13/14 会默认拦下通知、" +
                            "精确闹钟和后台运行，国内手机还会额外清后台。开一次，之后就不用管了。",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.size(10.dp))
                Button(
                    onClick = onOpenCheck,
                    modifier = Modifier.fillMaxWidth(),
                    shape = ChipShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) { Text(if (blocking.isEmpty()) "打开提醒自检" else "去开启并测试") }
            }
        }

        GuideStep(
            index = 1,
            title = "写下第一条",
            body = "首页右下角点「＋」，可以选普通笔记、待办清单、倒数日或纪念日。" +
                    "清单项可以直接在卡片上打勾，长内容会自动折叠，点「展开全部」看全文。",
            action = "现在去写一条",
            onAction = onOpenEditor
        )
        GuideStep(
            index = 2,
            title = "给重要的事加提醒",
            body = "在编辑器里点「⏰ 添加提醒」。如果这是一条倒数日 / 纪念日 / 生日，" +
                    "先选好目标日期，再选「当天 09:00 / 提前 1 天 / 提前 2 天 / 提前 3 天」——" +
                    "这些都是相对你选的那个日期算的，不是相对今天。保存后到点就会响。",
            action = null,
            onAction = null
        )
        GuideStep(
            index = 3,
            title = "验证提醒真的能到",
            body = "到「我的 → 提醒自检」点「立即测试通知」和「10 秒后测试闹钟」。" +
                    "点完按 Home 键退出或锁屏等 10 秒，能收到就说明 App 关闭时也不会漏。",
            action = "打开提醒自检",
            onAction = onOpenCheck
        )
        GuideStep(
            index = 4,
            title = "农历生日与每年重复",
            body = "纪念日里把重复设为「每年」，再切换到「农历」。农历每年对应的公历日期都不一样，" +
                    "拾光会自动换算下一次（支持 1900–2100、含闰月），提醒也会按农历重新排，不会每年错开十几天。",
            action = null,
            onAction = null
        )
        GuideStep(
            index = 5,
            title = "自定义分类，决定里面放什么",
            body = "「我的 → 分类」里可以新增、改名、改颜色；点一下某个分类就能勾选哪些笔记归进去，" +
                    "一次批量指派。删除分类不会删笔记，只会把它们变回未分类。首页筛选条会按条数排序，空的收进「更多分类」。",
            action = null,
            onAction = null
        )
        GuideStep(
            index = 6,
            title = "备份与换机",
            body = "「我的 → 数据迁移」导出一个 .json，里面含笔记、附件、分类、主题和全部偏好。" +
                    "开启自动备份并选一个文件夹后，进出 App 与改动内容都会静默写一份。" +
                    "备份文件夹属于本机信息，换机导入后要重新选一次。",
            action = null,
            onAction = null
        )

        Card(
            Modifier.fillMaxWidth(),
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("常见疑问", style = MaterialTheme.typography.titleSmall, color = accent)
                listOf(
                    "关掉 App 还会提醒吗？会。闹钟交给系统保管，到点由系统唤醒；不要点「强行停止」。",
                    "为什么我之前一条都没收到？多半是通知权限没给，或电池优化 / 自启动把闹钟清了，去提醒自检逐项开。",
                    "短信提醒会自动发吗？不会。到点只弹出预填好的短信，由你自己确认发送，不产生资费。",
                    "数据会上传吗？不会。所有内容只存在本机，备份文件也完全由你自己保管。",
                    "闹钟不弹响铃页？Android 14 需要在「设置 → 通知 → 全屏通知」里允许；点通知横幅也能打开响铃页。"
                ).forEach { q ->
                    Row(Modifier.padding(vertical = 5.dp)) {
                        Icon(
                            Icons.Filled.Check, null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            q,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.size(20.dp))
    }
}

@Composable
private fun GuideStep(
    index: Int,
    title: String,
    body: String,
    action: String?,
    onAction: (() -> Unit)?
) {
    val accent = LocalAccentColor.current
    Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$index", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.size(9.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null && onAction != null) {
                Spacer(Modifier.size(9.dp))
                OutlinedButton(onClick = onAction, shape = ChipShape) {
                    Icon(
                        when (index) {
                            1 -> Icons.Filled.Edit
                            3 -> Icons.Filled.Notifications
                            else -> Icons.Filled.Event
                        },
                        null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(action)
                }
            }
        }
    }
}
