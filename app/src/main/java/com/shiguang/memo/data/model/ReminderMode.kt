package com.shiguang.memo.data.model

/**
 * 提醒的送达方式。
 *
 * 说明：Android 不允许普通应用在后台静默发送短信（需要成为默认短信应用，
 * 且涉及资费与隐私），因此 SMS 的实现是「到点提醒 → 打开系统短信应用并预填内容」，
 * 由用户自己按下发送键，不自动扣费、不越权。
 */
enum class ReminderChannel(val value: Int, val label: String, val desc: String) {
    NOTIFICATION(0, "通知栏", "到点在通知栏提醒，安静不打扰"),
    ALARM(1, "闹钟响铃", "像闹钟一样全屏响铃，可选铃声"),
    SMS(2, "短信草稿", "到点提醒并预填短信，由你确认发送");

    companion object {
        fun from(value: Int) = entries.firstOrNull { it.value == value } ?: NOTIFICATION
    }
}
