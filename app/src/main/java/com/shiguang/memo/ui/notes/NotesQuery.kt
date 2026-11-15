package com.shiguang.memo.ui.notes

import com.shiguang.memo.data.local.entity.NoteWithItems

/**
 * 首页的筛选 + 排序条件。
 *
 * 之前这段逻辑直接写在 NotesScreen 的 remember {} 里，既没法单独测试，
 * 又把 UI 状态和一堆 filter/sortedWith 混在一起。抽成不可变值对象后：
 * - 条件变化只触发一次计算，且可以精确控制依赖；
 * - 搜索、筛选、排序的边界行为能用纯 JVM 测试覆盖。
 */
data class NotesQuery(
    val search: String = "",
    val pinnedOnly: Boolean = false,
    val categoryId: String? = null,
    val type: Int = -1,
    val onlyReminder: Boolean = false,
    val onlyImages: Boolean = false,
    val sortMode: Int = 0
) {
    /** 是否处于「非默认」状态（排序不算筛选，清除筛选时不应被重置） */
    val isFiltering: Boolean
        get() = search.isNotBlank() || pinnedOnly || categoryId != null ||
                type >= 0 || onlyReminder || onlyImages

    val activeCount: Int
        get() = (if (type >= 0) 1 else 0) +
                (if (onlyReminder) 1 else 0) +
                (if (onlyImages) 1 else 0)
}

/** 空格分隔的多个关键词按 AND 匹配，例如「会议 周一」 */
fun searchTerms(raw: String): List<String> =
    raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

private fun NoteWithItems.matches(term: String): Boolean =
    note.title.contains(term, ignoreCase = true) ||
            note.content.contains(term, ignoreCase = true) ||
            items.any { it.text.contains(term, ignoreCase = true) } ||
            category?.name?.contains(term, ignoreCase = true) == true

/**
 * 纯函数：应用全部条件并排序。不读系统时间、不碰 Android，输入相同输出必然相同。
 */
fun filterAndSortNotes(
    source: List<NoteWithItems>,
    query: NotesQuery
): List<NoteWithItems> {
    val terms = searchTerms(query.search)
    val filtered = source.filter { nw ->
        val catOk = query.categoryId?.let { nw.note.categoryId == it } ?: true
        val queryOk = terms.isEmpty() || terms.all { nw.matches(it) }
        val pinnedOk = !query.pinnedOnly || nw.note.isPinned
        val typeOk = query.type < 0 || nw.note.type == query.type
        val reminderOk = !query.onlyReminder || nw.note.reminderTime != null
        val imageOk = !query.onlyImages || nw.attachments.isNotEmpty()
        catOk && queryOk && pinnedOk && typeOk && reminderOk && imageOk
    }
    return when (query.sortMode) {
        1 -> filtered.sortedByDescending { it.note.createdAt }
        2 -> filtered.sortedWith(
            compareBy<NoteWithItems, String>(String.CASE_INSENSITIVE_ORDER) {
                it.note.title.ifBlank { "无标题" }
            }
        )
        else -> filtered.sortedWith(
            compareByDescending<NoteWithItems> { it.note.isPinned }
                .thenByDescending { it.note.updatedAt }
        )
    }
}
