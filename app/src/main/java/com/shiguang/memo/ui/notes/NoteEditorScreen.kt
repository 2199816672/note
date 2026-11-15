package com.shiguang.memo.ui.notes

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.model.ReminderChannel
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.reminder.PermissionCheck
import com.shiguang.memo.reminder.ReminderHealth
import com.shiguang.memo.reminder.ReminderRescheduler
import com.shiguang.memo.reminder.ReminderScheduler
import com.shiguang.memo.ui.components.noteTypeLabel
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.formatDateTime
import com.shiguang.memo.ui.util.nextLunarTargetMillis
import com.shiguang.memo.ui.util.relativeTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

private fun ringtoneTitle(context: Context, raw: String?): String {
    if (raw.isNullOrBlank()) return "系统默认闹钟音"
    return runCatching {
        RingtoneManager.getRingtone(context, Uri.parse(raw))?.getTitle(context)
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "已选铃声"
}

private fun previewRingtone(context: Context, raw: String?) {
    val uri = if (raw.isNullOrBlank()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    else runCatching { Uri.parse(raw) }.getOrNull()
    runCatching { uri?.let { RingtoneManager.getRingtone(context, it)?.play() } }
}

/** 复制 / 分享用的纯文本，清单会带上勾选状态 */
private fun draftAsText(d: EditorDraft): String = buildString {
    if (d.title.isNotBlank()) append(d.title.trim()).append('\n')
    if (d.content.isNotBlank()) append('\n').append(d.content.trim()).append('\n')
    if (d.type == NoteType.CHECKLIST && d.items.isNotEmpty()) {
        append('\n')
        d.items.filter { it.text.isNotBlank() }.forEach {
            append(if (it.checked) "✓ " else "○ ").append(it.text.trim()).append('\n')
        }
    }
    d.reminderTime?.let { append("\n提醒：").append(formatDateTime(it)) }
}.trim().ifBlank { "（这条记录还没有内容）" }

/**
 * 编辑器主屏幕：只负责加载 / 保存 / 组装界面。
 * 草稿状态在 [EditorDraft]，各类型输入区在 NoteEditorComponents，
 * 折叠设置与日期时间选择分别拆到了独立文件。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    repo: NoteRepository,
    noteId: String?,
    initialType: NoteType,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val appearance = LocalAppearance.current
    val isNew = noteId.isNullOrBlank()
    val draft = remember { EditorDraft(initialType, appearance, noteId) }

    val existing by if (isNew) {
        remember { mutableStateOf<NoteWithItems?>(null) }
    } else {
        repo.note(noteId!!).collectAsStateWithLifecycle(initialValue = null)
    }
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())

    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    /** 保存带提醒的笔记时，发现有权限会挡住送达就先弹这个对话框，别等用户回来才发现 */
    var permissionIssues by remember { mutableStateOf<List<PermissionCheck>>(emptyList()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // 用户从系统设置页返回：重新检查，全部就绪就自动完成保存；
    // 精确闹钟权限刚被授予时顺手把这条提醒重新登记成系统级闹钟。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && permissionIssues.isNotEmpty()) {
                val left = ReminderHealth.blocking(context)
                permissionIssues = left
                if (left.isEmpty()) onClose()
                else ReminderRescheduler.rescheduleAll(context, force = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(existing) {
        if (existing != null && !draft.initialized) draft.load(existing!!)
    }
    LaunchedEffect(Unit) {
        if (isNew && !draft.initialized) {
            val defaultColor = repo.settings.defaultColor.first()
            repo.ensureDefaultCategories()
            draft.loadDefaults(defaultColor, appearance)
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    val pickRingtone = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        draft.ringtoneUri = picked?.toString()
    }

    fun openRingtonePicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择提醒铃声")
            draft.ringtoneUri?.takeIf { it.isNotBlank() }?.let {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
            }
        }
        pickRingtone.launch(intent)
    }

    // OpenDocument 才能拿到可持久化的 URI 权限，重启后图片依旧可显示
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        draft.attachments.add(
            AttachmentEntity(
                id = UUID.randomUUID().toString(),
                noteId = draft.noteId,
                uri = uri.toString(),
                mimeType = "image/*",
                name = uri.lastPathSegment ?: "图片",
                sortOrder = draft.attachments.size
            )
        )
    }

    fun applyReminder(at: Long) {
        draft.reminderTime = at
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun doSave() {
        if (draft.isBlank()) {
            onClose()
            return
        }
        val note = draft.toEntity(System.currentTimeMillis())
        scope.launch {
            repo.saveNote(note, draft.checklistEntities(), draft.attachmentEntities())
            if (note.reminderTime != null) ReminderScheduler.schedule(context, note)
            else ReminderScheduler.cancel(context, note.id)

            // 以前这里用 snackbar 挂起等用户点「去开启」，但 onClose() 会把页面连同
            // SnackbarHost 一起销毁，提示根本留不住。改成走统一的权限自检，
            // 不通过时留在当前页弹对话框，逐项引导开启后才离开。
            if (note.reminderTime != null) {
                val issues = ReminderHealth.blocking(context)
                if (issues.isNotEmpty()) {
                    permissionIssues = issues
                    return@launch
                }
            }
            onClose()
        }
    }

    fun requestClose() {
        if (!draft.hasChanges) onClose()
        else if (appearance.autoSave) doSave()
        else showExitDialog = true
    }

    BackHandler {
        if (showExitDialog || showDeleteDialog) {
            showExitDialog = false
            showDeleteDialog = false
        } else requestClose()
    }

    // 提醒必须相对「这条笔记选的日期」算，而不是相对今天。
    // 农历生日原始存的是某一年的公历日期，先换算成下一次对应的公历日。
    val reminderAnchor = remember(draft.targetDate, draft.isLunar, draft.repeatType) {
        val t = draft.targetDate
        if (t != null && draft.isLunar && draft.repeatType == 1) nextLunarTargetMillis(t) else t
    }

    val accent = noteColor(draft.colorIndex).accent
    val channel = ReminderChannel.from(draft.reminderMode)
    val settingsSummary = buildList {
        if (categories.any { it.id == draft.categoryId }) {
            add(categories.first { it.id == draft.categoryId }.name)
        }
        draft.reminderTime?.let { add("⏰ ${formatDateTime(it)} · ${channel.label}") }
        if (draft.isPinned) add("已置顶")
        if (draft.attachments.isNotEmpty()) add("${draft.attachments.size} 张图片")
    }.joinToString(" · ").ifBlank { "配色、分类、提醒、铃声与图片" }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            if (isNew) "新建${noteTypeLabel(draft.type)}" else "编辑${noteTypeLabel(draft.type)}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            when {
                                draft.hasChanges -> "有未保存的修改"
                                isNew -> "随时记录，稍后再整理"
                                else -> "上次编辑 ${relativeTime(draft.createdAt ?: System.currentTimeMillis())}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draft.hasChanges) LocalAccentColor.current
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { requestClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Filled.MoreVert, "更多操作")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("复制内容") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                onClick = {
                                    showMoreMenu = false
                                    clipboard.setText(AnnotatedString(draftAsText(draft)))
                                    scope.launch { snackbarHostState.showSnackbar("已复制到剪贴板") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("分享为文字") },
                                leadingIcon = { Icon(Icons.Filled.Share, null) },
                                onClick = {
                                    showMoreMenu = false
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, draftAsText(draft))
                                        putExtra(Intent.EXTRA_SUBJECT, draft.title.ifBlank { "拾光备忘录" })
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(send, "分享这条记录"))
                                    }
                                }
                            )
                        }
                    }
                    if (!isNew) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Filled.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    FilledTonalButton(onClick = { doSave() }) { Text("保存") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            )
        }
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 主体内容：始终可见
            FormCard(noteTypeLabel(draft.type), Icons.Filled.Edit) {
                TextField(
                    value = draft.title,
                    onValueChange = { draft.title = it },
                    placeholder = { Text("给它起个名字…", style = MaterialTheme.typography.titleLarge) },
                    textStyle = MaterialTheme.typography.titleLarge,
                    singleLine = true,
                    colors = transparentFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                when (draft.type) {
                    NoteType.CHECKLIST -> ChecklistEditor(draft.items, accent)
                    NoteType.COUNTDOWN -> CountdownEditor(draft.targetDate, accent) { draft.targetDate = it }
                    NoteType.ANNIVERSARY -> AnniversaryEditor(
                        draft.targetDate, draft.repeatType, draft.isLunar, accent,
                        onDate = { draft.targetDate = it },
                        onRepeat = { draft.repeatType = it },
                        onLunar = { draft.isLunar = it }
                    )
                    else -> TextEditor(
                        content = draft.content,
                        isMarkdown = draft.isMarkdown,
                        previewMode = draft.previewMode,
                        accent = accent,
                        onContent = { draft.content = it },
                        onMarkdown = { draft.isMarkdown = it },
                        onPreview = { draft.previewMode = it }
                    )
                }

                // 设置收起后仍保留一个提醒快捷入口
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = { showReminderPicker = true },
                        leadingIcon = { Icon(Icons.Filled.Alarm, null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                draft.reminderTime?.let { "提醒 · ${formatDateTime(it)} · ${channel.label}" }
                                    ?: "添加提醒"
                            )
                        }
                    )
                    if (draft.reminderTime != null) {
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { draft.reminderTime = null }) {
                            Icon(
                                Icons.Filled.Close, "清除提醒",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            EditorSettingsCard(
                draft = draft,
                categories = categories,
                expanded = settingsExpanded,
                summary = settingsSummary,
                reduceMotion = appearance.reduceMotion,
                onToggleExpanded = { settingsExpanded = !settingsExpanded },
                onPickReminder = {
                    settingsExpanded = true
                    showReminderPicker = true
                },
                onPickImage = { pickImage.launch(arrayOf("image/*")) },
                ringtoneTitle = ringtoneTitle(context, draft.ringtoneUri),
                onPreviewRingtone = { previewRingtone(context, draft.ringtoneUri) },
                onPickRingtone = { openRingtonePicker() }
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showReminderPicker) {
        ReminderDateTimeDialog(
            initialTimeMillis = draft.reminderTime,
            anchorDate = reminderAnchor,
            defaultLeadDays = appearance.defaultReminderLeadDays,
            defaultHour = appearance.defaultReminderHour,
            onDismiss = { showReminderPicker = false },
            onConfirm = { at ->
                showReminderPicker = false
                applyReminder(at)
            }
        )
    }

    // 离开确认：保存 / 丢弃 / 继续编辑
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("还没保存哦") },
            text = { Text("这次修改还没保存，要保存后再离开吗？") },
            confirmButton = {
                TextButton(onClick = { showExitDialog = false; doSave() }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showExitDialog = false; onClose() }) {
                        Text("丢弃", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { showExitDialog = false }) { Text("继续编辑") }
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除这条记录？") },
            text = { Text("删除后无法恢复，确定要继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        repo.deleteNote(draft.noteId)
                        ReminderScheduler.cancel(context, draft.noteId)
                        onClose()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }

    if (permissionIssues.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { permissionIssues = emptyList(); onClose() },
            title = { Text("这条提醒可能发不出去") },
            text = {
                Column {
                    Text(
                        "笔记已保存，但下面这些系统开关没开，Android 会静默丢掉通知或清掉闹钟。" +
                                "开启后提醒才能在 App 关闭时也准时送达：",
                        style = MaterialTheme.typography.bodySmall
                    )
                    permissionIssues.forEach { item ->
                        Text(
                            "• ${item.title}：${item.detail.take(38)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(onClick = {
                        val left = ReminderHealth.blocking(context)
                        permissionIssues = left
                        if (left.isEmpty()) {
                            ReminderRescheduler.rescheduleAll(context, force = true)
                            onClose()
                        }
                    }) { Text("我开好了，重新检测") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val first = permissionIssues.first()
                    if (first.key == ReminderHealth.KEY_NOTIFICATIONS &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        ReminderHealth.openFix(context, first)
                    }
                }) { Text("去开启") }
            },
            dismissButton = {
                TextButton(onClick = { permissionIssues = emptyList(); onClose() }) {
                    Text("先这样")
                }
            }
        )
    }
}
