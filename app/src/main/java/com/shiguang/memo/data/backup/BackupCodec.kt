package com.shiguang.memo.data.backup

import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * 备份文件的 JSON 编解码。
 *
 * 用 Android 平台自带的 org.json，不引入 kotlinx.serialization / Gson，
 * 既不增加依赖与体积，也方便未来手工编辑或排查备份内容。
 */
object BackupCodec {

    private const val APP_ID = "com.shiguang.memo"

    /** 缩进 2 格，让备份文件本身是给人也能读懂的 */
    fun encode(payload: BackupPayload): String = JSONObject().apply {
        put("app", APP_ID)
        put("format", payload.format)
        put("schemaVersion", payload.schemaVersion)
        put("exportedAt", payload.exportedAt)
        put("device", payload.device)
        put("preferences", JSONObject().apply {
            val p = payload.preferences
            put("themeMode", p.themeMode)
            put("defaultColor", p.defaultColor)
            put("sortMode", p.sortMode)
            put("viewMode", p.viewMode)
            put("accentIndex", p.accentIndex)
            put("backgroundStyle", p.backgroundStyle)
            put("backgroundDim", p.backgroundDim)
            put("fontScale", p.fontScale)
            put("showHero", p.showHero)
            put("collapseCards", p.collapseCards)
            put("hideDoneItems", p.hideDoneItems)
            put("confirmDelete", p.confirmDelete)
            put("autoSave", p.autoSave)
            put("showWordCount", p.showWordCount)
            put("defaultMarkdown", p.defaultMarkdown)
            put("backupReminderDays", p.backupReminderDays)
            put("reduceMotion", p.reduceMotion)
            putNullable("backgroundImage", p.backgroundImage)
            put("autoBackupEnabled", p.autoBackupEnabled)
            put("autoBackupKeepCount", p.autoBackupKeepCount)
            put("autoBackupOnChange", p.autoBackupOnChange)
            put("defaultReminderChannel", p.defaultReminderChannel)
            put("defaultRingtoneUri", p.defaultRingtoneUri)
            put("defaultSmsNumber", p.defaultSmsNumber)
            put("defaultReminderLeadDays", p.defaultReminderLeadDays)
            put("defaultReminderHour", p.defaultReminderHour)
            put("showLunarDate", p.showLunarDate)
        })
        put("categories", JSONArray().apply {
            payload.categories.forEach { put(categoryToJson(it)) }
        })
        put("notes", JSONArray().apply {
            payload.notes.forEach { put(noteToJson(it)) }
        })
    }.toString(2)

    /**
     * 解析并校验备份。任何「不是本 App 的备份 / 版本过新 / 结构损坏」都抛
     * [BackupException]，message 是可直接展示给用户的中文提示。
     */
    fun decode(json: String): BackupPayload {
        if (json.isBlank()) throw BackupException("文件是空的，请选择正确的备份文件")
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw BackupException("这不是有效的 JSON 备份文件，请选择 .json 备份")
        }

        val format = root.optString("format")
        val app = root.optString("app")
        // 旧实现是 &&，只要其中一个字段对得上，外来文件就能混进来（伪造 app 或
        // 伪造 format 都能通过）。现在逐字段校验：非空且不匹配直接拒绝；
        // 允许老备份只缺其中一个标识，但两个都不认识的一律拒绝。
        if (format.isNotBlank() && format != BACKUP_FORMAT) {
            throw BackupException("这个文件不是拾光备忘录的备份，无法导入")
        }
        if (app.isNotBlank() && app != APP_ID) {
            throw BackupException("这个文件不是拾光备忘录的备份，无法导入")
        }
        if (format.isBlank() && app.isBlank()) {
            throw BackupException("这个文件不是拾光备忘录的备份，无法导入")
        }
        val versionRaw = root.opt("schemaVersion")
        val version = when (versionRaw) {
            is Number -> versionRaw.toLong()
            is String -> versionRaw.toLongOrNull() ?: 1L
            else -> 1L
        }
        if (version > BACKUP_SCHEMA_VERSION) {
            throw BackupException("备份来自更新版本（v$version），请先把 App 升级到最新版再导入")
        }
        if (version < 1) {
            throw BackupException("备份版本号无效，文件可能已损坏")
        }
        // 有 notes 这个键但不是数组（或为 null）时不能当成空备份放行：
        // 覆盖导入会先清空本机数据，静默当空的代价太大。
        val rawNotes = root.optJSONArray("notes")
            ?: throw BackupException("备份内容不完整（笔记数据不是有效列表），可能已损坏")
        val notes = ArrayList<BackupNote>(rawNotes.length())
        for (i in 0 until rawNotes.length()) {
            val obj = rawNotes.optJSONObject(i) ?: continue
            // 单条损坏只跳过这一条，不让整份备份作废
            runCatching { jsonToNote(obj) }.getOrNull()?.let { notes.add(it) }
        }
        if (rawNotes.length() > 0 && notes.isEmpty()) {
            throw BackupException("备份里的笔记数据无法读取，文件可能已损坏")
        }

        val rawCategories = root.optJSONArray("categories") ?: JSONArray()
        val categories = ArrayList<CategoryEntity>(rawCategories.length())
        for (i in 0 until rawCategories.length()) {
            val obj = rawCategories.optJSONObject(i) ?: continue
            runCatching { jsonToCategory(obj) }.getOrNull()?.let { categories.add(it) }
        }

        val prefsObj = root.optJSONObject("preferences") ?: JSONObject()
        return BackupPayload(
            format = format.ifBlank { BACKUP_FORMAT },
            schemaVersion = version.toInt(),
            exportedAt = root.optLong("exportedAt", 0L),
            device = root.optString("device", ""),
            // v1 备份没有这些键，opt*/默认值让它们自然回落，不需专门的版本分支
            preferences = BackupPreferences(
                themeMode = prefsObj.optInt("themeMode", 0),
                defaultColor = prefsObj.optInt("defaultColor", 0),
                sortMode = prefsObj.optInt("sortMode", 0),
                viewMode = prefsObj.optInt("viewMode", 0),
                accentIndex = prefsObj.optInt("accentIndex", 0),
                backgroundStyle = prefsObj.optInt("backgroundStyle", 0),
                backgroundDim = prefsObj.optInt("backgroundDim", 28),
                fontScale = prefsObj.optInt("fontScale", 1),
                showHero = prefsObj.optBoolean("showHero", true),
                collapseCards = prefsObj.optBoolean("collapseCards", true),
                hideDoneItems = prefsObj.optBoolean("hideDoneItems", false),
                confirmDelete = prefsObj.optBoolean("confirmDelete", false),
                autoSave = prefsObj.optBoolean("autoSave", false),
                showWordCount = prefsObj.optBoolean("showWordCount", true),
                defaultMarkdown = prefsObj.optBoolean("defaultMarkdown", false),
                backupReminderDays = prefsObj.optInt("backupReminderDays", 7),
                reduceMotion = prefsObj.optBoolean("reduceMotion", false),
                backgroundImage = prefsObj.optNullableString("backgroundImage"),
                autoBackupEnabled = prefsObj.optBoolean("autoBackupEnabled", false),
                autoBackupKeepCount = prefsObj.optInt("autoBackupKeepCount", 5),
                autoBackupOnChange = prefsObj.optBoolean("autoBackupOnChange", true),
                defaultReminderChannel = prefsObj.optInt("defaultReminderChannel", 0),
                defaultRingtoneUri = prefsObj.optString("defaultRingtoneUri", ""),
                defaultSmsNumber = prefsObj.optString("defaultSmsNumber", ""),
                defaultReminderLeadDays = prefsObj.optInt("defaultReminderLeadDays", 1),
                defaultReminderHour = prefsObj.optInt("defaultReminderHour", 9),
                showLunarDate = prefsObj.optBoolean("showLunarDate", true)
            ),
            categories = categories,
            notes = notes
        )
    }

    // ---------------- 编码 ----------------

    private fun categoryToJson(c: CategoryEntity) = JSONObject().apply {
        put("id", c.id)
        put("name", c.name)
        put("colorIndex", c.colorIndex)
        put("createdAt", c.createdAt)
    }

    private fun itemToJson(i: ChecklistItemEntity) = JSONObject().apply {
        put("id", i.id)
        put("text", i.text)
        put("isChecked", i.isChecked)
        put("position", i.position)
    }

    private fun attachmentToJson(a: BackupAttachment) = JSONObject().apply {
        put("id", a.entity.id)
        put("uri", a.entity.uri)
        put("mimeType", a.entity.mimeType)
        put("name", a.entity.name)
        put("sortOrder", a.entity.sortOrder)
        putNullable("inlineData", a.inlineData)
    }

    private fun noteToJson(bn: BackupNote) = JSONObject().apply {
        val n = bn.note
        put("id", n.id)
        put("type", n.type)
        put("title", n.title)
        put("content", n.content)
        put("colorIndex", n.colorIndex)
        putNullable("categoryId", n.categoryId)
        put("isPinned", n.isPinned)
        put("isArchived", n.isArchived)
        put("isMarkdown", n.isMarkdown)
        putNullable("reminderTime", n.reminderTime)
        put("reminderRepeat", n.reminderRepeat)
        put("reminderMode", n.reminderMode)
        putNullable("ringtoneUri", n.ringtoneUri)
        putNullable("smsNumber", n.smsNumber)
        putNullable("targetDate", n.targetDate)
        put("repeatType", n.repeatType)
        put("isLunar", n.isLunar)
        put("createdAt", n.createdAt)
        put("updatedAt", n.updatedAt)
        put("items", JSONArray().apply { bn.items.forEach { put(itemToJson(it)) } })
        put("attachments", JSONArray().apply {
            bn.attachments.forEach { put(attachmentToJson(it)) }
        })
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    // ---------------- 解码 ----------------

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key, 0L)

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key, "")

    private fun jsonToCategory(o: JSONObject) = CategoryEntity(
        id = o.optString("id", "").ifBlank { throw JSONException("missing id") },
        name = o.optString("name", "未命名分类"),
        colorIndex = o.optInt("colorIndex", 0),
        createdAt = o.optLong("createdAt", System.currentTimeMillis())
    )

    private fun jsonToNote(o: JSONObject): BackupNote {
        val id = o.optString("id", "").ifBlank { throw JSONException("missing id") }
        val note = NoteEntity(
            id = id,
            type = o.optInt("type", 0),
            title = o.optString("title", ""),
            content = o.optString("content", ""),
            colorIndex = o.optInt("colorIndex", 0),
            categoryId = o.optNullableString("categoryId"),
            isPinned = o.optBoolean("isPinned", false),
            isArchived = o.optBoolean("isArchived", false),
            isMarkdown = o.optBoolean("isMarkdown", false),
            reminderTime = o.optNullableLong("reminderTime"),
            reminderRepeat = o.optInt("reminderRepeat", 0),
            reminderMode = o.optInt("reminderMode", 0),
            ringtoneUri = o.optNullableString("ringtoneUri"),
            smsNumber = o.optNullableString("smsNumber"),
            targetDate = o.optNullableLong("targetDate"),
            repeatType = o.optInt("repeatType", 0),
            isLunar = o.optBoolean("isLunar", false),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )

        val rawItems = o.optJSONArray("items") ?: JSONArray()
        val items = ArrayList<ChecklistItemEntity>(rawItems.length())
        for (i in 0 until rawItems.length()) {
            val io = rawItems.optJSONObject(i) ?: continue
            val itemId = io.optString("id", "")
            if (itemId.isBlank()) continue
            items.add(
                ChecklistItemEntity(
                    id = itemId,
                    noteId = id,
                    text = io.optString("text", ""),
                    isChecked = io.optBoolean("isChecked", false),
                    position = io.optInt("position", i)
                )
            )
        }

        val rawAttachments = o.optJSONArray("attachments") ?: JSONArray()
        val attachments = ArrayList<BackupAttachment>(rawAttachments.length())
        for (i in 0 until rawAttachments.length()) {
            val ao = rawAttachments.optJSONObject(i) ?: continue
            val attId = ao.optString("id", "")
            if (attId.isBlank()) continue
            attachments.add(
                BackupAttachment(
                    entity = AttachmentEntity(
                        id = attId,
                        noteId = id,
                        uri = ao.optString("uri", ""),
                        mimeType = ao.optString("mimeType", "image/*"),
                        name = ao.optString("name", "图片"),
                        sortOrder = ao.optInt("sortOrder", i)
                    ),
                    inlineData = ao.optNullableString("inlineData")?.takeIf { it.isNotEmpty() }
                )
            )
        }

        return BackupNote(note = note, items = items, attachments = attachments)
    }
}
