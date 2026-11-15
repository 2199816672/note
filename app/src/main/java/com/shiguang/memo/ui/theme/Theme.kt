package com.shiguang.memo.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.shiguang.memo.data.settings.AppAppearance

/**
 * App 实际是否处于深色模式。
 * 卡片底色不能再直接用 isSystemInDarkTheme()，因为用户可手动覆盖深浅色。
 */
val LocalAppDark = staticCompositionLocalOf { false }

/** 当前主题主色：所有原本硬编码 Brand.Teal 的地方改读这里，用户换色即时生效 */
val LocalAccentColor = staticCompositionLocalOf { Brand.Teal }

/** Hero 渐变起止色 */
val LocalHeroColors = staticCompositionLocalOf { Brand.HeroStart to Brand.HeroEnd }

/** 主题主色上的内容色（按钮文字、选中图标），保证深浅色下都可读 */
val LocalOnAccentColor = staticCompositionLocalOf { Color.White }

/** 完整偏好快照，任何页面想读某个开关都从这里取，不必各自订阅 Flow */
val LocalAppearance = staticCompositionLocalOf { AppAppearance() }

/**
 * 全局主题：动态强调色 + 可透出自定义背景的半透明卡片 + 全局字号缩放。
 */
@Composable
fun MemorandaTheme(
    appearance: AppAppearance = AppAppearance(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (appearance.themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    val accent = accentTheme(appearance.accentIndex)
    val main = if (dark) accent.dark else accent.light
    val base = if (dark) DarkColorScheme else LightColorScheme

    // 有自定义照片时让卡片略微透出背景，形成「贴在照片上的纸卡」质感
    val surfaceAlpha = if (appearance.hasPhoto) 0.93f else 1f
    val scheme = base.copy(
        primary = main,
        primaryContainer = if (dark) accent.containerDark else accent.containerLight,
        secondary = main.copy(alpha = 0.86f),
        surfaceTint = main,
        surface = base.surface.copy(alpha = surfaceAlpha),
        surfaceContainerLow = base.surfaceContainerLow.copy(alpha = surfaceAlpha),
        surfaceContainer = base.surfaceContainer.copy(alpha = surfaceAlpha)
    )

    val density = LocalDensity.current
    val onAccent = if (dark) Color(0xFF10201D) else Color.White

    // 手动切深色时，状态栏/导航栏图标也要跟着变浅，否则深色底上看不清
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalAppDark provides dark,
        LocalAccentColor provides main,
        LocalOnAccentColor provides onAccent,
        LocalHeroColors provides (accent.heroStart to accent.heroEnd),
        LocalAppearance provides appearance,
        LocalDensity provides Density(density.density, density.fontScale * appearance.fontScaleFactor)
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
