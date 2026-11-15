package com.shiguang.memo.ui.me

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.backup.BackupManager
import com.shiguang.memo.data.backup.BackupPayload
import com.shiguang.memo.data.backup.BackupSummary
import com.shiguang.memo.data.backup.ImportMode
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.ui.theme.Brand
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.util.formatDateTime
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 「数据迁移」卡片内容（卡片外壳与折叠由设置页统一提供）。
 *
 * 用系统文件选择器（SAF）读写一个 .json 文件，不需要任何存储权限。
 * 导出 → 可选直接分享给另一台设备；导入 → 先看备份内容再决定合并还是覆盖。
 */
@Composable
fun BackupContent(repo: NoteRepository) {
    val context = LocalContext.current
    val app = context.applicationContext as MemorandaApp
    val manager = remember { app.container.backupManager }
    val scope = rememberCoroutineScope()
    val appearance = LocalAppearance.current

    val lastBackupAt by repo.settings.lastBackupAt.collectAsStateWithLifecycle(initialValue = 0L)
    val lastAutoBackupAt by repo.settings.lastAutoBackupAt.collectAsStateWithLifecycle(initialValue = 0L)
    val autoBackupStatus by repo.settings.autoBackupStatus.collectAsStateWithLifecycle(initialValue = "")
    val localNotes by repo.activeNotes.collectAsStateWithLifecycle(initialValue = emptyList())
    // 自动备份成功也算「已经备份」，否则会一直错误提示「还没备份过」
    val effectiveBackupAt = maxOf(lastBackupAt, lastAutoBackupAt)

    var state by remember { mutableStateOf<BackupUiState>(BackupUiState.Idle) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupManager.MIME_TYPE)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        state = BackupUiState.Working
        scope.launch {
            state = runCatching { manager.export(uri) }.fold(
                onSuccess = { BackupUiState.ExportDone(it, uri) },
                onFailure = { BackupUiState.Failed(it.message ?: "导出失败，请重试") }
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        state = BackupUiState.Working
        scope.launch {
            state = runCatching { manager.inspect(uri) }.fold(
                onSuccess = { BackupUiState.InspectDone(it, uri) },
                onFailure = { BackupUiState.Failed(it.message ?: "读取备份失败，请重试") }
            )
        }
    }

    val daysSinceBackup = if (effectiveBackupAt == 0L) -1L
    else (System.currentTimeMillis() - effectiveBackupAt) / (24L * 60 * 60 * 1000)
    val remindAfter = appearance.backupReminderDays
    val overdue = remindAfter > 0 &&
            (effectiveBackupAt == 0L || daysSinceBackup >= remindAfter)
    val backupHint = when {
        effectiveBackupAt == 0L -> "还没有备份过，建议先导出一份"
        overdue -> "距上次备份已 $daysSinceBackup 天，建议重新导出"
        else -> "上次备份：${formatDateTime(effectiveBackupAt)}"
    }
    val needsAttention = remindAfter > 0 &&
            (effectiveBackupAt == 0L || overdue)
    val autoBackupProblem = appearance.autoBackupEnabled && autoBackupStatus.isNotBlank() &&
            (autoBackupStatus.startsWith("失败") || autoBackupStatus.contains("授权") ||
                    autoBackupStatus.contains("请先选择") || autoBackupStatus.contains("请重新选择"))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (localNotes.isEmpty()) "换新手机了？选「导入备份」即可完整恢复。"
            else "换机或重装前导出一份，新设备导入这一个文件就能全部回来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            Modifier
                .fillMaxWidth()
                .clip(ChipShape)
                .background(
                    if (needsAttention) Brand.Orange.copy(alpha = 0.12f)
                    else LocalAccentColor.current.copy(alpha = 0.10f)
                )
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (needsAttention) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                null,
                tint = if (needsAttention) Brand.Orange else LocalAccentColor.current,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                backupHint,
                style = MaterialTheme.typography.labelSmall,
                color = if (needsAttention) Brand.Orange else LocalAccentColor.current
            )
        }

        if (autoBackupProblem) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(ChipShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Warning, null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "自动备份：$autoBackupStatus，请到「自动备份」检查文件夹",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { exportLauncher.launch(BackupManager.suggestedFileName()) },
                modifier = Modifier.weight(1f),
                shape = ChipShape,
                colors = ButtonDefaults.buttonColors(containerColor = LocalAccentColor.current)
            ) {
                Icon(Icons.Filled.CloudUpload, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("导出备份")
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f),
                shape = ChipShape
            ) {
                Icon(Icons.Filled.CloudDownload, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("导入备份")
            }
        }

        Text(
            "备份包含全部笔记、清单、分类、提醒方式与铃声、设置偏好、主题配色、" +
                    "自定义背景照片与图片附件，打包成一个 .json 文件。图片会一并嵌入，因此文件可能稍大；" +
                    "导入后提醒会自动重新生效。自动备份的文件夹属于本机，不会写进文件，" +
                    "换新机后到「自动备份」里重新选一次即可。全程离线，不需要联网或存储权限。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    when (val s = state) {
        BackupUiState.Idle -> Unit
        BackupUiState.Working -> WorkingDialog()
        is BackupUiState.InspectDone -> ImportConfirmDialog(
            payload = s.payload,
            suggestReplace = localNotes.isEmpty(),
            onDismiss = { state = BackupUiState.Idle },
            onConfirm = { mode, restorePrefs ->
                val uri = s.uri
                state = BackupUiState.Working
                scope.launch {
                    state = runCatching { manager.import(uri, mode, restorePrefs) }.fold(
                        onSuccess = { BackupUiState.ImportDone(it, mode, restorePrefs) },
                        onFailure = { BackupUiState.Failed(it.message ?: "导入失败，请重试") }
                    )
                }
            }
        )
        is BackupUiState.ExportDone -> ResultDialog(
            title = "备份已导出",
            icon = Icons.Filled.CheckCircle,
            lines = listOf(
                "笔记" to "${s.summary.noteCount} 条",
                "清单项" to "${s.summary.itemCount} 项",
                "分类" to "${s.summary.categoryCount} 个",
                "图片附件" to "${s.summary.embeddedCount}/${s.summary.attachmentCount} 张已嵌入",
                "文件大小" to readableSize(s.summary.bytes)
            ),
            note = buildString {
                append("文件已保存到你选择的位置，可以直接传到新手机导入。")
                append(" 主题配色、自定义背景照片、提醒方式与铃声、全部设置偏好也已包含在内。")
                if (s.summary.skippedCount > 0) {
                    append(" 有 ${s.summary.skippedCount} 个附件读取失败或过大，仅保存了引用。")
                }
            },
            extraAction = "分享备份文件" to { shareBackup(context, s.uri) },
            onDismiss = { state = BackupUiState.Idle }
        )
        is BackupUiState.ImportDone -> ResultDialog(
            title = "恢复完成",
            icon = Icons.Filled.CheckCircle,
            lines = listOf(
                "写入笔记" to "${s.summary.noteCount} 条",
                "清单项" to "${s.summary.itemCount} 项",
                "图片附件" to "${s.summary.embeddedCount} 张已还原",
                "分类" to "${s.summary.categoryCount} 个",
                "备份时间" to if (s.summary.exportedAt > 0)
                    formatDateTime(s.summary.exportedAt) else "未知"
            ),
            note = buildString {
                append("提醒已重新登记，桌面小组件也已刷新。")
                if (s.prefsRestored) {
                    append(" 主题配色、背景照片与全部设置偏好已一并恢复。")
                }
                if (s.mode == ImportMode.MERGE && s.summary.skippedCount > 0) {
                    append(" 有 ${s.summary.skippedCount} 条较旧的备份笔记保留了本机版本。")
                }
            },
            onDismiss = { state = BackupUiState.Idle }
        )
        is BackupUiState.Failed -> AlertDialog(
            onDismissRequest = { state = BackupUiState.Idle },
            icon = { Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("操作未完成") },
            text = { Text(s.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { state = BackupUiState.Idle }) { Text("好") }
            }
        )
    }
}

private sealed interface BackupUiState {
    data object Idle : BackupUiState
    data object Working : BackupUiState
    data class InspectDone(val payload: BackupPayload, val uri: Uri) : BackupUiState
    data class ExportDone(val summary: BackupSummary, val uri: Uri) : BackupUiState
    data class ImportDone(
        val summary: BackupSummary,
        val mode: ImportMode,
        val prefsRestored: Boolean
    ) : BackupUiState
    data class Failed(val message: String) : BackupUiState
}

// ---------------- 对话框 ----------------

@Composable
private fun WorkingDialog() {
    Dialog(onDismissRequest = {}) {
        Card(shape = CardShape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(16.dp))
                Text("正在处理，请稍候…", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ImportConfirmDialog(
    payload: BackupPayload,
    suggestReplace: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ImportMode, Boolean) -> Unit
) {
    var mode by remember { mutableStateOf(if (suggestReplace) ImportMode.REPLACE else ImportMode.MERGE) }
    var restorePrefs by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.CloudDownload, null, tint = LocalAccentColor.current) },
        title = { Text("确认导入备份") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (payload.exportedAt > 0) "备份时间：${formatDateTime(payload.exportedAt)}"
                    else "备份时间：未知",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (payload.device.isNotBlank()) {
                    Text(
                        "来自：${payload.device}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                SummaryRow("笔记", "${payload.noteCount} 条")
                SummaryRow("清单项", "${payload.itemCount} 项")
                SummaryRow("分类", "${payload.categoryCount} 个")
                SummaryRow("图片附件", "${payload.embeddedCount}/${payload.attachmentCount} 张内嵌")
                SummaryRow(
                    "设置偏好",
                    when {
                        payload.schemaVersion >= 3 -> "已包含（主题、背景、提醒与自动备份偏好）"
                        payload.schemaVersion == 2 -> "已包含（含主题与背景）"
                        else -> "旧版，仅基础项"
                    }
                )
                SummaryRow("备份格式", "v${payload.schemaVersion}")

                Spacer(Modifier.height(14.dp))
                SettingLabel("导入方式")
                Spacer(Modifier.height(6.dp))
                ModeOption(
                    selected = mode == ImportMode.MERGE,
                    title = "合并到现有数据",
                    desc = "相同笔记保留较新版本，本机独有的内容不会被删除",
                    onClick = { mode = ImportMode.MERGE }
                )
                Spacer(Modifier.height(7.dp))
                ModeOption(
                    selected = mode == ImportMode.REPLACE,
                    title = "清空并完整恢复",
                    desc = "适合换新机：先清空本机全部数据，再按备份还原",
                    danger = true,
                    onClick = { mode = ImportMode.REPLACE }
                )
                if (mode == ImportMode.REPLACE) {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "注意：本机现有笔记、清单与分类将被清除，且无法撤销。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "同时恢复主题、排序等偏好设置",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = restorePrefs, onCheckedChange = { restorePrefs = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mode, restorePrefs) }) {
                Text(if (mode == ImportMode.REPLACE) "清空并恢复" else "开始导入")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ModeOption(
    selected: Boolean,
    title: String,
    desc: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (selected) {
        if (danger) MaterialTheme.colorScheme.error else LocalAccentColor.current
    } else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) accent.copy(alpha = 0.09f)
                else MaterialTheme.colorScheme.surface
            )
            .border(1.dp, accent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
        )
        Text(
            desc,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ResultDialog(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    lines: List<Pair<String, String>>,
    note: String,
    extraAction: Pair<String, () -> Unit>? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, tint = LocalAccentColor.current, modifier = Modifier.size(30.dp)) },
        title = { Text(title) },
        text = {
            Column {
                lines.forEach { (label, value) -> SummaryRow(label, value) }
                Spacer(Modifier.height(12.dp))
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
        dismissButton = {
            extraAction?.let { (label, action) ->
                TextButton(onClick = action) {
                    Icon(Icons.Filled.Share, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(label)
                }
            }
        }
    )
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

// ---------------- 工具 ----------------

private fun readableSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.CHINA, "%.1f MB", bytes / (1024.0 * 1024.0))
}

private fun shareBackup(context: Context, uri: Uri) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = BackupManager.MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "拾光备份", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "分享备份文件"))
    }
}
