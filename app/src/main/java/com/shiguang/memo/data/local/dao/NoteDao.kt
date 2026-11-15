package com.shiguang.memo.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    // ---------- 笔记查询 ----------
    @Transaction
    @Query("SELECT * FROM notes WHERE isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActiveNotes(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchivedNotes(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeNote(id: String): Flow<NoteWithItems?>

    @Transaction
    @Query(
        "SELECT * FROM notes WHERE isArchived = 0 " +
                "AND (title LIKE :q ESCAPE '\\' OR content LIKE :q ESCAPE '\\') " +
                "ORDER BY updatedAt DESC"
    )
    fun searchNotes(q: String): Flow<List<NoteWithItems>>

    @Transaction
    @Query(
        "SELECT * FROM notes WHERE reminderTime IS NOT NULL AND reminderTime >= :now " +
                "ORDER BY reminderTime ASC"
    )
    fun observeUpcomingReminders(now: Long): Flow<List<NoteWithItems>>

    /** 全部设置了提醒的笔记（含已过期），便于分组展示与清理 */
    @Transaction
    @Query(
        "SELECT * FROM notes WHERE reminderTime IS NOT NULL AND isArchived = 0 " +
                "ORDER BY reminderTime ASC"
    )
    fun observeAllReminders(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE type = :type ORDER BY targetDate ASC")
    fun observeByType(type: Int): Flow<List<NoteWithItems>>

    // ---------- 笔记写操作 ----------
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    @Query("UPDATE notes SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE notes SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    // ---------- 清单项 ----------
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_items WHERE noteId = :noteId")
    suspend fun deleteItems(noteId: String)

    /** 卡片上直接勾选清单项，无需重写整条笔记 */
    @Query("UPDATE checklist_items SET isChecked = :checked WHERE id = :itemId")
    suspend fun setItemChecked(itemId: String, checked: Boolean)

    @Transaction
    suspend fun replaceItems(noteId: String, items: List<ChecklistItemEntity>) {
        deleteItems(noteId)
        if (items.isNotEmpty()) insertItems(items)
    }

    // ---------- 附件 ----------
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(items: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE noteId = :noteId")
    suspend fun deleteAttachments(noteId: String)

    @Transaction
    suspend fun replaceAttachments(noteId: String, items: List<AttachmentEntity>) {
        deleteAttachments(noteId)
        if (items.isNotEmpty()) insertAttachments(items)
    }

    // ---------- 分类 ----------
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Query("SELECT * FROM categories ORDER BY createdAt ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("UPDATE notes SET categoryId = NULL WHERE categoryId = :id")
    suspend fun unlinkCategoryFromNotes(id: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryRow(id: String)

    /**
     * 删除分类时把该分类下的笔记显式改成「未分类」。
     * 旧实现只删 categories 那一行，notes.categoryId 残留悬空引用，
     * 重新建同名分类（或导入旧备份）时会莫名「复活」出一批笔记。
     */
    @Transaction
    suspend fun deleteCategory(id: String) {
        unlinkCategoryFromNotes(id)
        deleteCategoryRow(id)
    }

    @Query("UPDATE categories SET name = :name, colorIndex = :color WHERE id = :id")
    suspend fun renameCategory(id: String, name: String, color: Int)

    /** 分类管理里批量指派笔记；调用方需按 SQLite 绑定参数上限分片 */
    @Query("UPDATE notes SET categoryId = :categoryId WHERE id IN (:ids)")
    suspend fun setNotesCategory(ids: List<String>, categoryId: String?)

    @Query("SELECT COUNT(*) FROM categories")
    fun countCategories(): Flow<Int>

    // ---------- 数据迁移：一次性快照与事务化恢复 ----------
    @Query("SELECT * FROM notes")
    suspend fun snapshotNotes(): List<NoteEntity>

    @Query("SELECT * FROM checklist_items")
    suspend fun snapshotItems(): List<ChecklistItemEntity>

    @Query("SELECT * FROM attachments")
    suspend fun snapshotAttachments(): List<AttachmentEntity>

    @Query("SELECT * FROM categories")
    suspend fun snapshotCategories(): List<CategoryEntity>

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Query("DELETE FROM checklist_items")
    suspend fun clearItems()

    @Query("DELETE FROM attachments")
    suspend fun clearAttachments()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM checklist_items WHERE noteId IN (:ids)")
    suspend fun deleteItemsForNotes(ids: List<String>)

    @Query("DELETE FROM attachments WHERE noteId IN (:ids)")
    suspend fun deleteAttachmentsForNotes(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(items: List<NoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    /**
     * 把一份备份数据写入数据库。整个方法在一个事务里完成，任何一步失败都会整体回滚，
     * 不会出现「恢复了一半」的损坏状态。
     *
     * [clearFirst] = true 表示覆盖恢复（先清空本机）；false 表示合并恢复，
     * 此时会先清掉被覆盖笔记的旧清单项/附件，避免残留脏数据。
     */
    @Transaction
    suspend fun applySnapshot(
        notes: List<NoteEntity>,
        items: List<ChecklistItemEntity>,
        attachments: List<AttachmentEntity>,
        categories: List<CategoryEntity>,
        clearFirst: Boolean
    ) {
        if (clearFirst) {
            clearNotes()
            clearItems()
            clearAttachments()
            clearCategories()
        } else if (notes.isNotEmpty()) {
            // SQLite 的 IN (...) 绑定参数有上限，笔记多时一次传全部会直接崩，分片处理
            notes.map { it.id }.chunked(500).forEach { chunk ->
                deleteItemsForNotes(chunk)
                deleteAttachmentsForNotes(chunk)
            }
        }
        // 先写分类，再写笔记，避免界面短暂出现「分类找不到」的空窗
        if (categories.isNotEmpty()) insertCategories(categories)
        if (notes.isNotEmpty()) insertNotes(notes)
        if (items.isNotEmpty()) insertItems(items)
        if (attachments.isNotEmpty()) insertAttachments(attachments)
    }
}
