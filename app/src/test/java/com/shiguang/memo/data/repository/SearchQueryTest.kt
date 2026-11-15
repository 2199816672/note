package com.shiguang.memo.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryTest {

    @Test
    fun `plain text becomes a contains pattern`() {
        assertEquals("%会议%", SearchQuery.pattern("会议"))
        assertEquals("%hi%", SearchQuery.pattern("  hi  "))
        assertEquals("%%", SearchQuery.pattern(""))
    }

    @Test
    fun `like wildcards typed by user are escaped`() {
        // 旧实现直接拼 "%$query%"，搜 "%" 会把全部笔记都列出来
        assertEquals("%100\\%%", SearchQuery.pattern("100%"))
        assertEquals("%a\\_b%", SearchQuery.pattern("a_b"))
        assertEquals("%\\%\\_\\%%", SearchQuery.pattern("%_%"))
    }

    @Test
    fun `escape character itself is escaped first`() {
        assertEquals("%a\\\\b%", SearchQuery.pattern("a\\b"))
    }

    @Test
    fun `chinese and mixed input is preserved`() {
        assertEquals("%周会 2026%", SearchQuery.pattern("周会 2026"))
    }
}
