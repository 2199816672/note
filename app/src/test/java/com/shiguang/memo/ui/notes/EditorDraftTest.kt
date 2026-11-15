package com.shiguang.memo.ui.notes

import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.settings.AppAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorDraftTest {

    private fun draft(
        type: NoteType = NoteType.TEXT,
        id: String? = null,
        appearance: AppAppearance = AppAppearance()
    ) = EditorDraft(type, appearance, id)

    @Test
    fun `editing existing note keeps its id`() {
        assertEquals("note-42", draft(id = "note-42").noteId)
        assertNotEquals("note-42", draft(id = "  ").noteId)
        assertTrue(draft().noteId.isNotBlank())
        assertNotEquals(draft().noteId, draft().noteId)
    }

    @Test
    fun `hasChanges tracks edits and returns to false when reverted`() {
        val d = draft()
        d.loadDefaults(2, AppAppearance())
        assertFalse(d.hasChanges)
        assertEquals(2, d.colorIndex)
        d.title = "新标题"
        assertTrue(d.hasChanges)
        d.title = ""
        assertFalse(d.hasChanges)
    }

    @Test
    fun `snapshot does not collide when content contains separators`() {
        val a = draft().apply { title = "a|b"; content = "" }
        val b = draft().apply { title = "a"; content = "b|" }
        // 旧版用 "|" 直接拼接，这两种不同内容会得到同一个快照，
        // 于是用户改了内容却被判定「没改动」，返回时静默丢失。
        assertNotEquals(a.snapshot(), b.snapshot())

        val c = draft().apply { items.add(ChecklistRow("i1", "买牛奶,鸡蛋;面包", false)) }
        val d = draft().apply {
            items.add(ChecklistRow("i1", "买牛奶", false))
            items.add(ChecklistRow("i2", "鸡蛋;面包", true))
        }
        assertNotEquals(c.snapshot(), d.snapshot())
    }

    @Test
    fun `snapshot covers archived flag and attachment metadata`() {
        val d = draft()
        d.loadDefaults(0, AppAppearance())
        val before = d.snapshot()
        d.isArchived = true
        assertNotEquals(before, d.snapshot())

        val withAttachment = draft()
        withAttachment.attachments.add(
            AttachmentEntity("a1", "x", "file:///1.jpg", "image/*", "图1", 0)
        )
        withAttachment.attachments.add(
            AttachmentEntity("a1", "x", "file:///2.jpg", "image/*", "图1", 0)
        )
        val other = draft()
        other.attachments.add(
            AttachmentEntity("a1", "x", "file:///1.jpg", "image/*", "图1", 0)
        )
        assertNotEquals(withAttachment.snapshot(), other.snapshot())
    }

    @Test
    fun `isBlank only drops truly empty notes`() {
        assertTrue(draft().isBlank())
        assertTrue(draft().apply { title = "  \t" }.isBlank())
        assertFalse(draft().apply { title = "有内容" }.isBlank())
        assertFalse(draft().apply { reminderTime = 123L }.isBlank())
        assertFalse(
            draft().apply {
                attachments.add(AttachmentEntity("a1", "x", "file:///a.jpg", "image/*", "图", 0))
            }.isBlank()
        )
        assertTrue(
            draft(NoteType.CHECKLIST).apply {
                items.add(ChecklistRow("i1", "   ", false))
            }.isBlank()
        )
        assertFalse(
            draft(NoteType.CHECKLIST).apply {
                items.add(ChecklistRow("i1", "牛奶", false))
            }.isBlank()
        )
        assertFalse(
            draft(NoteType.COUNTDOWN).apply { targetDate = 123L }.isBlank()
        )
        // 类型不是倒数日时，光有日期不算有效内容
        assertTrue(draft(NoteType.TEXT).apply { targetDate = 123L }.isBlank())
    }

    @Test
    fun `toEntity trims title keeps createdAt and normalizes empty strings`() {
        val d = draft(id = "n1")
        d.title = "  标题  "
        d.content = "正文"
        d.isPinned = true
        d.createdAt = 1_000L
        d.smsNumber = ""
        d.ringtoneUri = "   "
        val e = d.toEntity(9_000L)
        assertEquals("n1", e.id)
        assertEquals("标题", e.title)
        assertEquals("正文", e.content)
        assertTrue(e.isPinned)
        assertEquals(1_000L, e.createdAt)
        assertEquals(9_000L, e.updatedAt)
        assertNull(e.smsNumber)
        assertNull(e.ringtoneUri)
    }

    @Test
    fun `checklistEntities filters blank rows and renumbers positions`() {
        val d = draft(NoteType.CHECKLIST, id = "n2")
        d.items.add(ChecklistRow("i1", "牛奶", true))
        d.items.add(ChecklistRow("i2", "  ", false))
        d.items.add(ChecklistRow("i3", "鸡蛋", false))
        val items = d.checklistEntities()
        assertEquals(listOf("i1", "i3"), items.map { it.id })
        assertEquals(listOf(0, 1), items.map { it.position })
        assertEquals(listOf("n2", "n2"), items.map { it.noteId })
        assertTrue(draft(NoteType.TEXT).checklistEntities().isEmpty())
    }

    @Test
    fun `attachmentEntities rebind to the draft note id`() {
        val d = draft(id = "n3")
        d.attachments.add(AttachmentEntity("a1", "old-id", "file:///a.jpg", "image/*", "图", 0))
        assertEquals("n3", d.attachmentEntities().single().noteId)
    }

    @Test
    fun `load restores every field and resets the change baseline`() {
        val d = draft(id = "n4")
        val entity = NoteEntity(
            id = "n4", type = NoteType.CHECKLIST.value, title = "待办", content = "正文",
            colorIndex = 4, isPinned = true, reminderTime = 555L,
            createdAt = 100L, updatedAt = 200L
        )
        val nw = NoteWithItems(
            note = entity,
            items = listOf(ChecklistItemEntity("i1", "n4", "牛奶", true, 0)),
            attachments = emptyList(),
            category = null
        )
        d.load(nw)
        assertEquals("n4", d.noteId)
        assertEquals("待办", d.title)
        assertEquals(NoteType.CHECKLIST, d.type)
        assertEquals(1, d.items.size)
        assertTrue(d.isPinned)
        assertEquals(100L, d.createdAt)
        assertEquals(555L, d.reminderTime)
        assertFalse(d.hasChanges)
        d.items[0] = d.items[0].copy(text = "面包")
        assertTrue(d.hasChanges)
    }
}
