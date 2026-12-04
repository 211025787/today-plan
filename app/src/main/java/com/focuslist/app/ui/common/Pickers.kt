package com.focuslist.app.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.MaterialTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focuslist.app.ui.common.AppDialog
import com.focuslist.app.ui.common.sheetGlassColor
import com.focuslist.app.util.DateUtils
import androidx.compose.ui.unit.sp
import java.util.Calendar

/**
 * 日期选择对话框封装。
 *
 * 选中项在 Material3 里是按 **UTC 日历日** 算的，这里统一用
 * [DateUtils.localDayToUtcDay] / [DateUtils.utcDayToLocalDay] 换算，
 * 保证「打开时停在哪天」「确定后落在哪天」都是本地的同一天。
 *
 * @param initialMillis 初始选中日期时间戳（本地 0 点）；null 表示今天
 * @param onDismiss 取消回调
 * @param onConfirm 确认回调，参数为所选日期**本地** 0 点时间戳
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogWrapper(initialMillis: Long?, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val today = DateUtils.startOfDay(System.currentTimeMillis())
    val state = rememberDatePickerState(
        initialSelectedDateMillis = DateUtils.localDayToUtcDay(initialMillis ?: today)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onConfirm(DateUtils.utcDayToLocalDay(it)) }
            }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    ) {
        DatePicker(state = state)
    }
}

/**
 * 日期范围选择对话框：一次点击就能同时选起止两天，不用先选开始再选结束。
 *
 * @param initialStart 初始开始日期；null 表示今天
 * @param initialEnd 初始结束日期；null 表示不预选
 * @param onDismiss 取消回调
 * @param onConfirm 确认回调，参数为（开始 0 点, 结束 0 点）
 */
private val rangeDateFmt = SimpleDateFormat("M/d", Locale.CHINA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangePickerDialogWrapper(
    initialStart: Long?,
    initialEnd: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStart,
        initialSelectedEndDateMillis = initialEnd
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                // 无色磨砂玻璃，和底部弹层、右上角菜单保持一致
                .frostedPanel(corner = 28.dp, baseAlpha = 0.95f, tinted = false)
        ) {
            DateRangePicker(
                state = state,
                modifier = Modifier.fillMaxWidth().height(470.dp),
                showModeToggle = false,
                colors = DatePickerDefaults.colors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Text(
                        text = "选择执行区间",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 18.dp)
                    )
                },
                headline = {
                    // 默认标题是全角日期，窄屏会折成两行；这里用短格式压成一行
                    val start0 = state.selectedStartDateMillis
                    val end0 = state.selectedEndDateMillis
                    val text = if (start0 != null && end0 != null) {
                        "${rangeDateFmt.format(Date(start0))} – ${rangeDateFmt.format(Date(end0))}"
                    } else {
                        "点两个日期，一次选完"
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 24.dp, bottom = 10.dp)
                    )
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                TextButton(onClick = {
                    val start0 = state.selectedStartDateMillis
                    val end0 = state.selectedEndDateMillis ?: start0
                    if (start0 != null && end0 != null) onConfirm(start0, end0)
                }) { Text("确定") }
            }
        }
    }
}

/**
 * 时钟轮盘式时间选择（Material3 的 `TimePicker`），保留给需要表盘的地方。
 *
 * @param initialMillis 提供初始时分的时间戳；null 表示 09:00
 * @param onDismiss 取消回调
 * @param onConfirm 确认回调，参数为（小时, 分钟）
 * @param title 对话框标题
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogWrapper(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
    title: String = "选择时间"
) {
    val cal = Calendar.getInstance()
    if (initialMillis != null) {
        cal.timeInMillis = initialMillis
    } else {
        cal.set(Calendar.HOUR_OF_DAY, 9)
        cal.set(Calendar.MINUTE, 0)
    }
    val initialHour = cal.get(Calendar.HOUR_OF_DAY)
    val initialMinute = cal.get(Calendar.MINUTE)
    // 用 remember 而不是 rememberSaveable：下次再打开时应当回到传入的时间，
    // 而不是沿用上一次在这个页面选过的时/分
    val state = remember(initialMillis, initialHour, initialMinute) {
        TimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    }

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            TimePicker(state = state)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 滚轮式时间选择：上下滑动时 / 分两列数字，中间一行高亮。
 *
 * 比表盘更适合「几点出发」这种只需要精确到分的设置：
 * 不用转圈对准，直接上下滚，停下自动吸附到最近的数字。
 *
 * @param initialHour 初始小时（0-23）
 * @param initialMinute 初始分钟（0-59）
 * @param onDismiss 取消回调
 * @param onConfirm 确认回调，参数为（小时, 分钟）
 * @param title 对话框标题
 */
@Composable
fun WheelTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
    title: String = "选择时间"
) {
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                WheelColumn(
                    values = 0..23,
                    selected = hour,
                    onSelected = { hour = it }
                )
                Text(
                    text = ":",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                WheelColumn(
                    values = 0..59,
                    selected = minute,
                    onSelected = { minute = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 单列数字滚轮：可视 5 行，中间一行是选中值。
 *
 * @param values 数字范围
 * @param selected 初始选中值
 * @param onSelected 停止滚动后回调当前值
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelColumn(
    values: IntRange,
    selected: Int,
    onSelected: (Int) -> Unit
) {
    val itemHeight = 40.dp
    val visibleCount = 5
    // 用 remember 而不是 rememberLazyListState：每次打开都从传入的时分开始，
    // 不沿用上一次在这个页面滚到的位置
    val state = remember {
        LazyListState(firstVisibleItemIndex = (selected - values.first).coerceAtLeast(0))
    }
    val snap = rememberSnapFlingBehavior(lazyListState = state)
    // 滚动停下后把「第一行可见项」当选中值（contentPadding 让它正好落在中间高亮行）
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }
            .collect { index ->
                onSelected((values.first + index).coerceIn(values.first, values.last))
            }
    }
    Box(
        modifier = Modifier
            .width(76.dp)
            .height(itemHeight * visibleCount)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
    ) {
        // 中间高亮带
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
        )
        LazyColumn(
            state = state,
            flingBehavior = snap,
            contentPadding = PaddingValues(vertical = itemHeight * (visibleCount / 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(values.toList()) { value ->
                val active = value == selected
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "%02d".format(value),
                        fontSize = if (active) 23.sp else 18.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        }
                    )
                }
            }
        }
    }
}

/**
 * 将"日期 0 点 + 时分"合成完整时间戳。
 *
 * @param dayStart 当天 0 点时间戳
 * @param hour 小时（0-23）
 * @param minute 分钟（0-59）
 * @return 合成后的毫秒时间戳
 */
fun combineDayAndTime(dayStart: Long, hour: Int, minute: Int): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = dayStart
    cal.set(Calendar.HOUR_OF_DAY, hour)
    cal.set(Calendar.MINUTE, minute)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
