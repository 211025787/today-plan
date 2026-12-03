package com.focuslist.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 全站统一的毛玻璃对话框。
 *
 * 替代直接使用 `AlertDialog`：容器换成 [frostedPanel]（16% 白 + 鲜艳光斑 + 1px 内高光 + 柔和投影），
 * 标题 / 正文 / 按钮的排版保持 Material 习惯，这样每处弹窗都不再是一块死白的方块。
 *
 * @param onDismissRequest 关闭回调
 * @param title 标题行
 * @param text 正文
 * @param confirmButton 确认按钮
 * @param dismissButton 取消按钮
 * @param modifier 修饰符
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 32.dp)
                // 无色磨砂玻璃：不带彩色光斑，只留中性白底 + 白霜 + 内高光 + 投影
                .frostedPanel(corner = 28.dp, baseAlpha = 0.95f, tinted = false)
                .padding(horizontal = 22.dp, vertical = 20.dp)
        ) {
            Column {
                if (title != null) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurface
                    ) {
                        title()
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                }
                if (text != null) {
                    // 不再强制套 verticalScroll：调用方的正文里若已有 LazyColumn / 可滚动列表，
                    // 两层滚动会撞上「infinite maximum height」直接崩（删除计划弹窗就是这么崩的）。
                    Column(modifier = Modifier.fillMaxWidth()) {
                        text()
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

/**
 * 对话框标题（统一字号与颜色，避免各处重复写 style）。
 *
 * @param value 标题文案
 */
@Composable
fun AppDialogTitle(value: String) {
    Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
}
