package com.shiguang.memo.ui.me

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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.shiguang.memo.data.settings.BackgroundStyle
import com.shiguang.memo.ui.components.ColorSwatch
import com.shiguang.memo.ui.components.NotebookIllustration
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalHeroColors
import com.shiguang.memo.ui.theme.NotePalette

internal const val SECTION_APPEARANCE = "外观与主题"
internal const val SECTION_HABITS = "笔记习惯"
internal const val SECTION_SAFETY = "编辑与安全"
internal const val SECTION_REMIND = "提醒与备份"
internal const val SECTION_AUTO_BACKUP = "自动备份"
internal const val SECTION_CATEGORY = "分类管理"
internal const val SECTION_BACKUP = "数据迁移"
internal const val SECTION_ABOUT = "关于"

internal fun visible(q: String, title: String, keywords: List<String>): Boolean =
    q.isBlank() || title.contains(q, true) || keywords.any { it.contains(q, true) }

internal fun bgName(style: Int) = when (style) {
    BackgroundStyle.GRADIENT -> "柔和渐变"
    BackgroundStyle.DOTS -> "点阵纸"
    BackgroundStyle.PHOTO -> "自定义照片"
    else -> "奶油纸"
}

internal fun fontName(scale: Int) = when (scale) {
    0 -> "小"
    2 -> "大"
    3 -> "超大"
    else -> "标准"
}

/* ---------------- 搜索与折叠卡片 ---------------- */

@Composable
internal fun SettingSearch(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("搜索设置，比如「深色」「背景」「备份」") },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, null) } }
        } else null,
        singleLine = true,
        shape = ChipShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

/** 一个快捷标签精确对应一个设置分组，不再靠关键词模糊匹配 */
internal data class QuickSection(val label: String, val key: String)

internal val QUICK_SECTIONS = listOf(
    QuickSection("外观", "appearance"),
    QuickSection("习惯", "habits"),
    QuickSection("安全", "safety"),
    QuickSection("提醒", "remind"),
    QuickSection("自动备份", "auto_backup"),
    QuickSection("分类", "category"),
    QuickSection("迁移", "backup"),
    QuickSection("关于", "about")
)

/**
 * 旧版 7 个标签里「深色 / 背景 / 照片 / 字体」全都只命中「外观与主题」，
 * 看起来是 4 个入口、点开却是同一张卡片。现在改成 8 个分组各一个入口，
 * 点中后只显示该分组并自动展开，再点一次取消。
 */
@Composable
internal fun QuickSearchRow(active: String?, onPick: (String?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        QUICK_SECTIONS.forEach { section ->
            FilterChip(
                selected = active == section.key,
                onClick = { onPick(if (active == section.key) null else section.key) },
                label = { Text(section.label) }
            )
        }
    }
}

@Composable
internal fun CollapsibleCard(
    key: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    searching: Boolean,
    reduceMotion: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    var manualExpanded by rememberSaveable(key) { mutableStateOf(false) }
    val expanded = manualExpanded || searching
    val accent = LocalAccentColor.current

    Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .clickable(enabled = !searching) { manualExpanded = !manualExpanded }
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
                    Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = accent)
                    Text(
                        subtitle,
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

/* ---------------- 通用小组件 ---------------- */

@Composable
internal fun <T> ChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
internal fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun SettingLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun ThinDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}

@Composable
internal fun ProfileHero(noteCount: Int, onClick: () -> Unit) {
    val (heroStart, heroEnd) = LocalHeroColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
            .clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            NotebookIllustration(Modifier.size(74.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    "你好，记录者",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "已收藏 $noteCount 个瞬间",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "慢慢来，日子会发光 ✦",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .clip(ChipShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "点这里看 3 分钟上手指南 ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
internal fun StatBox(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = LocalAccentColor.current
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: Int) -> Unit,
    initialName: String = "",
    initialColor: Int = 0,
    title: String = "添加分类"
) {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim(), color) }) {
                Text("确定")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("分类名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotePalette.forEach { nc ->
                        ColorSwatch(
                            color = nc,
                            selected = color == nc.index,
                            onClick = { color = nc.index }
                        )
                    }
                }
            }
        }
    )
}
