package com.shiguang.memo.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * 「拾光」品牌色板 —— 取自 App 图标的奶油笔记本：
 * 青绿封面、奶油纸、橙色铅笔、星星黄、爱心粉。
 */
object Brand {
    val Teal        = Color(0xFF0E9E91)
    val TealLight   = Color(0xFF6FD8CF)
    val TealDeep    = Color(0xFF0A5C54)
    val Cream       = Color(0xFFFBF3DB)
    val CreamPale   = Color(0xFFFCEBC2)
    val Orange      = Color(0xFFF5A24A)
    val Yellow      = Color(0xFFF7DE8A)
    val Pink        = Color(0xFFF5A9B8)
    val Green       = Color(0xFF7CC96A)

    /** 纸张：卡片用的暖白，比纯白更柔和 */
    val Paper       = Color(0xFFFFFDF8)
    val PaperDark   = Color(0xFF182622)
    /** 墨色文字 */
    val Ink         = Color(0xFF1C2A27)
    val InkSoft     = Color(0xFF6C7B77)
    /** Hero 头部渐变 */
    val HeroStart   = Color(0xFF0E9E91)
    val HeroEnd     = Color(0xFF0B7269)
}

/**
 * 笔记配色。accent 用于「书脊」与图标，container 用于卡片极淡底色。
 * 整体走低饱和马卡龙手账色，保证纸感。
 */
data class NoteColor(
    val index: Int,
    val name: String,
    val accent: Color,
    val containerLight: Color,
    val containerDark: Color
)

val NotePalette = listOf(
    NoteColor(0, "青绿", Color(0xFF0E9E91), Color(0xFFE9F7F4), Color(0xFF132F2B)),
    NoteColor(1, "珊瑚", Color(0xFFE5685F), Color(0xFFFDEEEC), Color(0xFF35201E)),
    NoteColor(2, "暖橙", Color(0xFFF2994A), Color(0xFFFDF1E5), Color(0xFF35261A)),
    NoteColor(3, "草绿", Color(0xFF4FAE78), Color(0xFFECF7EF), Color(0xFF193024)),
    NoteColor(4, "晴蓝", Color(0xFF4C8FE0), Color(0xFFECF2FD), Color(0xFF182840)),
    NoteColor(5, "丁香", Color(0xFF9B6DD0), Color(0xFFF3EDFB), Color(0xFF291E38)),
    NoteColor(6, "蜜桃", Color(0xFFE86C9C), Color(0xFFFCEEF4), Color(0xFF351C28)),
    NoteColor(7, "石墨", Color(0xFF87939A), Color(0xFFEFF2F3), Color(0xFF22282B))
)

fun noteColor(index: Int): NoteColor =
    NotePalette.getOrElse(index.coerceIn(0, NotePalette.lastIndex)) { NotePalette[0] }

/** 统一的卡片底色计算，避免各处直接用系统深浅色判断导致主题错乱 */
fun noteContainer(index: Int, dark: Boolean): Color {
    val nc = noteColor(index)
    return if (dark) nc.containerDark else nc.containerLight
}

/** 浅色：奶油纸底 + 青绿主色 + 暖橙强调 */
val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0E9E91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7F1EA),
    onPrimaryContainer = Color(0xFF003733),
    inversePrimary = Color(0xFF6FD8CF),

    secondary = Color(0xFF4A8982),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8EFEB),
    onSecondaryContainer = Color(0xFF0A2A26),

    tertiary = Color(0xFFB5620A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0C2),
    onTertiaryContainer = Color(0xFF3A1A00),

    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    background = Color(0xFFFBF7F0),
    onBackground = Color(0xFF1C2A27),
    surface = Color(0xFFFFFDF8),
    onSurface = Color(0xFF1C2A27),
    surfaceVariant = Color(0xFFE8EDE7),
    onSurfaceVariant = Color(0xFF5A6B66),
    outline = Color(0xFF9AA9A4),
    outlineVariant = Color(0xFFDEE5DE),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2E3533),
    inverseOnSurface = Color(0xFFEFF1EF),
    surfaceTint = Color(0xFF0E9E91),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE9E3D8),
    surfaceContainer = Color(0xFFF2EDE3),
    surfaceContainerHigh = Color(0xFFF7F2E9),
    surfaceContainerHighest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFF6F1E8),
    surfaceContainerLowest = Color(0xFFFFFFFF)
)

/** 深色：深墨绿底 + 亮青绿主色 */
val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF78DDD2),
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF0A5C54),
    onPrimaryContainer = Color(0xFFB8F3EC),
    inversePrimary = Color(0xFF0E9E91),

    secondary = Color(0xFFB0D8D2),
    onSecondary = Color(0xFF0B3A35),
    secondaryContainer = Color(0xFF1F5A54),
    onSecondaryContainer = Color(0xFFC7EDE8),

    tertiary = Color(0xFFFFB877),
    onTertiary = Color(0xFF4A2400),
    tertiaryContainer = Color(0xFF6E3D00),
    onTertiaryContainer = Color(0xFFFFDCB9),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF680007),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = Color(0xFF0E1715),
    onBackground = Color(0xFFDEE8E4),
    surface = Color(0xFF14201D),
    onSurface = Color(0xFFDEE8E4),
    surfaceVariant = Color(0xFF263A35),
    onSurfaceVariant = Color(0xFFB8C9C3),
    outline = Color(0xFF859A94),
    outlineVariant = Color(0xFF3C4F49),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFDCE5E3),
    inverseOnSurface = Color(0xFF121B1A),
    surfaceTint = Color(0xFF6FD8CF),
    surfaceBright = Color(0xFF38524F),
    surfaceDim = Color(0xFF0D1614),
    surfaceContainer = Color(0xFF172521),
    surfaceContainerHigh = Color(0xFF22312C),
    surfaceContainerHighest = Color(0xFF2D3D38),
    surfaceContainerLow = Color(0xFF101C18),
    surfaceContainerLowest = Color(0xFF080F0E)
)
