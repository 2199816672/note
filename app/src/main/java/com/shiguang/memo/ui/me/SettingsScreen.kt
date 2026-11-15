package com.shiguang.memo.ui.me

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.data.settings.BackgroundStorage
import com.shiguang.memo.data.settings.BackgroundStyle
import com.shiguang.memo.reminder.ReminderHealth
import com.shiguang.memo.ui.navigation.Routes
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.theme.accentTheme
import com.shiguang.memo.ui.util.formatDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * 设置页：顶部固定搜索 + 分组快捷入口，卡片默认折叠（命中时自动展开）。
 * 分组内容在 SettingsSections，通用组件在 SettingsComponents。
 *
 * v1.1：快捷入口从「模糊关键词」改成「一个标签 = 一个分组」。
 * v1.2：统计卡片、问候卡、关于区全部改成真实可点击跳转；顶部常驻提醒权限横幅。
 */
@Composable
fun SettingsScreen(
    repo: NoteRepository,
    onOpenGuide: () -> Unit,
    onOpenCheck: () -> Unit,
    onOpenTab: (String, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppearance.current
    val accent = LocalAccentColor.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val active by repo.activeNotes.collectAsStateWithLifecycle(initialValue = emptyList())
    val archived by repo.archivedNotes.collectAsStateWithLifecycle(initialValue = emptyList())
    val allNotes = active + archived
    val lastBackupAt by repo.settings.lastBackupAt.collectAsStateWithLifecycle(initialValue = 0L)
    val autoBackupUri by repo.settings.autoBackupUri.collectAsStateWithLifecycle(initialValue = "")
    val lastAutoBackupAt by repo.settings.lastAutoBackupAt.collectAsStateWithLifecycle(initialValue = 0L)
    val autoBackupStatus by repo.settings.autoBackupStatus.collectAsStateWithLifecycle(initialValue = "")

    var query by rememberSaveable { mutableStateOf("") }
    var activeSection by rememberSaveable { mutableStateOf<String?>(null) }
    var showCatDialog by remember { mutableStateOf(false) }
    var catToRename by remember { mutableStateOf<CategoryEntity?>(null) }
    var catToManage by remember { mutableStateOf<CategoryEntity?>(null) }
    var catToDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var blocking by remember { mutableStateOf(ReminderHealth.blocking(context)) }
    val q = query.trim()

    // 从系统设置页返回后立刻刷新权限横幅，别一直显示「未开启」
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) blocking = ReminderHealth.blocking(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { BackgroundStorage.saveFromUri(context, uri) }
            if (path == null) {
                Toast.makeText(context, "这张图片读取失败，换一张试试", Toast.LENGTH_SHORT).show()
            } else {
                repo.settings.setBackgroundPath(path)
                repo.settings.setBackgroundStyle(BackgroundStyle.PHOTO)
                Toast.makeText(context, "背景已更新 ✦", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pickDefaultRingtone = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        scope.launch { repo.settings.setDefaultRingtoneUri(picked?.toString().orEmpty()) }
    }

    fun openDefaultRingtonePicker(current: String) {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "默认提醒铃声")
            current.takeIf { it.isNotBlank() }?.let {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
            }
        }
        pickDefaultRingtone.launch(intent)
    }

    fun clearPhoto() {
        BackgroundStorage.clear(context)
        scope.launch {
            repo.settings.setBackgroundPath("")
            repo.settings.setBackgroundStyle(BackgroundStyle.PAPER)
        }
    }

    val noteCount = active.size
    val checklistCount = active.count { NoteType.from(it.note.type) == NoteType.CHECKLIST }
    val timeCount = active.count {
        NoteType.from(it.note.type) == NoteType.COUNTDOWN ||
                NoteType.from(it.note.type) == NoteType.ANNIVERSARY
    }

    /** 快捷入口优先：选中某个分组时只显示那一张卡片，不再靠关键词撞车 */
    fun sectionVisible(key: String, title: String, keywords: List<String>): Boolean =
        if (activeSection != null) key == activeSection
        else visible(q, title, keywords)

    val vAppearance = sectionVisible(
        "appearance", SECTION_APPEARANCE,
        listOf("主题", "深色", "浅色", "颜色", "配色", "背景", "照片", "壁纸", "遮罩", "字号", "字体", "文字大小")
    )
    val vHabits = sectionVisible(
        "habits", SECTION_HABITS,
        listOf("排序", "视图", "网格", "列表", "默认颜色", "markdown", "问候", "hero", "折叠", "已完成", "字数", "农历")
    )
    val vSafety = sectionVisible(
        "safety", SECTION_SAFETY,
        listOf("自动保存", "保存", "删除", "确认", "动效", "动画")
    )
    val vRemind = sectionVisible(
        "remind", SECTION_REMIND,
        listOf("提醒", "备份提醒", "提前", "目标日期", "默认时间", "周期", "天", "通知", "闹钟", "铃声", "短信", "送达方式", "权限")
    )
    val vAutoBackup = sectionVisible(
        "auto_backup", SECTION_AUTO_BACKUP,
        listOf("自动备份", "自动", "备份位置", "文件夹", "目录", "保留", "份数", "进入", "退出", "立即备份")
    )
    val vCategory = sectionVisible(
        "category", SECTION_CATEGORY,
        listOf("分类", "标签", "分组", "内容", "改名", "重命名", "指派")
    )
    val vBackup = sectionVisible(
        "backup", SECTION_BACKUP,
        listOf("备份", "导出", "导入", "恢复", "换机", "迁移", "json")
    )
    val vAbout = sectionVisible(
        "about", SECTION_ABOUT,
        listOf("版本", "关于", "隐私", "教程", "指南", "帮助", "自检")
    )
    val searching = q.isNotBlank() || activeSection != null
    val noResult = q.isNotBlank() && activeSection == null && !vAppearance && !vHabits &&
            !vSafety && !vRemind && !vAutoBackup && !vCategory && !vBackup && !vAbout

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingSearch(query) {
            query = it
            activeSection = null
        }
        QuickSearchRow(activeSection) { picked ->
            activeSection = picked
            query = ""
        }

        // 提醒权限常驻横幅：没开就是「提醒一条都收不到」，必须放在最显眼的位置
        ReminderStatusBanner(blocking = blocking, onOpenCheck = onOpenCheck)

        if (q.isBlank() && activeSection == null) {
            ProfileHero(noteCount, onClick = onOpenGuide)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox("笔记", noteCount, Modifier.weight(1f)) {
                    onOpenTab(Routes.NOTES, -1)
                }
                StatBox("清单", checklistCount, Modifier.weight(1f)) {
                    onOpenTab(Routes.NOTES, NoteType.CHECKLIST.value)
                }
                StatBox("特别日子", timeCount, Modifier.weight(1f)) {
                    onOpenTab(Routes.TIME, -1)
                }
            }
            QuickLinksCard(
                onOpenGuide = onOpenGuide,
                onOpenCheck = onOpenCheck,
                onJump = { activeSection = it }
            )
        }

        if (vAppearance) {
            CollapsibleCard(
                key = "appearance",
                title = SECTION_APPEARANCE,
                subtitle = "${accentTheme(appearance.accentIndex).name} · ${bgName(appearance.backgroundStyle)} · ${fontName(appearance.fontScale)}字号",
                icon = Icons.Filled.Edit,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) {
                AppearanceSettings(
                    repo = repo,
                    onPickPhoto = { pickPhoto.launch(arrayOf("image/*")) },
                    onClearPhoto = { clearPhoto() }
                )
            }
        }

        if (vHabits) {
            CollapsibleCard(
                key = "habits",
                title = SECTION_HABITS,
                subtitle = "排序 · 视图 · 卡片与编辑器习惯",
                icon = Icons.Filled.Tune,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) { HabitsSettings(repo) }
        }

        if (vSafety) {
            CollapsibleCard(
                key = "safety",
                title = SECTION_SAFETY,
                subtitle = "自动保存 · 删除确认 · 动效",
                icon = Icons.Filled.Event,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) { SafetySettings(repo) }
        }

        if (vRemind) {
            CollapsibleCard(
                key = "remind",
                title = SECTION_REMIND,
                subtitle = "${ReminderChannel.from(appearance.defaultReminderChannel).label} · 备份提醒 ${appearance.backupReminderDays} 天",
                icon = Icons.Filled.Notifications,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) {
                ReminderDefaultsSettings(
                    repo = repo,
                    appearance = appearance,
                    onPickRingtone = { openDefaultRingtonePicker(appearance.defaultRingtoneUri) },
                    onOpenCheck = onOpenCheck
                )
            }
        }

        if (vAutoBackup) {
            CollapsibleCard(
                key = "auto_backup",
                title = SECTION_AUTO_BACKUP,
                subtitle = if (appearance.autoBackupEnabled)
                    "已开启 · ${if (autoBackupUri.isBlank()) "待选择文件夹" else "已选择文件夹"}"
                else "未开启 · 手动导出仍可正常使用",
                icon = Icons.Filled.Backup,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) {
                AutoBackupSettings(
                    repo = repo,
                    uri = autoBackupUri,
                    lastAt = lastAutoBackupAt,
                    status = autoBackupStatus
                )
            }
        }

        if (vCategory) {
            CollapsibleCard(
                key = "category",
                title = SECTION_CATEGORY,
                subtitle = "${categories.size} 个分类 · 可改名并挑选内容",
                icon = Icons.Filled.Add,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) {
                CategorySettings(
                    categories = categories,
                    active = allNotes,
                    onAdd = { showCatDialog = true },
                    onDelete = { catToDelete = it },
                    onRename = { catToRename = it },
                    onManage = { catToManage = it }
                )
            }
        }

        if (vBackup) {
            CollapsibleCard(
                key = "backup",
                title = SECTION_BACKUP,
                subtitle = if (maxOf(lastBackupAt, lastAutoBackupAt) == 0L) "还没有备份过"
                else "上次备份 ${formatDateTime(maxOf(lastBackupAt, lastAutoBackupAt))}",
                icon = Icons.Filled.Backup,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) { BackupContent(repo) }
        }

        if (vAbout) {
            CollapsibleCard(
                key = "about",
                title = SECTION_ABOUT,
                subtitle = "拾光备忘录 · 版本 1.1.1 · 指南与自检",
                icon = Icons.Filled.Person,
                searching = searching,
                reduceMotion = appearance.reduceMotion
            ) {
                AboutContent(
                    onOpenGuide = onOpenGuide,
                    onOpenCheck = onOpenCheck,
                    onJump = { activeSection = it }
                )
            }
        }

        if (noResult) {
            Card(
                Modifier.fillMaxWidth(),
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Search, null, tint = accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("没有找到「$q」相关的设置", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { query = "" }) { Text("清除搜索") }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showCatDialog) {
        AddCategoryDialog(
            onDismiss = { showCatDialog = false },
            onConfirm = { name, color ->
                scope.launch {
                    repo.upsertCategory(
                        CategoryEntity(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            colorIndex = color
                        )
                    )
                }
                showCatDialog = false
            }
        )
    }

    catToRename?.let { cat ->
        AddCategoryDialog(
            onDismiss = { catToRename = null },
            onConfirm = { name, color ->
                scope.launch { repo.renameCategory(cat.id, name, color) }
                catToRename = null
            },
            initialName = cat.name,
            initialColor = cat.colorIndex,
            title = "修改分类"
        )
    }

    catToManage?.let { cat ->
        CategoryNotesDialog(
            category = cat,
            allNotes = allNotes,
            onDismiss = { catToManage = null },
            onApply = { add, remove ->
                scope.launch {
                    if (add.isNotEmpty()) repo.setNotesCategory(add, cat.id)
                    if (remove.isNotEmpty()) repo.setNotesCategory(remove, null)
                }
            }
        )
    }

    catToDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { catToDelete = null },
            title = { Text("删除分类「${cat.name}」？") },
            text = { Text("分类下的笔记不会被删除，只会变成未分类。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.deleteCategory(cat.id) }
                    catToDelete = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { catToDelete = null }) { Text("取消") }
            }
        )
    }
}

/** 顶部常驻：有阻塞项时明确警告，全部就绪时也给一个自检入口 */
@Composable
private fun ReminderStatusBanner(
    blocking: List<com.shiguang.memo.reminder.PermissionCheck>,
    onOpenCheck: () -> Unit
) {
    val accent = LocalAccentColor.current
    val bad = blocking.isNotEmpty()
    Card(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable { onOpenCheck() },
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (bad) MaterialTheme.colorScheme.errorContainer
            else accent.copy(alpha = 0.10f)
        )
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        (if (bad) MaterialTheme.colorScheme.error else accent).copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Notifications, null,
                    tint = if (bad) MaterialTheme.colorScheme.error else accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (bad) "提醒可能发不出去" else "提醒权限已就绪",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (bad) MaterialTheme.colorScheme.error else accent
                )
                Text(
                    if (bad) "${blocking.size} 项必要权限未开启，通知和闹钟会被系统拦下"
                    else "点这里做一次自检或发一条测试提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = accent)
        }
    }
}

/** 「我的」页常用入口：以前这些位置只是纯文字，现在每条都能真正跳转 */
@Composable
private fun QuickLinksCard(
    onOpenGuide: () -> Unit,
    onOpenCheck: () -> Unit,
    onJump: (String) -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(6.dp)) {
            Text(
                "常用入口",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp)
            )
            LinkRow(Icons.Filled.Info, "3 分钟上手指南", "从写第一条到让提醒准时响", onOpenGuide)
            ThinDivider()
            LinkRow(Icons.Filled.Notifications, "提醒权限自检", "检测通知 / 精确闹钟 / 电池白名单并测试", onOpenCheck)
            ThinDivider()
            LinkRow(Icons.Filled.Backup, "数据迁移与备份", "导出 / 导入备份，换机不丢数据") { onJump("backup") }
            ThinDivider()
            LinkRow(Icons.Filled.Add, "自定义分类", "改名并挑选每个分类里放哪些笔记") { onJump("category") }
            ThinDivider()
            LinkRow(Icons.Filled.Event, "提醒默认设置", "提前天数、默认时间、送达方式、铃声") { onJump("remind") }
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ChipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("›", style = MaterialTheme.typography.titleMedium, color = accent)
    }
}
