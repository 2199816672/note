package com.shiguang.memo.data.backup

import com.shiguang.memo.data.local.entity.AttachmentEntity
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.ChecklistItemEntity
import com.shiguang.memo.data.local.entity.NoteEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {

    private val exportedAt = 1_700_000_000_000L

    private fun note(id: String = "n1") = NoteEntity(
        id = id,
        type = 1,
        title = "买牛奶",
        content = "顺便买鸡蛋",
        colorIndex = 3,
        categoryId = "c1",
        isPinned = true,
        isArchived = false,
        isMarkdown = true,
        reminderTime = 1_700_000_600_000L,
        reminderRepeat = 2,
        reminderMode = 1,
        ringtoneUri = "content://media/alarm/1",
        smsNumber = "13800000000",
        targetDate = 1_700_000_100_000L,
        repeatType = 1,
        createdAt = 1_600_000_000_000L,
        updatedAt = 1_650_000_000_000L
    )

    private fun fullPayload() = BackupPayload(
        format = BACKUP_FORMAT,
        schemaVersion = BACKUP_SCHEMA_VERSION,
        exportedAt = exportedAt,
        device = "Pixel",
        preferences = BackupPreferences(
            themeMode = 2,
            defaultColor = 4,
            sortMode = 2,
            viewMode = 1,
            accentIndex = 3,
            backgroundStyle = 2,
            backgroundDim = 55,
            fontScale = 2,
            showHero = false,
            collapseCards = false,
            hideDoneItems = true,
            confirmDelete = true,
            autoSave = true,
            showWordCount = false,
            defaultMarkdown = true,
            backupReminderDays = 30,
            reduceMotion = true,
            backgroundImage = "BASE64_BACKGROUND",
            autoBackupEnabled = true,
            autoBackupKeepCount = 10,
            autoBackupOnChange = false,
            defaultReminderChannel = 2,
            defaultRingtoneUri = "content://media/alarm/9",
            defaultSmsNumber = "13900000000"
        ),
        categories = listOf(CategoryEntity("c1", "生活", 2, 1000L)),
        notes = listOf(
            BackupNote(
                note = note(),
                items = listOf(
                    ChecklistItemEntity("i1", "n1", "牛奶", true, 0),
                    ChecklistItemEntity("i2", "n1", "鸡蛋", false, 1)
                ),
                attachments = listOf(
                    BackupAttachment(
                        AttachmentEntity("a1", "n1", "file:///a.jpg", "image/*", "图1", 0),
                        "BASE64_IMAGE"
                    ),
                    BackupAttachment(
                        AttachmentEntity("a2", "n1", "file:///b.jpg", "image/*", "图2", 1)
                    )
                )
            )
        )
    )

    @Test
    fun `round trip keeps every note field`() {
        val source = fullPayload()
        val decoded = BackupCodec.decode(BackupCodec.encode(source))

        assertEquals(BACKUP_FORMAT, decoded.format)
        assertEquals(BACKUP_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(exportedAt, decoded.exportedAt)
        assertEquals("Pixel", decoded.device)
        assertEquals(1, decoded.notes.size)

        val n = decoded.notes[0].note
        val original = source.notes[0].note
        assertEquals(original.id, n.id)
        assertEquals(original.type, n.type)
        assertEquals(original.title, n.title)
        assertEquals(original.content, n.content)
        assertEquals(original.colorIndex, n.colorIndex)
        assertEquals(original.categoryId, n.categoryId)
        assertEquals(original.isPinned, n.isPinned)
        assertEquals(original.isArchived, n.isArchived)
        assertEquals(original.isMarkdown, n.isMarkdown)
        assertEquals(original.reminderTime, n.reminderTime)
        assertEquals(original.reminderRepeat, n.reminderRepeat)
        assertEquals(original.reminderMode, n.reminderMode)
        assertEquals(original.ringtoneUri, n.ringtoneUri)
        assertEquals(original.smsNumber, n.smsNumber)
        assertEquals(original.targetDate, n.targetDate)
        assertEquals(original.repeatType, n.repeatType)
        assertEquals(original.createdAt, n.createdAt)
        assertEquals(original.updatedAt, n.updatedAt)
    }

    @Test
    fun `round trip keeps checklist items attachments and preferences`() {
        val decoded = BackupCodec.decode(BackupCodec.encode(fullPayload()))
        val bn = decoded.notes[0]

        assertEquals(2, bn.items.size)
        assertEquals("牛奶", bn.items[0].text)
        assertEquals(true, bn.items[0].isChecked)
        assertEquals("n1", bn.items[0].noteId)
        assertEquals(1, bn.items[1].position)

        assertEquals(2, bn.attachments.size)
        assertEquals("BASE64_IMAGE", bn.attachments[0].inlineData)
        assertNull(bn.attachments[1].inlineData)
        assertEquals("file:///b.jpg", bn.attachments[1].entity.uri)

        val p = decoded.preferences
        assertEquals(2, p.themeMode)
        assertEquals(3, p.accentIndex)
        assertEquals(55, p.backgroundDim)
        assertEquals("BASE64_BACKGROUND", p.backgroundImage)
        assertTrue(p.autoBackupEnabled)
        assertEquals(10, p.autoBackupKeepCount)
        assertFalse(p.autoBackupOnChange)
        assertEquals(2, p.defaultReminderChannel)
        assertEquals("content://media/alarm/9", p.defaultRingtoneUri)
        assertEquals("13900000000", p.defaultSmsNumber)

        assertEquals("生活", decoded.categories[0].name)
        assertEquals(2, decoded.categories[0].colorIndex)
    }

    @Test
    fun `v1 minimal backup falls back to defaults`() {
        val json = """
            {"app":"com.shiguang.memo","format":"shiguang-memo-backup",
             "notes":[{"id":"old","title":"旧笔记"}]}
        """.trimIndent()
        val decoded = BackupCodec.decode(json)

        assertEquals(1, decoded.schemaVersion)
        assertEquals(1, decoded.notes.size)
        assertEquals("旧笔记", decoded.notes[0].note.title)
        assertEquals("", decoded.notes[0].note.content)
        assertNull(decoded.notes[0].note.reminderTime)
        assertTrue(decoded.categories.isEmpty())

        val p = decoded.preferences
        assertEquals(0, p.themeMode)
        assertEquals(28, p.backgroundDim)
        assertEquals(1, p.fontScale)
        assertTrue(p.showHero)
        assertTrue(p.collapseCards)
        assertTrue(p.showWordCount)
        assertEquals(7, p.backupReminderDays)
        assertFalse(p.autoBackupEnabled)
        assertEquals(5, p.autoBackupKeepCount)
        assertTrue(p.autoBackupOnChange)
        assertEquals(0, p.defaultReminderChannel)
        assertEquals("", p.defaultRingtoneUri)
        assertNull(p.backgroundImage)
    }

    @Test
    fun `v2 backup without v3 fields uses v3 defaults`() {
        val json = """
            {"app":"com.shiguang.memo","format":"shiguang-memo-backup","schemaVersion":2,
             "preferences":{"themeMode":1,"accentIndex":4,"autoBackupKeepCount":20},
             "notes":[]}
        """.trimIndent()
        val decoded = BackupCodec.decode(json)

        assertEquals(2, decoded.schemaVersion)
        assertEquals(1, decoded.preferences.themeMode)
        assertEquals(4, decoded.preferences.accentIndex)
        assertEquals(20, decoded.preferences.autoBackupKeepCount)
        assertFalse(decoded.preferences.autoBackupEnabled)
        assertEquals(0, decoded.preferences.defaultReminderChannel)
        assertEquals("", decoded.preferences.defaultSmsNumber)
    }

    @Test
    fun `explicit nulls stay null after round trip`() {
        val payload = BackupPayload(
            notes = listOf(
                BackupNote(
                    note = note().copy(
                        reminderTime = null,
                        ringtoneUri = null,
                        smsNumber = null,
                        categoryId = null,
                        targetDate = null
                    )
                )
            )
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(payload))
        assertNull(decoded.notes[0].note.reminderTime)
        assertNull(decoded.notes[0].note.ringtoneUri)
        assertNull(decoded.notes[0].note.smsNumber)
        assertNull(decoded.notes[0].note.categoryId)
        assertNull(decoded.notes[0].note.targetDate)
        assertNull(decoded.preferences.backgroundImage)
    }

    @Test
    fun `broken single note is skipped but good ones survive`() {
        val json = """
            {"app":"com.shiguang.memo","format":"shiguang-memo-backup","notes":[
              {"id":"good","title":"能读"},{"title":"缺 id"},"完全不是对象"]}
        """.trimIndent()
        val decoded = BackupCodec.decode(json)
        assertEquals(1, decoded.notes.size)
        assertEquals("good", decoded.notes[0].note.id)
    }

    @Test
    fun `all notes broken throws readable error`() {
        val json = """{"app":"com.shiguang.memo","notes":[{"title":"缺 id"}]}"""
        assertBackupException(json)
    }

    @Test
    fun `blank and invalid json are rejected`() {
        assertBackupException("")
        assertBackupException("   ")
        assertBackupException("this is not json")
    }

    @Test
    fun `foreign backup is rejected`() {
        assertBackupException("""{"app":"other.app","format":"other-format","notes":[]}""")
    }

    @Test
    fun `newer schema version is rejected`() {
        val v = BACKUP_SCHEMA_VERSION + 1
        assertBackupException("""{"app":"com.shiguang.memo","schemaVersion":$v,"notes":[]}""")
    }

    @Test
    fun `missing notes array is rejected`() {
        assertBackupException("""{"app":"com.shiguang.memo","format":"shiguang-memo-backup"}""")
    }

    @Test
    fun `encoded json is indented and parseable`() {
        val encoded = BackupCodec.encode(fullPayload())
        assertTrue(encoded.contains("\n"))
        assertEquals(BACKUP_SCHEMA_VERSION, JSONObject(encoded).getInt("schemaVersion"))
        assertEquals(1, JSONObject(encoded).getJSONArray("notes").length())
    }

    @Test
    fun `payload summary counts are correct`() {
        val p = fullPayload()
        assertEquals(1, p.noteCount)
        assertEquals(2, p.itemCount)
        assertEquals(2, p.attachmentCount)
        assertEquals(1, p.embeddedCount)
        assertEquals(1, p.categoryCount)
    }

    private fun assertBackupException(json: String) {
        try {
            BackupCodec.decode(json)
            fail("应该抛出 BackupException：$json")
        } catch (e: BackupException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }
}
