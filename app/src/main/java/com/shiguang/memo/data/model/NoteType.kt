package com.shiguang.memo.data.model

/** 笔记类型 */
enum class NoteType(val value: Int) {
    TEXT(0),          // 文本笔记
    CHECKLIST(1),     // 清单 / 待办
    COUNTDOWN(2),     // 倒数日
    ANNIVERSARY(3);   // 纪念日

    companion object {
        fun from(value: Int) = entries.firstOrNull { it.value == value } ?: TEXT
    }
}

/** 提醒重复方式 */
enum class RepeatMode(val value: Int) {
    NONE(0), DAILY(1), WEEKLY(2), YEARLY(3);

    companion object {
        fun from(value: Int) = entries.firstOrNull { it.value == value } ?: NONE
    }
}
