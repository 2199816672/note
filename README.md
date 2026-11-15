# 拾光备忘录 (Memoranda)

一个基于 **Jetpack Compose + Material 3** 的现代化 Android 备忘录应用，美观、功能全面、注重用户体验。

> 当前版本 **v1.1.0**（versionCode 2，minSdk 26 / targetSdk 34）。设计预览：`preview/index.html`（浏览器直接打开即可查看高保真交互原型）。

---

## ✨ 功能一览

| 类别 | 功能 |
| --- | --- |
| 笔记 | 文本笔记、清单 / 待办（带勾选进度）、复制与分享为文字 |
| 组织 | 8 色配色、**自定义分类**（新增 / 改名 / 删除 / 一次勾选多条笔记归入分类）、置顶、归档、全文搜索与多维筛选 |
| 主题 | 跟随系统 / 浅色 / 深色、5 套强调色、4 种背景（含自定义照片）、全局字号缩放 |
| 提醒 | 笔记级闹钟，每天 / 每周 / 每年重复；**按所选目标日期**设置「当天 / 提前 1~3 天」提醒；开机自动重排；通知 / 闹钟 / 短信三种送达 |
| 时光 | 倒数日、纪念日（**公历 / 农历**都能记，农历生日每年自动换算成公历日期，提醒重排同样按农历） |
| 富媒体 | Markdown 实时渲染预览、图片附件（本地 URI 持久化） |
| 数据 | 单文件 JSON 备份（schemaVersion 4，兼容 v1~v3）、附件 Base64 内嵌、自动备份与保留份数、合并 / 覆盖导入、分享导出 |
| 桌面 | Glance 小组件，展示最近笔记并一键打开 App |
| 设置 | 8 个分组快捷入口（一个标签直达一个分组，不再重复跳转）、默认提前天数 / 默认提醒时间 / 农历显示 / 动效 / 自动保存等偏好 |

所有数据**仅保存在本机**，无账号、无服务端、无联网上传。

---

## 🧱 技术栈

- **Kotlin + Jetpack Compose**（Compose Compiler 1.5.10 / Kotlin 1.9.22）
- **Material 3**（动态配色、深浅色、`Scaffold` / 底部导航）
- **Room**（本地数据库，v3 显式迁移 `@Relation` 联表查询，不使用破坏性迁移）
- **Navigation Compose**（底部导航 + 编辑器路由）
- **DataStore**（外观 / 习惯偏好，聚合 Flow + 细粒度单字段订阅）
- **Glance**（AppWidget 小组件）
- **Coil**（图片加载）、**commonmark**（自研轻量 Markdown 渲染）
- **java.time**（1900–2100 农历换算与闰月处理，纯 Kotlin、零第三方依赖）
- **AlarmManager**（单次精确闹钟 + 到点重排下一次）
- **JUnit 4** 本地单测：备份编解码 / 农历 / 提醒周期 / 筛选排序 / 日期换算等纯逻辑

---

## 📂 目录结构

```
app/src/main/java/com/shiguang/memo/
├── MemorandaApp.kt            # Application：初始化数据库/仓库/通知渠道
├── MainActivity.kt            # 入口 Activity
├── di/AppContainer.kt         # 轻量依赖容器
├── data/
│   ├── local/                 # Room：实体、DAO、数据库 + MIGRATION_1_2 / 2_3
│   ├── model/                 # 笔记类型 / 重复方式 / 提醒方式枚举
│   ├── settings/              # AppAppearance + UserSettings
│   ├── backup/                # 版本化 JSON 备份、自动备份、偏好映射
│   ├── time/LunarCalendar.kt  # 公历↔农历（含闰月）
│   └── repository/            # NoteRepository + 搜索转义
├── ui/
│   ├── theme/                 # Color / Theme / 背景与色板
│   ├── navigation/AppNav.kt   # 导航与底部导航
│   ├── notes/                 # 笔记列表 + 编辑器 + 卡片 + 日期时间选择器
│   ├── reminders/             # 提醒页
│   ├── time/                  # 时光（倒数/纪念日/农历生日）
│   ├── me/                    # 我的（8 个设置分组 + 分类管理）
│   ├── markdown/              # 轻量 Markdown 渲染
│   └── util/                  # Format.kt / LunarTargets.kt
├── reminder/                  # AlarmManager 调度、广播接收、开机重排、农历周期计算
└── widget/                    # Glance 桌面小组件
```

根目录 `build-apk.ps1` 为打包脚本，`dist/` 存放构建产物（已在 `.gitignore` 中忽略）。

---

## ▶️ 如何在 Android Studio 运行

1. 用 **Android Studio (Hedgehog 或更新版本)** 打开 `Memoranda/` 目录并同步依赖。
2. 准备一台 **Android 8.0（API 26）及以上** 的设备或模拟器。
3. 点击 ▶ Run（Shift+F10）。首次启动会创建默认分类（工作 / 生活 / 灵感 / 旅行）。

命令行（需 JDK 17+、Android SDK 34）：

```bash
# 全量单元测试
./gradlew :app:testDebugUnitTest

# 一键打包：自动跑测试 + 构建 + 归档到 dist/ + 清理旧包
powershell -ExecutionPolicy Bypass -File .\build-apk.ps1
# 可选开关：-KeepOld（保留旧包） / -SkipTests / -Release（未签名 release）
```

> 首次 Sync 需要联网下载依赖，仓库已配置腾讯云镜像。

---

## 🔐 权限说明

- **通知**（Android 13+）：设置提醒时按需申请，用于弹出提醒通知。
- **精确闹钟**（`SCHEDULE_EXACT_ALARM`）：用于准时提醒；权限被关闭时自动降级。
- **开机完成**（`RECEIVE_BOOT_COMPLETED`）：重启后重新调度提醒。
- **存储**：通过 SAF（`CreateDocument` / `OpenDocument`）读写备份，无需存储权限。

---

## 🗺️ 后续可扩展方向

- 笔记加密 / 指纹锁
- 云端同步（Room + 远程数据源）
- 导出为 PDF / 图片分享
- 小部件交互（直接在桌面完成勾选）
- 手写 / 涂鸦笔记
