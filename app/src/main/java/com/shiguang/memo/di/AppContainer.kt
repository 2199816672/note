package com.shiguang.memo.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.data.backup.AutoBackupManager
import com.shiguang.memo.data.backup.BackupManager
import com.shiguang.memo.data.local.AppDatabase
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.data.settings.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private val Context.dataStore by preferencesDataStore(name = "memo_settings")

/**
 * 轻量级依赖容器（未引入 Hilt，减少编译复杂度）。
 * 在 [MemorandaApp] 中创建，供各 ViewModel 工厂使用。
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(appContext)
    }

    val userSettings: UserSettings by lazy {
        UserSettings(context.dataStore)
    }

    val noteRepository: NoteRepository by lazy {
        NoteRepository(database.noteDao(), userSettings)
    }

    /** 数据迁移：导出 / 导入备份文件 */
    val backupManager: BackupManager by lazy {
        BackupManager(appContext, database.noteDao(), userSettings)
    }

    /** 自动备份：进入 / 退出 / 数据变更后静默写一份到用户选的文件夹 */
    val autoBackup: AutoBackupManager by lazy {
        val scope = (context as? MemorandaApp)?.appScope
            ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)
        AutoBackupManager(appContext, backupManager, userSettings, scope)
    }
}
