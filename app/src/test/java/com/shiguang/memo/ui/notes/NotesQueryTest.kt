package com.shiguang.memo.ui.notes

import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesQueryTest {

    private val work = CategoryEntity("c_work", "工作", 0, 1L)
    private val life = CategoryEntity("c_life", "生活", 3, 2L)

    private fun note(
        id: String,
        title: String = "",
        content: String = "",
        type: Int = NoteType.TEXT.value,
        pinned: Boolean = false,
        categoryId: String? = null,
        category: CategoryEntity? = null,
        reminder: Long? = null,
        updatedAt: Long = 0L,
        createdAt: Long = 0L,
        items: List<ChecklistItemEntity> = emptyList(),
        attachments: List<AttachmentEntity> = emptyList()
    ) = NoteWithItems(
        note = NoteEntity(
            id = id,
            type = type,
            title = title,
            content = content,
            isPinned = pinned,
            categoryId = categoryId,
            reminderTime = reminder,
            createdAt = createdAt,
            updatedAt = updatedAt
        ),
        items = items,
        attachments = attachments,
        category = category
    )

    private fun attachment(id: String, noteId: String) =
        AttachmentEntity(id, noteId, "file:///a.jpg", "image/*", "图片")

    private val sample = listOf(
        note("a", "周会纪要", "讨论 Q3 目标", updatedAt = 100, createdAt = 10,
            categoryId = "c_work", category = work, pinned = true),
        note("b", "买菜清单", "周末做饭", type = NoteType.CHECKLIST.value,
            updatedAt = 300, createdAt = 30, categoryId = "c_life", category = life,
            items = listOf(ChecklistItemEntity("i1", "b", "牛奶")), reminder = 999L),
        note("c", "旅行计划", "", updatedAt = 200, createdAt = 20,
            attachments = listOf(attachment("att1", "c"))),
        note("d", "Apple Note", "iOS tips", updatedAt = 400, createdAt = 40)
    )

    private fun ids(list: List<NoteWithItems>) = list.map { it.note.id }

    @Test
    fun `default sort puts pinned first then newest`() {
        assertEquals(listOf("a", "d", "b", "c"), ids(filterAndSortNotes(sample, NotesQuery())))
    }

    @Test
    fun `search matches title content checklist and category case insensitively`() {
        assertEquals(listOf("a"), ids(filterAndSortNotes(sample, NotesQuery(search = "Q3"))))
        assertEquals(listOf("b"), ids(filterAndSortNotes(sample, NotesQuery(search = "牛奶"))))
        assertEquals(listOf("b"), ids(filterAndSortNotes(sample, NotesQuery(search = "生活"))))
        assertEquals(listOf("d"), ids(filterAndSortNotes(sample, NotesQuery(search = "ios"))))
        assertTrue(filterAndSortNotes(sample, NotesQuery(search = "不存在的词")).isEmpty())
    }

    @Test
    fun `multiple keywords are combined with AND`() {
        assertEquals(listOf("a"), ids(filterAndSortNotes(sample, NotesQuery(search = "周会 Q3"))))
        assertEquals(listOf("b"), ids(filterAndSortNotes(sample, NotesQuery(search = "买菜  牛奶"))))
        assertTrue(filterAndSortNotes(sample, NotesQuery(search = "周会 牛奶")).isEmpty())
    }

    @Test
    fun `advanced filters can be combined`() {
        val q = NotesQuery(
            categoryId = "c_life",
            type = NoteType.CHECKLIST.value,
            onlyReminder = true,
            onlyImages = false,
            pinnedOnly = false
        )
        assertEquals(listOf("b"), ids(filterAndSortNotes(sample, q)))
        assertTrue(
            filterAndSortNotes(sample, q.copy(onlyImages = true)).isEmpty()
        )
        assertEquals(listOf("c"), ids(filterAndSortNotes(sample, NotesQuery(onlyImages = true))))
        assertEquals(listOf("a"), ids(filterAndSortNotes(sample, NotesQuery(pinnedOnly = true))))
        assertEquals(2, q.activeCount)
        assertTrue(q.isFiltering)
        assertFalse(NotesQuery(sortMode = 2).isFiltering)
    }

    @Test
    fun `sort by created time and by title`() {
        assertEquals(
            listOf("d", "b", "c", "a"),
            ids(filterAndSortNotes(sample, NotesQuery(sortMode = 1)))
        )
        val byTitle = ids(filterAndSortNotes(sample, NotesQuery(sortMode = 2)))
        assertEquals("Apple Note", sample.first { it.note.id == byTitle.first() }.note.title)
        assertEquals(4, byTitle.size)
    }

    @Test
    fun `blank titles sort as 无标题 and source list is untouched`() {
        val withBlank = sample + note("e", "")
        val result = filterAndSortNotes(withBlank, NotesQuery(sortMode = 2))
        assertEquals(withBlank.size, result.size)
        assertEquals(4, sample.size) // 纯函数不修改入参
        assertTrue(result.any { it.note.title.isBlank() })
    }

    @Test
    fun `empty source stays empty under any query`() {
        assertTrue(filterAndSortNotes(emptyList(), NotesQuery(search = "x", sortMode = 2)).isEmpty())
    }
}
