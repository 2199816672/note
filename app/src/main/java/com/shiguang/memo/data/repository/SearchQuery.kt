package com.shiguang.memo.data.repository

/**
 * SQL LIKE 的查询串构造。
 *
 * 之前直接拼 `"%$query%"`，用户搜 `%` 或 `_` 会被当成通配符，结果把全部笔记
 * 都列出来；反斜杠也可能让 Room 的 ESCAPE 语义错位。这里统一转义，
 * 与 NoteDao 里的 `ESCAPE '\'` 成对使用。
 */
object SearchQuery {

    /** 把用户输入转成可直接传给 LIKE 的 %...% 模式 */
    fun pattern(raw: String): String = buildString {
        append('%')
        raw.trim().forEach { c ->
            if (c == '\\' || c == '%' || c == '_') append('\\')
            append(c)
        }
        append('%')
    }
}
