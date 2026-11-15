package com.shiguang.memo.data.backup

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Base64
import com.shiguang.memo.data.local.dao.NoteDao
import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.data.settings.BackgroundStorage
import com.shiguang.memo.data.settings.UserSettings
import com.shiguang.memo.reminder.ReminderScheduler
import com.shiguang.memo.widget.NotesWidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 数据迁移：把本机全部数据导出成一个 .json 文件，或从该文件恢复。
 *
 * 关键点：
 * - 通过 SAF 的 Uri 读写，不需要任何存储权限，用户自己选保存/读取位置。
 * - 附件是 content:// 引用，换机后必然失效，因此导出时把图片二进制 Base64 内嵌，
 *   导入时写回应用私有目录并改写 uri —— 这样「只拷一个文件」就是真正完整的恢复。
 * - 恢复在一个 Room 事务里完成，失败整体回滚，不会出现半套数据。
 * - 恢复后重建所有闹钟并通知桌面小组件刷新。
 */
class BackupManager(
    private val context: Context,
    private val dao: NoteDao,
    private val settings: UserSettings
) {

    companion object {
        const val MIME_TYPE = "application/json"

        private const val MAX_SINGLE_ATTACHMENT = 10 * 1024 * 1024      // 单个附件 10 MB
        private const val MAX_TOTAL_INLINE = 40L * 1024 * 1024           // 内嵌总量 40 MB
        private const val MAX_BACKUP_FILE = 120L * 1024 * 1024           // 读取上限 120 MB

        fun suggestedFileName(): String {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
            return "拾光备忘录-备份-$stamp.json"
        }

        fun deviceName(): String = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android 设备" }
    }

    // ---------------- 导出 ----------------

    /**
     * @param markLastBackup 手动导出时更新「上次备份」；自动备份单独记录时间，不干扰它
     */
    suspend fun export(uri: Uri, markLastBackup: Boolean = true): BackupSummary = withContext(Dispatchers.IO) {
        val notes = dao.snapshotNotes()
        val itemsByNote = dao.snapshotItems().groupBy { it.noteId }
        val attachmentsByNote = dao.snapshotAttachments().groupBy { it.noteId }
        val categories = dao.snapshotCategories()
        // 一次性读出全部外观/习惯偏好，并把自定义背景照片也打包进去，
        // 这样新机导入后连主题色、照片背景都和旧机一模一样
        val preferences = AppearanceMapping.toBackupPreferences(
            settings.appearance.first(),
            BackgroundStorage.encode(context)
        )

        var inlineBudget = MAX_TOTAL_INLINE
        var skipped = 0
        val backupNotes = notes.map { note ->
            BackupNote(
                note = note,
                items = itemsByNote[note.id].orEmpty(),
                attachments = attachmentsByNote[note.id].orEmpty().map { att ->
                    // 预算按「原始字节」计，而不是 Base64 字符串长度（后者多 1/3），
                    // 且读取前就传入剩余额度，避免单个大附件把总量上限撑破
                    val data = readInline(att.uri, inlineBudget)
                    if (data == null) {
                        skipped++
                        BackupAttachment(entity = att)
                    } else {
                        inlineBudget -= data.second
                        BackupAttachment(entity = att, inlineData = data.first)
                    }
                }
            )
        }

        val payload = BackupPayload(
            exportedAt = System.currentTimeMillis(),
            device = deviceName(),
            preferences = preferences,
            categories = categories,
            notes = backupNotes
        )

        val json = BackupCodec.encode(payload)
        // 写文件前先自检：必须能被自己完整读回来，避免导出一份「导不回来」的坏备份
        val roundTrip = runCatching { BackupCodec.decode(json) }.getOrNull()
        if (roundTrip == null || roundTrip.noteCount != payload.noteCount ||
            roundTrip.itemCount != payload.itemCount
        ) {
            throw BackupException("备份数据自检未通过，已取消导出，本机数据没有改动")
        }

        val bytes = json.toByteArray(Charsets.UTF_8)
        try {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw BackupException("无法写入所选位置，请换一个目录重试")
            stream.use { it.write(bytes) }
        } catch (e: BackupException) {
            deleteIncompleteFile(uri)
            throw e
        } catch (e: Exception) {
            deleteIncompleteFile(uri)
            throw BackupException("写入失败：${e.message ?: "未知错误"}")
        }

        if (markLastBackup) settings.setLastBackupAt(payload.exportedAt)

        BackupSummary(
            noteCount = payload.noteCount,
            itemCount = payload.itemCount,
            attachmentCount = payload.attachmentCount,
            embeddedCount = payload.embeddedCount,
            skippedCount = skipped,
            categoryCount = payload.categoryCount,
            bytes = bytes.size.toLong(),
            exportedAt = payload.exportedAt,
            device = payload.device
        )
    }

    /** 把附件内容读成 Base64；读不到或超限时返回 null（只保留引用） */
    private fun readInline(uriString: String, budgetBytes: Long): Pair<String, Int>? = try {
        val bytes = if (budgetBytes <= 0) null
        else context.contentResolver.openInputStream(Uri.parse(uriString))
            ?.use { it.readBytes() }
        if (bytes == null || bytes.isEmpty() ||
            bytes.size > MAX_SINGLE_ATTACHMENT || bytes.size > budgetBytes
        ) null
        else Base64.encodeToString(bytes, Base64.NO_WRAP) to bytes.size
    } catch (e: Exception) {
        null
    }

    private fun deleteIncompleteFile(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
    }

    // ---------------- 导入 ----------------

    /** 只读取并校验，不改动数据库，用于导入前的确认弹窗 */
    suspend fun inspect(uri: Uri): BackupPayload = withContext(Dispatchers.IO) {
        BackupCodec.decode(readText(uri))
    }

    suspend fun import(
        uri: Uri,
        mode: ImportMode,
        restorePreferences: Boolean
    ): BackupSummary = withContext(Dispatchers.IO) {
        val payload = inspect(uri)
        // 空备份 + 覆盖 = 误清空本机数据的风险，直接拦下
        if (mode == ImportMode.REPLACE && payload.notes.isEmpty()) {
            throw BackupException("这份备份里没有任何笔记，为避免误清空本机数据，已取消覆盖导入")
        }
        val existing = dao.snapshotNotes()
        val existingById = existing.associateBy { it.id }

        // 合并模式：同 ID 以「最后编辑时间更晚」的一方为准，避免旧备份盖掉本机新内容
        val accepted = if (mode == ImportMode.REPLACE) payload.notes
        else payload.notes.filter { bn ->
            val local = existingById[bn.note.id]
            local == null || bn.note.updatedAt >= local.updatedAt
        }

        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val restoredAttachments = accepted.flatMap { bn ->
            bn.attachments.map { ba -> restoreAttachment(ba, bn.note.id, dir) }
        }

        val categoriesToWrite = if (mode == ImportMode.REPLACE && payload.categories.isEmpty()) {
            // 备份里没有分类时补上默认分类，避免恢复后分类列表空空如也
            NoteRepository.DEFAULT_CATEGORIES
        } else payload.categories

        dao.applySnapshot(
            notes = accepted.map { it.note },
            items = accepted.flatMap { it.items },
            attachments = restoredAttachments,
            categories = categoriesToWrite,
            clearFirst = mode == ImportMode.REPLACE
        )

        if (restorePreferences) {
            val restoredPath = payload.preferences.backgroundImage
                ?.let { BackgroundStorage.restore(context, it) }
            if (restoredPath == null) BackgroundStorage.clear(context)
            // 批量写回，避免出现「主题换了但字号还是旧的」这类中间态
            settings.applyAppearance(
                AppearanceMapping.toAppearance(payload.preferences, restoredPath ?: "")
            )
            // 备份目录 Uri 不随备份恢复。若备份里开启了自动备份，提醒用户重新选目录
            val localUri = settings.autoBackupUri.first()
            settings.setAutoBackupStatus(
                if (payload.preferences.autoBackupEnabled && localUri.isBlank())
                    "自动备份已开启，请重新选择备份文件夹"
                else ""
            )
        }

        // 旧闹钟先全部撤销，再按恢复后的数据重新登记，避免出现孤儿提醒
        rescheduleReminders(existing.map { it.id } + payload.notes.map { it.note.id })
        refreshWidgets()

        BackupSummary(
            noteCount = accepted.size,
            itemCount = accepted.sumOf { it.items.size },
            attachmentCount = restoredAttachments.size,
            embeddedCount = restoredAttachments.count {
                it.uri.startsWith("file://")
            },
            skippedCount = payload.notes.size - accepted.size,
            categoryCount = categoriesToWrite.size,
            exportedAt = payload.exportedAt,
            device = payload.device
        )
    }

    /** 有内嵌数据就还原成应用私有文件，Coil 可直接加载 file:// Uri */
    private fun restoreAttachment(ba: BackupAttachment, noteId: String, dir: File): AttachmentEntity {
        val raw = ba.entity.copy(noteId = noteId)
        val data = ba.inlineData ?: return raw
        return try {
            val bytes = Base64.decode(data, Base64.DEFAULT)
            val safeName = ba.entity.name
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(40)
                .ifBlank { "attachment" }
            val file = File(dir, "${ba.entity.id}_$safeName")
            file.writeBytes(bytes)
            raw.copy(uri = Uri.fromFile(file).toString())
        } catch (e: Exception) {
            raw // 还原失败时保留原引用，不让整份备份导入失败
        }
    }

    private suspend fun rescheduleReminders(ids: Collection<String>) {
        ids.distinct().forEach { ReminderScheduler.cancel(context, it) }
        dao.snapshotNotes()
            .filter { it.reminderTime != null && !it.isArchived }
            .forEach { ReminderScheduler.schedule(context, it) }
    }

    private fun refreshWidgets() {
        runCatching {
            val component = ComponentName(context, NotesWidgetReceiver::class.java)
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                this.component = component
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }

    private fun readText(uri: Uri): String {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize }
        }.getOrNull()?.let { size ->
            if (size > MAX_BACKUP_FILE) {
                throw BackupException("文件超过 120 MB，可能不是拾光备忘录的备份")
            }
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw BackupException("无法读取所选文件，请重新选择")
        // 有些 content provider 拿不到 statSize。这里按字符分块读并再兜一层上限，
        // 不再一次 readBytes() 把整个文件吞进内存（原来会额外产生一份大数组拷贝）。
        val maxChars = MAX_BACKUP_FILE.toInt()
        val sb = StringBuilder()
        val buf = CharArray(8 * 1024)
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            var total = 0
            while (true) {
                val n = reader.read(buf)
                if (n < 0) break
                total += n
                if (total > maxChars) {
                    throw BackupException("文件超过 120 MB，可能不是拾光备忘录的备份")
                }
                sb.append(buf, 0, n)
            }
        }
        return sb.toString()
    }
}

