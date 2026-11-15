package com.shiguang.memo.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shiguang.memo.data.settings.AppAppearance
import com.shiguang.memo.data.settings.BackgroundStyle
import java.io.File

/**
 * 全局背景层。放在 AppRoot 的最底层，页面与 Scaffold 都用透明底色，
 * 这样背景纹理 / 用户照片能真正透出来，而不是被一层纯白盖住。
 */
@Composable
fun AppBackground(appearance: AppAppearance, modifier: Modifier = Modifier) {
    val dark = LocalAppDark.current
    val base = if (dark) Color(0xFF0E1715) else Color(0xFFFBF7F0)

    Box(modifier.fillMaxSize().background(base)) {
        when (appearance.backgroundStyle) {
            BackgroundStyle.GRADIENT -> GradientLayer(dark)
            BackgroundStyle.DOTS -> DotsLayer(dark)
            BackgroundStyle.PHOTO -> PhotoLayer(appearance, dark)
            else -> PaperLayer(dark)
        }
    }
}

/** 奶油纸：极淡的上下渐变 + 两团柔光，避免纯色发闷 */
@Composable
private fun PaperLayer(dark: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    if (dark) Color(0xFF0E1715) else Color(0xFFFBF7F0),
                    if (dark) Color(0xFF101D1A) else Color(0xFFF5EEDF)
                )
            )
        )
        drawCircle(
            color = if (dark) Color(0xFF1C3B35) else Color(0xFFE8F4EE),
            radius = size.minDimension * 0.55f,
            center = Offset(size.width * 1.02f, size.height * 0.02f)
        )
        drawCircle(
            color = if (dark) Color(0xFF203028) else Color(0xFFFBEED6),
            radius = size.minDimension * 0.42f,
            center = Offset(-size.width * 0.08f, size.height * 1.02f)
        )
    }
}

/** 柔和渐变：顶部一抹主题色微光，下方回到奶油纸 */
@Composable
private fun GradientLayer(dark: Boolean) {
    val accent = LocalAccentColor.current
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = if (dark) 0.20f else 0.15f),
                    if (dark) Color(0xFF0E1715) else Color(0xFFFBF7F0),
                    if (dark) Color(0xFF0E1715) else Color(0xFFFBF7F0)
                )
            )
        )
        drawCircle(
            color = Brand.Yellow.copy(alpha = if (dark) 0.05f else 0.13f),
            radius = size.minDimension * 0.48f,
            center = Offset(size.width * 0.92f, size.height * 0.14f)
        )
    }
}

/** 点阵纸：手账本内页的细点，密度克制 */
@Composable
private fun DotsLayer(dark: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    if (dark) Color(0xFF0E1715) else Color(0xFFFBF7F0),
                    if (dark) Color(0xFF111F1C) else Color(0xFFF6F0E4)
                )
            )
        )
        val dot = if (dark) Color(0xFF2A423B) else Color(0xFFDCD6C4)
        val spacing = 26.dp.toPx()
        val r = 1.15.dp.toPx()
        // 一屏大约三千个点。逐个 drawCircle 会产生三千次绘制指令；
        // 收集坐标后一次 drawPoints 画完，滚动/主题切换时 GPU 压力明显更小。
        val points = ArrayList<Offset>((size.width / spacing * size.height / spacing).toInt() + 1)
        var y = spacing / 2
        while (y < size.height) {
            var x = spacing / 2
            while (x < size.width) {
                points.add(Offset(x, y))
                x += spacing
            }
            y += spacing
        }
        drawPoints(
            points = points,
            pointMode = PointMode.Points,
            color = dot,
            strokeWidth = r * 2
        )
    }
}

/** 自定义照片：铺满裁切 + 可调遮罩，保证卡片与文字始终可读 */
@Composable
private fun PhotoLayer(appearance: AppAppearance, dark: Boolean) {
    // 磁盘 exists() 只在路径变化时做一次，别在每次重组里都查文件系统
    val photoFile = remember(appearance.backgroundPath) {
        appearance.backgroundPath.takeIf { it.isNotBlank() }?.let { File(it) }
    }
    val hasPhoto = remember(photoFile) { photoFile?.exists() == true }
    if (hasPhoto && photoFile != null) {
        AsyncImage(
            model = photoFile,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        PaperLayer(dark)
    }
    val dim = appearance.backgroundDim.coerceIn(0, 70) / 100f
    val veil = if (dark) Color.Black.copy(alpha = dim)
    else Color(0xFFFBF7F0).copy(alpha = dim)
    Box(Modifier.fillMaxSize().background(veil))
    // 底部再压一层渐变，避免底部导航区域被照片抢掉对比度
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Transparent, veil.copy(alpha = veil.alpha * 0.6f))
                )
            )
    )
}
