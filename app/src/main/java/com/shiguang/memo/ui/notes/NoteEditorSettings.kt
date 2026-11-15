package com.shiguang.memo.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.data.model.RepeatMode
import com.shiguang.memo.ui.components.ColorSwatch
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.NotePalette
import com.shiguang.memo.ui.theme.noteColor

/** 编辑器里可折叠的「更多设置」整块，从主屏幕抽出来单独维护 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorSettingsCard(
    draft: EditorDraft,
    categories: List<CategoryEntity>,
    expanded: Boolean,
    summary: String,
    reduceMotion: Boolean,
    onToggleExpanded: () -> Unit,
    onPickReminder: () -> Unit,
    onPickImage: () -> Unit,
    ringtoneTitle: String,
    onPreviewRingtone: () -> Unit,
    onPickRingtone: () -> Unit
) {
    val accent = LocalAccentColor.current
    val channel = ReminderChannel.from(draft.reminderMode)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .clickable(onClick = onToggleExpanded)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ExpandMore, null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("更多设置", style = MaterialTheme.typography.titleSmall, color = accent)
                    Text(
                        summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    if (expanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) fadeIn() else expandVertically() + fadeIn(),
                exit = if (reduceMotion) fadeOut() else shrinkVertically() + fadeOut()
            ) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 配色 + 分类
                    SettingGroup("外观", Icons.Filled.Event) {
                        Text(
                            "配色",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotePalette.forEach { nc ->
                                ColorSwatch(nc, draft.colorIndex == nc.index, { draft.colorIndex = nc.index })
                            }
                        }
                        if (categories.isNotEmpty()) {
                            Text(
                                "分类",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = draft.categoryId == cat.id,
                                        onClick = {
                                            draft.categoryId = if (draft.categoryId == cat.id) null else cat.id
                                        },
                                        label = { Text(cat.name) },
                                        leadingIcon = {
                                            Box(
                                                Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(noteColor(cat.colorIndex).accent)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 提醒
                    SettingGroup("提醒", Icons.Filled.Alarm) {
                        ReminderTimeCard(
                            reminderTime = draft.reminderTime,
                            onPickDate = onPickReminder,
                            onClear = { draft.reminderTime = null }
                        )
                        if (draft.reminderTime != null) {
                            Text(
                                "送达方式",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ReminderChannel.entries.forEach { option ->
                                ChannelOption(
                                    channel = option,
                                    selected = draft.reminderMode == option.value,
                                    onClick = { draft.reminderMode = option.value }
                                )
                            }
                            when (channel) {
                                ReminderChannel.ALARM -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.MusicNote, null,
                                            tint = accent, modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("闹钟铃声", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                ringtoneTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = onPreviewRingtone) { Text("试听") }
                                        TextButton(onClick = onPickRingtone) { Text("更换") }
                                    }
                                }
                                ReminderChannel.SMS -> {
                                    OutlinedTextField(
                                        value = draft.smsNumber,
                                        onValueChange = { draft.smsNumber = it },
                                        label = { Text("收件人号码（可留空）") },
                                        placeholder = { Text("留空则打开短信后自己选联系人") },
                                        singleLine = true,
                                        shape = ChipShape,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        "到点会弹出提醒，点一下打开系统短信并自动填好内容，由你确认发送。" +
                                                "App 不会自动发短信，也不会产生短信费用。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                else -> Unit
                            }

                            Text(
                                "重复",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                RepeatMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = draft.reminderRepeat == mode.value,
                                        onClick = { draft.reminderRepeat = mode.value },
                                        label = {
                                            Text(
                                                when (mode) {
                                                    RepeatMode.NONE -> "不重复"
                                                    RepeatMode.DAILY -> "每天"
                                                    RepeatMode.WEEKLY -> "每周"
                                                    RepeatMode.YEARLY -> "每年"
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 置顶
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PushPin, null, tint = accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "在列表中置顶",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = draft.isPinned, onCheckedChange = { draft.isPinned = it })
                    }

                    // 图片
                    if (draft.type != NoteType.COUNTDOWN && draft.type != NoteType.ANNIVERSARY) {
                        SettingGroup("图片", Icons.Filled.Image) {
                            AssistChip(
                                onClick = onPickImage,
                                leadingIcon = { Icon(Icons.Filled.Add, null) },
                                label = { Text("添加图片") }
                            )
                            if (draft.attachments.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    draft.attachments.forEach { att ->
                                        Box {
                                            AsyncImage(
                                                model = att.uri,
                                                contentDescription = att.name,
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                            )
                                            IconButton(
                                                onClick = { draft.attachments.remove(att) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(24.dp)
                                                    .background(
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                        CircleShape
                                                    )
                                            ) {
                                                Icon(Icons.Filled.Delete, null, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
