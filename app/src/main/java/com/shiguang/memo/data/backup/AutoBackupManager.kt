package com.shiguang.memo.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.shiguang.memo.data.settings.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * 自动备份协调器。
 *
 * 触发时机：
 * - 进入 App（Lifecycle ON_START）
 * - 退出 App（Lifecycle ON_STOP）
 * - 笔记内容变化（去抖 8 秒，旋转屏幕 / 连续编辑不会疯狂写文件）
 * - 设置页「立即备份」
 *
 * 位置由用户用系统文件选择器选一个文件夹（SAF tree Uri），取持久化读写授权；
 * 每次在该目录写一个新的带时间戳 .json，并只保留最近 N 份。
 * 全程静默，不弹窗、不需要存储权限；成功/失败都写进设置里的状态文案。
 */
class AutoBackupManager(
    private val context: Context,
    private val backupManager: BackupManager,
    private val settings: UserSettings,
    private val scope: CoroutineScope
) {
    private val mutex = Mutex()
    private var debounceJob: Job? = null

    fun onEnter() {
        scope.launch { run(Trigger.ENTER) }
    }

    fun onExit() {
        scope.launch { run(Trigger.EXIT) }
    }

    fun onDataChanged() {
        scope.launch {
            if (!settings.appearance.first().autoBackupOnChange) return@launch
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(DATA_DEBOUNCE_MS)
                run(Trigger.CHANGE, hasChanges = true)
            }
        }
    }

    /** 设置页「立即备份」：忽略节流，结果用于 Toast */
    suspend fun runNow(): AutoBackupOutcome = run(Trigger.MANUAL, hasChanges = true, force = true)

    private suspend fun run(
        trigger: Trigger,
        hasChanges: Boolean = false,
        force: Boolean = false
    ): AutoBackupOutcome = withContext(kotlinx.coroutines.Dispatchers.IO) {
        mutex.withLock {
            val appearance = settings.appearance.first()
            if (!appearance.autoBackupEnabled) {
                return@withLock AutoBackupOutcome.Skipped("自动备份未开启")
            }
            val rawUri = settings.autoBackupUri.first()
            if (rawUri.isBlank()) {
                record("请先选择备份文件夹")
                return@withLock AutoBackupOutcome.Failed("请先选择备份文件夹")
            }
            val treeUri = Uri.parse(rawUri)
            if (!hasWritePermission(treeUri)) {
                record("备份文件夹授权已失效，请重新选择")
                return@withLock AutoBackupOutcome.Failed("备份文件夹授权已失效，请重新选择")
            }

            val now = System.currentTimeMillis()
            val last = settings.lastAutoBackupAt.first()
            // 进入/退出与内容变更常常前后脚发生（保存后立刻退出），合并成一次，
            // 避免同一个状态下连写两三个几乎一样的备份文件。
            val minGap = if (hasChanges) CHANGE_MIN_GAP_MS else MIN_INTERVAL_MS
            if (!force && now - last < minGap) {
                return@withLock AutoBackupOutcome.Skipped("距上次备份太近，已跳过")
            }

            val outcome = runCatching {
                val docUri = createDocument(treeUri, now)
                    ?: throw BackupException("无法在所选文件夹创建备份文件，请重新选择目录")
                val summary = backupManager.export(docUri, markLastBackup = false)
                trimOldFiles(treeUri, appearance.autoBackupKeepCount.coerceIn(1, 20))
                settings.setLastAutoBackupAt(now)
                val size = readableSize(summary.bytes)
                record("成功 · ${trigger.label} · ${formatStamp(now)} · ${summary.noteCount} 条 · $size")
                AutoBackupOutcome.Done(summary)
            }.getOrElse { e ->
                if (e is CancellationException) throw e
                val msg = e.message ?: "未知错误"
                record("失败（${trigger.label}）：$msg")
                AutoBackupOutcome.Failed(msg)
            }
            outcome
        }
    }

    private suspend fun record(status: String) {
        runCatching { settings.setAutoBackupStatus(status) }
    }

    private fun hasWritePermission(treeUri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == treeUri.toString() && it.isWritePermission
        }

    private fun createDocument(treeUri: Uri, now: Long): Uri? = runCatching {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.CHINA).format(Date(now))
        DocumentsContract.createDocument(
            context.contentResolver, parent, BackupManager.MIME_TYPE,
            "$FILE_PREFIX$stamp"
        )
    }.getOrNull()

    /** 只保留最近 keep 份本 App 的自动备份，其他文件一概不动 */
    private fun trimOldFiles(treeUri: Uri, keep: Int) {
        runCatching {
            val treeId = DocumentsContract.getTreeDocumentId(treeUri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
            val found = ArrayList<Pair<String, String>>()   // documentId to displayName
            context.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null, null, null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val id = if (idCol >= 0) cursor.getString(idCol) ?: "" else ""
                    // 有的文件提供器会自动补 .json，有的不会；只按专属前缀识别，
                    // 避免扩展名差异导致旧文件永远清理不掉、越堆越多。
                    if (id.isNotEmpty() && name.startsWith(FILE_PREFIX)) {
                        found.add(id to name)
                    }
                }
            }
            found.sortedByDescending { it.second }.drop(keep).forEach { (docId, _) ->
                runCatching {
                    DocumentsContract.deleteDocument(
                        context.contentResolver,
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    )
                }
            }
        }
    }

    private fun formatStamp(millis: Long) =
        SimpleDateFormat("M月d日 HH:mm:ss", Locale.CHINA).format(Date(millis))

    private fun readableSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.CHINA, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /** 给设置页显示当前备份文件夹的名字 */
    fun folderName(rawUri: String): String {
        if (rawUri.isBlank()) return "未选择"
        return runCatching {
            val treeUri = Uri.parse(rawUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            context.contentResolver.query(
                docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (col >= 0) cursor.getString(col) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "已选择的文件夹"
    }

    /** 用户重新选择目录后，清掉旧授权，避免残留 */
    fun releasePermission(rawUri: String) {
        if (rawUri.isBlank()) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(rawUri),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private enum class Trigger(val label: String) {
        ENTER("进入时"), EXIT("退出时"), CHANGE("内容变更"), MANUAL("手动")
    }

    sealed interface AutoBackupOutcome {
        data class Done(val summary: BackupSummary) : AutoBackupOutcome
        data class Skipped(val reason: String) : AutoBackupOutcome
        data class Failed(val reason: String) : AutoBackupOutcome
    }

    companion object {
        const val FILE_PREFIX = "拾光备忘录-自动备份-"
        // 旋转屏幕 / 秒切应用造成的重复触发合并掉
        private const val MIN_INTERVAL_MS = 5_000L
        // 内容变更后的留存间隔：保存后立刻退出也只写一份，但持续编辑仍会定期留档
        private const val CHANGE_MIN_GAP_MS = 15_000L
        private const val DATA_DEBOUNCE_MS = 8_000L
    }
}
