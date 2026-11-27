package com.focuslist.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 顶栏圆形按钮的可见圆形直径。 */
val GlassIconButtonSize: Dp = 38.dp

/** 顶栏圆形按钮的图标尺寸。 */
val GlassIconButtonIconSize: Dp = 19.dp

/** 顶栏圆形按钮的触控占位直径：可见圆 38dp，外围留 3dp 触控余量，相邻按钮视觉间距可控。 */
val GlassIconButtonTouchSize: Dp = 44.dp

/**
 * 顶栏轻量玻璃圆形图标按钮。
 *
 * 统计 / 搜索 / 功能菜单等入口共用这一套几何参数（44dp 触控占位内居中 38dp 白玻璃圆、
 * 19dp 图标、白 0.42 底、无描边），避免各处各写一份 `IconButton` 时被默认最小触控尺寸
 * 撑成不同大小，导致顶栏按钮视觉大小与间距不一致。
 *
 * @param icon 图标
 * @param contentDescription 无障碍描述
 * @param onClick 点击回调
 * @param modifier 布局修饰符
 * @param touchSize 触控占位直径，默认 [GlassIconButtonTouchSize]
 */
@Composable
fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    touchSize: Dp = GlassIconButtonTouchSize
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(touchSize)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(GlassIconButtonSize)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.42f))
                .clickable(onClick = onClick)
                .semantics { this.contentDescription = contentDescription }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                modifier = Modifier.size(GlassIconButtonIconSize)
            )
        }
    }
}
