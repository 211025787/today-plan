package com.focuslist.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 全站统一的毛玻璃底部弹层。
 *
 * 容器本身透明，内容区由 [frostedPanel] 铺一层「16% 白 + 鲜艳光斑 + 1px 内高光」的磨砂玻璃，
 * 这样所有底部弹层（添加计划、备注、行程、铃声、成就详情…）都是同一套观感。
 *
 * @param onDismissRequest 关闭回调
 * @param sheetState 弹层状态
 * @param modifier 修饰符
 * @param dragHandle 是否显示顶部拖拽条
 * @param content 弹层内容
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    dragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.18f),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 无色磨砂玻璃：中性白底 88% + 上下淡白霜面 + 1px 内高光 + 投影，
                // 不带彩色光斑；下层日历只透出一层极淡的明暗（和右上角菜单同一套观感）
                .frostedPanel(corner = 28.dp, topOnly = true, baseAlpha = 0.95f, tinted = false)
        ) {
            if (dragHandle) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.Black.copy(alpha = 0.16f))
                    )
                }
            }
            content()
        }
    }
}
