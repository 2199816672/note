package com.shiguang.memo.ui.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.ui.components.NoteTypeBadge
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.daysUntilTarget
import com.shiguang.memo.ui.util.formatShortDate
import com.shiguang.memo.ui.util.relativeTime
import com.shiguang.memo.ui.util.reminderLabel
import kotlin.math.abs

/**
 * 笔记卡片：暖白纸卡 + 左侧彩色「书脊」+ 类型徽章，清单可在卡片上直接勾选。
 * compact = true 时用于双列网格，省略次要信息。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteWithItems,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
    onToggleItem: (String, Boolean) -> Unit,
    compact: Boolean = false,
    collapsible: Boolean = false,
    hideDoneItems: Boolean = false,
    modifier: Modifier = Modifier
) {
    val nc = noteColor(note.note.colorIndex)
    val accent = nc.accent
    val type = NoteType.from(note.note.type)
    var menuExpanded by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    // 只有「确实还藏了内容」时才给展开按钮，避免每张卡都多一行。
    // 旧判断只看字数：一段分成 4~5 行的短文本同样会被 maxLines 截断，
    // 却没有展开入口，用户根本看不到后半段 —— 这里把换行数也算进来。
    val hiddenByLines = note.note.content.length > 80 ||
            note.note.content.count { it == '\n' } >= 3
    val hiddenByItems = type == NoteType.CHECKLIST && note.items.size > 3
    val canExpand = !compact && collapsible && (hiddenByLines || hiddenByItems)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(0f, 0f),
                        size = Size(6.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 20.dp, end = 12.dp, top = 15.dp, bottom = 14.dp)
            ) {
                // ---- 头部：类型徽章 / 标题 / 时间 / 菜单 ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NoteTypeBadge(type, accent)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            note.note.title.ifBlank { "无标题" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            relativeTime(note.note.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (note.note.isPinned) {
                        Icon(
                            Icons.Filled.PushPin, "已置顶",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Filled.MoreVert, "更多操作",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (note.note.isPinned) "取消置顶" else "置顶") },
                                leadingIcon = { Icon(Icons.Filled.PushPin, null) },
                                onClick = { menuExpanded = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (note.note.isArchived) "取消归档" else "归档") },
                                leadingIcon = { Icon(Icons.Filled.Folder, null) },
                                onClick = { menuExpanded = false; onToggleArchive() }
                            )
                            DropdownMenuItem(
                                text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Delete, null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = { menuExpanded = false; onDelete() }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // ---- 内容区 ----
                when (type) {
                    NoteType.CHECKLIST -> ChecklistPreview(
                        note, accent, onToggleItem, compact, expanded, hideDoneItems
                    )
                    NoteType.COUNTDOWN, NoteType.ANNIVERSARY -> CountdownPreview(note, accent)
                    NoteType.TEXT -> TextPreview(note.note.content, compact, expanded)
                }

                // 折叠卡片：默认只露一点，点一下看全文
                if (canExpand) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            if (expanded) "收起" else "展开全部",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }

                // ---- 底部标签 ----
                if (!compact) {
                    val hasMeta = note.category != null ||
                            note.note.reminderTime != null || note.attachments.isNotEmpty()
                    if (hasMeta) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            note.category?.let { MiniPill(it.name, accent) }
                            note.note.reminderTime?.let {
                                MiniPill(reminderLabel(it), accent, Icons.Filled.Alarm)
                            }
                            if (note.attachments.isNotEmpty()) {
                                MiniPill("${note.attachments.size} 张图片", accent, Icons.Filled.Image)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextPreview(content: String, compact: Boolean, expanded: Boolean) {
    if (content.isBlank()) {
        Text(
            "还没有写内容…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        )
    } else {
        Text(
            if (expanded) content else content.replace('\n', ' '),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = when {
                compact -> 2
                expanded -> Int.MAX_VALUE
                else -> 3
            },
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CountdownPreview(note: NoteWithItems, accent: Color) {
    val days = note.note.targetDate?.let {
        daysUntilTarget(it, note.note.repeatType == 1, isLunar = note.note.isLunar)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (days == null) "—" else abs(days).toString(),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 34.sp,
                color = accent
            )
        )
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                when {
                    days == null -> "未设置日期"
                    days >= 0 -> "天后"
                    else -> "天前"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            note.note.targetDate?.let {
                Text(
                    formatShortDate(it),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChecklistPreview(
    note: NoteWithItems,
    accent: Color,
    onToggleItem: (String, Boolean) -> Unit,
    compact: Boolean,
    expanded: Boolean,
    hideDone: Boolean
) {
    val total = note.items.size
    val done = note.items.count { it.isChecked }
    val progress = if (total == 0) 0f else done.toFloat() / total

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$done / $total 已完成",
            style = MaterialTheme.typography.labelMedium,
            color = accent
        )
        Spacer(Modifier.weight(1f))
        Text(
            "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(8.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(ChipShape)
            .background(accent.copy(alpha = 0.14f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(ChipShape)
                .background(accent)
        )
    }

    if (!compact && total > 0) {
        val visible = if (hideDone) note.items.filter { !it.isChecked } else note.items
        val shown = if (expanded) visible else visible.take(3)
        Spacer(Modifier.height(10.dp))
        shown.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                MiniCheckbox(
                    checked = item.isChecked,
                    accent = accent,
                    onToggle = { onToggleItem(item.id, !item.isChecked) }
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    item.text.ifBlank { "待办项" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isChecked)
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (visible.isEmpty()) {
            Text(
                "全部完成啦 ✦",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        } else if (visible.size > shown.size) {
            Text(
                "还有 ${visible.size - shown.size} 项…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniCheckbox(checked: Boolean, accent: Color, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .size(18.dp)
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
            Icon(
                Icons.Filled.Check, null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun MiniPill(text: String, accent: Color, icon: ImageVector? = null) {
    Row(
        Modifier
            .clip(ChipShape)
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = accent)
    }
}
