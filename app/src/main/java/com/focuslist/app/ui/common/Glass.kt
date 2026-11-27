package com.focuslist.app.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focuslist.app.ui.theme.GlassDarkBorder
import com.focuslist.app.ui.theme.GlassDarkFill
import com.focuslist.app.ui.theme.GlassLightBorder
import com.focuslist.app.ui.theme.GlassLightFill

/**
 * 全应用毛玻璃背景：浅色底 + 四角鲜艳色斑（粉 / 紫 / 蓝 / 橙）。
 *
 * 色斑用径向渐变自然衰减，观感等于 `backdrop-filter: blur(16px) saturate(180%)` 后的色块。
 * 所有页面共用同一层背景，切换页面时色斑不动，页面上的玻璃面板都从这层色斑上「透」出来。
 *
 * @param modifier 布局修饰符
 * @param content 页面内容
 */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val dark = isSystemInDarkTheme()

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 底色：近白（深色下深靛蓝），色斑画在上面
            drawRect(if (dark) Color(0xFF11131F) else Color(0xFFF6F4FD))

            val blobs = if (dark) {
                listOf(
                    Color(0xFF7B5CFF) to 0.46f,
                    Color(0xFF2A7FFF) to 0.42f,
                    Color(0xFFFF4D8D) to 0.32f,
                    Color(0xFF17C3B2) to 0.28f
                )
            } else {
                listOf(
                    Color(0xFFFF6FA8) to 0.46f,
                    Color(0xFF7C5CFF) to 0.46f,
                    Color(0xFF2FB8FF) to 0.42f,
                    Color(0xFFFFA23D) to 0.38f
                )
            }
            // 四个色斑铺满四角、略微探到中间：面板下面的那半块也要有颜色，
            // 半透明白才会把颜色「洗」成磨砂效果，否则面板和背景分不出来。
            val spots = listOf(
                Offset(w * 0.02f, h * 0.02f) to w * 0.92f,
                Offset(w * 1.02f, h * 0.22f) to w * 0.86f,
                Offset(w * -0.02f, h * 0.72f) to w * 0.88f,
                Offset(w * 1.02f, h * 0.96f) to w * 0.90f
            )
            blobs.forEachIndexed { index, (color, alpha) ->
                val (center, radius) = spots[index]
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
        content()
    }
}

/**
 * 毛玻璃容器修饰符：半透明白底 + 1px 内高光 + 柔和投影。
 *
 * 对应 Web 的 frosted glass panel：
 * `background: rgba(255,255,255,.16)` / `1px inner white highlight` / `soft drop shadow`。
 * 底下那层鲜艳色斑透过面板被「洗淡」，就是磨砂玻璃的观感。
 *
 * @param cornerRadius 圆角，默认 20dp
 * @param fillAlpha 覆盖默认填充白度（0..1）；浮在复杂地图上时可调高保证可读性
 * @return 修饰符
 */
@Composable
fun Modifier.glass(cornerRadius: Dp = 20.dp, fillAlpha: Float? = null): Modifier {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val fill = when {
        fillAlpha != null -> Color.White.copy(alpha = fillAlpha)
        dark -> GlassDarkFill
        else -> GlassLightFill
    }
    // 1px 内高光：上沿亮、下沿弱，是毛玻璃「透光边」的关键
    val highlightTop = if (dark) GlassDarkBorder else GlassLightBorder
    val highlightBottom = Color.White.copy(alpha = if (dark) 0.10f else 0.22f)
    // soft drop shadow：蓝紫调，别发黑
    val shadowColor = if (dark) Color.Black else Color(0xFF4A3FA8)
    return this
        .shadow(
            elevation = 8.dp,
            shape = shape,
            clip = false,
            ambientColor = shadowColor.copy(alpha = if (dark) 0.22f else 0.10f),
            spotColor = shadowColor.copy(alpha = if (dark) 0.26f else 0.14f)
        )
        .clip(shape)
        .background(fill)
        // 顶部一层淡白光：模拟 saturate(180%) 带来的提亮通透感
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.05f else 0.16f),
                    Color.Transparent
                )
            )
        )
        .drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            val radius = (cornerRadius.toPx() - stroke / 2f).coerceAtLeast(0f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(highlightTop, highlightBottom)),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = stroke)
            )
        }
}

/**
 * 毛玻璃面板：一块比卡片更大的玻璃容器，用来承载整块内容区（首页日历、设置页、统计页等）。
 *
 * @param modifier 布局修饰符
 * @param corner 圆角
 * @param content 面板内容
 */
@Composable
fun FrostedGlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.glass(cornerRadius = corner)) {
        content()
    }
}

/**
 * 底部弹层 / 对话框的容器色：高白度半透明。
 *
 * 弹层压在内容之上，白度要比页面级面板高得多才读得清文字，
 * 但仍留一成左右的透光，保持和整页同一套毛玻璃语言。
 *
 * @return 容器色
 */
@Composable
fun sheetGlassColor(): Color {
    val dark = isSystemInDarkTheme()
    return if (dark) Color(0xFF1F1F26).copy(alpha = 0.97f) else Color.White.copy(alpha = 0.97f)
}

/**
 * 玻璃卡片：iOS 风格的通透内容容器。
 *
 * @param modifier 布局修饰符
 * @param cornerRadius 圆角，默认 20dp
 * @param fillAlpha 覆盖默认玻璃填充白度；浮在复杂地图上时可调高保证可读性
 * @param content 卡片内容
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    fillAlpha: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.glass(cornerRadius, fillAlpha)) {
        content()
    }
}

/**
 * 弹层用的「磨砂玻璃片」：`rgba(255,255,255,.16)` + `blur/saturate 后的鲜艳色斑` + 1px 内高光 + 柔和投影。
 *
 * Compose 没有 `backdrop-filter`（无法采样背后的像素做模糊），所以这里在面板内部
 * 直接画一层「大而柔的高饱和色斑」当作已被模糊的背景，再压 16% 白 —— 视觉上就是
 * 一块透出彩色光斑的磨砂玻璃，同时保证文字仍然可读。
 *
 * @param corner 圆角
 * @param topOnly 只圆上方两角（底部弹层用）
 * @return 修饰符
 */
@Composable
fun Modifier.frostedPanel(corner: Dp = 24.dp, topOnly: Boolean = false): Modifier {
    val dark = isSystemInDarkTheme()
    val shape = if (topOnly) {
        RoundedCornerShape(topStart = corner, topEnd = corner)
    } else {
        RoundedCornerShape(corner)
    }
    // 面板自带的彩色光斑（模拟 blur(16px) saturate(180%) 之后的背景）
    val blobs = if (dark) {
        listOf(
            Color(0xFF7B5CFF) to 0.34f,
            Color(0xFF2A7FFF) to 0.28f,
            Color(0xFFFF4D8D) to 0.22f
        )
    } else {
        listOf(
            Color(0xFFFF6FA8) to 0.34f,
            Color(0xFF7C5CFF) to 0.32f,
            Color(0xFF2FB8FF) to 0.26f,
            Color(0xFFFFA23D) to 0.24f
        )
    }
    val base = if (dark) Color(0xFF14141F) else Color(0xFFFBF9FF)
    val shadowColor = if (dark) Color.Black else Color(0xFF4A3FA8)

    return this
        .shadow(
            elevation = 20.dp,
            shape = shape,
            clip = false,
            ambientColor = shadowColor.copy(alpha = if (dark) 0.26f else 0.16f),
            spotColor = shadowColor.copy(alpha = if (dark) 0.30f else 0.22f)
        )
        .clip(shape)
        .drawBehind {
            val w = size.width
            val h = size.height
            drawRect(base)
            // 四个角各放一团柔光，中间留白，避免整块糊成一片
            val spots = listOf(
                Offset(-w * 0.05f, -h * 0.10f) to w * 0.95f,
                Offset(w * 1.05f, h * 0.05f) to w * 0.90f,
                Offset(-w * 0.05f, h * 1.05f) to w * 0.90f,
                Offset(w * 1.05f, h * 1.05f) to w * 0.85f
            )
            blobs.forEachIndexed { index, (color, alpha) ->
                val (center, radius) = spots[index]
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
            // background: rgba(255,255,255,.16)
            drawRect(Color.White.copy(alpha = if (dark) 0.10f else 0.16f))
        }
        .drawWithContent {
            drawContent()
            // 1px inner white highlight
            val stroke = 1.dp.toPx()
            val r = (corner.toPx() - stroke / 2f).coerceAtLeast(0f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.36f else 0.88f), Color.White.copy(alpha = if (dark) 0.10f else 0.26f))
                ),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = stroke)
            )
        }
}
