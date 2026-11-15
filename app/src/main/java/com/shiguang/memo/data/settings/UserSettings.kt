package com.shiguang.memo.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 用户偏好持久化（DataStore）。
 *
 * 对外既提供聚合的 [appearance]（主题/设置页/备份用一次读全），
 * 也保留细粒度 Flow 与 setter 给各页面局部订阅，避免整页因为一个开关重组。
 */
class UserSettings(private val dataStore: DataStore<Preferences>) {

    val appearance: Flow<AppAppearance> = dataStore.data.map { it.toAppearance() }

    val themeMode: Flow<Int> = dataStore.data.map { it[THEME_KEY] ?: 0 }
    val defaultColor: Flow<Int> = dataStore.data.map { it[COLOR_KEY] ?: 0 }
    val sortMode: Flow<Int> = dataStore.data.map { it[SORT_KEY] ?: 0 }
    val viewMode: Flow<Int> = dataStore.data.map { it[VIEW_KEY] ?: 0 }
    val lastBackupAt: Flow<Long> = dataStore.data.map { it[BACKUP_KEY] ?: 0L }

    /** 自动备份目录（SAF tree Uri）。这是设备本地信息，不参与备份文件 */
    val autoBackupUri: Flow<String> = dataStore.data.map { it[AUTO_BACKUP_URI_KEY] ?: "" }
    val lastAutoBackupAt: Flow<Long> = dataStore.data.map { it[AUTO_BACKUP_AT_KEY] ?: 0L }
    val autoBackupStatus: Flow<String> = dataStore.data.map { it[AUTO_BACKUP_STATUS_KEY] ?: "" }

    // ---------------- 单字段写入 ----------------

    suspend fun setThemeMode(v: Int) = edit { it[THEME_KEY] = v }
    suspend fun setDefaultColor(v: Int) = edit { it[COLOR_KEY] = v }
    suspend fun setSortMode(v: Int) = edit { it[SORT_KEY] = v }
    suspend fun setViewMode(v: Int) = edit { it[VIEW_KEY] = v }
    suspend fun setLastBackupAt(v: Long) = edit { it[BACKUP_KEY] = v }

    suspend fun setAccentIndex(v: Int) = edit { it[ACCENT_KEY] = v }
    suspend fun setBackgroundStyle(v: Int) = edit { it[BG_STYLE_KEY] = v }
    suspend fun setBackgroundPath(v: String) = edit { it[BG_PATH_KEY] = v }
    suspend fun setBackgroundDim(v: Int) = edit { it[BG_DIM_KEY] = v }
    suspend fun setFontScale(v: Int) = edit { it[FONT_KEY] = v }
    suspend fun setShowHero(v: Boolean) = edit { it[SHOW_HERO_KEY] = v }
    suspend fun setCollapseCards(v: Boolean) = edit { it[COLLAPSE_CARDS_KEY] = v }
    suspend fun setHideDoneItems(v: Boolean) = edit { it[HIDE_DONE_KEY] = v }
    suspend fun setConfirmDelete(v: Boolean) = edit { it[CONFIRM_DELETE_KEY] = v }
    suspend fun setAutoSave(v: Boolean) = edit { it[AUTO_SAVE_KEY] = v }
    suspend fun setShowWordCount(v: Boolean) = edit { it[SHOW_WORD_COUNT_KEY] = v }
    suspend fun setDefaultMarkdown(v: Boolean) = edit { it[DEFAULT_MARKDOWN_KEY] = v }
    suspend fun setBackupReminderDays(v: Int) = edit { it[BACKUP_REMINDER_KEY] = v }
    suspend fun setReduceMotion(v: Boolean) = edit { it[REDUCE_MOTION_KEY] = v }

    suspend fun setAutoBackupEnabled(v: Boolean) = edit { it[AUTO_BACKUP_ENABLED_KEY] = v }
    suspend fun setAutoBackupKeepCount(v: Int) = edit { it[AUTO_BACKUP_KEEP_KEY] = v }
    suspend fun setAutoBackupOnChange(v: Boolean) = edit { it[AUTO_BACKUP_CHANGE_KEY] = v }
    suspend fun setDefaultReminderChannel(v: Int) = edit { it[DEFAULT_CHANNEL_KEY] = v }
    suspend fun setDefaultRingtoneUri(v: String) = edit { it[DEFAULT_RINGTONE_KEY] = v }
    suspend fun setDefaultSmsNumber(v: String) = edit { it[DEFAULT_SMS_KEY] = v }
    suspend fun setDefaultReminderLeadDays(v: Int) = edit { it[DEFAULT_LEAD_KEY] = v }
    suspend fun setDefaultReminderHour(v: Int) = edit { it[DEFAULT_HOUR_KEY] = v }
    suspend fun setShowLunarDate(v: Boolean) = edit { it[SHOW_LUNAR_KEY] = v }

    suspend fun setAutoBackupUri(v: String) = edit { it[AUTO_BACKUP_URI_KEY] = v }
    suspend fun setLastAutoBackupAt(v: Long) = edit { it[AUTO_BACKUP_AT_KEY] = v }
    suspend fun setAutoBackupStatus(v: String) = edit { it[AUTO_BACKUP_STATUS_KEY] = v }

    /** 批量恢复：导入备份时一次性写回全部偏好，避免中间态 */
    suspend fun applyAppearance(a: AppAppearance) = dataStore.edit { p ->
        p[THEME_KEY] = a.themeMode
        p[COLOR_KEY] = a.defaultColor
        p[SORT_KEY] = a.sortMode
        p[VIEW_KEY] = a.viewMode
        p[ACCENT_KEY] = a.accentIndex
        p[BG_STYLE_KEY] = a.backgroundStyle
        p[BG_PATH_KEY] = a.backgroundPath
        p[BG_DIM_KEY] = a.backgroundDim
        p[FONT_KEY] = a.fontScale
        p[SHOW_HERO_KEY] = a.showHero
        p[COLLAPSE_CARDS_KEY] = a.collapseCards
        p[HIDE_DONE_KEY] = a.hideDoneItems
        p[CONFIRM_DELETE_KEY] = a.confirmDelete
        p[AUTO_SAVE_KEY] = a.autoSave
        p[SHOW_WORD_COUNT_KEY] = a.showWordCount
        p[DEFAULT_MARKDOWN_KEY] = a.defaultMarkdown
        p[BACKUP_REMINDER_KEY] = a.backupReminderDays
        p[REDUCE_MOTION_KEY] = a.reduceMotion
        p[AUTO_BACKUP_ENABLED_KEY] = a.autoBackupEnabled
        p[AUTO_BACKUP_KEEP_KEY] = a.autoBackupKeepCount
        p[AUTO_BACKUP_CHANGE_KEY] = a.autoBackupOnChange
        p[DEFAULT_CHANNEL_KEY] = a.defaultReminderChannel
        p[DEFAULT_RINGTONE_KEY] = a.defaultRingtoneUri
        p[DEFAULT_SMS_KEY] = a.defaultSmsNumber
        p[DEFAULT_LEAD_KEY] = a.defaultReminderLeadDays
        p[DEFAULT_HOUR_KEY] = a.defaultReminderHour
        p[SHOW_LUNAR_KEY] = a.showLunarDate
        // 注意：AUTO_BACKUP_URI_KEY 绝不从备份恢复，旧手机的目录在新设备上没有意义
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }

    private fun Preferences.toAppearance() = AppAppearance(
        themeMode = this[THEME_KEY] ?: 0,
        defaultColor = this[COLOR_KEY] ?: 0,
        sortMode = this[SORT_KEY] ?: 0,
        viewMode = this[VIEW_KEY] ?: 0,
        accentIndex = this[ACCENT_KEY] ?: 0,
        backgroundStyle = this[BG_STYLE_KEY] ?: BackgroundStyle.PAPER,
        backgroundPath = this[BG_PATH_KEY] ?: "",
        backgroundDim = this[BG_DIM_KEY] ?: 28,
        fontScale = this[FONT_KEY] ?: 1,
        showHero = this[SHOW_HERO_KEY] ?: true,
        collapseCards = this[COLLAPSE_CARDS_KEY] ?: true,
        hideDoneItems = this[HIDE_DONE_KEY] ?: false,
        confirmDelete = this[CONFIRM_DELETE_KEY] ?: false,
        autoSave = this[AUTO_SAVE_KEY] ?: false,
        showWordCount = this[SHOW_WORD_COUNT_KEY] ?: true,
        defaultMarkdown = this[DEFAULT_MARKDOWN_KEY] ?: false,
        backupReminderDays = this[BACKUP_REMINDER_KEY] ?: 7,
        reduceMotion = this[REDUCE_MOTION_KEY] ?: false,
        autoBackupEnabled = this[AUTO_BACKUP_ENABLED_KEY] ?: false,
        autoBackupKeepCount = this[AUTO_BACKUP_KEEP_KEY] ?: 5,
        autoBackupOnChange = this[AUTO_BACKUP_CHANGE_KEY] ?: true,
        defaultReminderChannel = this[DEFAULT_CHANNEL_KEY] ?: 0,
        defaultRingtoneUri = this[DEFAULT_RINGTONE_KEY] ?: "",
        defaultSmsNumber = this[DEFAULT_SMS_KEY] ?: "",
        defaultReminderLeadDays = this[DEFAULT_LEAD_KEY] ?: 1,
        defaultReminderHour = this[DEFAULT_HOUR_KEY] ?: 9,
        showLunarDate = this[SHOW_LUNAR_KEY] ?: true
    )

    companion object {
        val THEME_KEY = intPreferencesKey("theme_mode")
        val COLOR_KEY = intPreferencesKey("default_color")
        val SORT_KEY = intPreferencesKey("sort_mode")
        val VIEW_KEY = intPreferencesKey("view_mode")
        val BACKUP_KEY = longPreferencesKey("last_backup_at")

        val ACCENT_KEY = intPreferencesKey("accent_index")
        val BG_STYLE_KEY = intPreferencesKey("background_style")
        val BG_PATH_KEY = stringPreferencesKey("background_path")
        val BG_DIM_KEY = intPreferencesKey("background_dim")
        val FONT_KEY = intPreferencesKey("font_scale")
        val SHOW_HERO_KEY = booleanPreferencesKey("show_hero")
        val COLLAPSE_CARDS_KEY = booleanPreferencesKey("collapse_cards")
        val HIDE_DONE_KEY = booleanPreferencesKey("hide_done_items")
        val CONFIRM_DELETE_KEY = booleanPreferencesKey("confirm_delete")
        val AUTO_SAVE_KEY = booleanPreferencesKey("auto_save")
        val SHOW_WORD_COUNT_KEY = booleanPreferencesKey("show_word_count")
        val DEFAULT_MARKDOWN_KEY = booleanPreferencesKey("default_markdown")
        val BACKUP_REMINDER_KEY = intPreferencesKey("backup_reminder_days")
        val REDUCE_MOTION_KEY = booleanPreferencesKey("reduce_motion")

        val AUTO_BACKUP_ENABLED_KEY = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_KEEP_KEY = intPreferencesKey("auto_backup_keep_count")
        val AUTO_BACKUP_CHANGE_KEY = booleanPreferencesKey("auto_backup_on_change")
        val DEFAULT_CHANNEL_KEY = intPreferencesKey("default_reminder_channel")
        val DEFAULT_RINGTONE_KEY = stringPreferencesKey("default_ringtone_uri")
        val DEFAULT_SMS_KEY = stringPreferencesKey("default_sms_number")
        val DEFAULT_LEAD_KEY = intPreferencesKey("default_reminder_lead_days")
        val DEFAULT_HOUR_KEY = intPreferencesKey("default_reminder_hour")
        val SHOW_LUNAR_KEY = booleanPreferencesKey("show_lunar_date")

        val AUTO_BACKUP_URI_KEY = stringPreferencesKey("auto_backup_uri")
        val AUTO_BACKUP_AT_KEY = longPreferencesKey("auto_backup_at")
        val AUTO_BACKUP_STATUS_KEY = stringPreferencesKey("auto_backup_status")
    }
}
