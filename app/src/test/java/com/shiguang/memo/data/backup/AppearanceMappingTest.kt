package com.shiguang.memo.data.backup

import com.shiguang.memo.data.settings.AppAppearance
import com.shiguang.memo.data.settings.BackgroundStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceMappingTest {

    @Test
    fun `round trip keeps every preference`() {
        val source = AppAppearance(
            themeMode = 2, defaultColor = 5, sortMode = 2, viewMode = 1,
            accentIndex = 4, backgroundStyle = BackgroundStyle.DOTS,
            backgroundPath = "/files/background.jpg", backgroundDim = 66, fontScale = 3,
            showHero = false, collapseCards = false, hideDoneItems = true,
            confirmDelete = true, autoSave = true, showWordCount = false,
            defaultMarkdown = true, backupReminderDays = 30, reduceMotion = true,
            autoBackupEnabled = true, autoBackupKeepCount = 9,
            autoBackupOnChange = false, defaultReminderChannel = 2,
            defaultRingtoneUri = "content://media/9", defaultSmsNumber = "13900000000"
        )
        val prefs = AppearanceMapping.toBackupPreferences(source, "BASE64")
        assertEquals("BASE64", prefs.backgroundImage)
        val restored = AppearanceMapping.toAppearance(prefs, "/new/background.jpg")
        assertEquals(source.copy(backgroundPath = "/new/background.jpg"), restored)
    }

    @Test
    fun `out of range indexes from a hand edited backup fall back safely`() {
        val evil = BackupPreferences(
            themeMode = -5, defaultColor = 999, sortMode = 88, viewMode = -1,
            accentIndex = 100, backgroundStyle = 77, backgroundDim = 500,
            fontScale = -3, backupReminderDays = -10,
            autoBackupKeepCount = 0, defaultReminderChannel = 42
        )
        val appearance = AppearanceMapping.toAppearance(evil, "")
        assertEquals(0, appearance.themeMode)
        assertEquals(0, appearance.defaultColor)
        assertEquals(0, appearance.sortMode)
        assertEquals(0, appearance.viewMode)
        assertEquals(0, appearance.accentIndex)
        assertEquals(BackgroundStyle.PAPER, appearance.backgroundStyle)
        assertEquals(28, appearance.backgroundDim)
        assertEquals(1, appearance.fontScale)
        assertEquals(7, appearance.backupReminderDays)
        assertEquals(5, appearance.autoBackupKeepCount)
        assertEquals(0, appearance.defaultReminderChannel)
        assertEquals(1f, appearance.fontScaleFactor)
    }

    @Test
    fun `valid boundary values are kept`() {
        val edge = BackupPreferences(
            themeMode = 2, defaultColor = 7, sortMode = 2, viewMode = 1,
            accentIndex = 4, backgroundStyle = BackgroundStyle.PHOTO,
            backgroundDim = 70, fontScale = 3, backupReminderDays = 0,
            autoBackupKeepCount = 30, defaultReminderChannel = 2
        )
        val appearance = AppearanceMapping.toAppearance(edge, "/photo.jpg")
        assertEquals(2, appearance.themeMode)
        assertEquals(7, appearance.defaultColor)
        assertEquals(4, appearance.accentIndex)
        assertEquals(70, appearance.backgroundDim)
        assertEquals(0, appearance.backupReminderDays)
        assertEquals(30, appearance.autoBackupKeepCount)
        assertEquals(BackgroundStyle.PHOTO, appearance.backgroundStyle)
        assertTrue(appearance.hasPhoto)
    }

    @Test
    fun `photo style without an image falls back to paper`() {
        val appearance = AppearanceMapping.toAppearance(
            BackupPreferences(backgroundStyle = BackgroundStyle.PHOTO), ""
        )
        assertEquals(BackgroundStyle.PAPER, appearance.backgroundStyle)
        assertFalse(appearance.hasPhoto)
    }
}
