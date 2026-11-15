package com.shiguang.memo.ui.theme

import androidx.compose.ui.graphics.Color

/** 用户可切换的主题色。light/dark 分别用于浅色与深色下的主色，保证对比度。 */
data class AccentTheme(
    val name: String,
    val light: Color,
    val dark: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val containerLight: Color,
    val containerDark: Color
)

val AccentPalette = listOf(
    AccentTheme(
        "青绿", Color(0xFF0E9E91), Color(0xFF78DDD2),
        Color(0xFF0E9E91), Color(0xFF0B7269),
        Color(0xFFC7F1EA), Color(0xFF0A5C54)
    ),
    AccentTheme(
        "珊瑚", Color(0xFFD9584F), Color(0xFFFFB3AB),
        Color(0xFFE5685F), Color(0xFFB93C36),
        Color(0xFFFBD9D5), Color(0xFF5A211E)
    ),
    AccentTheme(
        "晴蓝", Color(0xFF3B7FD1), Color(0xFFA7C8FF),
        Color(0xFF4C8FE0), Color(0xFF2C5EA8),
        Color(0xFFD8E7FC), Color(0xFF173254)
    ),
    AccentTheme(
        "丁香", Color(0xFF8B5CC4), Color(0xFFD5B4FF),
        Color(0xFF9B6DD0), Color(0xFF6B3E9E),
        Color(0xFFEADDF9), Color(0xFF3B2560)
    ),
    AccentTheme(
        "暖橙", Color(0xFFD97B22), Color(0xFFFFB877),
        Color(0xFFF2994A), Color(0xFFC26218),
        Color(0xFFFDE6C9), Color(0xFF5A3210)
    )
)

fun accentTheme(index: Int): AccentTheme =
    AccentPalette.getOrElse(index) { AccentPalette[0] }
