package com.shiguang.memo.ui.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.data.repository.NoteRepository
import com.shiguang.memo.ui.guide.GuideScreen
import com.shiguang.memo.ui.me.ReminderCheckScreen
import com.shiguang.memo.ui.me.SettingsScreen
import com.shiguang.memo.ui.notes.NoteEditorScreen
import com.shiguang.memo.ui.notes.NotesScreen
import com.shiguang.memo.ui.reminders.RemindersScreen
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalOnAccentColor
import com.shiguang.memo.ui.time.TimeScreen

object Routes {
    const val NOTES = "notes"
    const val REMINDERS = "reminders"
    const val TIME = "time"
    const val ME = "me"
    const val EDITOR = "editor?noteId={noteId}&type={type}"
    /** 全屏子页：提醒自检与使用指南 */
    const val CHECK = "check"
    const val GUIDE = "guide"
}

data class TopLevelRoute(val route: String, val label: String, val icon: ImageVector)

val topLevelRoutes = listOf(
    TopLevelRoute(Routes.NOTES, "笔记", Icons.Filled.Edit),
    TopLevelRoute(Routes.REMINDERS, "提醒", Icons.Filled.Notifications),
    TopLevelRoute(Routes.TIME, "时光", Icons.Filled.Event),
    TopLevelRoute(Routes.ME, "我的", Icons.Filled.Person)
)

fun NavHostController.navigateTop(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppNav(
    repo: NoteRepository,
    openNoteId: String? = null,
    openScreen: String? = null,
    onScreenHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val context = LocalContext.current

    // 「我的」页统计卡片点进来时，首页自动带上对应筛选，而不是只跳到一个空列表
    var notesFilterType by rememberSaveable { mutableStateOf(-1) }
    var notesFilterNonce by rememberSaveable { mutableStateOf(0) }

    // 从通知 / 闹钟响铃页点进来时直接打开对应笔记。
    // 以 openNoteId 为 key，旋转屏幕（值不变）不会重复导航。
    LaunchedEffect(openNoteId) {
        if (!openNoteId.isNullOrBlank()) {
            navController.navigate("editor?noteId=$openNoteId&type=${NoteType.TEXT.value}")
        }
    }

    // 测试通知、首次启动的权限向导等入口，直接跳到自检 / 指南页
    LaunchedEffect(openScreen) {
        when (openScreen) {
            Routes.CHECK -> navController.navigate(Routes.CHECK)
            Routes.GUIDE -> navController.navigate(Routes.GUIDE)
        }
        if (openScreen != null) onScreenHandled()
    }

    // 编辑器与两个全屏子页不显示底部导航
    val showBottomBar = topLevelRoutes.any { it.route == currentRoute }

    val accent = LocalAccentColor.current
    val onAccent = LocalOnAccentColor.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // 透明，让全局背景层（纹理 / 用户照片）透出来
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 0.dp,
                    modifier = Modifier.clip(
                        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                    )
                ) {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = navBackStackEntry?.destination
                    topLevelRoutes.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = {
                                Text(item.label, style = MaterialTheme.typography.labelSmall)
                            },
                            selected = currentDestination?.hierarchy?.any {
                                it.route == item.route
                            } == true,
                            alwaysShowLabel = true,
                            onClick = {
                                if (item.route == Routes.NOTES) {
                                    notesFilterType = -1
                                    notesFilterNonce++
                                }
                                navController.navigateTop(item.route)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = onAccent,
                                selectedTextColor = accent,
                                indicatorColor = accent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.NOTES,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Routes.NOTES) {
                val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
                NotesScreen(
                    repo = repo,
                    categories = categories,
                    initialFilterType = notesFilterType,
                    filterNonce = notesFilterNonce,
                    onFilterConsumed = { notesFilterType = -1 },
                    onOpenEditor = { noteId, type ->
                        navController.navigate("editor?noteId=$noteId&type=${type.value}")
                    }
                )
            }
            composable(Routes.REMINDERS) {
                RemindersScreen(repo = repo, onOpenEditor = { noteId, type ->
                    navController.navigate("editor?noteId=$noteId&type=${type.value}")
                })
            }
            composable(Routes.TIME) {
                TimeScreen(repo = repo, onOpenEditor = { noteId, type ->
                    navController.navigate("editor?noteId=$noteId&type=${type.value}")
                })
            }
            composable(Routes.ME) {
                SettingsScreen(
                    repo = repo,
                    onOpenGuide = { navController.navigate(Routes.GUIDE) },
                    onOpenCheck = { navController.navigate(Routes.CHECK) },
                    onOpenTab = { route, filterType ->
                        if (route == Routes.NOTES) {
                            notesFilterType = filterType
                            notesFilterNonce++
                            if (filterType >= 0) {
                                Toast.makeText(context, "已筛选：清单", Toast.LENGTH_SHORT).show()
                            }
                        }
                        navController.navigateTop(route)
                    }
                )
            }
            composable(Routes.CHECK) {
                ReminderCheckScreen(
                    onBack = { navController.popBackStack() },
                    onOpenGuide = { navController.navigate(Routes.GUIDE) }
                )
            }
            composable(Routes.GUIDE) {
                GuideScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCheck = { navController.navigate(Routes.CHECK) },
                    onOpenEditor = {
                        navController.navigate("editor?noteId=null&type=${NoteType.TEXT.value}")
                    }
                )
            }
            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("noteId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("type") {
                        type = NavType.IntType
                        defaultValue = NoteType.TEXT.value
                    }
                )
            ) {
                val args = it.arguments
                val noteId = args?.getString("noteId")?.takeIf { v -> v != "null" }
                val type = NoteType.from(args?.getInt("type") ?: NoteType.TEXT.value)
                NoteEditorScreen(
                    repo = repo,
                    noteId = noteId,
                    initialType = type,
                    onClose = { navController.popBackStack() }
                )
            }
        }
    }
}
