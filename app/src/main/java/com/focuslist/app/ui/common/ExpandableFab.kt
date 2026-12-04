package com.focuslist.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * 菜单项的视觉语气。
 */
enum class FabItemTone {
    /** 普通项：中性配色。 */
    NORMAL,

    /** 主操作：主题色淡底 + 加粗，一眼看到这是最常用的入口。 */
    PRIMARY,

    /** 破坏性操作：红色描边/文字，和新建类操作拉开距离，避免误触。 */
    DANGER
}

/**
 * 展开菜单项。
 *
 * @property icon 项图标（emoji 文本）
 * @property label 项文案（展示与无障碍提示）
 * @property onClick 点击回调
 * @property subtitle 一句话说明「点进去会发生什么」；为空则只显示标题
 * @property tone 视觉语气，见 [FabItemTone]
 */
data class FabMenuItem(
    val icon: String,
    val label: String,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val tone: FabItemTone = FabItemTone.NORMAL
)

/**
 * 菜单分组：一组同类操作（新建 / 管理），带小标题，组与组之间一条细分割线。
 *
 * @property title 组标题；为空表示不画标题
 * @property items 组内菜单项
 */
data class FabMenuSection(val title: String = "", val items: List<FabMenuItem>)

/**
 * 锚点下方右对齐的弹出位置提供器：菜单从按钮右下角向下展开，右边缘与按钮对齐。
 */
private val BelowEndProvider = object : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset(
        x = anchorBounds.right - popupContentSize.width,
        y = anchorBounds.bottom
    )
}

/** 菜单宽度：定宽而不是跟着内容撑，标题、副标题才能对整齐。 */
private val MenuWidth = 252.dp

/**
 * 右上角功能按钮：渐变圆形（Apps 网格图标），点击向下展开玻璃胶囊菜单。
 *
 * 菜单用「分组 + 副标题」组织：新建类在上、管理类在下，中间一条分割线；
 * 主操作（一句话建计划）用主题色淡底突出，删除类用红色表示破坏性操作。
 * 展开时按钮图标变成 ✕，一眼能看出「再点一下就是收起」。
 *
 * 用 Popup 实现浮层，不受 TopAppBar 裁剪限制。
 *
 * @param sections 分组后的菜单内容
 * @param modifier 布局修饰符
 * @param prominent 是否使用渐变主色大按钮；false 时改为轻量玻璃按钮
 */
@Composable
fun ExpandableFab(
    sections: List<FabMenuSection>,
    modifier: Modifier = Modifier,
    prominent: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    // 主按钮渐变色：主题色到稍透亮，配阴影突出悬浮感
    val primary = MaterialTheme.colorScheme.primary
    Box(modifier = modifier) {
        // 默认保留渐变主按钮；日历页复用顶栏那套玻璃圆按钮，避免各写一份导致大小不一致。
        if (prominent) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(primary, primary.copy(alpha = 0.72f)),
                            start = Offset(0f, 0f),
                            end = Offset.Infinite
                        )
                    )
                    .clickable { expanded = !expanded }
                    .semantics { contentDescription = if (expanded) "收起功能菜单" else "功能菜单" }
            ) {
                FabGlyph(expanded = expanded, tint = Color.White)
            }
        } else {
            GlassCircleIconButton(
                icon = if (expanded) Icons.Default.Close else Icons.Default.Apps,
                contentDescription = if (expanded) "收起功能菜单" else "功能菜单",
                onClick = { expanded = !expanded }
            )
        }
        // 向下展开的玻璃胶囊菜单：Popup 浮层不受父容器裁剪
        if (expanded) {
            Popup(
                popupPositionProvider = BelowEndProvider,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Column(
                    modifier = Modifier
                        .width(MenuWidth)
                        // 拟态玻璃：无色模式（tinted = false）只铺中性白底 + 白色渐变霜面 + 1px 内高光 + 投影，
                        // 不带任何彩色光斑。底压到 96%：这一版每项带副标题、字更多，
                        // 86% 时下层的日期与金额会透上来跟文字叠在一起，读起来很脏
                        .frostedPanel(corner = 24.dp, baseAlpha = 0.96f, tinted = false)
                        .padding(vertical = 6.dp, horizontal = 6.dp)
                ) {
                    sections.forEachIndexed { index, section ->
                        if (index > 0) {
                            // 组间分割线：短短一条居中，比通栏细线轻
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                            )
                        }
                        if (section.title.isNotEmpty()) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
                            )
                        }
                        section.items.forEach { item ->
                            FabMenuRow(item = item) {
                                expanded = false
                                item.onClick()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 主按钮里的图标：展开时把 Apps 换成 ✕，明确「再点一下收起」。 */
@Composable
private fun FabGlyph(expanded: Boolean, tint: Color) {
    Icon(
        imageVector = if (expanded) Icons.Default.Close else Icons.Default.Apps,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp)
    )
}

/**
 * 单行菜单项：emoji 圆 + 标题 + 可选副标题。
 *
 * @param item 菜单项数据
 * @param onClick 点击回调
 */
@Composable
private fun FabMenuRow(item: FabMenuItem, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val danger = Color(0xFFD0503F)
    val accent = when (item.tone) {
        FabItemTone.PRIMARY -> scheme.primary
        FabItemTone.DANGER -> danger
        FabItemTone.NORMAL -> scheme.onSurface.copy(alpha = 0.82f)
    }
    val background = when (item.tone) {
        FabItemTone.PRIMARY -> scheme.primary.copy(alpha = 0.12f)
        FabItemTone.DANGER -> danger.copy(alpha = 0.06f)
        FabItemTone.NORMAL -> Color.Transparent
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics { contentDescription = item.label }
    ) {
        // emoji 小圆：主操作/危险操作用各自的淡底，普通项用中性淡底
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    when (item.tone) {
                        FabItemTone.PRIMARY -> scheme.primary.copy(alpha = 0.14f)
                        FabItemTone.DANGER -> danger.copy(alpha = 0.10f)
                        FabItemTone.NORMAL -> scheme.onSurface.copy(alpha = 0.06f)
                    }
                )
        ) {
            Text(text = item.icon, style = MaterialTheme.typography.titleMedium)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.tone == FabItemTone.NORMAL) FontWeight.Medium else FontWeight.SemiBold,
                color = accent
            )
            if (item.subtitle != null) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = scheme.onSurfaceVariant.copy(alpha = if (item.tone == FabItemTone.NORMAL) 0.72f else 0.85f)
                )
            }
        }
    }
}
