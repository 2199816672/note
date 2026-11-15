package com.shiguang.memo.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** 统一的大圆角，营造柔和的纸感卡片 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val CardShape = RoundedCornerShape(24.dp)
val ChipShape = RoundedCornerShape(999.dp)
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
