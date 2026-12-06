package com.focuslist.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import com.focuslist.app.data.repo.PlanRepository
import com.focuslist.app.data.prefs.SettingsStore
import com.focuslist.app.ui.common.AppSheet
import com.focuslist.app.ui.common.sheetGlassColor
import com.focuslist.app.ui.common.GlassCard
import com.focuslist.app.ui.theme.parseThemeColor
import com.focuslist.app.util.DateUtils
import com.focuslist.app.util.Money
import com.focuslist.app.util.PlanCategory
import com.focuslist.app.util.PaceStatus
import com.focuslist.app.util.PlanDayPoint
import com.focuslist.app.util.PlanInsight
import com.focuslist.app.util.PlanInsights
import com.focuslist.app.util.PlanPace
import com.focuslist.app.util.PlanPaces
import com.focuslist.app.util.PlanSchedule
import com.focuslist.app.util.PlanCoach
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 计划有效期展示格式 */
private val sheetRangeFormat = SimpleDateFormat("M/d", Locale.CHINA)

/** 选中日期展示格式 */
private val sheetDayFormat = SimpleDateFormat("M月d日", Locale.CHINA)

/** 柱子下方只显示几号 */
private val sheetDayOfMonthFormat = SimpleDateFormat("d", Locale.CHINA)

/**
 * 统计弹层里的一个操作按钮。
 *
 * 原长按菜单里剩下需要按钮的功能（存为模板 / 导出日历 / 删除计划）
 * 由调用方以这种描述传进来，弹层只负责统一排版，不碰具体业务状态。
 * 「编辑今日时长」不再用按钮/弹窗，改成下面那条可拖动的今日进度条。
 *
 * @property icon 图标
 * @property label 文案
 * @property destructive 是否危险操作（用 error 色）
 * @property onClick 点击回调
 */
data class PlanSheetAction(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * 计划投入统计弹层：点计划卡即打开，看这个计划最近的投入节奏。
 *
 * 内容从上到下：
 * 1. 头图（图标 + 名称 + 有效期与每日目标）；
 * 2. 一排操作按钮（原来要长按卡片才出现的功能，现在点开统计就能用）；
 * 3. 整体节奏 / **可直接拖动的今日进度条**（滑动改今日时长，计划已结束时隐藏）；
 * 4. 连续达标 / 最长连续 / 达标率三个数字；
 * 5. 最近 14 天柱状图，点柱子看某天详情；
 * 6. 累计投入与活跃日日均。
 *
 * @param plan 计划实体
 * @param todaySeconds 今天的累计秒数（含未落库的运行段），由首页实时传入
 * @param repository 计划仓库（读逐日投入）
 * @param onDismiss 关闭回调
 * @param onTodayMinutesChange 在今日进度条上滑动后提交的新分钟数
 * @param onTodayAmountChange 理财计划在金额条上滑动后提交的新金额（分，有符号）
 * @param actions 统计页内的操作按钮（空列表则整块不显示）
 * @param hint 操作区下方的一行手势提示；null 则不显示
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanInsightSheet(
    plan: PlanEntity,
    todaySeconds: Long,
    repository: PlanRepository,
    settingsStore: SettingsStore,
    onDismiss: () -> Unit,
    onTodayMinutesChange: (Int) -> Unit = {},
    /** 今天实际记下的金额（分），理财计划专用 */
    todayAmountCents: Long = 0L,
    /** 当天记录里的目标时长快照；0 表示回落到计划当前目标 */
    dayGoalMinutes: Int = 0,
    /** 改「今天记了多少」 */
    onTodayAmountChange: (Long) -> Unit = {},
    /** 改「每日目标额度」 */
    onPlanAmountGoalChange: (Long) -> Unit = {},
    actions: List<PlanSheetAction> = emptyList(),
    hint: String? = null
) {
    val today = remember { DateUtils.startOfDay(System.currentTimeMillis()) }
    val planColor = parseThemeColor(plan.colorHex)
    // 理财看的是钱：这条弹层里所有「分钟 / 达标 / 连续」对它都没意义，
    // 只留头部、操作区和一条能拖着改的金额条
    // 只看分类，不看金额：额度可以被设成 0（这天不打算花/赚），
    // 但 0 不该让这些计划"退回成按时长算"——那会把额度行换成分钟
    val moneyPlan = PlanCategory.fromStorage(plan.category) == PlanCategory.FINANCE
    var logs by remember(plan.id) { mutableStateOf<List<PlanLogEntity>>(emptyList()) }
    var selectedDate by remember(plan.id) { mutableStateOf<Long?>(null) }
    // 今日进度条正在拖动时的草稿值：拖动时先本地即时跟手，松手再落库，
    // 数据库把新值发回来后清掉草稿，避免挡住计时器的实时更新。
    var draftMinutes by remember(plan.id) { mutableStateOf<Int?>(null) }
    var dragging by remember(plan.id) { mutableStateOf(false) }
    LaunchedEffect(todaySeconds) {
        if (!dragging) draftMinutes = null
    }
    val shownSeconds = draftMinutes?.let { it.toLong() * 60L } ?: todaySeconds

    LaunchedEffect(plan.id) {
        // 取整个计划跨度：整体节奏要算总投入，14 天窗口只是其中一段
        logs = repository.logsOfPlan(plan.id, plan.startDate, today)
    }

    // 今天用调用方传入的实时秒数（或拖动草稿）覆盖库中值（运行中的计时还没落库）
    val daily = remember(logs, plan.id, plan.startDate, plan.endDate, shownSeconds, today) {
        val map = logs.associate { it.date to it.accumulatedSec }.toMutableMap()
        if (today in plan.startDate..plan.endDate) {
            map[today] = shownSeconds.coerceAtLeast(0L)
        }
        map
    }
    // 这一天的目标：优先取当天记录里的快照。改过计划目标之后，
    // 从历史日期打开详情仍应显示当时的目标，而不是新的那个
    val goalMinutesNow = dayGoalMinutes.takeIf { it > 0 } ?: plan.dailyGoalMinutes
    val insight = remember(daily, goalMinutesNow, plan.startDate, plan.endDate, today) {
        PlanInsights.of(
            planStart = plan.startDate,
            planEnd = plan.endDate,
            goalMinutes = goalMinutesNow,
            dailySeconds = daily,
            today = today
        )
    }
    // 教练建议：回看最近一周执行情况，给出加减量/休息建议
    val scope = rememberCoroutineScope()
    val weekKey = remember(today) { PlanCoach.weekStart(today) }
    var coachDismissed by remember(plan.id) { mutableStateOf(false) }
    LaunchedEffect(plan.id, goalMinutesNow, plan.weekdaysMask, plan.dayRule, logs) {
        coachDismissed = settingsStore.isPlanCoachDismissed(plan.id, weekKey)
    }
    val coach = remember(plan, logs, today) { PlanCoach.suggest(plan, today, logs) }

    // 整体节奏：把「时间过了多少」与「目标完成多少」放在一起比
    val pace = remember(daily, goalMinutesNow, plan.startDate, plan.endDate, shownSeconds, today) {
        PlanPaces.of(
            planStart = plan.startDate,
            planEnd = plan.endDate,
            goalMinutes = goalMinutesNow,
            totalSeconds = daily.values.sum(),
            today = today,
            activeTotalDays = PlanSchedule.countActive(plan),
            activeElapsedDays = PlanSchedule.activeIndexUntil(plan, today)
        )
    }

    AppSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PlanHeader(
                plan = plan,
                color = planColor,
                money = moneyPlan,
                goalMinutes = goalMinutesNow
            )
            PlanActions(actions = actions, hint = hint)
            if (moneyPlan) {
                // 「目标额度」和「今天记了多少」是两个数：
                // 上面一行是计划的目标（这一批日期共用），下面一条拖的是今天这一笔
                GoalAmountRow(
                    plan = plan,
                    color = planColor,
                    onSave = onPlanAmountGoalChange
                )
                MoneyAmountBlock(
                    cents = todayAmountCents,
                    isRange = plan.startDate != plan.endDate,
                    color = planColor,
                    label = "今天记了多少",
                    onCommit = onTodayAmountChange
                )
            } else {
                // 每日目标时长可以改：改的是这个计划本身，创建时那一批日期一起跟着变，
                // 不是逐天调当天的进度
                GoalMinutesRow(
                    plan = plan,
                    color = planColor,
                    shownMinutes = goalMinutesNow,
                    onSave = { minutes ->
                        scope.launch { repository.save(plan.copy(dailyGoalMinutes = minutes)) }
                    }
                )
                if (coach != null && !coachDismissed) {
                    CoachCard(
                        suggestion = coach,
                        color = planColor,
                        onApply = {
                            val updated = plan.copy(
                                dailyGoalMinutes = coach.newMinutes ?: plan.dailyGoalMinutes,
                                weekdaysMask = coach.newMask ?: plan.weekdaysMask,
                                dayRule = coach.newRule ?: plan.dayRule
                            )
                            scope.launch { repository.save(updated) }
                        },
                        onDismiss = {
                            coachDismissed = true
                            scope.launch { settingsStore.dismissPlanCoach(plan.id, weekKey) }
                        }
                    )
                }
                PaceBlock(pace = pace, color = planColor)
                insight.today?.let { point ->
                    TodayProgress(
                        point = point,
                        insight = insight,
                        color = planColor,
                        onDragStart = { dragging = true },
                        onMinutesChange = { minutes -> draftMinutes = minutes },
                        onCommit = { minutes ->
                            dragging = false
                            onTodayMinutesChange(minutes)
                        }
                    )
                }
                InsightCard(
                    insight = insight,
                    planColor = planColor,
                    selectedDate = selectedDate,
                    onSelectDay = { date -> selectedDate = if (selectedDate == date) null else date }
                )
                Text(
                    text = "${insight.totalText} · ${insight.averageText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 弹层头图：图标 + 名称 + 有效期与目标。
 *
 * @param plan 计划实体
 * @param color 计划主题色
 * @param money 是否是金额型（理财）计划：这一行改成「支出 ¥200」而不是「每日 30 分钟」
 */
@Composable
private fun PlanHeader(
    plan: PlanEntity,
    color: Color,
    money: Boolean = false,
    goalMinutes: Int = plan.dailyGoalMinutes
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f))
        ) {
            PlanIconView(
                icon = plan.icon,
                size = 24.dp,
                tint = color
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plan.title.ifBlank { "未命名计划" },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${sheetRangeFormat.format(Date(plan.startDate))} - " +
                    "${sheetRangeFormat.format(Date(plan.endDate))} · " +
                    // 只占一天的计划（理财的一笔账）不必再喊一句「每天」
                    (if (plan.startDate == plan.endDate) "" else "${PlanSchedule.ruleText(plan)} · ") +
                    if (money) {
                        (if (plan.dailyGoalCents < 0) "支出 " else "收入 ") +
                            Money.format(kotlin.math.abs(plan.dailyGoalCents)).removePrefix("+")
                    } else {
                        "每日 ${goalMinutes} 分钟"
                    },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** 金额条的最小金额：再怎么拖也留 ¥1，0 会让这条计划退回「按时长」的口径。 */
private const val MinAmountCents = 0L

/**
 * 理财计划的「金额条」：一条能拖着改的条，替代时长的今日进度条。
 *
 * 理财没有「今天做了多少分钟」，能改的只有这笔账的金额，所以这里给的是
 * 一条 **0 ~ 2 倍当前金额（至少 ¥100）** 的滑杆：按下或左右拖动即时改数字，
 * 松手才落库；方向（支出 / 收入）保持不变，拖动只改数值大小。按「元」吸附，
 * 拖出来不会是一堆 3.47 元这种数。落库后当前值变了，行程会再翻一倍，
 * 想改得更大就再拖一次——比一次给到 1 亿的行程精确得多。
 *
 * @param cents 当前金额（分，有符号：负=支出）
 * @param isRange 是否是一段日期：影响下面那句说明
 * @param color 计划主题色
 * @param onCommit 松手时提交的新金额（分，带原来的方向）
 */
@Composable
private fun MoneyAmountBlock(
    cents: Long,
    isRange: Boolean,
    color: Color,
    label: String = "金额",
    onCommit: (Long) -> Unit
) {
    val sign = if (cents < 0) -1L else 1L
    val current = kotlin.math.abs(cents).coerceAtLeast(MinAmountCents)
    // 最小可以是 0（这天不打算花/赚），但轨道总长要给个保底，否则 0 元时除零
    val maxCents = maxOf(100_00L, current * 2L)
    var draft by remember(cents) { mutableStateOf<Long?>(null) }
    val shown = draft ?: current
    val fraction = (shown.toFloat() / maxCents).coerceIn(0f, 1f)
    val commitNow = rememberUpdatedState(onCommit)

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = (if (cents < 0) "支出 " else "收入 ") + Money.compact(shown),
                style = MaterialTheme.typography.titleSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(32.dp)
                .pointerInput(maxCents) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var last = shown
                        fun apply(x: Float) {
                            val raw = (x / size.width.toFloat() * maxCents).toLong()
                            // 按元吸附，再夹在「至少 ¥1」与行程上限之间
                            last = ((raw / 100L) * 100L).coerceIn(MinAmountCents, maxCents)
                            draft = last
                        }
                        apply(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            apply(change.position.x)
                        }
                        commitNow.value(sign * last)
                    }
                }
        ) {
            // 轨道
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            // 已选金额
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
            // 滑块
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = maxWidth * fraction - 10.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, color, CircleShape)
            )
        }
        Text(
            text = "← 在金额条上左右滑动，直接改这笔金额 →",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = if (isRange) {
                "这是一段日期，改的是每天都记的这个金额"
            } else {
                "只改这一天的金额，松手生效"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * 统计弹层的操作区：把四个功能排成一行小按钮，放在头图正下方。
 *
 * 以前这些功能藏在「长按卡片」弹出的菜单里，用户得先知道有长按才行；
 * 现在单击卡片打开统计就能看到，长按只保留「抓起卡片拖动」这一件事。
 *
 * @param actions 操作列表；为空时整块不渲染
 * @param hint 下方的一行手势提示；null 不显示
 */
@Composable
private fun PlanActions(actions: List<PlanSheetAction>, hint: String?) {
    if (actions.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.forEach { action ->
                val tint = if (action.destructive) scheme.error else scheme.primary
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceVariant.copy(alpha = 0.6f))
                        .clickable(onClick = action.onClick)
                        .padding(vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * 整体进度：一条投入进度条 + 一个「时间进度」刻度 + 一句结论。
 *
 * 只画一条填充条（投入），再用一根竖线标出「按时间该到哪」——
 * 两条并排的条读起来要来回对照，一根刻度线更直接：柱子在线左边就是落后。
 *
 * @param pace 整体节奏
 * @param color 计划主题色
 */
@Composable
private fun PaceBlock(pace: PlanPace, color: Color) {
    val scheme = MaterialTheme.colorScheme
    val accent = when (pace.status) {
        PaceStatus.AHEAD, PaceStatus.ON_TRACK, PaceStatus.FINISHED_DONE -> scheme.primary
        PaceStatus.SLIGHTLY_BEHIND -> scheme.secondary
        PaceStatus.BEHIND -> scheme.tertiary
        else -> scheme.onSurfaceVariant
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("整体进度", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = pace.progressText,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(scheme.surfaceVariant)
        ) {
            // 投入进度
            if (pace.actualFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pace.actualFraction.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(color)
                )
            }
            // 时间刻度：按时间该到的位置
            if (pace.timeFraction in 0.02f..0.98f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pace.timeFraction)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(scheme.onSurface.copy(alpha = 0.55f))
                    )
                }
            }
        }
        Text(
            text = pace.headline,
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
        Text(
            text = pace.detail,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant
        )
    }
}

/**
 * 今日进度：一行实时数字 + **可直接拖动的进度条**。
 *
 * 以前要改今日时长得再开一个输入框弹窗，隔着一层、也不直观；现在进度条
 * 本身就是滑杆：按下或左右滑动即时改写今天的分钟数，松手才落库。
 * 白色圆点是滑块，条上给出「滑动调整」的提示，所见即所得。
 *
 * @param point 今天的投入点（拖动中会是草稿值）
 * @param insight 计划画像（取今日文案）
 * @param color 计划主题色
 * @param onDragStart 拖动开始回调（用于锁住草稿、挡住外部数据刷新）
 * @param onMinutesChange 拖动过程中的草稿分钟数
 * @param onCommit 松手时提交的最终分钟数
 */
@Composable
private fun TodayProgress(
    point: PlanDayPoint,
    insight: PlanInsight,
    color: Color,
    onDragStart: () -> Unit,
    onMinutesChange: (Int) -> Unit,
    onCommit: (Int) -> Unit
) {
    val startNow = rememberUpdatedState(onDragStart)
    val changeNow = rememberUpdatedState(onMinutesChange)
    val commitNow = rememberUpdatedState(onCommit)
    val goal = point.goalMinutes.coerceAtLeast(1)
    val fraction = (point.minutes.toFloat() / goal).coerceIn(0f, 1f)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "今天",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${point.minutes} / $goal 分钟",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Medium
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(32.dp)
                .pointerInput(goal) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        startNow.value()
                        var lastMinutes = point.minutes
                        fun apply(x: Float) {
                            val minutes = (x / size.width.toFloat() * goal)
                                .roundToInt().coerceIn(0, goal)
                            lastMinutes = minutes
                            changeNow.value(minutes)
                        }
                        apply(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            apply(change.position.x)
                        }
                        commitNow.value(lastMinutes)
                    }
                }
        ) {
            // 轨道
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            // 已完成部分
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(color)
                )
            }
            // 滑块：白色圆点，跟着当前值走
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = maxWidth * fraction - 10.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, color, CircleShape)
            )
        }
        Text(
            text = "← 在进度条上左右滑动，直接调整今日时长 →",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = insight.todayText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * 统计卡：三个关键数字 + 最近窗口柱状图 + 逐日详情。
 *
 * @param insight 计划画像
 * @param planColor 计划主题色
 * @param selectedDate 当前选中的日期；null 表示未选中
 * @param onSelectDay 点击柱子回调
 */
@Composable
private fun InsightCard(
    insight: PlanInsight,
    planColor: Color,
    selectedDate: Long?,
    onSelectDay: (Long) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatCell(value = "${insight.streak} 天", label = "连续达标", color = planColor, modifier = Modifier.weight(1f))
                StatDivider()
                StatCell(value = "${insight.bestStreak} 天", label = "最长连续", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                StatDivider()
                StatCell(value = "${insight.ratePercent}%", label = "达标率", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 12.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (insight.isEmpty) "还没有可统计的日子" else "最近 ${insight.windowDays} 天",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "目标 ${insight.goalMinutes} 分钟",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (insight.isEmpty) {
                Text(
                    text = insight.todayText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            } else {
                InsightBars(
                    insight = insight,
                    planColor = planColor,
                    selectedDate = selectedDate,
                    onSelectDay = onSelectDay
                )
                val selected = insight.days.firstOrNull { it.date == selectedDate }
                Text(
                    text = when {
                        selected != null ->
                            "${sheetDayFormat.format(Date(selected.date))} · ${selected.minutes} 分钟" +
                                if (selected.achieved) " · 达标" else ""
                        insight.today == null -> insight.todayText
                        else -> "点柱子查看某天详情"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

/**
 * 最近窗口的柱状图：柱子按目标归一化，达标满格、未达标淡化。
 *
 * @param insight 计划画像
 * @param planColor 计划主题色
 * @param selectedDate 选中日期
 * @param onSelectDay 点击柱子回调
 */
@Composable
private fun InsightBars(
    insight: PlanInsight,
    planColor: Color,
    selectedDate: Long?,
    onSelectDay: (Long) -> Unit
) {
    val lastIndex = insight.days.lastIndex
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        // 目标参考线：柱子按目标归一化，顶线即「刚好达标」的高度
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            insight.days.forEachIndexed { index, point ->
                val selected = point.date == selectedDate
                val isToday = insight.activeToday && index == lastIndex
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDay(point.date) }
                ) {
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                    ) {
                        if (point.seconds > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .fillMaxHeight(point.barRatio.coerceAtLeast(0.06f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (point.achieved) planColor else planColor.copy(alpha = 0.4f))
                                    .then(
                                        if (selected) {
                                            Modifier.border(1.5.dp, planColor, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (index % 2 == 0 || isToday) {
                            sheetDayOfMonthFormat.format(Date(point.date))
                        } else {
                            ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) planColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/**
 * 单个统计数字（值 + 说明）。
 *
 * @param value 主数字
 * @param label 说明文案
 * @param color 数字颜色
 * @param modifier 布局修饰符
 */
@Composable
private fun StatCell(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * 统计数字之间的细竖线分隔。
 */
@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}

/**
 * 教练建议卡：回看一周后给出的调整建议。
 *
 * @param suggestion 建议内容
 * @param color 计划主题色
 * @param onApply 应用建议
 * @param onDismiss 本周忽略
 */
@Composable
private fun CoachCard(
    suggestion: PlanCoach.Suggestion,
    color: Color,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("🌱 教练建议", style = MaterialTheme.typography.titleSmall)
            Text(
                text = suggestion.headline,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = suggestion.detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                TextButton(onClick = onDismiss) { Text("本周忽略") }
                TextButton(onClick = onApply) { Text(suggestion.actionLabel) }
            }
        }
    }
}
/**
 * 「每日目标」一行 + 修改弹窗。
 *
 * 改动落在 `plans.dailyGoalMinutes`，也就是**创建时那一批日期共用的目标**；
 * 每日完成度是另一条线（在 [TodayProgress] 里拖），两者不能混。
 *
 * @param plan 当前计划
 * @param color 计划主题色
 * @param shownMinutes 这一行显示的目标（历史日期传当天快照）
 * @param onSave 保存新的每日目标（分钟），从今天起生效
 */
@Composable
private fun GoalMinutesRow(
    plan: PlanEntity,
    color: Color,
    shownMinutes: Int,
    onSave: (Int) -> Unit
) {
    var dialog by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("每日目标", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "${shownMinutes} 分钟",
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(10.dp))
        TextButton(onClick = { dialog = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("修改", style = MaterialTheme.typography.labelMedium)
        }
    }

    if (dialog) {
        var draft by remember(shownMinutes) {
            mutableFloatStateOf(shownMinutes.toFloat())
        }
        AlertDialog(
            onDismissRequest = { dialog = false },
            // 主题里的对话框底色是半透明的，压着下面一堆卡片看不清字，这里钉成不透视
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("每日目标时长") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${draft.roundToInt()} 分钟",
                        style = MaterialTheme.typography.headlineSmall,
                        color = color
                    )
                    Slider(
                        value = draft,
                        onValueChange = { draft = (it / 5f).roundToInt() * 5f },
                        valueRange = 5f..480f
                    )
                    Text(
                        text = "改完从**今天起**生效：今天和以后按新目标算，之前的日期仍按各自当时的目标",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSave(draft.roundToInt())
                    dialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = false }) { Text("取消") }
            }
        )
    }
}

/**
 * 理财计划的「每日目标额度」一行 + 修改弹窗。
 *
 * 这个数是**计划的目标**（创建时那一批日期共用），和「今天记了多少」是两回事：
 * 改这里不会动今天已经记下的那笔账。
 *
 * @param plan 当前计划
 * @param color 计划主题色
 * @param onSave 保存新的目标金额（分，有符号）
 */
@Composable
private fun GoalAmountRow(
    plan: PlanEntity,
    color: Color,
    onSave: (Long) -> Unit
) {
    var dialog by remember { mutableStateOf(false) }
    val expense = plan.dailyGoalCents <= 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("每日目标额度", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = (if (expense) "支出 " else "收入 ") +
                Money.compact(kotlin.math.abs(plan.dailyGoalCents)),
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(10.dp))
        TextButton(onClick = { dialog = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("修改", style = MaterialTheme.typography.labelMedium)
        }
    }

    if (dialog) {
        var text by remember(plan.dailyGoalCents) {
            mutableStateOf(
                if (plan.dailyGoalCents == 0L) "" else
                    (kotlin.math.abs(plan.dailyGoalCents) / 100.0).toString()
            )
        }
        var isExpense by remember(plan.dailyGoalCents) { mutableStateOf(expense) }
        AlertDialog(
            onDismissRequest = { dialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("每日目标额度") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("支出" to true, "收入" to false).forEach { (label, exp) ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isExpense == exp) Color.White
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isExpense == exp) color else Color.Transparent)
                                    .clickable { isExpense = exp }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = text,
                        onValueChange = { raw ->
                            text = raw.filter { it.isDigit() || it == '.' }.take(10)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(color = color),
                        cursorBrush = SolidColor(color),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)) {
                                if (text.isEmpty()) {
                                    Text("0", style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                                }
                                inner()
                            }
                        }
                    )
                    Text(
                        text = "这一批日期共用这个目标；今天记了多少在下面那条上改",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cents = Money.parseCents(text.ifBlank { "0" }, isExpense) ?: 0L
                    onSave(cents)
                    dialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { dialog = false }) { Text("取消") }
            }
        )
    }
}
