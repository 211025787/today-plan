package com.focuslist.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Pool
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 计划图标选项：单色矢量图标 + 稳定 key。
 *
 * 采用 Material Symbols（Rounded 圆润系）——线条统一、端点圆角，正好贴合液态玻璃那套
 * 「单色细描边 + 彩色玻璃底」的观感。数据库里存的是 [PlanIconOption.key]（如 "run"），
 * 旧数据里的 emoji 仍按 emoji 渲染，保证兼容。
 *
 * @property key 持久化用的英文键
 * @property vector 图标矢量
 * @property emoji 兼容用的小图标（桌面小组件、纯文本场景）
 * @property tintHex 分组强调色：让选择器里每个图标都有颜色，又不至于五颜六色
 */
data class PlanIconOption(
    val key: String,
    val vector: ImageVector,
    val emoji: String,
    val tintHex: String
)

/** 计划图标池（顺序即添加计划弹层里的排列顺序，每行 6 个）。 */
val PlanIconOptions: List<PlanIconOption> = listOf(
    // 学习 / 思考
    PlanIconOption("book", Icons.Outlined.MenuBook, "📖", "#5B7CFA"),
    PlanIconOption("read", Icons.Outlined.AutoStories, "📚", "#5B7CFA"),
    PlanIconOption("write", Icons.Outlined.Edit, "✍️", "#5B7CFA"),
    PlanIconOption("brain", Icons.Outlined.Psychology, "🧠", "#5B7CFA"),
    PlanIconOption("idea", Icons.Outlined.Lightbulb, "💡", "#5B7CFA"),
    PlanIconOption("note", Icons.Outlined.Folder, "🗂", "#5B7CFA"),
    // 运动 / 健康
    PlanIconOption("run", Icons.Outlined.DirectionsRun, "🏃", "#F2764B"),
    PlanIconOption("gym", Icons.Outlined.FitnessCenter, "💪", "#F2764B"),
    PlanIconOption("bike", Icons.Outlined.DirectionsBike, "🚴", "#F2764B"),
    PlanIconOption("swim", Icons.Outlined.Pool, "🏊", "#F2764B"),
    PlanIconOption("yoga", Icons.Outlined.SelfImprovement, "🧘", "#F2764B"),
    PlanIconOption("ball", Icons.Outlined.SportsSoccer, "⚽", "#F2764B"),
    // 生活 / 作息
    PlanIconOption("coffee", Icons.Outlined.LocalCafe, "☕", "#3EA97C"),
    PlanIconOption("meal", Icons.Outlined.Restaurant, "🍳", "#3EA97C"),
    PlanIconOption("sleep", Icons.Outlined.Bedtime, "🛏️", "#3EA97C"),
    PlanIconOption("clean", Icons.Outlined.CleaningServices, "🧹", "#3EA97C"),
    PlanIconOption("care", Icons.Outlined.Spa, "🌱", "#3EA97C"),
    PlanIconOption("music", Icons.Outlined.Headphones, "🎧", "#3EA97C"),
    // 工作 / 输出
    PlanIconOption("code", Icons.Outlined.Laptop, "💻", "#7A6BF0"),
    PlanIconOption("goal", Icons.Outlined.CheckCircle, "🎯", "#7A6BF0"),
    PlanIconOption("chart", Icons.Outlined.BarChart, "📊", "#7A6BF0"),
    PlanIconOption("flag", Icons.Outlined.Flag, "📝", "#7A6BF0"),
    PlanIconOption("paint", Icons.Outlined.Palette, "🎨", "#7A6BF0"),
    PlanIconOption("instrument", Icons.Outlined.MusicNote, "🎸", "#7A6BF0"),
    // 出行 / 财务
    PlanIconOption("travel", Icons.Outlined.Public, "🌍", "#E0A02C"),
    PlanIconOption("flight", Icons.Outlined.Flight, "✈️", "#E0A02C"),
    PlanIconOption("photo", Icons.Outlined.PhotoCamera, "📷", "#E0A02C"),
    PlanIconOption("money", Icons.Outlined.Savings, "💰", "#E0A02C"),
    PlanIconOption("shop", Icons.Outlined.ShoppingCart, "🛒", "#E0A02C"),
    PlanIconOption("pet", Icons.Outlined.Pets, "🐱", "#E0A02C")
)

private val iconByKey: Map<String, ImageVector> = PlanIconOptions.associate { it.key to it.vector }

/** 旧数据里存的是 emoji，这里反查回矢量图标，历史计划也能统一成新图标风格。 */
private val iconByEmoji: Map<String, ImageVector> = buildMap {
    PlanIconOptions.forEach { put(it.emoji, it.vector) }
    // 老图标池 / 用户手选过的常见 emoji 也接上，避免这些计划在卡片上还留着彩色 emoji
    put("🪙", iconByKey.getValue("money"))
    put("💵", iconByKey.getValue("money"))
    put("🏋️", iconByKey.getValue("gym"))
    put("🚶", iconByKey.getValue("run"))
    put("📕", iconByKey.getValue("book"))
    put("✒️", iconByKey.getValue("write"))
    put("🖥️", iconByKey.getValue("code"))
    put("🎼", iconByKey.getValue("instrument"))
    put("🏖️", iconByKey.getValue("travel"))
    put("🗺️", iconByKey.getValue("travel"))
}

/**
 * 把数据库里的图标字段解析成矢量图标。
 *
 * @param icon 持久化值（新数据是 key，旧数据是 emoji）
 * @return 对应矢量；旧 emoji 或未知值返回 null，调用方回退成文本渲染
 */
fun planIconVector(icon: String): ImageVector? = iconByKey[icon] ?: iconByEmoji[icon]

/**
 * 把图标字段转成 emoji 兜底值：新数据查到映射，旧数据原样返回。
 *
 * @param icon 持久化值
 * @return emoji 文本
 */
fun planIconEmoji(icon: String): String =
    PlanIconOptions.firstOrNull { it.key == icon }?.emoji ?: icon


/**
 * 彩色图标徽章：圆角方块底（计划色 / 分组色渐变）+ 白色矢量符号 + 1px 内高光。
 *
 * 纯线条图标太单薄，这里做成「彩色小方块 + 白符号」，和参考稿里那种彩色小图标同档，
 * 且所有图标共用同一套矢量符号，不会像 emoji 那样风格各异。
 *
 * @param icon 图标字段
 * @param size 徽章边长
 * @param tint 徽章主色
 * @param modifier 修饰符
 */
@Composable
fun IconBadge(vector: ImageVector, side: Dp, tint: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(side * 0.3f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(side)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        androidx.compose.ui.graphics.lerp(tint, Color.White, 0.22f),
                        androidx.compose.ui.graphics.lerp(tint, Color.Black, 0.08f)
                    )
                )
            )
            .drawWithContent {
                drawContent()
                val stroke = 1.dp.toPx()
                val r = (side.toPx() * 0.3f - stroke / 2f).coerceAtLeast(0f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = stroke)
                )
            }
    ) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(side * 0.58f)
        )
    }
}

@Composable
fun PlanIconBadge(icon: String, side: Dp, tint: Color, modifier: Modifier = Modifier) {
    val vector = planIconVector(icon)
    if (vector == null) {
        Text(text = icon, fontSize = (side.value * 0.8f).sp, modifier = modifier)
        return
    }
    IconBadge(vector = vector, side = side, tint = tint, modifier = modifier)
}

/**
 * 计划图标渲染：新数据画矢量图标，旧数据（emoji）回退成文本。
 *
 * @param icon 数据库里的图标字段
 * @param size 图标边长
 * @param tint 图标颜色
 * @param modifier 修饰符
 */
@Composable
fun PlanIconView(icon: String, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    val vector = planIconVector(icon)
    if (vector != null) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
    } else {
        Text(text = icon, fontSize = (size.value * 0.9f).sp, modifier = modifier)
    }
}
