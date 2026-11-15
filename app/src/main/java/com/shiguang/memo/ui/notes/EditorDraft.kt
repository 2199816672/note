package com.shiguang.memo.ui.notes

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.settings.AppAppearance
import java.util.UUID

/** 编辑器里的一行清单（UI 态，保存时才转成数据库实体） */
data class ChecklistRow(val id: String, val text: String, val checked: Boolean)

/** 「长度:内容;」编码，任意字符都不会让两个不同状态撞出同一个快照 */
private fun StringBuilder.appendField(value: Any?) {
    val s = value?.toString() ?: ""
    append(s.length).append(':').append(s).append(';')
}

/**
 * 编辑器的全部草稿状态。
 *
 * 之前二十多个 mutableStateOf 直接散落在 NoteEditorScreen 里，导致那个文件
 * 既管状态、又管持久化、又画 UI。这里把它们收进一个可观察对象后，主屏幕只需要
 * 负责「加载 / 保存 / 组装界面」，而快照比对、空白判断、实体转换都集中在此，
 * 也便于单独写测试。
 */
@Stable
class EditorDraft(
    initialType: NoteType,
    defaults: AppAppearance,
    existingId: String? = null
) {

    /** 编辑已有笔记时必须沿用原 id，否则保存会变成新建一条 */
    val noteId: String = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()

    var type by mutableStateOf(initialType)
    var title by mutableStateOf("")
    var content by mutableStateOf("")
    var isMarkdown by mutableStateOf(false)
    var colorIndex by mutableStateOf(0)
    var categoryId by mutableStateOf<String?>(null)
    var isPinned by mutableStateOf(false)
    var isArchived by mutableStateOf(false)
    var createdAt by mutableStateOf<Long?>(null)

    var reminderTime by mutableStateOf<Long?>(null)
    var reminderRepeat by mutableStateOf(0)
    var reminderMode by mutableStateOf(defaults.defaultReminderChannel)
    var ringtoneUri by mutableStateOf(defaults.defaultRingtoneUri.takeIf { it.isNotBlank() })
    var smsNumber by mutableStateOf(defaults.defaultSmsNumber)

    var targetDate by mutableStateOf<Long?>(null)
    var repeatType by mutableStateOf(0)
    /** 纪念日按农历过（生日、忌日常见）；false = 公历 */
    var isLunar by mutableStateOf(false)
    var previewMode by mutableStateOf(false)

    val items: SnapshotStateList<ChecklistRow> = mutableStateListOf()
    val attachments: SnapshotStateList<AttachmentEntity> = mutableStateListOf()

    var initialized by mutableStateOf(false)
    var initialSnapshot by mutableStateOf<String?>(null)

    /**
     * 用于判断「是否改动过」，避免返回时静默丢失内容。
     *
     * 旧实现用 `|` / `;` / `,` 直接拼接，用户标题或待办里正好带上这些符号时，
     * 两种不同内容可能生成同一个快照（例如 "a|b" + "" 与 "a" + "b|"），
     * 于是「有改动」被误判成「没改动」而静默丢弃。改成长度前缀编码后不会再撞串。
     * 同时补上归档状态与附件元数据，改了这些也会提示保存。
     */
    fun snapshot(): String = buildString {
        appendField(title)
        appendField(content)
        appendField(type.value)
        appendField(isMarkdown)
        appendField(colorIndex)
        appendField(categoryId)
        appendField(isPinned)
        appendField(isArchived)
        appendField(reminderTime)
        appendField(reminderRepeat)
        appendField(reminderMode)
        appendField(ringtoneUri)
        appendField(smsNumber)
        appendField(targetDate)
        appendField(repeatType)
        appendField(isLunar)
        appendField(items.size)
        items.forEach {
            appendField(it.id)
            appendField(it.text)
            appendField(it.checked)
        }
        appendField(attachments.size)
        attachments.forEach {
            appendField(it.id)
            appendField(it.uri)
            appendField(it.mimeType)
            appendField(it.name)
            appendField(it.sortOrder)
        }
    }

    val hasChanges: Boolean
        get() = initialSnapshot != null && snapshot() != initialSnapshot

    /** 只设了提醒或只加了图片也算一条有效记录，不能被「空白笔记」逻辑悄悄丢掉 */
    fun isBlank(): Boolean {
        val hasText = title.isNotBlank() || content.isNotBlank()
        val hasItems = type == NoteType.CHECKLIST && items.any { it.text.isNotBlank() }
        val hasDate = (type == NoteType.COUNTDOWN || type == NoteType.ANNIVERSARY) && targetDate != null
        return !hasText && !hasItems && !hasDate && reminderTime == null && attachments.isEmpty()
    }

    fun load(n: NoteWithItems) {
        val e = n.note
        title = e.title
        content = e.content
        type = NoteType.from(e.type)
        isMarkdown = e.isMarkdown
        colorIndex = e.colorIndex
        categoryId = e.categoryId
        isPinned = e.isPinned
        isArchived = e.isArchived
        createdAt = e.createdAt
        reminderTime = e.reminderTime
        reminderRepeat = e.reminderRepeat
        reminderMode = e.reminderMode
        ringtoneUri = e.ringtoneUri
        smsNumber = e.smsNumber.orEmpty()
        targetDate = e.targetDate
        repeatType = e.repeatType
        isLunar = e.isLunar
        items.clear()
        items.addAll(n.items.map { ChecklistRow(it.id, it.text, it.isChecked) })
        attachments.clear()
        attachments.addAll(n.attachments)
        initialized = true
        initialSnapshot = snapshot()
    }

    fun loadDefaults(defaultColor: Int, appearance: AppAppearance) {
        colorIndex = defaultColor
        isMarkdown = appearance.defaultMarkdown
        initialized = true
        initialSnapshot = snapshot()
    }

    fun toEntity(now: Long): NoteEntity = NoteEntity(
        id = noteId,
        type = type.value,
        title = title.trim(),
        content = content,
        colorIndex = colorIndex,
        categoryId = categoryId,
        isPinned = isPinned,
        isArchived = isArchived,
        isMarkdown = isMarkdown,
        reminderTime = reminderTime,
        reminderRepeat = reminderRepeat,
        reminderMode = reminderMode,
        ringtoneUri = ringtoneUri?.takeIf { it.isNotBlank() },
        smsNumber = smsNumber.takeIf { it.isNotBlank() },
        targetDate = targetDate,
        repeatType = repeatType,
        isLunar = isLunar,
        createdAt = createdAt ?: now,
        updatedAt = now
    )

    fun checklistEntities(): List<ChecklistItemEntity> =
        if (type != NoteType.CHECKLIST) emptyList()
        else items.filter { it.text.isNotBlank() }
            .mapIndexed { i, r -> ChecklistItemEntity(r.id, noteId, r.text, r.checked, i) }

    fun attachmentEntities(): List<AttachmentEntity> = attachments.map { it.copy(noteId = noteId) }

    fun newChecklistRow() {
        items.add(ChecklistRow(UUID.randomUUID().toString(), "", false))
    }
}
