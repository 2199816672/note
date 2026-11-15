package com.shiguang.memo.ui.me

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.backup.AutoBackupManager
import com.shiguang.memo.data.backup.AutoBackupManager.AutoBackupOutcome
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.data.settings.AppAppearance
import com.shiguang.memo.data.settings.BackgroundStyle
import com.shiguang.memo.ui.components.ColorSwatch
import com.shiguang.memo.ui.theme.AccentPalette
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.NotePalette
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.formatDateTime
import kotlinx.coroutines.launch
import java.io.File

/* ---------------- 外观 / 习惯 / 安全 ---------------- */

@Composable
internal fun AppearanceSettings(
    repo: NoteRepository,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val appearance = com.shiguang.memo.ui.theme.LocalAppearance.current
    val accent = LocalAccentColor.current

    SettingLabel("主题模式")
    ChoiceRow(
        options = listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色"),
        selected = appearance.themeMode
    ) { v -> scope.launch { repo.settings.setThemeMode(v) } }

    SettingLabel("主题色")
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        AccentPalette.forEachIndexed { index, theme ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (appearance.accentIndex == index)
                                theme.light.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .clickable { scope.launch { repo.settings.setAccentIndex(index) } },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(theme.light)
                    )
                }
                Text(
                    theme.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (appearance.accentIndex == index) accent
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    SettingLabel("背景样式")
    ChoiceRow(
        options = listOf(
            BackgroundStyle.PAPER to "奶油纸",
            BackgroundStyle.GRADIENT to "柔和渐变",
            BackgroundStyle.DOTS to "点阵纸",
            BackgroundStyle.PHOTO to "我的照片"
        ),
        selected = appearance.backgroundStyle
    ) { v ->
        scope.launch { repo.settings.setBackgroundStyle(v) }
        if (v == BackgroundStyle.PHOTO && !appearance.hasPhoto) onPickPhoto()
    }

    if (appearance.backgroundStyle == BackgroundStyle.PHOTO) {
        if (appearance.hasPhoto) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = File(appearance.backgroundPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(11.dp))
                Text("当前背景照片", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onPickPhoto) { Text("更换") }
                TextButton(onClick = onClearPhoto) { Text("移除") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("背景遮罩", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text("${appearance.backgroundDim}%", style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Slider(
                value = appearance.backgroundDim.toFloat(),
                onValueChange = { v -> scope.launch { repo.settings.setBackgroundDim(v.toInt()) } },
                valueRange = 0f..70f
            )
            Text(
                "遮罩越浓，文字越清晰；越淡，照片越明显。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            TextButton(onClick = onPickPhoto) {
                Icon(Icons.Filled.Image, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("选择一张照片当背景")
            }
        }
    }

    SettingLabel("文字大小")
    ChoiceRow(
        options = listOf(0 to "小", 1 to "标准", 2 to "大", 3 to "超大"),
        selected = appearance.fontScale
    ) { v -> scope.launch { repo.settings.setFontScale(v) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitsSettings(repo: NoteRepository) {
    val scope = rememberCoroutineScope()
    val appearance = com.shiguang.memo.ui.theme.LocalAppearance.current

    SettingLabel("列表排序")
    ChoiceRow(
        options = listOf(0 to "最近编辑", 1 to "创建时间", 2 to "标题"),
        selected = appearance.sortMode
    ) { v -> scope.launch { repo.settings.setSortMode(v) } }

    SettingLabel("默认视图")
    ChoiceRow(
        options = listOf(0 to "舒适列表", 1 to "双列网格"),
        selected = appearance.viewMode
    ) { v -> scope.launch { repo.settings.setViewMode(v) } }

    SettingLabel("新建笔记默认颜色")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        NotePalette.forEach { nc ->
            ColorSwatch(
                color = nc,
                selected = appearance.defaultColor == nc.index,
                onClick = { scope.launch { repo.settings.setDefaultColor(nc.index) } }
            )
        }
    }

    SwitchRow("首页显示问候卡片", "关闭后首页更紧凑", appearance.showHero) {
        scope.launch { repo.settings.setShowHero(it) }
    }
    SwitchRow("笔记卡片默认折叠", "长内容只露开头，点「展开全部」看全文", appearance.collapseCards) {
        scope.launch { repo.settings.setCollapseCards(it) }
    }
    SwitchRow("清单隐藏已完成项", "卡片上只看还没做的事", appearance.hideDoneItems) {
        scope.launch { repo.settings.setHideDoneItems(it) }
    }
    SwitchRow("编辑器显示字数", "正文下方显示当前字数", appearance.showWordCount) {
        scope.launch { repo.settings.setShowWordCount(it) }
    }
    SwitchRow("新建笔记默认 Markdown", "适合习惯用 Markdown 记录的人", appearance.defaultMarkdown) {
        scope.launch { repo.settings.setDefaultMarkdown(it) }
    }
    SwitchRow("显示农历日期", "时光页的农历生日/纪念日附带显示农历", appearance.showLunarDate) {
        scope.launch { repo.settings.setShowLunarDate(it) }
    }
}

@Composable
internal fun SafetySettings(repo: NoteRepository) {
    val scope = rememberCoroutineScope()
    val appearance = com.shiguang.memo.ui.theme.LocalAppearance.current

    SwitchRow("离开编辑器自动保存", "关闭时仍可选择「保存 / 丢弃 / 继续编辑」", appearance.autoSave) {
        scope.launch { repo.settings.setAutoSave(it) }
    }
    SwitchRow("删除前二次确认", "避免误删；删除后依然可以撤销", appearance.confirmDelete) {
        scope.launch { repo.settings.setConfirmDelete(it) }
    }
    SwitchRow("减少动效", "展开、收起与新建菜单不再做动画", appearance.reduceMotion) {
        scope.launch { repo.settings.setReduceMotion(it) }
    }
}

/* ---------------- 提醒与备份提醒 ---------------- */

private fun defaultRingtoneName(context: Context, raw: String): String {
    if (raw.isBlank()) return "系统默认闹钟音"
    return runCatching {
        RingtoneManager.getRingtone(context, Uri.parse(raw))?.getTitle(context)
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "已选铃声"
}

@Composable
internal fun ReminderDefaultsSettings(
    repo: NoteRepository,
    appearance: AppAppearance,
    onPickRingtone: () -> Unit,
    onOpenCheck: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val channel = ReminderChannel.from(appearance.defaultReminderChannel)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("提醒能不能真的送达", style = MaterialTheme.typography.bodyMedium)
            Text(
                "检测通知、精确闹钟、电池白名单并做一次测试",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onOpenCheck) { Text("去自检") }
    }
    ThinDivider()

    SettingLabel("有目标日期时，默认提前多久提醒")
    ChoiceRow(
        options = listOf(0 to "当天", 1 to "1 天", 2 to "2 天", 3 to "3 天", 7 to "7 天"),
        selected = appearance.defaultReminderLeadDays
    ) { v -> scope.launch { repo.settings.setDefaultReminderLeadDays(v) } }
    Text(
        "倒数日、纪念日、生日添加提醒时，按目标日期而不是今天来算。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SettingLabel("默认提醒时间")
    ChoiceRow(
        options = listOf(8 to "8:00", 9 to "9:00", 12 to "12:00", 20 to "20:00"),
        selected = appearance.defaultReminderHour
    ) { v -> scope.launch { repo.settings.setDefaultReminderHour(v) } }

    ThinDivider()
    SettingLabel("新建提醒的默认方式")
    ChoiceRow(
        options = ReminderChannel.entries.map { it.value to it.label },
        selected = appearance.defaultReminderChannel
    ) { v -> scope.launch { repo.settings.setDefaultReminderChannel(v) } }
    Text(
        channel.desc,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    when (channel) {
        ReminderChannel.ALARM -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("默认铃声", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        defaultRingtoneName(context, appearance.defaultRingtoneUri),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onPickRingtone) { Text("更换") }
            }
        }
        ReminderChannel.SMS -> {
            OutlinedTextField(
                value = appearance.defaultSmsNumber,
                onValueChange = { v -> scope.launch { repo.settings.setDefaultSmsNumber(v) } },
                label = { Text("默认收件人号码（可留空）") },
                singleLine = true,
                shape = ChipShape,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "短信方式不会自动发送：到点弹出提醒，点一下打开系统短信并预填内容，由你确认发送。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        else -> Unit
    }

    ThinDivider()
    SettingLabel("备份提醒")
    ChoiceRow(
        options = listOf(0 to "关闭", 7 to "7 天", 14 to "14 天", 30 to "30 天"),
        selected = appearance.backupReminderDays
    ) { v -> scope.launch { repo.settings.setBackupReminderDays(v) } }
    Text(
        "提醒只会出现在设置页与数据迁移卡片里，不会打扰你记笔记。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/* ---------------- 分类管理 ---------------- */

@Composable
internal fun CategorySettings(
    categories: List<CategoryEntity>,
    active: List<NoteWithItems>,
    onAdd: () -> Unit,
    onDelete: (CategoryEntity) -> Unit,
    onRename: (CategoryEntity) -> Unit,
    onManage: (CategoryEntity) -> Unit
) {
    categories.forEach { cat ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onManage(cat) }
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(noteColor(cat.colorIndex).accent)
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(cat.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${active.count { it.note.categoryId == cat.id }} 条 · 点开挑选内容",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { onRename(cat) }) { Text("改名") }
            IconButton(onClick = { onDelete(cat) }) {
                Icon(Icons.Filled.Delete, "删除分类", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ThinDivider()
    }
    TextButton(onClick = onAdd) {
        Icon(Icons.Filled.Add, null)
        Spacer(Modifier.width(5.dp))
        Text("添加分类")
    }
}

/** 自定义「这个分类里放哪些内容」：一次勾选多条笔记批量指派，不用逐条进编辑器改 */
@Composable
internal fun CategoryNotesDialog(
    category: CategoryEntity,
    allNotes: List<NoteWithItems>,
    onDismiss: () -> Unit,
    onApply: (add: List<String>, remove: List<String>) -> Unit
) {
    val initial = remember(category.id, allNotes) {
        allNotes.filter { it.note.categoryId == category.id }.map { it.note.id }.toSet()
    }
    var checked by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("「${category.name}」里放什么") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "勾选的笔记归入这个分类，取消勾选会变回未分类。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (allNotes.isEmpty()) {
                    Text("还没有笔记，先去记一条吧", style = MaterialTheme.typography.bodyMedium)
                }
                allNotes.forEach { nw ->
                    val id = nw.note.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                checked = if (id in checked) checked - id else checked + id
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = id in checked, onCheckedChange = null)
                        Text(
                            nw.note.title.ifBlank { "未命名" },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onApply((checked - initial).toList(), (initial - checked).toList())
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
internal fun AboutContent(
    onOpenGuide: () -> Unit,
    onOpenCheck: () -> Unit,
    onJump: (String) -> Unit
) {
    val accent = LocalAccentColor.current
    Text("拾光备忘录", style = MaterialTheme.typography.titleMedium)
    Text(
        "版本 1.1.1 · 记录每一个值得记住的瞬间",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        "所有内容仅保存在本机，不会上传到任何服务器；导出的备份文件也完全由你自己保管。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    ThinDivider()
    listOf(
        Triple("3 分钟上手指南", "写第一条、设提醒、农历生日、分类与备份", onOpenGuide),
        Triple("提醒权限自检", "通知 / 精确闹钟 / 电池白名单 + 测试提醒", onOpenCheck),
        Triple("数据迁移与备份", "导出 JSON、自动备份、换机恢复") { onJump("backup") },
        Triple("自定义分类", "改名并批量指派笔记") { onJump("category") },
        Triple("提醒默认设置", "提前天数、默认时间、送达方式") { onJump("remind") }
    ).forEach { (title, subtitle, action) ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(ChipShape)
                .clickable { action() }
                .padding(vertical = 9.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = accent)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = accent)
        }
        ThinDivider()
    }
}

/* ---------------- 自动备份 ---------------- */

/**
 * 自动备份设置：开启时强制先选文件夹，之后进入 / 退出 / 数据变更都静默写一份。
 * 备份目录 Uri 属于设备本地信息，不写进备份文件；换机后需要重新选一次文件夹。
 */
@Composable
internal fun AutoBackupSettings(
    repo: NoteRepository,
    uri: String,
    lastAt: Long,
    status: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = com.shiguang.memo.ui.theme.LocalAppearance.current
    val accent = LocalAccentColor.current
    val app = context.applicationContext as MemorandaApp
    val autoBackup = remember { app.container.autoBackup }
    var busy by remember { mutableStateOf(false) }

    val pickFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val tree = result.data?.data ?: return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val granted = runCatching {
            context.contentResolver.takePersistableUriPermission(tree, flags)
        }.isSuccess
        if (!granted) {
            Toast.makeText(context, "文件夹授权失败，请重新选择", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        if (uri.isNotBlank() && uri != tree.toString()) autoBackup.releasePermission(uri)
        scope.launch {
            repo.settings.setAutoBackupUri(tree.toString())
            repo.settings.setAutoBackupEnabled(true)
            repo.settings.setAutoBackupStatus("")
            autoBackup.runNow()
        }
    }

    fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && uri.isNotBlank()) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(uri))
            }
        }
        pickFolder.launch(intent)
    }

    SwitchRow(
        "开启自动备份",
        "进入、退出 App 以及笔记内容变更后，自动写入你选的文件夹",
        appearance.autoBackupEnabled
    ) { enabled ->
        scope.launch { repo.settings.setAutoBackupEnabled(enabled) }
        if (enabled && uri.isBlank()) openFolderPicker()
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Backup, null, tint = accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("备份文件夹", style = MaterialTheme.typography.bodyMedium)
            Text(
                autoBackup.folderName(uri),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        TextButton(onClick = { openFolderPicker() }) {
            Text(if (uri.isBlank()) "选择" else "更换")
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(ChipShape)
            .background(accent.copy(alpha = 0.08f))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                if (lastAt == 0L) "还没有自动备份过" else "上次自动备份：${formatDateTime(lastAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            if (status.isNotBlank()) {
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.startsWith("失败") || status.contains("授权"))
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    SettingLabel("保留最近几份")
    ChoiceRow(
        options = listOf(3 to "3 份", 5 to "5 份", 10 to "10 份", 20 to "20 份"),
        selected = appearance.autoBackupKeepCount
    ) { v -> scope.launch { repo.settings.setAutoBackupKeepCount(v) } }

    SwitchRow(
        "内容变更后也自动备份",
        "新建、编辑、删除笔记后延迟几秒写一份（连续操作会合并）",
        appearance.autoBackupOnChange
    ) { scope.launch { repo.settings.setAutoBackupOnChange(it) } }

    Button(
        onClick = {
            scope.launch {
                busy = true
                val result = autoBackup.runNow()
                busy = false
                val msg = when (result) {
                    is AutoBackupOutcome.Done -> "已备份 ${result.summary.noteCount} 条笔记到所选文件夹"
                    is AutoBackupOutcome.Skipped -> "本次已跳过：${result.reason}"
                    is AutoBackupOutcome.Failed -> "备份失败：${result.reason}"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        },
        enabled = !busy && appearance.autoBackupEnabled && uri.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        shape = ChipShape,
        colors = ButtonDefaults.buttonColors(containerColor = accent)
    ) {
        Text(if (busy) "正在备份…" else "立即备份一次")
    }

    ThinDivider()
    Text(
        "自动备份与手动导出用的是同一份完整数据（笔记、清单、分类、图片、主题与全部偏好）。" +
                "每次生成一个新的带时间戳 .json，超出保留份数会自动删最旧的，其他文件不会被动。" +
                "全程离线、不需要存储权限；备份文件夹属于这台设备，不会被写进备份文件，" +
                "换机恢复后请重新选一次文件夹。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
