package com.shiguang.memo.data.repository

import com.shiguang.memo.data.local.dao.NoteDao
import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.settings.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first

/**
 * 统一数据访问入口：封装 DAO 与设置，供 ViewModel 使用。
 */
class NoteRepository(
    private val dao: NoteDao,
    val settings: UserSettings
) {

    /** 任何写操作完成后发出一次信号，供自动备份做去抖触发 */
    private val _dataChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val dataChanges: SharedFlow<Unit> = _dataChanges.asSharedFlow()

    val activeNotes: Flow<List<NoteWithItems>> = dao.observeActiveNotes()
    val archivedNotes: Flow<List<NoteWithItems>> = dao.observeArchivedNotes()
    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()

    fun search(query: String): Flow<List<NoteWithItems>> =
        dao.searchNotes(SearchQuery.pattern(query))

    fun upcomingReminders(now: Long = System.currentTimeMillis()): Flow<List<NoteWithItems>> =
        dao.observeUpcomingReminders(now)

    val allReminders: Flow<List<NoteWithItems>> = dao.observeAllReminders()

    fun byType(type: NoteType): Flow<List<NoteWithItems>> =
        dao.observeByType(type.value)

    fun note(id: String): Flow<NoteWithItems?> = dao.observeNote(id)

    suspend fun saveNote(
        note: NoteEntity,
        items: List<ChecklistItemEntity> = emptyList(),
        attachments: List<AttachmentEntity> = emptyList()
    ) {
        dao.insertNote(note)
        dao.replaceItems(note.id, items)
        dao.replaceAttachments(note.id, attachments)
        _dataChanges.tryEmit(Unit)
    }

    suspend fun deleteNote(id: String) {
        dao.deleteNote(id)
        _dataChanges.tryEmit(Unit)
    }

    suspend fun setPinned(id: String, pinned: Boolean) {
        dao.setPinned(id, pinned)
        _dataChanges.tryEmit(Unit)
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        dao.setArchived(id, archived)
        _dataChanges.tryEmit(Unit)
    }

    /** 卡片上直接勾选清单项 */
    suspend fun setItemChecked(itemId: String, checked: Boolean) {
        dao.setItemChecked(itemId, checked)
        _dataChanges.tryEmit(Unit)
    }

    /** 撤销删除：把整条笔记（含清单项、附件）原样恢复 */
    suspend fun restoreNote(note: NoteWithItems) =
        saveNote(note.note, note.items, note.attachments)

    suspend fun upsertCategory(category: CategoryEntity) {
        dao.insertCategory(category)
        _dataChanges.tryEmit(Unit)
    }

    suspend fun deleteCategory(id: String) {
        dao.deleteCategory(id)
        _dataChanges.tryEmit(Unit)
    }

    suspend fun renameCategory(id: String, name: String, colorIndex: Int) {
        dao.renameCategory(id, name, colorIndex)
        _dataChanges.tryEmit(Unit)
    }

    /** 一次勾选多条笔记归入（或移出）某个分类，分批避免 SQLite 变量上限 */
    suspend fun setNotesCategory(ids: List<String>, categoryId: String?) {
        ids.chunked(500).forEach { dao.setNotesCategory(it, categoryId) }
        _dataChanges.tryEmit(Unit)
    }

    suspend fun ensureDefaultCategories() {
        // 仅当分类表为空时初始化默认分类
        if (dao.countCategories().first() == 0) {
            DEFAULT_CATEGORIES.forEach { dao.insertCategory(it) }
        }
    }

    companion object {
        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(id = "cat_work", name = "工作", colorIndex = 0),
            CategoryEntity(id = "cat_life", name = "生活", colorIndex = 3),
            CategoryEntity(id = "cat_idea", name = "灵感", colorIndex = 5),
            CategoryEntity(id = "cat_trip", name = "旅行", colorIndex = 2)
        )
    }
}
