package com.shiguang.memo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.memo.data.model.NoteType
import com.shiguang.memo.ui.theme.Brand
import com.shiguang.memo.ui.theme.CardShape
import com.shiguang.memo.ui.theme.ChipShape
import com.shiguang.memo.ui.theme.LocalAccentColor
import com.shiguang.memo.ui.theme.LocalAppDark
import com.shiguang.memo.ui.theme.LocalHeroColors
import com.shiguang.memo.ui.theme.NoteColor
import kotlin.math.cos
import kotlin.math.sin

/* ---------------- 类型图标与文案 ---------------- */

fun noteTypeIcon(type: NoteType): ImageVector = when (type) {
    NoteType.TEXT -> Icons.Filled.Edit
    NoteType.CHECKLIST -> Icons.Filled.CheckBox
    NoteType.COUNTDOWN -> Icons.Filled.HourglassEmpty
    NoteType.ANNIVERSARY -> Icons.Filled.Cake
}

fun noteTypeLabel(type: NoteType): String = when (type) {
    NoteType.TEXT -> "笔记"
    NoteType.CHECKLIST -> "清单"
    NoteType.COUNTDOWN -> "倒数日"
    NoteType.ANNIVERSARY -> "纪念日"
}

/* ---------------- Hero 头部 ---------------- */

/**
 * 首页头部：青绿渐变纸卡，包含日期、问候语与轻量统计。
 */
@Composable
fun HeroHeader(
    greeting: String,
    dateLabel: String,
    noteCount: Int,
    pendingCount: Int,
    modifier: Modifier = Modifier
) {
    val (heroStart, heroEnd) = LocalHeroColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 158.dp)
            .clip(CardShape)
            .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
    ) {
        // 背景装饰：柔和的圆与光斑
        Box(
            Modifier
                .size(170.dp)
                .align(Alignment.TopEnd)
                .offset(x = 48.dp, y = (-58).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
        )
        Box(
            Modifier
                .size(96.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 34.dp, y = 36.dp)
                .clip(CircleShape)
                .background(Brand.Yellow.copy(alpha = 0.10f))
        )
        Box(
            Modifier
                .size(9.dp)
                .align(Alignment.TopEnd)
                .offset(x = (-34).dp, y = 34.dp)
                .clip(CircleShape)
                .background(Brand.Yellow.copy(alpha = 0.85f))
        )

        Column(Modifier.padding(20.dp)) {
            Text(
                dateLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                greeting,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "今天也值得被好好记录 ✦",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f)
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPill("$noteCount 条记录")
                HeroPill("$pendingCount 项待办")
            }
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    Row(
        modifier = Modifier
            .clip(ChipShape)
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Brand.Yellow)
        )
        Spacer(Modifier.width(7.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

/* ---------------- 空状态插画 ---------------- */

/** 纯 Canvas 绘制的「奶油笔记本」插画，不依赖任何图片资源 */
@Composable
fun NotebookIllustration(modifier: Modifier = Modifier) {
    val dark = LocalAppDark.current
    val accent = LocalAccentColor.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val u = minOf(w, h)

        drawCircle(
            color = accent.copy(alpha = if (dark) 0.20f else 0.10f),
            radius = u * 0.46f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Brand.Yellow.copy(alpha = if (dark) 0.09f else 0.18f),
            radius = u * 0.31f,
            center = Offset(cx + u * 0.23f, cy - u * 0.27f)
        )

        val bookW = u * 0.50f
        val bookH = u * 0.60f
        val left = cx - bookW * 0.55f
        val top = cy - bookH * 0.46f
        val corner = u * 0.045f

        // 柔和投影
        drawRoundRect(
            color = Color.Black.copy(alpha = if (dark) 0.22f else 0.09f),
            topLeft = Offset(left + u * 0.018f, top + u * 0.028f),
            size = Size(bookW, bookH),
            cornerRadius = CornerRadius(corner, corner)
        )
        // 纸张
        drawRoundRect(
            color = if (dark) Color(0xFF243630) else Brand.Paper,
            topLeft = Offset(left, top),
            size = Size(bookW, bookH),
            cornerRadius = CornerRadius(corner, corner)
        )
        // 青绿书脊
        drawRoundRect(
            color = accent,
            topLeft = Offset(left, top),
            size = Size(u * 0.075f, bookH),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRect(
            color = accent,
            topLeft = Offset(left + u * 0.045f, top),
            size = Size(u * 0.032f, bookH)
        )
        // 纸面横线
        val lineColor = if (dark) Color(0xFF43574F) else Color(0xFFDCE7E1)
        for (i in 0..3) {
            val y = top + bookH * (0.26f + i * 0.17f)
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(left + bookW * 0.25f, y),
                size = Size(bookW * (if (i == 3) 0.40f else 0.60f), u * 0.012f),
                cornerRadius = CornerRadius(u * 0.006f, u * 0.006f)
            )
        }

        // 橙色铅笔
        val penW = u * 0.085f
        val penH = u * 0.38f
        val penLeft = cx + bookW * 0.34f
        val penTop = cy - penH * 0.62f
        rotate(degrees = 32f, pivot = Offset(penLeft + penW / 2, penTop + penH / 2)) {
            drawRoundRect(
                color = Brand.Orange,
                topLeft = Offset(penLeft, penTop),
                size = Size(penW, penH),
                cornerRadius = CornerRadius(u * 0.012f, u * 0.012f)
            )
            drawRoundRect(
                color = Color(0xFFEAD6B4),
                topLeft = Offset(penLeft + penW * 0.14f, penTop + penH),
                size = Size(penW * 0.72f, u * 0.062f),
                cornerRadius = CornerRadius(u * 0.008f, u * 0.008f)
            )
            drawRect(
                color = Brand.TealDeep,
                topLeft = Offset(penLeft + penW * 0.38f, penTop + penH + u * 0.046f),
                size = Size(penW * 0.24f, u * 0.022f)
            )
        }

        // 星星与光点
        drawStar(Offset(cx - u * 0.35f, cy - u * 0.33f), u * 0.078f, Brand.Yellow)
        drawStar(Offset(cx + u * 0.36f, cy + u * 0.30f), u * 0.046f, Brand.Pink)
        drawCircle(
            color = Brand.Orange.copy(alpha = 0.75f),
            radius = u * 0.020f,
            center = Offset(cx - u * 0.40f, cy + u * 0.31f)
        )
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) radius else radius * 0.45f
            val a = Math.toRadians(-90.0 + i * 36.0)
            val x = center.x + (r * cos(a)).toFloat()
            val y = center.y + (r * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(path, color)
}

/** 有插画、有引导按钮的空状态 */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NotebookIllustration(Modifier.size(178.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            FilledTonalButton(onClick = onAction, shape = ChipShape) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

/* ---------------- 通用小组件 ---------------- */

/** 次级页面统一标题：图标徽章 + 主标题 + 副标题 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 4.dp, height = 16.dp)
                .clip(ChipShape)
                .background(accent)
        )
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** 固定尺寸的配色圆点，选中时不再改变大小（避免布局跳动） */
@Composable
fun ColorSwatch(
    color: NoteColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(color.accent.copy(alpha = 0.18f))
            )
        }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(color.accent),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** 笔记类型小徽章 */
@Composable
fun NoteTypeBadge(type: NoteType, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(accent.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            noteTypeIcon(type),
            null,
            tint = accent,
            modifier = Modifier.size(19.dp)
        )
    }
}
