package com.shiguang.memo.reminder

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * 国内厂商 ROM 会额外清理后台应用与闹钟。这部分无法用系统 API 精确检测，
 * 只能按品牌给出「自启动 / 后台运行 / 电池白名单」的人工检查步骤与设置入口。
 *
 * 纯字符串与 Intent 构造逻辑放在这里，方便 JVM 单测覆盖品牌识别与文案。
 */
enum class OemBrand { XIAOMI, HUAWEI, OPPO, VIVO, SAMSUNG, ONEPLUS, GENERIC }

object OemGuide {

    fun brandOf(manufacturer: String, brand: String = ""): OemBrand {
        val s = "$manufacturer $brand".lowercase()
        return when {
            s.contains("oneplus") -> OemBrand.ONEPLUS
            s.contains("xiaomi") || s.contains("redmi") || s.contains("poco") ||
                    s.contains("miui") || s.contains("hyperos") -> OemBrand.XIAOMI

            s.contains("huawei") || s.contains("honor") || s.contains("emui") ||
                    s.contains("harmony") -> OemBrand.HUAWEI

            s.contains("oppo") || s.contains("realme") || s.contains("coloros") -> OemBrand.OPPO
            s.contains("vivo") || s.contains("iqoo") -> OemBrand.VIVO
            s.contains("samsung") -> OemBrand.SAMSUNG
            else -> OemBrand.GENERIC
        }
    }

    fun brandLabel(brand: OemBrand): String = when (brand) {
        OemBrand.XIAOMI -> "小米 / Redmi / POCO"
        OemBrand.HUAWEI -> "华为 / 荣耀"
        OemBrand.OPPO -> "OPPO / realme"
        OemBrand.VIVO -> "vivo / iQOO"
        OemBrand.SAMSUNG -> "三星"
        OemBrand.ONEPLUS -> "一加"
        OemBrand.GENERIC -> "本机"
    }

    /** 厂商专属的自启动 / 后台设置步骤，按「影响程度」排序 */
    fun steps(brand: OemBrand): List<String> {
        val common = listOf(
            "把「拾光备忘录」加入电池优化白名单（不受限制 / 不优化）",
            "在系统「应用详情 → 通知」里确认允许通知、允许锁屏通知与横幅",
            "不要点「强行停止」；被强行停止后系统不会再派发开机广播，必须重新从桌面打开一次"
        )
        val specific = when (brand) {
            OemBrand.XIAOMI -> listOf(
                "设置 → 应用设置 → 授权管理 → 自启动管理：允许拾光备忘录自启动",
                "设置 → 应用设置 → 应用管理 → 拾光备忘录 → 省电策略：选择「无限制」",
                "最近任务里把拾光备忘录下拉加锁，避免一键清理时清掉"
            )

            OemBrand.HUAWEI -> listOf(
                "设置 → 应用和服务 → 应用启动管理 → 拾光备忘录：改为「手动管理」，并打开允许自启动 / 关联启动 / 后台活动",
                "设置 → 电池 → 更多电池设置：关闭睡眠待机优化对拾光备忘录的限制",
                "手机管家 → 应用启动管理 → 保持三项开关开启"
            )

            OemBrand.OPPO -> listOf(
                "设置 → 应用管理 → 自启动：允许拾光备忘录",
                "设置 → 电池 → 更多设置 → 允许后台运行 / 允许后台高耗电：开启",
                "最近任务中把应用卡片下拉加锁"
            )

            OemBrand.VIVO -> listOf(
                "设置 → 应用与权限 → 权限管理 → 自启动：允许拾光备忘录",
                "i管家 → 应用管理 → 权限管理 → 后台高耗电：允许",
                "设置 → 电池 → 后台高耗电：把拾光备忘录加进去"
            )

            OemBrand.SAMSUNG -> listOf(
                "设置 → 应用程序 → 拾光备忘录 → 电池：选择「不受限制」",
                "设置 → 电池和设备维护 → 后台使用限制：不要放进「休眠应用程序」/「深度休眠」",
                "设置 → 应用程序 → 拾光备忘录 → 权限：允许通知"
            )

            OemBrand.ONEPLUS -> listOf(
                "设置 → 应用管理 → 拾光备忘录 → 电池使用情况：允许后台活动",
                "设置 → 电池 → 电池优化 → 拾光备忘录：不优化",
                "最近任务中锁定应用卡片"
            )

            OemBrand.GENERIC -> listOf(
                "设置 → 应用 → 拾光备忘录 → 电池：选择「不受限制 / 不优化」",
                "检查手机自带的「自启动 / 后台清理 / 省电管家」白名单",
                "把拾光备忘录从「受保护的后台清理列表」里排除，或加入白名单"
            )
        }
        return specific + common
    }

    /** 尝试直达厂商的自启动设置页；失败时由调用方降级到应用详情 / 电池设置列表 */
    fun autostartIntents(packageName: String, brand: OemBrand): List<Intent> {
        fun intent(pkg: String, cls: String) = Intent().apply {
            component = ComponentName(pkg, cls)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("packageName", packageName)
            putExtra("package", packageName)
        }

        val candidates = when (brand) {
            OemBrand.XIAOMI -> listOf(
                intent("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                intent("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")
            )

            OemBrand.HUAWEI -> listOf(
                intent("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                intent("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")
            )

            OemBrand.OPPO -> listOf(
                intent("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                intent("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")
            )

            OemBrand.VIVO -> listOf(
                intent("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                intent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")
            )

            OemBrand.SAMSUNG -> listOf(
                intent("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")
            )

            OemBrand.ONEPLUS -> listOf(
                intent("com.oneplus.security", "com.oneplus.security.OptFeatureActivity")
            )

            OemBrand.GENERIC -> emptyList()
        }
        return candidates + listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
