package com.shiguang.memo.data.backup

import com.shiguang.memo.data.settings.AppAppearance
import com.shiguang.memo.data.settings.BackgroundStyle

/**
 * 备份文件里的偏好 ↔ App 内部偏好的映射。
 *
 * 从 BackupManager 的私有顶层函数挪出来，一是可单元测试，二是把「不可信输入」
 * 的归一化集中在一处：备份文件可能被手工编辑、被旧版本写坏、甚至来自别的设备，
 * 索引类字段一旦越界，轻则设置页选中项消失，重则取模/取列表时抛异常。
 */
object AppearanceMapping {

    /** 与各枚举/色板保持一致的范围；越界一律夹到合法区间或回落默认值 */
    private fun Int.clamp(default: Int, range: IntRange): Int =
        if (this in range) this else default

    fun toAppearance(p: BackupPreferences, backgroundPath: String): AppAppearance {
        // 备份里标了「照片」但图片缺失时回落到奶油纸，避免出现一片空白背景
        val styleRaw = p.backgroundStyle.clamp(BackgroundStyle.PAPER, 0..3)
        val style = if (styleRaw == BackgroundStyle.PHOTO && backgroundPath.isBlank())
            BackgroundStyle.PAPER else styleRaw
        return AppAppearance(
            themeMode = p.themeMode.clamp(0, 0..2),
            defaultColor = p.defaultColor.clamp(0, 0..7),
            sortMode = p.sortMode.clamp(0, 0..2),
            viewMode = p.viewMode.clamp(0, 0..1),
            accentIndex = p.accentIndex.clamp(0, 0..4),
            backgroundStyle = style,
            backgroundPath = backgroundPath,
            backgroundDim = p.backgroundDim.clamp(28, 0..70),
            fontScale = p.fontScale.clamp(1, 0..3),
            showHero = p.showHero,
            collapseCards = p.collapseCards,
            hideDoneItems = p.hideDoneItems,
            confirmDelete = p.confirmDelete,
            autoSave = p.autoSave,
            showWordCount = p.showWordCount,
            defaultMarkdown = p.defaultMarkdown,
            backupReminderDays = p.backupReminderDays.clamp(7, 0..365),
            reduceMotion = p.reduceMotion,
            autoBackupEnabled = p.autoBackupEnabled,
            autoBackupKeepCount = p.autoBackupKeepCount.clamp(5, 1..30),
            autoBackupOnChange = p.autoBackupOnChange,
            defaultReminderChannel = p.defaultReminderChannel.clamp(0, 0..2),
            defaultRingtoneUri = p.defaultRingtoneUri,
            defaultSmsNumber = p.defaultSmsNumber,
            defaultReminderLeadDays = p.defaultReminderLeadDays.clamp(1, 0..7),
            defaultReminderHour = p.defaultReminderHour.clamp(9, 0..23),
            showLunarDate = p.showLunarDate
        )
    }

    fun toBackupPreferences(a: AppAppearance, backgroundImage: String?): BackupPreferences =
        BackupPreferences(
            themeMode = a.themeMode,
            defaultColor = a.defaultColor,
            sortMode = a.sortMode,
            viewMode = a.viewMode,
            accentIndex = a.accentIndex,
            backgroundStyle = a.backgroundStyle,
            backgroundDim = a.backgroundDim,
            fontScale = a.fontScale,
            showHero = a.showHero,
            collapseCards = a.collapseCards,
            hideDoneItems = a.hideDoneItems,
            confirmDelete = a.confirmDelete,
            autoSave = a.autoSave,
            showWordCount = a.showWordCount,
            defaultMarkdown = a.defaultMarkdown,
            backupReminderDays = a.backupReminderDays,
            reduceMotion = a.reduceMotion,
            backgroundImage = backgroundImage,
            autoBackupEnabled = a.autoBackupEnabled,
            autoBackupKeepCount = a.autoBackupKeepCount,
            autoBackupOnChange = a.autoBackupOnChange,
            defaultReminderChannel = a.defaultReminderChannel,
            defaultRingtoneUri = a.defaultRingtoneUri,
            defaultSmsNumber = a.defaultSmsNumber,
            defaultReminderLeadDays = a.defaultReminderLeadDays,
            defaultReminderHour = a.defaultReminderHour,
            showLunarDate = a.showLunarDate
        )
}
