package com.shiguang.memo.ui.reminders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.data.model.RepeatMode
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.reminder.ReminderScheduler
import com.shiguang.memo.ui.components.EmptyState
import com.shiguang.memo.ui.components.PageHeader
import com.shiguang.memo.ui.components.SectionLabel
import com.shiguang.memo.ui.components.noteTypeIcon
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalOnAccentColor
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.formatTime
import com.shiguang.memo.ui.util.midnight
import com.shiguang.memo.ui.util.reminderLabel
import kotlinx.coroutines.launch
import java.util.Calendar

private val GROUP_ORDER = listOf("已过期", "今天", "明天", "本周", "以后")

private fun repeatLabel(value: Int): String = when (RepeatMode.from(value)) {
    RepeatMode.DAILY -> "每天"
    RepeatMode.WEEKLY -> "每周"
    RepeatMode.YEARLY -> "每年"
    else -> ""
}

@Composable
fun RemindersScreen(
    repo: NoteRepository,
    onOpenEditor: (String, NoteType) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val reminders by repo.allReminders.collectAsStateWithLifecycle(initialValue = emptyList())

    // 按时间分组，过期的也展示出来，方便清理
    val groups = remember(reminders) {
        val today = midnight(System.currentTimeMillis())
        reminders.groupBy { nw ->
            val t = nw.note.reminderTime ?: 0L
            if (t < System.currentTimeMillis()) {
                "已过期"
            } else {
                val diff = (midnight(t) - today) / (24L * 60 * 60 * 1000)
                when {
                    diff <= 0L -> "今天"
                    diff == 1L -> "明天"
                    diff <= 7L -> "本周"
                    else -> "以后"
                }
            }
        }
    }

    /** 取消提醒后给一次撤销机会 */
    fun cancelWithUndo(note: NoteWithItems) {
        val original = note.note
        scope.launch {
            repo.saveNote(
                original.copy(reminderTime = null, reminderRepeat = 0),
                note.items, note.attachments
            )
            ReminderScheduler.cancel(context, original.id)
            val result = snackbarHostState.showSnackbar(
                message = "已取消提醒",
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                repo.saveNote(original, note.items, note.attachments)
                ReminderScheduler.schedule(context, original)
            }
        }
    }

    Scaffold(
        // 外层导航已处理系统栏 inset，这里必须关掉，否则会再空出一条状态栏高度
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenEditor("", NoteType.TEXT) },
                containerColor = LocalAccentColor.current,
                contentColor = LocalOnAccentColor.current,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.Add, "新建提醒笔记")
            }
        }
    ) { padding ->
        if (reminders.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                PageHeader("提醒", "别让重要的事悄悄溜走", Icons.Filled.Notifications)
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    title = "还没有提醒",
                    message = "在笔记里设置一个时间，到点我会轻轻提醒你",
                    actionLabel = "新建一条",
                    onAction = { onOpenEditor("", NoteType.TEXT) }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    PageHeader(
                        "提醒",
                        "共 ${reminders.size} 条 · 按时间排列",
                        Icons.Filled.Notifications
                    )
                    Spacer(Modifier.height(6.dp))
                }
                GROUP_ORDER.forEach { key ->
                    val list = groups[key].orEmpty()
                    if (list.isNotEmpty()) {
                        item {
                            SectionLabel(
                                text = key,
                                trailing = {
                                    Text(
                                        "${list.size} 条",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                        items(list, key = { it.note.id }) { note ->
                            ReminderCard(
                                note = note,
                                overdue = key == "已过期",
                                onClick = {
                                    onOpenEditor(note.note.id, NoteType.from(note.note.type))
                                },
                                onCancel = { cancelWithUndo(note) }
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    note: NoteWithItems,
    overdue: Boolean,
    onClick: () -> Unit,
    onCancel: () -> Unit
) {
    val nc = noteColor(note.note.colorIndex)
    val time = note.note.reminderTime ?: 0L
    val cal = Calendar.getInstance().apply { timeInMillis = time }
    val bg = if (overdue) MaterialTheme.colorScheme.errorContainer
    else MaterialTheme.colorScheme.primaryContainer
    val fg = if (overdue) MaterialTheme.colorScheme.onErrorContainer
    else MaterialTheme.colorScheme.onPrimaryContainer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(bg),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    cal.get(Calendar.DAY_OF_MONTH).toString(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = fg
                )
                Text(
                    "${cal.get(Calendar.MONTH) + 1}月",
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    note.note.title.ifBlank { "无标题" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        noteTypeIcon(NoteType.from(note.note.type)), null,
                        tint = nc.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    val status = if (overdue) "已过期" else reminderLabel(time)
                    val repeat = repeatLabel(note.note.reminderRepeat)
                    Text(
                        status + if (repeat.isBlank()) "" else " · $repeat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatTime(time),
                        style = MaterialTheme.typography.labelSmall,
                        color = nc.accent
                    )
                    Spacer(Modifier.width(8.dp))
                    val channel = ReminderChannel.from(note.note.reminderMode)
                    val channelIcon = when (channel) {
                        ReminderChannel.NOTIFICATION -> Icons.Filled.Notifications
                        ReminderChannel.ALARM -> Icons.Filled.Alarm
                        ReminderChannel.SMS -> Icons.Filled.Sms
                    }
                    Row(
                        modifier = Modifier
                            .clip(ChipShape)
                            .background(nc.accent.copy(alpha = 0.10f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(channelIcon, null, tint = nc.accent, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            channel.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = nc.accent
                        )
                    }
                }
            }
            IconButton(onClick = onCancel) {
                Icon(
                    Icons.Filled.Close, "取消提醒",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
