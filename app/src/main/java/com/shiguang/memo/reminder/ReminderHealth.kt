package com.shiguang.memo.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shiguang.memo.MainActivity
import com.shiguang.memo.MemorandaApp
import com.shiguang.memo.R
import com.shiguang.memo.ui.navigation.Routes

/** 一项自检结果的严重程度：CRITICAL 会直接导致「完全收不到提醒」 */
enum class CheckSeverity { CRITICAL, RECOMMEND, INFO }

data class PermissionCheck(
    val key: String,
    val title: String,
    val detail: String,
    val ok: Boolean,
    val severity: CheckSeverity,
    val fixLabel: String,
    val fix: Intent? = null
)

/**
 * 提醒能否送达的「唯一真源」。
 *
 * Android 13/14 之后，闹钟登记成功 ≠ 用户能收到：`POST_NOTIFICATIONS` 没给、
 * 通知渠道被关、精确闹钟权限被撤、电池优化没加白名单，都会让 `notify()` 被静默丢弃
 * 或让闹钟在息屏时被系统推迟。所有入口（编辑器保存、我的页横幅、自检页、接收器兜底）
 * 都读这里，避免各写一套判断。
 */
object ReminderHealth {

    const val KEY_NOTIFICATIONS = "notifications"
    const val KEY_CHANNEL = "channel"
    const val KEY_EXACT_ALARM = "exact_alarm"
    const val KEY_FULL_SCREEN = "full_screen"
    const val KEY_BATTERY = "battery"
    const val KEY_AUTOSTART = "autostart"

    private const val TEST_NOTIFICATION_ID = 0x51A101

    private fun packageUri(context: Context) = Uri.parse("package:${context.packageName}")

    private fun notificationSettings(context: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun exactAlarmSettings(context: Context) =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(packageUri(context))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun batterySettings(context: Context) =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(packageUri(context))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @Suppress("DEPRECATION")
    private fun fullScreenSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData(packageUri(context))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else notificationSettings(context)

    /** 通知是否真的能被系统显示出来（权限 + 总开关） */
    fun canPostNotifications(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
        } else true
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExact(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        } else true

    fun canUseFullScreen(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
        } else true

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true

    private fun channelBlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val normal = manager.getNotificationChannel(MemorandaApp.CHANNEL_ID)
        val alarm = manager.getNotificationChannel(MemorandaApp.CHANNEL_ALARM_ID)
        // 渠道还没创建（首次启动竞态）不算被关；被用户手动关掉时 importance == NONE
        return (normal != null && normal.importance == NotificationManager.IMPORTANCE_NONE) ||
                (alarm != null && alarm.importance == NotificationManager.IMPORTANCE_NONE)
    }

    /** 每次调用都实时读系统状态，从系统设置页返回后重新调用即可刷新 */
    fun checks(context: Context): List<PermissionCheck> {
        val list = mutableListOf<PermissionCheck>()

        list += PermissionCheck(
            key = KEY_NOTIFICATIONS,
            title = "通知权限",
            detail = "Android 13 以上没给这个权限时，系统会静默丢弃全部提醒通知；" +
                    "闹钟的响铃页也是挂在这条通知上的，所以「通知和闹钟都没反应」通常就是它没开。",
            ok = canPostNotifications(context),
            severity = CheckSeverity.CRITICAL,
            fixLabel = "去开启",
            fix = notificationSettings(context)
        )

        list += PermissionCheck(
            key = KEY_CHANNEL,
            title = "提醒通知渠道",
            detail = "「拾光提醒 / 闹钟提醒」两个渠道如果被手动关成「无声 / 不显示」，" +
                    "提醒依然不会弹出来，只会在通知栏里留一个不显眼的记录。",
            ok = !channelBlocked(context),
            severity = CheckSeverity.CRITICAL,
            fixLabel = "去检查",
            fix = notificationSettings(context)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list += PermissionCheck(
                key = KEY_EXACT_ALARM,
                title = "精确闹钟（闹钟和提醒）",
                detail = "关掉时只能登记「不精确」闹钟，息屏 / 省电模式下可能被推迟几十分钟甚至被跳过。" +
                        "开启后本 App 使用系统级 setAlarmClock，即使 App 被关闭也会准时唤醒设备。",
                ok = canScheduleExact(context),
                severity = CheckSeverity.CRITICAL,
                fixLabel = "去开启",
                fix = exactAlarmSettings(context)
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            list += PermissionCheck(
                key = KEY_FULL_SCREEN,
                title = "全屏通知（闹钟响铃页）",
                detail = "Android 14 起默认不给非闹钟类应用全屏通知。关着的时候闹钟只会显示成一条横幅，" +
                        "不会自动弹出响铃页；点一下横幅仍可打开响铃页。",
                ok = canUseFullScreen(context),
                severity = CheckSeverity.RECOMMEND,
                fixLabel = "去开启",
                fix = fullScreenSettings(context)
            )
        }

        list += PermissionCheck(
            key = KEY_BATTERY,
            title = "电池优化白名单",
            detail = "没加白名单时，手机在锁屏、清理后台或省电模式下会冻结进程并清除已登记的闹钟，" +
                    "这正是「App 关掉就收不到」最常见的原因。",
            ok = isIgnoringBatteryOptimizations(context),
            severity = CheckSeverity.CRITICAL,
            fixLabel = "去允许",
            fix = batterySettings(context)
        )

        val brand = OemGuide.brandOf(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())
        list += PermissionCheck(
            key = KEY_AUTOSTART,
            title = "自启动与后台运行（${OemGuide.brandLabel(brand)}）",
            detail = "这一项系统不提供检测接口，需要你按手机品牌手动确认一次。" +
                    "小米 / 华为 / OPPO / vivo 等 ROM 默认会禁止自启动和关联启动，不加白名单后台闹钟会被清掉。",
            ok = true,
            severity = CheckSeverity.INFO,
            fixLabel = "去检查",
            fix = OemGuide.autostartIntents(context.packageName, brand).firstOrNull()
        )

        return list
    }

    /** 纯逻辑：从一组自检结果里挑出会直接导致「收不到提醒」的项，方便单测 */
    fun blockingOf(items: List<PermissionCheck>): List<PermissionCheck> =
        items.filter { it.severity == CheckSeverity.CRITICAL && !it.ok }

    /** 会直接导致「收不到提醒」的项 */
    fun blocking(context: Context): List<PermissionCheck> = blockingOf(checks(context))

    fun hasBlockingIssues(context: Context): Boolean = blocking(context).isNotEmpty()

    fun readyCount(context: Context): Pair<Int, Int> {
        val all = checks(context).filter { it.severity != CheckSeverity.INFO }
        return all.count { it.ok } to all.size
    }

    /**
     * 打开对应系统设置页。厂商自启动页有一串候选，某个 ROM 上没有对应 Activity 时
     * 自动降级到下一个，最后兜底到「应用详情」，绝不因为 ActivityNotFoundException 崩溃。
     */
    fun openFix(context: Context, check: PermissionCheck): Boolean {
        val candidates = when (check.key) {
            KEY_AUTOSTART -> OemGuide.autostartIntents(
                context.packageName,
                OemGuide.brandOf(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())
            )
            // 有些 ROM 没有直接请求的对话框，退回「电池优化列表」
            KEY_BATTERY -> listOfNotNull(check.fix) + listOf(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            // 部分设备没有「管理全屏通知」页，退回应用通知设置
            KEY_FULL_SCREEN -> listOfNotNull(check.fix) + listOf(notificationSettings(context))
            else -> listOfNotNull(check.fix)
        }
        for (candidate in candidates) {
            val ok = runCatching {
                context.startActivity(candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(packageUri(context))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    /** 立即发一条测试通知，用来验证「通知权限 + 渠道」这一半链路 */
    @SuppressLint("MissingPermission") // 下面已在同一方法内显式校验 POST_NOTIFICATIONS 与通知总开关
    fun postTestNotification(context: Context): Boolean {
        // 权限检查必须内联在这里：lint 无法跨方法推断，而且 notify() 在权限缺失时
        // 是「静默丢弃」而不是抛异常，运行时也必须自己先挡一道。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // 点测试通知直接回到自检页，方便用户接着看哪项没过
            putExtra(MainActivity.EXTRA_OPEN_SCREEN, Routes.CHECK)
        }
        val pi = PendingIntent.getActivity(
            context, TEST_NOTIFICATION_ID, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MemorandaApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("拾光 · 测试通知")
            .setContentText("看到这条，说明通知权限和提醒渠道都正常 ✓")
            .setStyle(NotificationCompat.BigTextStyle().bigText("看到这条，说明通知权限和提醒渠道都正常 ✓ 再试试「10 秒后测试闹钟」，把 App 退到后台或锁屏，验证关掉 App 也能送达。"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    /** 走和真实提醒完全相同的 AlarmManager → 广播 → 通知链路 */
    fun scheduleTestAlarm(context: Context, mode: Int, delaySeconds: Long = 10L) {
        val at = System.currentTimeMillis() + delaySeconds * 1000L
        ReminderScheduler.scheduleTest(context, at, mode, delaySeconds)
    }
}
