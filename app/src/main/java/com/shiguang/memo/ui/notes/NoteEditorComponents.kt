package com.shiguang.memo.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.ui.markdown.MarkdownText
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.util.daysUntilTarget
import com.shiguang.memo.ui.util.formatDate
import com.shiguang.memo.ui.util.reminderLabel

/* ---------------- 分区卡片 ---------------- */

@Composable
internal fun FormCard(
    title: String,
    icon: ImageVector?,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        icon, null,
                        tint = LocalAccentColor.current,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LocalAccentColor.current
                )
            }
            content()
        }
    }
}

@Composable
internal fun SettingGroup(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = LocalAccentColor.current, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, color = LocalAccentColor.current)
        }
        content()
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        )
    }
}

@Composable
internal fun transparentFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent
)

/* ---------------- 各类型编辑区 ---------------- */

@Composable
internal fun ColumnScope.TextEditor(
    content: String,
    isMarkdown: Boolean,
    previewMode: Boolean,
    accent: Color,
    onContent: (String) -> Unit,
    onMarkdown: (Boolean) -> Unit,
    onPreview: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Markdown 渲染", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Switch(checked = isMarkdown, onCheckedChange = onMarkdown)
        Spacer(Modifier.weight(1f))
        if (isMarkdown) {
            TextButton(onClick = { onPreview(!previewMode) }) {
                Text(if (previewMode) "编辑" else "预览")
            }
        }
    }
    if (isMarkdown && previewMode) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
        ) {
            MarkdownText(content.ifBlank { "没有可预览的内容" }, Modifier.padding(16.dp))
        }
    } else {
        TextField(
            value = content,
            onValueChange = onContent,
            placeholder = { Text("写点什么…") },
            minLines = 6,
            colors = transparentFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (LocalAppearance.current.showWordCount) {
        Text(
            "${content.length} 字",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.align(Alignment.End)
        )
    }
}

/** 清单编辑：加了进度条与全部完成的小鼓励，长清单也能一眼看到进度 */
@Composable
internal fun ChecklistEditor(items: SnapshotStateList<ChecklistRow>, accent: Color) {
    val done = items.count { it.checked }
    val total = items.size
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$done / $total 已完成",
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
        Spacer(Modifier.weight(1f))
        if (done > 0) {
            TextButton(onClick = {
                items.removeAll(items.filter { it.checked })
            }) { Text("清除已完成") }
        }
    }
    if (total > 0) {
        LinearProgressIndicator(
            progress = { done.toFloat() / total.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = accent,
            trackColor = accent.copy(alpha = 0.14f)
        )
        if (done == total) {
            Text(
                "全部完成啦，今天也很棒 ✦",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
    items.forEachIndexed { index, row ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorCheckbox(row.checked, accent) {
                items[index] = row.copy(checked = !row.checked)
            }
            Spacer(Modifier.width(8.dp))
            TextField(
                value = row.text,
                onValueChange = { items[index] = row.copy(text = it) },
                placeholder = { Text("待办项") },
                singleLine = true,
                colors = transparentFieldColors(),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { items.removeAt(index) }) {
                Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    TextButton(onClick = {
        items.add(ChecklistRow(java.util.UUID.randomUUID().toString(), "", false))
    }) {
        Icon(Icons.Filled.Add, null)
        Spacer(Modifier.width(4.dp))
        Text("添加一项")
    }
}

@Composable
internal fun EditorCheckbox(checked: Boolean, accent: Color, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(24.dp)
            .clip(shape)
            .background(if (checked) accent else Color.Transparent)
            .then(
                if (!checked) Modifier.border(1.5.dp, accent.copy(alpha = 0.55f), shape)
                else Modifier
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun CountdownEditor(targetDate: Long?, accent: Color, onDate: (Long) -> Unit) {
    DateButton(targetDate, onDate)
    targetDate?.let {
        val left = daysUntilTarget(it, false)
        Text(
            if (left >= 0) "距离目标还有 $left 天" else "已过去 ${-left} 天",
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}

@Composable
internal fun AnniversaryEditor(
    targetDate: Long?,
    repeatType: Int,
    isLunar: Boolean,
    accent: Color,
    onDate: (Long) -> Unit,
    onRepeat: (Int) -> Unit,
    onLunar: (Boolean) -> Unit
) {
    DateButton(targetDate, onDate)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("按哪种历法", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.FilterChip(
            selected = !isLunar,
            onClick = { onLunar(false) },
            label = { Text("公历") }
        )
        Spacer(Modifier.size(6.dp))
        androidx.compose.material3.FilterChip(
            selected = isLunar,
            onClick = { onLunar(true) },
            label = { Text("农历") }
        )
    }
    if (isLunar) {
        val lunar = targetDate?.let { com.shiguang.memo.ui.util.lunarLabelOf(it) }
        Text(
            if (lunar != null) "农历$lunar · 每年按农历这一天过" else "农历生日会按每年的农历日期自动换算",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("每年重复", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = repeatType == 1, onCheckedChange = { onRepeat(if (it) 1 else 0) })
    }
    targetDate?.let {
        val left = daysUntilTarget(it, repeatType == 1, isLunar = isLunar)
        Text(
            if (left >= 0) "还有 $left 天" else "已过 ${-left} 天",
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}

/** 倒数日 / 纪念日选日期：与 App 风格一致的 Material3 日历，不再弹系统原生对话框 */
@Composable
internal fun DateButton(targetDate: Long?, onDate: (Long) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    AssistChip(
        onClick = { showPicker = true },
        leadingIcon = { Icon(Icons.Filled.Event, null) },
        label = { Text(targetDate?.let { formatDate(it) } ?: "选择日期") }
    )
    if (showPicker) {
        MemoDatePickerDialog(
            initialTimeMillis = targetDate,
            title = "选择日期",
            confirmLabel = "确定",
            onDismiss = { showPicker = false },
            onConfirm = { millis -> showPicker = false; onDate(millis) }
        )
    }
}

/* ---------------- 提醒相关组件 ---------------- */

/** 一张大卡片直接显示日期时间，点一下进入日期 + 时间选择 */
@Composable
internal fun ReminderTimeCard(
    reminderTime: Long?,
    onPickDate: () -> Unit,
    onClear: () -> Unit
) {
    val accent = LocalAccentColor.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onPickDate),
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (reminderTime != null) accent.copy(alpha = 0.09f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Event, null, tint = accent, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    reminderTime?.let { reminderLabel(it) } ?: "还没有设置提醒",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (reminderTime != null) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    reminderTime?.let { "${formatDate(it)} · 点击修改" } ?: "点击选择日期和时间",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reminderTime != null) accent
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (reminderTime != null) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Filled.Close, "清除提醒", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun ChannelOption(channel: ReminderChannel, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    val icon = when (channel) {
        ReminderChannel.NOTIFICATION -> Icons.Filled.Notifications
        ReminderChannel.ALARM -> Icons.Filled.Alarm
        ReminderChannel.SMS -> Icons.Filled.Sms
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.10f) else Color.Transparent)
            .border(
                1.dp,
                if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                channel.label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                channel.desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(Icons.Filled.Check, null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}
