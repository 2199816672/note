# 拾光备忘录 (Memoranda)

一个基于 **Jetpack Compose + Material 3** 的现代化 Android 备忘录应用，美观、功能全面、注重用户体验。

> 当前版本 **v1.1.1**（versionCode 3，minSdk 26 / targetSdk 34）。设计预览：`preview/index.html`（19 屏高保真交互原型，底部导航与所有入口可点击跳转，含提醒自检与使用指南）。

## 🆕 v1.1.1 更新：让提醒真的能送达

这一版专门解决「通知不弹、闹钟没反应、App 关掉就收不到」：

- **系统级闹钟**：改用 `setAlarmClock()`，免 Doze、息屏唤醒，厂商 ROM 认作闹钟；权限被拒时逐级降级且不崩。
- **全场景重排**：开机 / 应用更新 / 时间与时区变化 / 精确闹钟权限变化，用 `BootReceiver.goAsync()` + Application 级协程全量重登记；`MainActivity.onResume()` 从系统设置返回也会按最新权限重排。
- **送达兜底**：`ReminderReceiver` 持 15s `WAKE_LOCK`，通知发不出去时尽力直接拉起响铃页；通知渠道补提示音与震动，补齐全屏通知权限引导。
- **提醒权限自检页**：通知权限 / 通知渠道 / 精确闹钟 / 全屏通知 / 电池优化白名单 / 厂商自启动逐项检测与一键开启，附「立即测试通知」「10 秒后测试闹钟」「重新登记全部提醒」。
- **上手更顺**：首次启动权限向导、3 分钟使用指南、保存提醒前的阻塞权限提示；「我的」页统计卡 / 问候卡 / 常用入口 / 关于区全部改成真实跳转。
- **正式 release 签名链路**：`setup-signing.ps1` 生成 PKCS12 密钥库，凭据本地保存且不入库；`build-apk.ps1 -Release` 产出正式签名包。

> **发布包只有正式签名版**：`Memoranda-v1.1.1-release-*.apk`，不再提供 debug 包。
> 此前 v1.1.0 / v1.1.1 的 debug 附件使用 Android debug 证书，与正式版**签名不同，无法直接覆盖安装**。
> 已装过 debug 版的用户需要做一次迁移：**设置 → 数据迁移 → 导出备份 → 卸载旧版 → 安装正式版 → 导入备份**。
> 这是一次性代价；此后所有版本都用同一把正式密钥，可以直接覆盖升级。
> 另外 `debug` 构建类型在有 `keystore.properties` 时也会复用这把密钥，Android Studio 直接 ▶ Run 不会再与正式包冲突。

---

## ✨ 功能一览

| 类别 | 功能 |
| --- | --- |
| 笔记 | 文本笔记、清单 / 待办（带勾选进度）、复制与分享为文字 |
| 组织 | 8 色配色、**自定义分类**（新增 / 改名 / 删除 / 一次勾选多条笔记归入分类）、置顶、归档、全文搜索与多维筛选 |
| 主题 | 跟随系统 / 浅色 / 深色、5 套强调色、4 种背景（含自定义照片）、全局字号缩放 |
| 提醒 | 系统级 `setAlarmClock` 闹钟（息屏 / Doze / **App 已关闭**都会唤醒设备），每天 / 每周 / 每年重复；**按所选目标日期**设置「当天 / 提前 1~3 天」；开机、时间与时区变化、权限变化后自动全量重排；通知 / 闹钟 / 短信三种送达 |
| 可靠性 | **提醒自检中心**：通知权限、通知渠道、精确闹钟、全屏通知、电池优化白名单、厂商自启动逐项检测并一键开启；「立即测试通知」「10 秒后测试闹钟」「重新登记全部提醒」端到端验证 |
| 上手 | 首次启动权限向导、**3 分钟使用指南**、收不到提醒的厂商排障步骤；「我的」页统计卡 / 问候卡 / 常用入口 / 关于区全部可点击跳转 |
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
- **AlarmManager**（`setAlarmClock` 系统级闹钟 + 到点重排下一次，权限被拒时逐级降级）
- **JUnit 4** 本地单测：备份编解码 / 农历 / 提醒周期 / 筛选排序 / 日期换算 / 权限自检与厂商识别等纯逻辑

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
│   ├── me/                    # 我的（8 个设置分组 + 分类管理 + 提醒自检屏）
│   ├── guide/GuideScreen.kt   # 3 分钟使用指南与常见疑问
│   ├── markdown/              # 轻量 Markdown 渲染
│   └── util/                  # Format.kt / LunarTargets.kt
├── reminder/                  # 闹钟调度、广播接收、开机重排、农历周期、权限自检与厂商引导
└── widget/                    # Glance 桌面小组件
```

根目录 `build-apk.ps1` 为打包脚本（默认产出正式签名 release 包），`dist/` 存放构建产物（已在 `.gitignore` 中忽略）。
`setup-signing.ps1` / `keystore.properties.example` 用于配置正式 release 签名，见下方章节。

---

## ▶️ 如何在 Android Studio 运行

1. 用 **Android Studio (Hedgehog 或更新版本)** 打开 `Memoranda/` 目录并同步依赖。
2. 准备一台 **Android 8.0（API 26）及以上** 的设备或模拟器。
3. 点击 ▶ Run（Shift+F10）。首次启动会创建默认分类（工作 / 生活 / 灵感 / 旅行），并弹出权限向导。
4. **装好后先去「我的 → 提醒权限自检」把红色项全部开启，再做一次 10 秒测试闹钟**，否则系统可能静默吞掉提醒。详见下方「首次使用必读」。

命令行（需 JDK 17+、Android SDK 34）：

```bash
# 全量单元测试（133 个）
./gradlew :app:testDebugUnitTest

# 只验证 release 签名配置是否正确（不产出 APK）
./gradlew :app:validateSigningRelease

# 默认就是正式签名包：自动跑测试 + 构建 + 归档到 dist/ + 清理旧包
powershell -ExecutionPolicy Bypass -File .\build-apk.ps1

# 仅供本地开发调试的 debug 包（不发布）
powershell -ExecutionPolicy Bypass -File .\build-apk.ps1 -DevBuild -SkipTests

# 可选开关：-KeepOld（保留旧包） / -SkipTests / -Release（兼容旧命令，等价于默认）
```

> 首次 Sync 需要联网下载依赖，仓库已配置腾讯云镜像。

---

## 🔑 Release 签名（正式包）

发布包**一律使用正式 release 密钥**。本地存在 `keystore.properties` 时，`debug` 构建类型也复用同一把密钥——Android Studio 直接 ▶ Run 装的开发包与正式包签名一致，可互相覆盖，不会再出现「签名冲突 / 应用未安装」。首次只需运行一次：

```powershell
powershell -ExecutionPolicy Bypass -File .\setup-signing.ps1
```

脚本会生成两个**仅本地保留**的文件：

| 文件 | 作用 |
| --- | --- |
| `signing/memoranda-release.p12` | PKCS12 密钥库，RSA 2048，有效期 10000 天 |
| `keystore.properties` | 库路径、库密码、别名、密钥密码 |

两者都已写进 `.gitignore`，**绝不能提交到仓库**。密码由脚本随机生成并保存在 `keystore.properties`；请把 `.p12` 和该文件一起备份到安全位置——一旦丢失，就再也无法用同一把密钥给已安装用户推送升级（只能卸载重装）。

`app/build.gradle.kts` 会检测 `keystore.properties`：**存在且密钥库文件有效**时，`release` 构建类型自动挂上 `signingConfig`；不存在时配置阶段不报错，只是产出未签名 APK，`build-apk.ps1 -Release` 会明确警告。想换成自己的密钥，按 `keystore.properties.example` 改四个字段即可，不必动构建脚本。

> PKCS12 密钥库的库密码与密钥密码必须一致（keytool 会忽略单独的 `-keypass`），脚本已按此生成；自己生成密钥时同样注意这一点。

常用校验：

```bash
./gradlew :app:validateSigningRelease          # 只校验签名配置，不打包
apksigner verify --print-certs <apk路径>       # 打包后核对签名与证书
```

`setup-signing.ps1 -Force` 会重新生成密钥，**之后所有已安装用户都无法覆盖升级，只能备份 → 卸载 → 重装**。正式版发布之后千万不要重建密钥；`.p12` 与 `keystore.properties` 务必异地备份。

---

## 🔔 首次使用必读：让提醒真的能送达

提醒**不依赖 App 常驻后台**：保存提醒时把一个系统级闹钟（`setAlarmClock`）交给 Android，到点由系统唤醒设备并派发广播，即使 App 进程不存在也能收到。但下面这些系统开关会静默拦下它，装好 App 请先走一遍「**我的 → 提醒权限自检**」：

| 自检项 | 不开会怎样 | 一键去哪开 |
| --- | --- | --- |
| 通知权限 / 通知渠道 | Android 13+ 没给 `POST_NOTIFICATIONS` 时 `notify()` 被**静默丢弃**，通知和闹钟都没反应 | 运行时授权 / 应用通知设置 |
| 精确闹钟 | 只能登记不精确闹钟，息屏 / 省电模式下可能被推迟很久甚至跳过 | 设置 → 特殊应用权限 → 闹钟和提醒 |
| 全屏通知（Android 14+） | 闹钟只显示成横幅，不会自动弹出响铃页（点横幅仍可打开） | 设置 → 通知 → 全屏通知 |
| 电池优化白名单 | 锁屏 / 清理后台时冻结进程并清除闹钟，是「App 关掉就收不到」最常见原因 | 忽略电池优化 |
| 厂商自启动 / 后台运行 | 小米、华为、OPPO、vivo 等 ROM 默认禁止自启动、关联启动与后台高耗电 | 按品牌给出逐步说明与直达入口 |

自检页提供「立即测试通知」「10 秒后测试提醒」「10 秒后测试闹钟响铃」，点完按 Home 键或锁屏等 10 秒即可验证；还有「重新登记全部提醒」。保存带提醒的笔记时若发现阻塞项，会先弹对话框逐项引导，不会等用户回来才发现收不到。

再强调一次：**不要在系统设置里点「强行停止」**。被强行停止后应用进入 stopped 状态，连开机广播都不会再派发，必须重新从桌面打开一次 App。

实现要点：`BootReceiver` 用 `goAsync()` + Application 级协程处理开机 / 应用更新 / 时间与时区变化 / 精确闹钟权限变化；`MainActivity.onResume()` 从系统设置返回时按最新权限重新登记；`ReminderReceiver` 短暂持有 `WAKE_LOCK` 保证通知发布与响铃页拉起，并在通知发不出去时尽力直接拉起响铃页；普通与闹钟通知渠道都配了提示音与震动。

## 🔐 权限说明

- **通知**（`POST_NOTIFICATIONS`，Android 13+）：首次启动向导与设置提醒时按需申请。
- **精确闹钟**（`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`）：系统级闹钟必需，被关时逐级降级并提示。
- **全屏通知**（`USE_FULL_SCREEN_INTENT`）：Android 14+ 需用户手动允许，自检页有直达入口。
- **电池优化**（`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）：自检页一键请求白名单。
- **开机完成**（`RECEIVE_BOOT_COMPLETED`）：重启 / 更新 / 时间与时区变化后重新调度提醒。
- **唤醒锁**（`WAKE_LOCK`）：到点后短暂持锁，避免 CPU 在通知发布前重新休眠。
- **存储**：通过 SAF（`CreateDocument` / `OpenDocument`）读写备份，无需存储权限。

---

## 🗺️ 后续可扩展方向

- 笔记加密 / 指纹锁
- 云端同步（Room + 远程数据源）
- 导出为 PDF / 图片分享
- 小部件交互（直接在桌面完成勾选）
- 手写 / 涂鸦笔记
