package com.focuslist.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.TripEntity
import com.focuslist.app.ui.theme.parseThemeColor
import com.focuslist.app.util.CalendarCategorySummary
import com.focuslist.app.util.CalendarMonthSummary
import com.focuslist.app.util.CalendarPlanDayProgress
import com.focuslist.app.util.CalendarSummary
import com.focuslist.app.util.PlanCategory
import java.util.Calendar

/** 日历卡片使用的明亮蓝色强调色。 */
private val CalendarBlue = Color(0xFF668CFF)

/** 完成状态使用的绿色。 */
private val CalendarDone = Color(0xFF35B98A)

/** 日卡中日期数字所在行的高度：压低一点，好让下面的事项行紧贴数字。 */
private val DayHeaderHeight = 16.dp

/** 日卡中单条事项行的高度：固定行高，事项从日期数字下方开始排，不再按剩余高度均分。 */
private val DayPlanRowHeight = 15.dp

/** 今天高亮的渐变起点色（紫）：日期数字块与整格扩散底色同源。 */
private val TodayGlowStart = Color(0xFF8A76FF)

/** 今天高亮的渐变终点色（蓝）。 */
private val TodayGlowEnd = Color(0xFF5B8CFF)

/** 今天卡片上的深一档文字色，保证淡紫底上仍可读。 */
private val TodayInk = Color(0xFF5B4ED0)

/**
 * 月度玻璃统计卡：左侧完成率圆环，右侧展示本月投入最多的四个计划。
 *
 * @param summary 月度计划完成统计
 * @param modifier 布局修饰符
 */
@Composable
internal fun CalendarMonthGlassCard(summary: CalendarMonthSummary, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(28.dp)
    val fill = if (dark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF2A2F49).copy(alpha = 0.55f),
                Color(0xFF20263C).copy(alpha = 0.38f)
            )
        )
    } else {
        // 面板里再叠一层白会发成「白板子」，这里只留很淡的一层，主要靠面板透出的色斑
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.42f),
                Color(0xFFF4F1FF).copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.32f)
            )
        )
    }
    Box(
        modifier = modifier
            .height(86.dp)
            .shadow(
                elevation = 14.dp,
                shape = shape,
                clip = false,
                ambientColor = CalendarBlue.copy(alpha = 0.16f),
                spotColor = Color(0xFFB9A8FF).copy(alpha = 0.20f)
            )
            .clip(shape)
            .background(fill)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.08f else 0.10f),
                        Color.Transparent
                    )
                )
            )
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
        ) {
            CompletionRing(percent = summary.percent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.widthIn(min = 82.dp)) {
                Text(
                    text = "本月完成率",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                )
                Text(
                    text = "${summary.completed} / ${summary.total} 项",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                summary.categories.forEach { category ->
                    CategoryStat(summary = category, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 月度完成率圆环，使用渐变描边和 700ms 进度动画。
 *
 * @param percent 完成百分比，范围 0..100
 */
@Composable
private fun CompletionRing(percent: Int) {
    val animatedProgress by animateFloatAsState(
        targetValue = percent.coerceIn(0, 100) / 100f,
        animationSpec = tween(durationMillis = 700),
        label = "monthCompletion"
    )
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 6.5.dp.toPx()
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(Color(0xFF6C8CFF), Color(0xFF9B8AFB), Color(0xFF6C8CFF))
                ),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "${percent.coerceIn(0, 100)}%",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 月度统计卡右侧的单个分类进度：分类图标 + 名称 + "完成 / 总数"。
 *
 * @param summary 分类月度统计
 * @param modifier 布局修饰符
 */
@Composable
private fun CategoryStat(summary: CalendarCategorySummary, modifier: Modifier = Modifier) {
    val tint = categoryTint(summary.category)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(25.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = categoryIcon(summary.category),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = summary.category.label,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = tint, fontWeight = FontWeight.Bold)) {
                    append("${summary.completed}")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append("/${summary.total}")
                }
            },
            fontSize = 9.5.sp,
            modifier = Modifier.padding(top = 1.dp)
        )
    }
}

/**
 * 分类对应的矢量图标。
 *
 * @param category 分类桶
 * @return 图标
 */
private fun categoryIcon(category: PlanCategory): ImageVector = when (category) {
    PlanCategory.SPORT -> Icons.AutoMirrored.Filled.DirectionsRun
    PlanCategory.STUDY -> Icons.AutoMirrored.Filled.MenuBook
    PlanCategory.FINANCE -> Icons.Default.MonetizationOn
    else -> Icons.Default.Apps
}

/**
 * 分类对应的强调色：运动绿、学习紫、理财橙、其他橙红。
 *
 * @param category 分类桶
 * @return 颜色
 */
private fun categoryTint(category: PlanCategory): Color = when (category) {
    PlanCategory.SPORT -> Color(0xFF2FA37C)
    PlanCategory.STUDY -> Color(0xFF7C6CF6)
    PlanCategory.FINANCE -> Color(0xFFF2A24A)
    else -> Color(0xFFEF8A4B)
}

/**
 * 月历中的玻璃日期卡片，展示日完成率、最多三个事项和底部渐变进度条。
 *
 * @param dayStart 当天 0 点时间戳
 * @param inMonth 是否属于当前展示月
 * @param isToday 是否今天
 * @param isSelected 是否为最后选中的日期
 * @param plans 当天生效计划
 * @param trips 当天旅游行程
 * @param secondsByPlan 计划 ID 到当天投入秒数的映射
 * @param onClick 点击日期回调
 * @param modifier 布局修饰符
 */
@Composable
internal fun CalendarGlassDayCell(
    dayStart: Long,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    plans: List<PlanEntity>,
    trips: List<TripEntity>,
    secondsByPlan: Map<Long, Long>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val planProgresses = remember(plans, secondsByPlan) {
        CalendarSummary.dayPlans(plans, secondsByPlan)
    }
    val daySummary = remember(plans, secondsByPlan) { CalendarSummary.day(plans, secondsByPlan) }
    val hasContent = plans.isNotEmpty() || trips.isNotEmpty()
    val dayNumber = remember(dayStart) {
        Calendar.getInstance().apply { timeInMillis = dayStart }.get(Calendar.DAY_OF_MONTH)
    }
    val shape = RoundedCornerShape(14.dp)
    val fill = if (dark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF30344B).copy(
                    alpha = when {
                        isSelected -> 0.82f
                        hasContent -> 0.58f
                        else -> 0.34f
                    }
                ),
                Color(0xFF222A40).copy(alpha = if (hasContent) 0.46f else 0.30f)
            )
        )
    } else {
        // 日卡在毛玻璃面板里，白色再压低一档：让面板后面的色斑能透过来，
        // 不要变成「面板里又贴一层白卡片」。
        Brush.linearGradient(
            listOf(
                Color.White.copy(
                    alpha = when {
                        isSelected -> 0.74f
                        hasContent -> 0.56f
                        else -> 0.26f
                    }
                ),
                Color(0xFFF4F5FF).copy(
                    alpha = when {
                        isSelected -> 0.50f
                        hasContent -> 0.28f
                        else -> 0.13f
                    }
                ),
                Color.White.copy(
                    alpha = when {
                        isSelected -> 0.48f
                        hasContent -> 0.38f
                        else -> 0.18f
                    }
                )
            )
        )
    }
    // 今天优先于选中：即使今天正好是选中日，也保留紫蓝高亮，只把描边加粗一档
    val borderColor = when {
        isToday -> TodayGlowEnd.copy(alpha = if (isSelected) 1f else 0.66f)
        isSelected -> CalendarBlue.copy(alpha = 0.98f)
        else -> Color.White.copy(alpha = if (dark) 0.16f else if (hasContent) 0.62f else 0.40f)
    }
    val borderWidth = when {
        isSelected -> 1.6.dp
        isToday -> 1.2.dp
        else -> 0.8.dp
    }
    // 今天整格压一层扩散渐变：左下角浓一点、左上角跟日期块呼应，一眼扫到当天
    val todayGlow = TodayGlowStart.copy(alpha = if (dark) 0.34f else 0.44f)
    val todayGlowSoft = TodayGlowEnd.copy(alpha = if (dark) 0.20f else 0.24f)

    BoxWithConstraints(
        modifier = modifier
            .padding(2.dp)
            .graphicsLayer { alpha = if (inMonth) 1f else 0.32f }
            .shadow(
                elevation = if (isSelected) 12.dp else if (isToday) 9.dp else if (hasContent) 6.dp else 1.dp,
                shape = shape,
                clip = false,
                ambientColor = CalendarBlue.copy(alpha = 0.18f),
                spotColor = CalendarBlue.copy(alpha = 0.24f)
            )
            .clip(shape)
            .background(fill)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.08f else 0.12f),
                        Color.Transparent
                    )
                )
            )
            // 扩散底色画在白雾之上，才不会被洗淡
            .drawBehind {
                if (isToday) {
                    // 左上角：托住日期块的柔和蓝光
                    val topCenter = Offset(size.width * 0.06f, size.height * 0.02f)
                    val topRadius = size.width * 0.85f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(todayGlowSoft, Color.Transparent),
                            center = topCenter,
                            radius = topRadius
                        ),
                        radius = topRadius,
                        center = topCenter
                    )
                    // 左下角：向外扩散的紫色主光
                    val center = Offset(size.width * 0.18f, size.height * 0.88f)
                    val radius = size.width * 1.35f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(todayGlow, Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            }
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            // 左边/上边多留 1dp：日期块贴着卡片圆角，留少了会被圆角切掉一个斜角
            .padding(start = 4.dp, end = 2.dp, top = 4.dp, bottom = 3.dp)
    ) {
        val maxItems = when {
            maxHeight >= 74.dp -> 3
            maxHeight >= 56.dp -> 2
            maxHeight >= 38.dp -> 1
            else -> 0
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(DayHeaderHeight)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            when {
                                isToday -> Brush.linearGradient(listOf(TodayGlowStart, TodayGlowEnd))
                                isSelected -> SolidColor(CalendarBlue)
                                else -> SolidColor(Color.Transparent)
                            }
                        )
                ) {
                    Text(
                        text = dayNumber.toString(),
                        fontSize = 10.sp,
                        // 行高压到 11sp：默认行距比 16dp 的日期块还高，数字会溢出到底下
                        lineHeight = 11.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected || isToday -> Color.White
                            else -> scheme.onSurface.copy(alpha = 0.88f)
                        }
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (daySummary.total > 0) {
                    Text(
                        text = "${daySummary.percent}%",
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isToday -> TodayInk
                            daySummary.percent >= 80 -> CalendarDone
                            else -> scheme.onSurface.copy(alpha = 0.68f)
                        }
                    )
                }
            }
            // 事项行紧接着日期数字往下排：行高固定、不再按剩余高度均分，
            // 否则每行文字在行内垂直居中，会把第一条事项推离日期数字一大截。
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val visiblePlans = planProgresses.take(maxItems)
                visiblePlans.forEach { progress ->
                    DayPlanRow(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth().height(DayPlanRowHeight)
                    )
                }
                trips.take((maxItems - visiblePlans.size).coerceAtLeast(0)).forEach { trip ->
                    DayTripRow(trip = trip)
                }
                val hiddenCount = planProgresses.size + trips.size - maxItems
                if (maxItems > 0 && hiddenCount > 0) {
                    Text(
                        text = "+$hiddenCount",
                        fontSize = 7.sp,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * 日卡中的单个规划行：整行就是一条迷你进度条，文字与图标直接落在条上。
 *
 * 配色和参考稿一致：底是柔和粉彩，文字统一用深墨色（所有行同一个色，不跟计划色跑），
 * 彩色只出现在 emoji 图标和进度填充上，整块日历才不会花。
 *
 * @param progress 该规划当日独立进度
 */
@Composable
private fun DayPlanRow(progress: CalendarPlanDayProgress, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val baseColor = parseThemeColor(progress.colorHex)
    val fraction = progress.percent.coerceIn(0, 100) / 100f
    // 轨道/填充都用实色而不是半透明叠色：半透明会跟卡片紫底混成发灰的浊色，配深色文字显脏。
    // 浅色下把计划色往白里提成柔和的粉彩，深色下往黑里压成暗调。
    // 0% 的行整行就是轨道，所以稍微留点色（不然是一根白条）；已有填充时轨道再压淡一点，突出进度。
    val trackColor = if (dark) {
        lerp(baseColor, Color.Black, if (fraction > 0f) 0.62f else 0.54f)
    } else {
        lerp(baseColor, Color.White, if (fraction > 0f) 0.90f else 0.76f)
    }
    val fillStart = if (dark) lerp(baseColor, Color.Black, 0.14f) else lerp(baseColor, Color.White, 0.44f)
    val fillEnd = if (dark) lerp(baseColor, Color.Black, 0.32f) else lerp(baseColor, Color.White, 0.58f)
    // 文字统一深墨色：彩色底 + 彩色字会显花，参考稿就是彩色底配同一档深色字
    val titleColor = if (dark) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            // 行高 15dp 用 4dp 圆角，接近参考稿那种「小圆角标签」
            .clip(RoundedCornerShape(4.dp))
            .drawBehind {
                drawRect(trackColor)
                if (fraction > 0f) {
                    val fillWidth = size.width * fraction
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(fillStart, fillEnd),
                            startX = 0f,
                            endX = fillWidth
                        ),
                        size = Size(fillWidth, size.height)
                    )
                }
            }
            .padding(start = 3.dp, end = 2.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${progress.category.label} · ${progress.title}，完成 ${progress.percent}%"
            }
    ) {
        // 左侧分类色条：3dp 宽的小圆角竖条。15dp 高的行里塞彩色 emoji 太碎太花，
        // 改成参考稿那种「一根实色小条」——颜色照样能分辨分类，但整行干净。
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(9.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(baseColor)
        )
        Text(
            text = progress.title,
            fontSize = 8.5.sp,
            // 固定紧凑行高：行高收到 15dp 后，默认行距会把文字压得偏下/发虚
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = titleColor,
            modifier = Modifier.weight(1f).padding(start = 4.dp)
        )
    }
}


/**
 * 日卡中的旅游行程行，行程不参与计划完成率计算。
 *
 * @param trip 旅游行程实体
 */
@Composable
private fun DayTripRow(trip: TripEntity) {
    val tripColor = parseThemeColor(trip.colorHex)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(15.dp)
            .padding(horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(RoundedCornerShape(50))
                .background(tripColor)
        )
        Text(
            text = trip.title,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
            modifier = Modifier.weight(1f).padding(start = 3.dp)
        )
    }
}

/**
 * 通用渐变进度条，提供半透明轨道和圆角进度填充。
 *
 * @param progress 进度比例，调用方传入 0..1，绘制时会再次约束范围
 * @param brush 进度填充渐变
 * @param trackBrush 轨道渐变；null 时使用默认浅灰轨道
 * @param modifier 布局修饰符
 */
@Composable
private fun GlassProgressBar(progress: Float, brush: Brush, modifier: Modifier = Modifier, trackBrush: Brush? = null) {
    val defaultTrack = Brush.horizontalGradient(
        listOf(
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
        )
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(trackBrush ?: defaultTrack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(brush)
        )
    }
}