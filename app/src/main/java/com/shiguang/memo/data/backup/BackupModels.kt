package com.shiguang.memo.data.backup

import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity

/**
 * 「拾光备忘录」备份文件的数据模型。
 *
 * 设计原则：
 * 1. 自包含 —— 笔记、清单项、分类、偏好设置、图片内容全部装进一个 .json 文件，
 *    换机后只拷这一个文件就能完整恢复，不依赖旧手机上的任何 content:// 引用。
 * 2. 版本化 —— [schemaVersion] 让未来字段变化时仍可兼容旧备份。
 * 3. 容错 —— 解析时缺失字段一律回落默认值，不会因为一个字段损坏导致整份备份打不开。
 */

const val BACKUP_FORMAT = "shiguang-memo-backup"

/**
 * v3：新增提醒方式（通知 / 闹钟铃声 / 短信草稿）、自动备份开关与保留份数、
 *     以及默认提醒偏好。
 * v4：笔记新增 isLunar（农历纪念日），偏好新增默认提前天数 / 提醒时间 / 农历显示。
 *     v1 / v2 / v3 缺失字段一律回落默认值，旧备份仍可正常导入。
 * 注意：自动备份目录 Uri 属于设备本地信息，故意不写进备份文件。
 */
const val BACKUP_SCHEMA_VERSION = 4

/** 偏好设置快照（备份文件里的 JSON 契约，与内部 AppAppearance 解耦） */
data class BackupPreferences(
    val themeMode: Int = 0,
    val defaultColor: Int = 0,
    val sortMode: Int = 0,
    val viewMode: Int = 0,

    val accentIndex: Int = 0,
    /** 0 奶油纸 / 1 柔和渐变 / 2 点阵纸 / 3 自定义照片 */
    val backgroundStyle: Int = 0,
    val backgroundDim: Int = 28,
    val fontScale: Int = 1,

    val showHero: Boolean = true,
    val collapseCards: Boolean = true,
    val hideDoneItems: Boolean = false,
    val confirmDelete: Boolean = false,
    val autoSave: Boolean = false,
    val showWordCount: Boolean = true,
    val defaultMarkdown: Boolean = false,
    val backupReminderDays: Int = 7,
    val reduceMotion: Boolean = false,

    /** 压缩后的背景照片 JPEG Base64；旧的 content:// 路径不再保存 */
    val backgroundImage: String? = null,

    // ---- v3 ----
    /** 自动备份开关（不携带备份目录 Uri） */
    val autoBackupEnabled: Boolean = false,
    val autoBackupKeepCount: Int = 5,
    val autoBackupOnChange: Boolean = true,
    /** 新建提醒的默认送达方式 */
    val defaultReminderChannel: Int = 0,
    val defaultRingtoneUri: String = "",
    val defaultSmsNumber: String = "",

    // ---- v4 ----
    /** 有目标日期时，新建提醒默认提前几天（0 当天 / 1 / 2 / 3 / 7） */
    val defaultReminderLeadDays: Int = 1,
    /** 默认提醒时间的小时（0..23） */
    val defaultReminderHour: Int = 9,
    /** 时光页与卡片是否附带显示农历 */
    val showLunarDate: Boolean = true
)

/**
 * 附件。[inlineData] 是文件二进制的 Base64（NO_WRAP）。
 * 为空说明该附件只保存了 URI 引用（读取失败、文件太大或来自旧版备份）。
 */
data class BackupAttachment(
    val entity: AttachmentEntity,
    val inlineData: String? = null
)

/** 一条笔记 + 它的清单项与附件，备份里按笔记分组，便于人阅读与后续处理 */
data class BackupNote(
    val note: NoteEntity,
    val items: List<ChecklistItemEntity> = emptyList(),
    val attachments: List<BackupAttachment> = emptyList()
)

data class BackupPayload(
    val format: String = BACKUP_FORMAT,
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val device: String = "",
    val preferences: BackupPreferences = BackupPreferences(),
    val categories: List<CategoryEntity> = emptyList(),
    val notes: List<BackupNote> = emptyList()
) {
    val noteCount: Int get() = notes.size
    val itemCount: Int get() = notes.sumOf { it.items.size }
    val attachmentCount: Int get() = notes.sumOf { it.attachments.size }
    val embeddedCount: Int get() = notes.sumOf { n -> n.attachments.count { it.inlineData != null } }
    val categoryCount: Int get() = categories.size
}

/** 操作结果摘要，直接用于结果弹窗展示 */
data class BackupSummary(
    val noteCount: Int,
    val itemCount: Int,
    val attachmentCount: Int,
    val embeddedCount: Int,
    val skippedCount: Int = 0,
    val categoryCount: Int = 0,
    val bytes: Long = 0L,
    val exportedAt: Long = 0L,
    val device: String = ""
)

/** MERGE 合并到现有数据；REPLACE 清空本机后完整恢复（换机场景） */
enum class ImportMode { MERGE, REPLACE }

/** 面向用户的可读错误，UI 直接展示 message */
class BackupException(message: String) : Exception(message)
