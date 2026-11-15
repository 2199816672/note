package com.shiguang.memo.ui.time

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.ui.components.EmptyState
import com.shiguang.memo.ui.components.NoteTypeBadge
import com.shiguang.memo.ui.components.PageHeader
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.theme.LocalOnAccentColor
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.daysUntilTarget
import com.shiguang.memo.ui.util.formatDate
import com.shiguang.memo.ui.util.lunarLabelOf
import kotlin.math.abs

@Composable
fun TimeScreen(
    repo: NoteRepository,
    onOpenEditor: (String, NoteType) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    val showLunar = LocalAppearance.current.showLunarDate
    val countdown by repo.byType(NoteType.COUNTDOWN)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val anniversary by repo.byType(NoteType.ANNIVERSARY)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val list = if (tab == 0) countdown else anniversary
    val currentType = if (tab == 0) NoteType.COUNTDOWN else NoteType.ANNIVERSARY

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenEditor("", currentType) },
                containerColor = LocalAccentColor.current,
                contentColor = LocalOnAccentColor.current,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.Add, "新建")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader("时光", "把重要的日子，放在心上", Icons.Filled.Event)
                Spacer(Modifier.height(6.dp))
            }
            item {
                SegmentedTab(tab) { tab = it }
                Spacer(Modifier.height(8.dp))
            }
            if (list.isEmpty()) {
                item {
                    EmptyState(
                        title = if (tab == 0) "还没有倒数日" else "还没有纪念日",
                        message = if (tab == 0)
                            "为考试、旅行或某个约定，留一个期待"
                        else
                            "记下生日、纪念日，每年都替你记得",
                        actionLabel = if (tab == 0) "添加倒数日" else "添加纪念日",
                        onAction = { onOpenEditor("", currentType) }
                    )
                }
            } else {
                items(list, key = { it.note.id }) { note ->
                    TimeCard(
                        note = note,
                        showLunar = showLunar,
                        onClick = {
                            onOpenEditor(note.note.id, NoteType.from(note.note.type))
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }
}

@Composable
private fun SegmentedTab(tab: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ChipShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(0 to "倒数日", 1 to "纪念日").forEach { (index, label) ->
            val selected = tab == index
            Surface(
                modifier = Modifier.weight(1f),
                shape = ChipShape,
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (selected) 2.dp else 0.dp
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(ChipShape)
                        .clickable { onChange(index) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (index == 0) Icons.Filled.HourglassEmpty else Icons.Filled.Cake,
                        null,
                        tint = if (selected) LocalAccentColor.current
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) LocalAccentColor.current
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeCard(note: NoteWithItems, showLunar: Boolean, onClick: () -> Unit) {
    val accent = noteColor(note.note.colorIndex).accent
    val target = note.note.targetDate
    val yearly = note.note.repeatType == 1
    val isLunar = note.note.isLunar
    val days = target?.let { daysUntilTarget(it, yearly, isLunar = isLunar) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent, accent.copy(alpha = 0.20f))
                        )
                    )
            )
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    NoteTypeBadge(NoteType.from(note.note.type), accent)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        note.note.title.ifBlank { "未命名" },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        target?.let {
                            val lunar = if (isLunar && showLunar)
                                lunarLabelOf(it)?.let { label -> " · 农历$label" }.orEmpty()
                            else ""
                            formatDate(it) + lunar
                        } ?: "未设置日期",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (yearly) {
                        Spacer(Modifier.height(9.dp))
                        Text(
                            "${if (isLunar) "农历每年" else "每年重复"} · 下一次 " +
                                    "${target?.let { formatDate(nextTarget(it, isLunar)) } ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier
                                .clip(ChipShape)
                                .background(accent.copy(alpha = 0.12f))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (days == null) "—" else abs(days).toString(),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    )
                    Text(
                        when {
                            days == null -> "未设置"
                            days >= 0 -> "天后"
                            else -> "天前"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun nextTarget(targetDate: Long, isLunar: Boolean): Long =
    com.shiguang.memo.ui.util.nextTargetMillis(targetDate, true, isLunar = isLunar)
