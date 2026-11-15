package com.shiguang.memo.data.backup

import com.shiguang.memo.data.local.entity.NoteEntity
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v4 备份：农历标记与新偏好字段的往返、兼容与越界夹取 */
class BackupV4Test {

    private fun note(isLunar: Boolean) = NoteEntity(
        id = "n1",
        type = 3,
        title = "外婆生日",
        content = "",
        targetDate = 1_700_000_000_000L,
        repeatType = 1,
        isLunar = isLunar,
        createdAt = 1_600_000_000_000L,
        updatedAt = 1_650_000_000_000L
    )

    private fun legacyJson(withLunar: Boolean): String = JSONObject().apply {
        put("app", "com.shiguang.memo")
        put("format", BACKUP_FORMAT)
        put("schemaVersion", 3)
        put("notes", JSONArray().apply {
            put(JSONObject().apply {
                put("id", "n1")
                put("type", 3)
                put("title", "外婆生日")
                put("targetDate", 1_700_000_000_000L)
                put("repeatType", 1)
                if (withLunar) put("isLunar", true)
            })
        })
    }.toString()

    @Test
    fun lunarFlagSurvivesRoundTrip() {
        val encoded = BackupCodec.encode(
            BackupPayload(notes = listOf(BackupNote(note = note(true))))
        )
        assertTrue(
            JSONObject(encoded).getJSONArray("notes").getJSONObject(0).getBoolean("isLunar")
        )
        assertTrue(BackupCodec.decode(encoded).notes[0].note.isLunar)
    }

    @Test
    fun solarAnniversaryStaysSolar() {
        val decoded = BackupCodec.decode(
            BackupCodec.encode(BackupPayload(notes = listOf(BackupNote(note = note(false)))))
        )
        assertFalse(decoded.notes[0].note.isLunar)
    }

    @Test
    fun legacyBackupWithoutLunarFieldFallsBackToSolar() {
        assertFalse(BackupCodec.decode(legacyJson(withLunar = false)).notes[0].note.isLunar)
        assertTrue(BackupCodec.decode(legacyJson(withLunar = true)).notes[0].note.isLunar)
    }

    @Test
    fun newPreferencesSurviveRoundTrip() {
        val payload = BackupPayload(
            preferences = BackupPreferences(
                defaultReminderLeadDays = 3,
                defaultReminderHour = 20,
                showLunarDate = false
            )
        )
        val p = BackupCodec.decode(BackupCodec.encode(payload)).preferences
        assertEquals(3, p.defaultReminderLeadDays)
        assertEquals(20, p.defaultReminderHour)
        assertFalse(p.showLunarDate)
    }

    @Test
    fun missingV4PreferencesUseDefaults() {
        val p = BackupCodec.decode(legacyJson(withLunar = false)).preferences
        assertEquals(1, p.defaultReminderLeadDays)
        assertEquals(9, p.defaultReminderHour)
        assertTrue(p.showLunarDate)
    }

    @Test
    fun outOfRangePreferencesAreClampedBeforeReachingTheUi() {
        val a = AppearanceMapping.toAppearance(
            BackupPreferences(defaultReminderLeadDays = 99, defaultReminderHour = -5),
            ""
        )
        assertEquals(1, a.defaultReminderLeadDays)
        assertEquals(9, a.defaultReminderHour)
    }

    @Test
    fun schemaVersionIsFour() {
        assertEquals(4, BACKUP_SCHEMA_VERSION)
    }
}
