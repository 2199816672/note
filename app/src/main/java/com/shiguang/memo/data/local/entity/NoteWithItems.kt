package com.shiguang.memo.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/**
 * 一条笔记及其关联数据（清单项、附件、分类），用于界面展示。
 */
data class NoteWithItems(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val items: List<ChecklistItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "noteId")
    val attachments: List<AttachmentEntity>,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: CategoryEntity?
)
