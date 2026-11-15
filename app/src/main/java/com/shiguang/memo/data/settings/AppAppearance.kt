package com.shiguang.memo.data.settings

/**
 * 全 App 的「外观 + 使用习惯」偏好快照。
 *
 * 集中成一个不可变数据类，好处是：主题、设置页、备份文件都读写同一份契约，
 * 新增设置时只要在这里加一个字段，不会出现「界面能改、备份却漏掉」的情况。
 */
data class AppAppearance(
    /** 0 跟随系统，1 浅色，2 深色 */
    val themeMode: Int = 0,
    /** 新建笔记默认配色索引 */
    val defaultColor: Int = 0,
    /** 0 按更新时间，1 按创建时间，2 按标题 */
    val sortMode: Int = 0,
    /** 0 舒适列表，1 双列网格 */
    val viewMode: Int = 0,

    // ---- 主题与背景 ----
    /** AccentPalette 索引：青绿 / 珊瑚 / 晴蓝 / 丁香 / 暖橙 */
    val accentIndex: Int = 0,
    /** 见 [BackgroundStyle] */
    val backgroundStyle: Int = BackgroundStyle.PAPER,
    /** 自定义背景图在应用私有目录里的绝对路径，空表示没有 */
    val backgroundPath: String = "",
    /** 背景图上的遮罩浓度 0..70（百分比） */
    val backgroundDim: Int = 28,
    /** 0 小、1 标准、2 大、3 超大 */
    val fontScale: Int = 1,

    // ---- 使用习惯 ----
    /** 首页显示问候 Hero 卡片 */
    val showHero: Boolean = true,
    /** 笔记卡片长内容默认折叠，点「展开」看全文 */
    val collapseCards: Boolean = true,
    /** 清单预览隐藏已完成项 */
    val hideDoneItems: Boolean = false,
    /** 删除笔记前二次确认 */
    val confirmDelete: Boolean = false,
    /** 离开编辑器时自动保存改动（关闭则弹保存/丢弃/继续编辑） */
    val autoSave: Boolean = false,
    /** 编辑器显示字数统计 */
    val showWordCount: Boolean = true,
    /** 新建笔记默认开启 Markdown */
    val defaultMarkdown: Boolean = false,
    /** 超过多少天未备份给出提醒，0 表示关闭 */
    val backupReminderDays: Int = 7,
    /** 减少动效（展开/收起不再做动画） */
    val reduceMotion: Boolean = false,

    // ---- 自动备份 ----
    /** 是否开启自动备份。备份目录 Uri 属于设备本地信息，不写进备份文件 */
    val autoBackupEnabled: Boolean = false,
    /** 自动备份保留最近几份，超出会删掉最旧的 */
    val autoBackupKeepCount: Int = 5,
    /** 笔记内容变化后也自动备份一次（合并去重，不会疯狂写文件） */
    val autoBackupOnChange: Boolean = true,

    // ---- 提醒默认值 ----
    /** [com.shiguang.memo.data.model.ReminderChannel] 的序号 */
    val defaultReminderChannel: Int = 0,
    /** 默认铃声 content:// Uri，空表示系统默认 */
    val defaultRingtoneUri: String = "",
    /** 默认短信收件人，可空 */
    val defaultSmsNumber: String = "",

    // ---- v1.1 新增 ----
    /** 有目标日期的笔记，提醒默认提前几天：0 当天 / 1 / 2 / 3 / 7 */
    val defaultReminderLeadDays: Int = 1,
    /** 快捷提醒的默认小时（0..23），9 = 早上 9 点 */
    val defaultReminderHour: Int = 9,
    /** 时光页与卡片附带显示农历日期 */
    val showLunarDate: Boolean = true
) {
    val hasPhoto: Boolean
        get() = backgroundStyle == BackgroundStyle.PHOTO && backgroundPath.isNotBlank()

    /** 通过 Density.fontScale 缩放所有 sp 字号，一处生效全局生效 */
    val fontScaleFactor: Float
        get() = when (fontScale) {
            0 -> 0.90f
            2 -> 1.12f
            3 -> 1.25f
            else -> 1f
        }
}

object BackgroundStyle {
    const val PAPER = 0      // 奶油纸
    const val GRADIENT = 1   // 柔和渐变
    const val DOTS = 2       // 点阵纸
    const val PHOTO = 3      // 自定义照片
}
