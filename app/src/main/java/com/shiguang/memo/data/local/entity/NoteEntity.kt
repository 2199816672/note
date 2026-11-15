package com.shiguang.memo.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 笔记主表。通过 [type] 区分：文本 / 清单 / 倒数日 / 纪念日。
 *
 * v2 新增 [reminderMode] / [ringtoneUri] / [smsNumber] 三个提醒字段，
 * 由 AppDatabase.MIGRATION_1_2 做原地升级（不清数据）。
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    /** [com.shiguang.memo.data.model.NoteType] 的序号 */
    val type: Int,
    val title: String,
    val content: String,
    /** 配色索引，对应主题色板 */
    val colorIndex: Int = 0,
    /** 关联分类 id，可空 */
    val categoryId: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    /** 正文是否按 Markdown 渲染 */
    val isMarkdown: Boolean = false,
    /** 提醒时间（epoch millis），可空表示无提醒 */
    val reminderTime: Long? = null,
    /** 提醒重复：0 不重复，1 每天，2 每周，3 每年 */
    val reminderRepeat: Int = 0,
    /** [com.shiguang.memo.data.model.ReminderChannel]：0 通知 / 1 闹钟 / 2 短信草稿 */
    @ColumnInfo(defaultValue = "0") val reminderMode: Int = 0,
    /** 闹钟铃声的 content:// Uri，空表示系统默认闹钟音 */
    val ringtoneUri: String? = null,
    /** 短信草稿的默认收件人，可空（留空则打开短信应用后自行选择） */
    val smsNumber: String? = null,
    /** 倒数日 / 纪念日目标日期（日期 0 点 epoch millis），可空 */
    val targetDate: Long? = null,
    /** 纪念日重复类型：0 不重复，1 每年 */
    val repeatType: Int = 0,
    /** v3：目标日期是否按农历记（很多地方生日、忌日过的是农历） */
    @ColumnInfo(defaultValue = "0") val isLunar: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)
