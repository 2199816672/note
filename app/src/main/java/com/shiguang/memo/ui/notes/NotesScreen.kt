package com.shiguang.memo.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiguang.memo.data.local.entity.CategoryEntity
import com.shiguang.memo.data.local.entity.NoteWithItems
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.reminder.ReminderScheduler
import com.shiguang.memo.ui.components.EmptyState
import com.shiguang.memo.ui.components.HeroHeader
import com.shiguang.memo.ui.components.SectionLabel
import com.shiguang.memo.ui.components.noteTypeIcon
import com.shiguang.memo.ui.components.noteTypeLabel
import com.shiguang.memo.ui.theme.Brand
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppearance
import com.shiguang.memo.ui.theme.LocalOnAccentColor
import com.shiguang.memo.ui.theme.noteColor
import com.shiguang.memo.ui.util.greeting
import com.shiguang.memo.ui.util.todayLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class NoteFilter { ALL, PINNED, ARCHIVED }

private data class AdvancedFilter(
    val type: Int = -1,
    val onlyReminder: Boolean = false,
    val onlyImages: Boolean = false
) {
    val activeCount: Int
        get() = (if (type >= 0) 1 else 0) +
                (if (onlyReminder) 1 else 0) +
                (if (onlyImages) 1 else 0)
}

private fun sortLabel(mode: Int): String = when (mode) {
    1 -> "创建时间"
    2 -> "标题"
    else -> "最近编辑"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    repo: NoteRepository,
    categories: List<CategoryEntity>,
    /** 从「我的」页统计卡片跳进来时预置的类型筛选，-1 = 不筛选 */
    initialFilterType: Int = -1,
    /** 每次点击统计卡都 +1，保证连点同一张卡也能重新应用筛选 */
    filterNonce: Int = 0,
    onFilterConsumed: () -> Unit = {},
    onOpenEditor: (noteId: String, type: NoteType) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val appearance = LocalAppearance.current
    val accent = LocalAccentColor.current
    val snackbarHostState = remember { SnackbarHostState() }

    val active by repo.activeNotes.collectAsStateWithLifecycle(initialValue = emptyList())
    val archived by repo.archivedNotes.collectAsStateWithLifecycle(initialValue = emptyList())
    val sortMode by repo.settings.sortMode.collectAsStateWithLifecycle(initialValue = 0)
    val viewMode by repo.settings.viewMode.collectAsStateWithLifecycle(initialValue = 0)

    var query by remember { mutableStateOf("") }
    // 输入框即时响应，真正的过滤延后 180ms：连续打字时不再每敲一个字就全量排序，
    // 长列表下能明显减少主线程抖动。清空/清除筛选立即生效。
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        if (query.isNotBlank()) delay(180L)
        debouncedQuery = query
    }
    var filter by remember { mutableStateOf(NoteFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var advanced by remember { mutableStateOf(AdvancedFilter(type = initialFilterType)) }
    // 「我的」页统计卡跳转：NavHost 可能复用同一条目，用 nonce 强制重新应用一次筛选；
    // 应用完立刻把外部状态清掉，避免之后进编辑器再回来又被莫名筛一次。
    LaunchedEffect(filterNonce) {
        if (filterNonce > 0) {
            advanced = AdvancedFilter(type = initialFilterType)
            if (initialFilterType >= 0) onFilterConsumed()
        }
    }
    var showFilterSheet by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<NoteWithItems?>(null) }

    // 长列表滚过几屏后给一个轻量的回顶入口，不用一直手动滑回去
    val gridState = rememberLazyGridState()
    val showBackToTop by remember { derivedStateOf { gridState.firstVisibleItemIndex > 4 } }

    val displayed = remember(
        active, archived, debouncedQuery, filter, selectedCategory, advanced, sortMode
    ) {
        val base = if (filter == NoteFilter.ARCHIVED) archived else active
        filterAndSortNotes(
            base,
            NotesQuery(
                search = debouncedQuery,
                pinnedOnly = filter == NoteFilter.PINNED,
                categoryId = selectedCategory,
                type = advanced.type,
                onlyReminder = advanced.onlyReminder,
                onlyImages = advanced.onlyImages,
                sortMode = sortMode
            )
        )
    }

    // 换关键词 / 切分类 / 改筛选条件后把列表带回顶部，
    // 否则用户还停在旧列表中间，新结果看起来像「跳过了几条」
    LaunchedEffect(debouncedQuery, filter, selectedCategory, advanced) {
        if (gridState.firstVisibleItemIndex > 0) gridState.scrollToItem(0)
    }

    val pendingCount = remember(active) {
        active.filter { NoteType.from(it.note.type) == NoteType.CHECKLIST }
            .sumOf { nw -> nw.items.count { !it.isChecked } }
    }
    val filtering = query.isNotBlank() || filter != NoteFilter.ALL ||
            selectedCategory != null || advanced.activeCount > 0

    /** 删除后给出撤销机会，避免误删不可恢复 */
    fun performDelete(note: NoteWithItems) {
        val label = note.note.title.ifBlank { "无标题" }
        scope.launch {
            repo.deleteNote(note.note.id)
            ReminderScheduler.cancel(context, note.note.id)
            val result = snackbarHostState.showSnackbar(
                message = "已删除「$label」",
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                repo.restoreNote(note)
                note.note.reminderTime?.let { ReminderScheduler.schedule(context, note.note) }
            }
        }
    }

    fun clearFilters() {
        query = ""
        filter = NoteFilter.ALL
        selectedCategory = null
        advanced = AdvancedFilter()
    }

    Scaffold(
        // 外层导航 Scaffold 已经吃过一次状态栏 inset，这里必须关掉，
        // 否则首页顶部会平白空出两大块（截图里那片空白的根因）。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            NewNoteFab(
                expanded = fabExpanded,
                reduceMotion = appearance.reduceMotion,
                onToggle = { fabExpanded = it },
                onOpenEditor = { id, type ->
                    fabExpanded = false
                    onOpenEditor(id, type)
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyVerticalGrid(
                state = gridState,
                columns = if (viewMode == 1) GridCells.Fixed(2) else GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                // 顶部留白收紧到 8dp，Hero 贴近状态栏，不再空一大片
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (appearance.showHero) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        HeroHeader(
                            greeting = greeting(),
                            dateLabel = todayLabel(),
                            noteCount = active.size,
                            pendingCount = pendingCount
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(4.dp)) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SearchField(query) { query = it }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(4.dp)) }

                // 状态 + 分类合并成一行横向筛选条
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FilterBar(
                        filter = filter,
                        onFilter = { filter = it },
                        categories = categories,
                        notes = active + archived,
                        selectedCategory = selectedCategory,
                        onCategory = { selectedCategory = it },
                        advancedCount = advanced.activeCount,
                        accent = accent,
                        onOpenSheet = { showFilterSheet = true }
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(6.dp)) }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionLabel(
                        text = "共 ${displayed.size} 条",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (filtering) {
                                    TextButton(onClick = { clearFilters() }) {
                                        Icon(
                                            Icons.Filled.Close, null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text("清除筛选", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        repo.settings.setViewMode(if (viewMode == 1) 0 else 1)
                                    }
                                }) {
                                    Text(
                                        if (viewMode == 1) "列表" else "网格",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    )
                }

                if (displayed.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        val emptyAction: () -> Unit = if (filtering) {
                            { clearFilters() }
                        } else {
                            { onOpenEditor("", NoteType.TEXT) }
                        }
                        EmptyState(
                            title = if (filtering) "没有找到相关记录" else "这里还是空白页",
                            message = if (filtering)
                                "换个关键词，或清除筛选条件试试"
                            else
                                "写下第一条笔记、待办，或为一个重要的日子倒数吧",
                            actionLabel = if (filtering) "清除筛选" else "开始记录",
                            onAction = emptyAction
                        )
                    }
                } else {
                    items(displayed, key = { it.note.id }) { note ->
                        NoteCard(
                            note = note,
                            onClick = { onOpenEditor(note.note.id, NoteType.from(note.note.type)) },
                            onTogglePin = {
                                scope.launch { repo.setPinned(note.note.id, !note.note.isPinned) }
                            },
                            onToggleArchive = {
                                scope.launch { repo.setArchived(note.note.id, !note.note.isArchived) }
                            },
                            onDelete = {
                                if (appearance.confirmDelete) pendingDelete = note
                                else performDelete(note)
                            },
                            onToggleItem = { itemId, checked ->
                                scope.launch { repo.setItemChecked(itemId, checked) }
                            },
                            compact = viewMode == 1,
                            collapsible = appearance.collapseCards,
                            hideDoneItems = appearance.hideDoneItems
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(88.dp)) }
            }

            if (fabExpanded) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable { fabExpanded = false }
                )
            }

            AnimatedVisibility(
                visible = showBackToTop && !fabExpanded,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 16.dp),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SmallFloatingActionButton(
                    onClick = { scope.launch { gridState.animateScrollToItem(0) } },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = accent
                ) {
                    Icon(Icons.Filled.KeyboardArrowUp, "回到顶部")
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterSheet(
            advanced = advanced,
            sortMode = sortMode,
            viewMode = viewMode,
            onAdvanced = { advanced = it },
            onSort = { scope.launch { repo.settings.setSortMode(it) } },
            onView = { scope.launch { repo.settings.setViewMode(it) } },
            onClear = { clearFilters(); showFilterSheet = false },
            onDismiss = { showFilterSheet = false }
        )
    }

    pendingDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条记录？") },
            text = { Text("「${note.note.title.ifBlank { "无标题" }}」将被删除，删除后仍可在提示条里撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    performDelete(note)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

/* ---------------- 头部与筛选 ---------------- */

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text("搜索标题、内容、清单项…") },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = if (query.isNotEmpty()) {
            { IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, null) } }
        } else null,
        singleLine = true,
        shape = ChipShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

/** 状态与分类挤进同一条可横滑的筛选栏，不再各占一行 */
@Composable
private fun FilterBar(
    filter: NoteFilter,
    onFilter: (NoteFilter) -> Unit,
    categories: List<CategoryEntity>,
    notes: List<NoteWithItems>,
    selectedCategory: String?,
    onCategory: (String?) -> Unit,
    advancedCount: Int,
    accent: Color,
    onOpenSheet: () -> Unit
) {
    // 自定义分类多了以后，一排 chip 会变成滑不到头的长条，且大半点开是空的。
    // 有笔记的分类按条数排前面；空分类收进「更多分类」菜单，仍然可以随时筛选。
    val counts = remember(categories, notes) {
        val map = HashMap<String, Int>()
        notes.forEach { n ->
            n.note.categoryId?.let { id -> map[id] = (map[id] ?: 0) + 1 }
        }
        map
    }
    val used = remember(categories, counts) {
        categories.filter { (counts[it.id] ?: 0) > 0 }
            .sortedByDescending { counts[it.id] ?: 0 }
    }
    val empty = categories - used.toSet()
    val showMore = remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                NoteFilter.ALL to "全部",
                NoteFilter.PINNED to "置顶",
                NoteFilter.ARCHIVED to "归档"
            ).forEach { (value, label) ->
                FilterChip(
                    selected = filter == value,
                    onClick = { onFilter(value) },
                    label = { Text(label) }
                )
            }
            if (categories.isNotEmpty()) {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                used.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.id,
                        onClick = {
                            onCategory(if (selectedCategory == cat.id) null else cat.id)
                        },
                        label = { Text("${cat.name} ${counts[cat.id] ?: 0}") },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(noteColor(cat.colorIndex).accent)
                            )
                        }
                    )
                }
                if (empty.isNotEmpty()) {
                    FilterChip(
                        selected = selectedCategory in empty.map { it.id },
                        onClick = { showMore.value = true },
                        label = { Text("更多分类") }
                    )
                    androidx.compose.material3.DropdownMenu(
                        expanded = showMore.value,
                        onDismissRequest = { showMore.value = false }
                    ) {
                        empty.forEach { cat ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    onCategory(if (selectedCategory == cat.id) null else cat.id)
                                    showMore.value = false
                                }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(2.dp))
        Box {
            IconButton(onClick = onOpenSheet) {
                Icon(Icons.Filled.Tune, "更多筛选", tint = accent)
            }
            if (advancedCount > 0) {
                Box(
                    Modifier
                        .size(8.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Brand.Orange)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    advanced: AdvancedFilter,
    sortMode: Int,
    viewMode: Int,
    onAdvanced: (AdvancedFilter) -> Unit,
    onSort: (Int) -> Unit,
    onView: (Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("筛选与排序", style = MaterialTheme.typography.titleLarge)
            Text(
                "只影响首页显示，不会改动任何笔记",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SheetLabel("笔记类型")
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FilterChip(
                    selected = advanced.type < 0,
                    onClick = { onAdvanced(advanced.copy(type = -1)) },
                    label = { Text("全部类型") }
                )
                NoteType.entries.forEach { t ->
                    FilterChip(
                        selected = advanced.type == t.value,
                        onClick = { onAdvanced(advanced.copy(type = t.value)) },
                        label = { Text(noteTypeLabel(t)) },
                        leadingIcon = { Icon(noteTypeIcon(t), null, Modifier.size(15.dp)) }
                    )
                }
            }

            SheetLabel("只看")
            SheetSwitch(
                "设置了提醒的记录",
                advanced.onlyReminder,
                Icons.Filled.Notifications
            ) { onAdvanced(advanced.copy(onlyReminder = it)) }
            SheetSwitch(
                "带图片附件的记录",
                advanced.onlyImages,
                Icons.Filled.Image
            ) { onAdvanced(advanced.copy(onlyImages = it)) }

            SheetLabel("排序")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(0 to "最近编辑", 1 to "创建时间", 2 to "标题").forEach { (v, label) ->
                    FilterChip(
                        selected = sortMode == v,
                        onClick = { onSort(v) },
                        label = { Text(label) }
                    )
                }
            }

            SheetLabel("显示方式")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(
                    selected = viewMode == 0,
                    onClick = { onView(0) },
                    label = { Text("舒适列表") }
                )
                FilterChip(
                    selected = viewMode == 1,
                    onClick = { onView(1) },
                    label = { Text("双列网格") }
                )
            }

            TextButton(onClick = onClear) { Text("清除全部筛选条件") }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SheetSwitch(
    label: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = LocalAccentColor.current, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/* ---------------- 新建菜单 ---------------- */

@Composable
private fun NewNoteFab(
    expanded: Boolean,
    reduceMotion: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenEditor: (String, NoteType) -> Unit
) {
    Column(horizontalAlignment = Alignment.End) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) fadeIn() else fadeIn() + slideInVertically { it / 2 },
            exit = if (reduceMotion) fadeOut() else fadeOut() + slideOutVertically { it / 2 }
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NoteType.entries.forEach { type ->
                    FabOption(type) { onOpenEditor("", type) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val rotation by animateFloatAsState(if (expanded) 45f else 0f)
        FloatingActionButton(
            onClick = { onToggle(!expanded) },
            containerColor = LocalAccentColor.current,
            contentColor = LocalOnAccentColor.current,
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(
                Icons.Filled.Add, "新建",
                modifier = Modifier
                    .size(26.dp)
                    .rotate(if (reduceMotion) 0f else rotation)
            )
        }
    }
}

@Composable
private fun FabOption(type: NoteType, onClick: () -> Unit) {
    val accent = when (type) {
        NoteType.TEXT -> noteColor(0).accent
        NoteType.CHECKLIST -> noteColor(3).accent
        NoteType.COUNTDOWN -> noteColor(2).accent
        NoteType.ANNIVERSARY -> noteColor(6).accent
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = ChipShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp
        ) {
            Text(
                noteTypeLabel(type),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = accent,
            contentColor = Color.White
        ) {
            Icon(noteTypeIcon(type), noteTypeLabel(type), modifier = Modifier.size(20.dp))
        }
    }
}
