package com.focuslist.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.TripEntity
import com.focuslist.app.ui.common.GlassCard
import com.focuslist.app.ui.theme.LocalIsDarkTheme
import com.focuslist.app.ui.theme.parseThemeColor
import com.focuslist.app.util.CalendarCategorySummary
import com.focuslist.app.util.CalendarMonthSummary
import com.focuslist.app.util.CalendarPlanDayProgress
import com.focuslist.app.util.CalendarSummary
import com.focuslist.app.util.Money
import com.focuslist.app.util.PlanCategory
import java.util.Calendar

/**
 * 日格高亮圆角：跟设置页卡片同一套「小圆角玻璃块」语言，但格子更小，所以收窄到 12dp。
 */
private val DayCellShape = RoundedCornerShape(12.dp)

/**
 * 日期那一行的高度（也是日期数字的占位盒）。
 *
 * 18dp 时数字离顶部 5dp、离第一条事项 8dp，上一版看起来"数字吊在半空"。
 * 收到 14dp 后整行上移 4dp，配合 [DayNumberOffsetY] 把数字往下压一点，
 * 顶部留白和到第一条进度条的距离就一样了（各约 4.5dp）。
 */
private val DayDateRowHeight = 14.dp

/**
 * 日期数字在占位盒里再往下挪的距离。
 *
 * 12sp 的行盒是上下对称的，但数字没有下伸部分（descender），墨迹实际贴在行盒顶部，
 * 所以几何居中看起来偏高 1.5dp 左右——往下挪这么多才是"看起来"居中。
 */
private val DayNumberOffsetY = 1.dp

/** 格子内容的内边距：左右同为 2.5dp，这样每行进度条两端的留白跟格子边框完全一致。 */
private val DayContentStart = 2.5.dp
private val DayContentEnd = 2.5.dp
private val DayContentTop = 2.dp
private val DayContentBottom = 2.dp

/** 日期行相对内容区再往右缩的距离，凑够 6dp 好躲开格子圆角。 */
private val DayNumberInset = 3.5.dp

/** 事项行左侧分类色条的宽高（3×8dp），颜色即计划色原色。 */
private val PlanBarWidth = 3.dp
private val PlanBarHeight = 8.dp

/** 单条事项行的高度上限：再高一条就顶掉下面半条了。 */
private val PlanLabelHeight = 18.dp

/** 行高下限：行数按格子高度算，行高可以在这个值和上限之间浮动，再低文字就贴上下了。 */
private val MinPlanLabelHeight = 12.dp

/** 事项行之间的最小间隙：行块本身已经很高，这里只留一道细缝。 */
private val PlanLabelGap = 1.5.dp

/**
 * 行间最大间隙。
 *
 * 行高被 [PlanLabelHeight] 封顶后，格子底下会剩一截空白（5 条时实测空出 8dp）。
 * 现在把余量按行分摊到间距上，最多摊到 3dp——间距再大行就散成一块块互不相干的了。
 * 这样 5 条时正好从日期行铺到格子底边，不多不少。
 */
private val PlanLabelMaxGap = 3.dp

/** 日期光晕的横向/纵向半径：横向铺得开，纵向收在日期行里，绝不压到下面的进度条上。 */
private val GlowRadiusX = 18.dp
private val GlowRadiusY = 6.5.dp

/**
 * 一个格子里最多画几条进度条。
 *
 * 再多的话每行会被压到 11.5dp 以下（字都糊了），同一格里也分不出主次；
 * 超出的条数收进右上角的「+N」，点进当天就能看全。
 */
private const val MaxPlanRows = 5


/**
 * 月度统计卡：左侧完成率圆环，右侧展示本月投入最多的四个计划。
 *
 * 直接复用全站共用的 [GlassCard]（半透明白 + 1px 内高光 + 蓝紫柔投影），
 * 与「我的」页的入口卡是同一块玻璃，首页不再单独长出一套白底卡。
 *
 * @param summary 月度计划完成统计
 * @param modifier 布局修饰符
 */
@Composable
internal fun CalendarMonthGlassCard(
    summary: CalendarMonthSummary,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.height(86.dp),
        cornerRadius = 22.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            CompletionRing(percent = summary.percent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.widthIn(min = 80.dp)) {
                Text(
                    text = "本月完成率",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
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
    val ringDark = LocalIsDarkTheme.current
    val trackColor = if (ringDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(54.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 6.dp.toPx()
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
                    if (ringDark) {
                        listOf(Color(0xFF8AA4FF), Color(0xFFB7A8FF), Color(0xFF8AA4FF))
                    } else {
                        listOf(Color(0xFF6C8CFF), Color(0xFF9B8AFB), Color(0xFF6C8CFF))
                    }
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
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 月度统计卡右侧的单个分类进度：分类图标 + 名称 + 数值。
 *
 * 数值分两种画法：运动 / 学习 / 其他是「完成 / 总数」；**理财看钱**——
 * 当月支出与收入各一行（`支 ¥1,200` / `收 ¥3,000`），不再显示一个永远为 0 的完成率。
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
                .background(tint.copy(alpha = 0.16f))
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
            // 不写 lineHeight 会继承 bodyLarge 的 24sp 行盒：10.5sp 的小字占掉 24dp，
            // 理财那两行金额就会被挤出卡片下沿（实测第二行只露出半截）
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.padding(top = 2.dp)
        )
        if (summary.isMoney) {
            // 深色玻璃上 9sp 小字需要更亮一档才读得清，浅色用稍重的一档
            val isDark = LocalIsDarkTheme.current
            val expenseTone = if (isDark) Color(0xFFF2836F) else Color(0xFFD9503C)
            val incomeTone = if (isDark) Color(0xFF5FCB97) else Color(0xFF2E9E6B)
            // 只有一边有金额时就只画一行，不占着一个空位写「收 ¥0」
            if (summary.expenseCents != 0L) {
                CategoryMoneyLine(
                    label = "支",
                    cents = summary.expenseCents,
                    tone = expenseTone,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            if (summary.incomeCents != 0L) {
                CategoryMoneyLine(
                    label = "收",
                    cents = summary.incomeCents,
                    tone = incomeTone,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        } else {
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
}

/**
 * 统计卡里的一行金额：`支 ¥1,200` / `收 ¥3,000`。
 *
 * 分类列只有 70dp 宽，所以金额走 [Money.compact] 的紧凑写法（一万以上压成「万」），
 * 方向用「支 / 收」一个字加颜色说清，不再叠一个符号。
 */
@Composable
private fun CategoryMoneyLine(
    label: String,
    cents: Long,
    tone: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = tone, fontWeight = FontWeight.Bold)) { append("$label ") }
            append(Money.compact(cents))
        },
        fontSize = 9.sp,
        lineHeight = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
        modifier = modifier
    )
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
 * 月历中的日期格：日期数字 + 事项标签行。
 *
 * 跟设置页同一套玻璃语言：格子本身不画白卡、不描边，日期数字保持素净；
 * 只有「今天 / 选中」铺一层很淡的主色圆角底，并把日期数字落成一枚实心主色胶囊，
 * 让视线先落在那一天上。事项行是「细色条 + 淡色底 + 标题」三样，
 * 不再叠进度填充，避免 42 个格子一起变成彩色花块。
 *
 * @param dayStart 当天 0 点时间戳
 * @param inMonth 是否属于当前展示月
 * @param isToday 是否今天
 * @param isSelected 是否为最后选中的日期
 * @param plans 当天生效计划
 * @param trips 当天旅游行程
 * @param secondsByPlan 计划 ID 到当天投入秒数的映射（保留参数以沿用既有调用方）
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
    amountByPlan: Map<Long, Long> = emptyMap(),
    /** 当天记录里的目标时长快照 */
    goalByPlan: Map<Long, Int> = emptyMap(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val planProgresses = remember(plans, secondsByPlan, amountByPlan, goalByPlan) {
        CalendarSummary.dayPlans(plans, secondsByPlan, amountByPlan, goalByPlan)
    }
    val dayNumber = remember(dayStart) {
        Calendar.getInstance().apply { timeInMillis = dayStart }.get(Calendar.DAY_OF_MONTH)
    }
    // 今天和「点选的日期」要能一眼分开，所以给两套不同的画法：
    //   今天   = 被点亮：底色最浓 + 1.5dp 实线描边 + 日期背后一团光晕
    //   选中   = 只是被框住：极淡底色 + 1dp 细描边 + 没有光晕
    // 两者落在同一天时按「今天」画（今天本来就得第一时间看见）。
    val isTodayCell = isToday
    val isSelectedOnly = isSelected && !isToday
    val highlighted = isTodayCell || isSelectedOnly
    val highlightFill = if (isTodayCell) {
        scheme.primary.copy(alpha = if (dark) 0.28f else 0.18f)
    } else {
        scheme.primary.copy(alpha = if (dark) 0.12f else 0.07f)
    }
    val highlightBorder = scheme.primary.copy(
        alpha = when {
            isTodayCell -> if (dark) 0.62f else 0.50f
            else -> if (dark) 0.40f else 0.30f
        }
    )
    val highlightBorderWidth = if (isTodayCell) 1.5.dp else 1.dp

    BoxWithConstraints(
        modifier = modifier
            // 留一点缝，让高亮块之间不粘在一起；普通格完全透明，不切碎整块玻璃
            .padding(1.5.dp)
            .clip(DayCellShape)
            .background(if (highlighted) highlightFill else Color.Transparent)
            // 光晕画在「已裁剪的整格」这一层：以前画在内容层上，而内容层自带内边距，
            // 裁剪边界落在格子内侧 —— 顶上会先露出一条平色带、再突变到最亮（放大后能直接看到直边）。
            // 挪到这里后边界正好是格子自己的圆角轮廓，衰减只会在格子边缘结束。
            // 只有「今天」才发光：选中日只是被框住，一发光就和今天分不出来了
            .drawBehind {
                if (isTodayCell) {
                    // 光晕是一枚横向铺开、纵向压扁的椭圆：
                    // 圆心对准日期数字，纵向半径只到日期行的下沿就衰减完，
                    // 所以它绝不会压到下面那几条进度条上（第一版的圆形光晕往下渗，
                    // 半透明的事项底会把它透出来，看着像把进度条盖住了一层颜色）。
                    val radius = GlowRadiusX.toPx()
                    val center = Offset(
                        x = DayContentStart.toPx() + DayNumberInset.toPx() + DayDateRowHeight.toPx() / 2f,
                        // 纵向圆心跟数字墨迹的实际中心对齐（占位盒中心 + 那个视觉补偿量）
                        y = DayContentTop.toPx() + DayDateRowHeight.toPx() / 2f + DayNumberOffsetY.toPx()
                    )
                    val brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to scheme.primary.copy(alpha = 0.46f),
                            0.40f to scheme.primary.copy(alpha = 0.20f),
                            0.74f to scheme.primary.copy(alpha = 0.07f),
                            1f to Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    )
                    // 纵横向半径比要在这里先算好：withTransform 的 lambda 里接收者是
                    // DrawTransform，取不到 DrawScope 的 Dp.toPx()
                    val scaleY = GlowRadiusY.toPx() / radius
                    withTransform({
                        scale(scaleX = 1f, scaleY = scaleY, pivot = center)
                    }) {
                        drawCircle(brush = brush, radius = radius, center = center)
                    }
                }
            }
            .then(
                if (highlighted) {
                    Modifier.border(highlightBorderWidth, highlightBorder, DayCellShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            // 左右同为 2.5dp：一行进度条两端的留白要跟格子边框一模一样，
            // 日期行自己再缩 DayNumberInset 凑够 6dp 才不出弧
            .padding(
                start = DayContentStart,
                end = DayContentEnd,
                top = DayContentTop,
                bottom = DayContentBottom
            )
    ) {
        // 事项行数先由格子高度定：能塞几行就塞几行（矮屏少画几行、高屏多画几行），
        // 但最多 5 条（[MaxPlanRows]）——再多就把行高压到 11.5dp 以下，字开始糊，
        // 一格里也分不出主次；超出的条数收进右上角的「+N」。
        // 行高在 11.5dp–18dp 之间浮动，余量不足以再放一行（<11.5dp）就留给「+N」。
        // 注意每行标签自带 gap 的上间距，所以「一行」实际占 行高 + 间距，
        // 算行数时必须用这个组合高度，否则最后一行会被挤出格子底边。
        // 事项行能用的高度 = 格子内容高 - 日期行 - 底部内边距。
        // 底部那 2dp 必须在这里扣掉：`maxHeight` 是列的最大约束，行高按它均分后
        // 最后一行会一路顶到格子边框上（实测底边只剩 0.4dp，另外三边是 2.5dp）。
        val contentHeight = maxHeight - DayDateRowHeight - DayContentBottom
        val totalLabels = planProgresses.size + trips.size
        val maxRows = if (contentHeight < MinPlanLabelHeight + PlanLabelGap) {
            0
        } else {
            (contentHeight / (MinPlanLabelHeight + PlanLabelGap)).toInt()
        }
        val slots = totalLabels.coerceAtMost(minOf(maxRows, MaxPlanRows))
        // 每行该占的完整高度（行高 + 间距）：直接拿格子高度均分，
        // 这样 5 条时刚好从日期行铺到格子底边。以前只按行高上限算，
        // 5 条会剩 8dp 空白堆在格子底下（实测 contentH 93dp、行只占 85dp）。
        val rowPitch = if (slots > 0) contentHeight / slots else PlanLabelHeight + PlanLabelGap
        val labelHeight = if (slots > 0) {
            minOf(PlanLabelHeight, rowPitch - PlanLabelGap)
        } else {
            PlanLabelHeight
        }
        // 行高被封顶后剩下的那点零头匀给间距（最多 4dp），
        // 既把格子正好填满，又不至于把几行拆得七零八落
        val labelGap = if (slots > 0) {
            (rowPitch - labelHeight).coerceIn(PlanLabelGap, PlanLabelMaxGap)
        } else {
            PlanLabelGap
        }
        // 「+N」放在日期那一行的右端，不单独占一行事项的位置——
        // 否则正常屏幕上事项会少显示一条，反而显得计划少了
        val showMore = totalLabels > slots

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // 内容区左边只留 4dp 给事项行多用一点宽度，日期行自己再缩一点躲圆角
                modifier = Modifier.fillMaxWidth().padding(start = DayNumberInset)
            ) {
                // 日期数字：今天/选中不再铺实心色块，改成数字背后一团向外扩散的主色光晕，
                // 视觉上像被点亮，也不会像方块那样把格子占满
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(DayDateRowHeight)
                ) {
                    Text(
                        text = dayNumber.toString(),
                        // 不写 lineHeight 会继承 bodyLarge 的 24sp 行高，盒子里
                        // 数字会被压到偏下；固定 12sp 行高再关掉字框留白，才是真正居中。
                        // 再叠一个 DayNumberOffsetY：数字没有下伸部分，墨迹实际偏上
                        modifier = Modifier.offset(y = DayNumberOffsetY),
                        style = LocalTextStyle.current.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        fontWeight = if (isTodayCell) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isTodayCell -> scheme.primary
                            // 选中日不用高亮色抢今天的风头，只比普通日期重一点
                            isSelectedOnly -> scheme.primary.copy(alpha = 0.85f)
                            !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.32f)
                            else -> scheme.onSurface.copy(alpha = 0.86f)
                        }
                    )
                }
                if (showMore) {
                    Spacer(modifier = Modifier.weight(1f))
                    // 右上角的「+N」：多出来的几条收在这里。做成一枚小圆角标，
                    // 免得它和日期、事项标题混成一片同样粗细的小字
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(scheme.onSurface.copy(alpha = if (dark) 0.16f else 0.07f))
                            .padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = "+${totalLabels - slots}",
                            fontSize = 8.sp,
                            lineHeight = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }
            // 事项标签（计划 + 行程，条数由格子高度决定）
            val planLabels = planProgresses.take(slots)
            val tripLabels = trips.take((slots - planLabels.size).coerceAtLeast(0))
            planLabels.forEach { progress ->
                DayPlanLabel(progress = progress, height = labelHeight, gap = labelGap, dark = dark)
            }
            tripLabels.forEach { trip ->
                DayTripLabel(trip = trip, height = labelHeight, gap = labelGap, dark = dark)
            }
        }
    }
}

/**
 * 日期格中的单条计划标签：浅色圆角底 + 左侧分类色条 + 标题 + 行尾当日完成率。
 *
 * 整行本身就是一根迷你进度条：底色是计划色的淡版，当天投入按比例从左往右叠一层更实的同色，
 * 所以格子扫一眼就知道「这件事今天做到哪儿了」。文字统一用同一档墨色、不跟计划色跑，
 * 彩色只出现在色条、底和填充上，一行行叠下来才不会花。
 *
 * @param progress 该规划当日本地进度
 * @param dark 当前是否深色主题
 */
@Composable
private fun DayPlanLabel(
    progress: CalendarPlanDayProgress,
    height: androidx.compose.ui.unit.Dp,
    gap: androidx.compose.ui.unit.Dp,
    dark: Boolean
) {
    val baseColor = parseThemeColor(progress.colorHex)
    val fraction = progress.percent.coerceIn(0, 100) / 100f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = gap)
            .height(height)
            .clip(RoundedCornerShape(3.5.dp))
            .drawBehind {
                // 淡色轨道 + 按完成比例叠一层更实的同色
                drawRect(baseColor.copy(alpha = if (dark) 0.30f else 0.18f))
                if (fraction > 0f) {
                    drawRect(
                        color = baseColor.copy(alpha = 0.40f),
                        size = Size(size.width * fraction, size.height)
                    )
                }
            }
            .padding(horizontal = 3.dp)
    ) {
        Box(
            modifier = Modifier
                // 行被压到 11.5dp 时色条也跟着收：上下各留 1.5dp，不会顶出这一行
                .size(PlanBarWidth, minOf(PlanBarHeight, height - 3.dp))
                .clip(RoundedCornerShape(1.5.dp))
                .background(baseColor)
        )
        Text(
            text = progress.title,
            // 只给 fontSize 不给 lineHeight 时，行高会沿用 MaterialTheme 的 24sp，
            // 14dp 的行里文字被裁掉上下两截、看着也偏下；再把 includeFontPadding 关掉，
            // 去掉字框自带的那圈上下留白，文字才会真正落在这一行的垂直中线上
            style = LocalTextStyle.current.copy(
                fontSize = 8.sp,
                lineHeight = 10.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
            modifier = Modifier.weight(1f).padding(start = 2.5.dp)
        )
        // 行尾：普通计划是当日完成率，理财计划是金额本身
        //（理财不按时长算，写个 0% 毫无意义；这里直接把 -¥200 / +¥300 摆出来）
        // 理财行尾摆的是**当天实际记了多少**，不是计划目标：目标和"今天花了多少"
        // 是两个数，格子这么窄，只能放更有信息量的那一个
        val financeGoal = progress.category == PlanCategory.FINANCE
        Text(
            text = if (financeGoal) {
                // 金额为 0 时别写成「+¥0」：格子窄，那个加号会被误读成"收入"
                if (progress.amountCents == 0L) "¥0"
                else Money.format(progress.amountCents, grouped = false)
            } else {
                progress.percent.toString()
            },
            style = LocalTextStyle.current.copy(
                fontSize = 7.sp,
                lineHeight = 9.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = if (financeGoal) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 日期格中的单条旅游行程标签：与计划行同一套形态（浅色底 + 分类色条 + 标题），
 * 但颜色取行程自己的主题色，不参与完成率计算，所以没有行尾数字。
 *
 * @param trip 旅游行程实体
 * @param dark 当前是否深色主题
 */
@Composable
private fun DayTripLabel(
    trip: TripEntity,
    height: androidx.compose.ui.unit.Dp,
    gap: androidx.compose.ui.unit.Dp,
    dark: Boolean
) {
    val baseColor = parseThemeColor(trip.colorHex)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = gap)
            .height(height)
            .clip(RoundedCornerShape(3.5.dp))
            .background(baseColor.copy(alpha = if (dark) 0.30f else 0.18f))
            .padding(horizontal = 3.dp)
    ) {
        Box(
            modifier = Modifier
                // 行被压到 11.5dp 时色条也跟着收：上下各留 1.5dp，不会顶出这一行
                .size(PlanBarWidth, minOf(PlanBarHeight, height - 3.dp))
                .clip(RoundedCornerShape(1.5.dp))
                .background(baseColor)
        )
        Text(
            text = trip.title,
            style = LocalTextStyle.current.copy(
                fontSize = 8.sp,
                lineHeight = 10.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
            modifier = Modifier.weight(1f).padding(start = 2.5.dp)
        )
    }
}
