package com.focuslist.app.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * 统计 / 搜索 / 功能菜单等入口共用这一套几何参数（44dp 触控占位内居中 38dp 玻璃圆、
 * 19dp 图标），并与设置页卡片共用同一个 [glass] 修饰符：半透明白 + 1px 内高光 + 蓝紫柔投影，
 * 避免顶栏单独长成一排「扁平白圆」。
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
                // 与设置页卡片同一块玻璃：半透明白 + 1px 内高光 + 柔投影
                .glass(cornerRadius = GlassIconButtonSize / 2)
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
