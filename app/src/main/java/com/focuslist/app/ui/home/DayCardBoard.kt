package com.focuslist.app.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.TripEntity
import com.focuslist.app.data.local.entity.TripLegEntity
import com.focuslist.app.data.local.entity.TripStopEntity
import com.focuslist.app.ui.theme.LocalIsDarkTheme
import com.focuslist.app.ui.theme.parseThemeColor
import com.focuslist.app.ui.plan.IconBadge
import com.focuslist.app.ui.plan.PlanIconBadge
import com.focuslist.app.ui.plan.PlanIconView
import com.focuslist.app.ui.plan.planIconVector
import com.focuslist.app.util.CardBoard
import com.focuslist.app.util.CardBox
import com.focuslist.app.util.CardShape
import com.focuslist.app.util.DateUtils
import com.focuslist.app.util.Money
import com.focuslist.app.util.PlanCategory
import com.focuslist.app.util.PlanSchedule
import com.focuslist.app.util.TravelFormat
import com.focuslist.app.util.TravelMode
import com.focuslist.app.util.TripPhase
import com.focuslist.app.util.tripCursor
import com.focuslist.app.util.tripProgress
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 卡片挪位的弹簧：临界阻尼（dampingRatio = 1）。
 *
 * 刻意不给回弹——冲过头就等于短暂压到邻居，而这块板子的核心承诺是「任何时候都不重叠」。
 * 顺滑感来自速度连续（弹簧会接着上一段速度走），不需要靠过冲。
 */
private val CardMoveSpring = spring<IntOffset>(dampingRatio = 1f, stiffness = 420f)

/** 尺寸变化用的弹簧，同样不越界 */
private val CardSizeSpring = spring<Dp>(dampingRatio = 1f, stiffness = 520f)

/** 松手归位用的弹簧，比挪位更紧，让"啪嗒"落定得干脆 */
private val SettleSpring = spring<Float>(dampingRatio = 1f, stiffness = 700f)

/** 抓起时的抬升弹簧 */
private val CardLiftSpring = spring<Float>(dampingRatio = 1f, stiffness = 600f)

/**
 * 日卡片展示数据：计划 + 当天实时秒数 + 是否计时中 + 节奏角标。
 *
 * @property plan 计划实体
 * @property todaySec 当天累计秒数（含未落库的当前段）
 * @property running 是否正在计时
 * @property paceText 节奏角标；null 表示不显示
 */
data class DayPlanCardData(
    val plan: PlanEntity,
    val todaySec: Long,
    val running: Boolean,
    val paceText: String?
)

/**
 * 日卡片展示数据：旅游行程。
 *
 * @property trip 行程实体
 * @property stops 按顺序排好的站点
 * @property legs 站间交通（用来按「停留 + 行驶」推算当前走到哪一站）
 */
data class DayTripCardData(
    val trip: TripEntity,
    val stops: List<TripStopEntity> = emptyList(),
    val legs: List<TripLegEntity> = emptyList()
)

/** 当前手势类型 */
private enum class BoardGesture { NONE, MOVE, RESIZE }

/**
 * 自由摆放的计划 / 行程卡片画布。
 *
 * 与原来的 `LazyVerticalGrid` 不同：
 * - 卡片坐标由数据库里的 (cardX, cardY) 决定，不再自动流式重排；
 * - 长按卡片进入拖动，松手落到最近的格子，压到的卡自动整理；
 * - 右下角手柄拖动改大小，按格取整，被压到的卡**实时**让位（不用等松手）；
 * - 第一次打开的旧数据会自动补位并写回，之后位置不再自动变化。
 *
 * @param plans 当天生效的计划
 * @param trips 当天生效的行程
 * @param cellWidth 单格宽度
 * @param spacing 卡片间距
 * @param manageMode 是否多选管理
 * @param selectedPlanIds 已选计划
 * @param onPlanClick 点击计划（非管理态打开统计）
 * @param onTripClick 点击行程
 * @param onToggleTimer 开始 / 暂停计划计时
 * @param onToggleSelect 管理态切换勾选
 * @param onPlanLayout 计划位置 / 大小落库
 * @param onTripLayout 行程位置 / 大小落库
 * @param modifier 布局修饰
 */
@Composable
fun DayCardBoard(
    plans: List<DayPlanCardData>,
    trips: List<DayTripCardData>,
    cellWidth: Dp,
    spacing: Dp,
    manageMode: Boolean,
    selectedPlanIds: Set<Long>,
    onPlanClick: (PlanEntity) -> Unit,
    onTripClick: (TripEntity) -> Unit,
    onToggleTimer: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
    selectedTripIds: Set<Long> = emptySet(),
    onToggleTripSelect: (Long) -> Unit = {},
    onPlanLayout: (Long, Int, Int, Int, Int, Long) -> Unit,
    onTripLayout: (Long, Int, Int, Int, Int, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val step = cellWidth + spacing
    val stepPx = with(density) { step.toPx() }
    // 落库回调也要能从旧组合的函数里读到最新值
    val planLayoutNow = rememberUpdatedState(onPlanLayout)
    val tripLayoutNow = rememberUpdatedState(onTripLayout)

    // 数据库里的尺寸/坐标 → 算法占位。cardCols/cardRows 为 0 的旧数据用 cardSize 兜底；
    // 超出 1..4 的脏数据由 pack 里的 normalize 夹回去。
    val boxes = remember(plans, trips) {
        buildList {
            plans.forEach { data ->
                val plan = data.plan
                add(
                    CardBox(
                        key = plan.id,
                        trip = false,
                        cols = if (plan.cardCols > 0) plan.cardCols else legacyCols(plan.cardSize),
                        rows = if (plan.cardRows > 0) plan.cardRows else legacyRows(plan.cardSize),
                        x = plan.cardX,
                        y = plan.cardY
                    )
                )
            }
            trips.forEach { data ->
                val trip = data.trip
                add(
                    CardBox(
                        key = trip.id,
                        trip = true,
                        cols = if (trip.cardCols > 0) trip.cardCols else legacyCols(trip.cardSize),
                        rows = if (trip.cardRows > 0) trip.cardRows else legacyRows(trip.cardSize),
                        x = trip.cardX,
                        y = trip.cardY
                    )
                )
            }
        }
    }
    val packed = remember(boxes) { CardBoard.pack(boxes) }
    // 按「卡片 id」对号入座，不用 take/drop 按索引切：
    // 只要 plans/trips 的顺序或数量有一次和 packed 对不齐（新增卡、过滤、
    // 列表重排），index 取到的就会是别人的 box——那张卡的规格当场就变了，
    // 表现正是「松手时其它卡片缩放抖一下」。
    val packedByKey = remember(packed) {
        packed.associateBy { if (it.trip) "t${it.key}" else "p${it.key}" }
    }

    // 松手落库到列表重新发射之间有一小段空窗。这期间如果直接按 packed 画，
    // 卡片会先弹回原位、再跳到新位置——看起来就像"拖了却没放对"。
    // 用一条乐观值顶住，等 packed 里出现同样的坐标再撤掉。
    var pending by remember { mutableStateOf<Map<String, CardBox>>(emptyMap()) }
    val pendingNow = rememberUpdatedState(pending)

    // 旧卡 / 新卡第一次出现：自动补位并写回，从此位置固定；
    // 超出 1–4 格的脏数据由 normalize 夹回去，这里负责把夹过的结果写回数据库。
    // 但**落库还没追平**时绝不写回：逐张 UPDATE 会让 Room 发射若干中间态，
    // pack 拿到半新半旧的板子会重新「往上收」，autoplace 再把这份整理结果
    // 写进库，用户的布局就被永久改掉了——这正是「松手后其它卡自动整理」。
    val autoPlaced = remember { mutableSetOf<String>() }
    LaunchedEffect(packed) {
        if (pendingNow.value.isEmpty()) {
        plans.forEach { data ->
            val plan = data.plan
            val box = packedByKey["p${plan.id}"] ?: return@forEach
            // 位置和 pack 算出来的不一致（没摆过、或历史重叠被往下让过）就写回
            val needsPlace = plan.cardX != box.x || plan.cardY != box.y
            val needsShape = plan.cardCols > 0 &&
                (plan.cardCols != box.cols || plan.cardRows != box.rows)
            if (needsPlace || needsShape) {
                val key = "p${plan.id}"
                if (autoPlaced.add(key)) {
                    onPlanLayout(plan.id, box.cols, box.rows, box.x, box.y, plan.cardZ)
                }
            }
        }
        trips.forEach { data ->
            val trip = data.trip
            val box = packedByKey["t${trip.id}"] ?: return@forEach
            val needsPlace = trip.cardX != box.x || trip.cardY != box.y
            val needsShape = trip.cardCols > 0 &&
                (trip.cardCols != box.cols || trip.cardRows != box.rows)
            if (needsPlace || needsShape) {
                val key = "t${trip.id}"
                if (autoPlaced.add(key)) {
                    onTripLayout(trip.id, box.cols, box.rows, box.x, box.y, trip.cardZ)
                }
            }
        }
        }

        // packed 里已经出现同样的坐标，对应的乐观值就可以撤了
        if (pending.isNotEmpty()) {
            // 直接用 packed 本身按 id 比对，不再经过任何按 index 切出来的中间列表
            val actual = packed.associateBy { if (it.trip) "t${it.key}" else "p${it.key}" }
            val left = pending.filter { (key, want) -> actual[key] != want }
            if (left.size != pending.size) pending = left
        }
    }

    // 当前手势：只允许一张卡同时被拖动/缩放
    var activeKey by remember { mutableStateOf<String?>(null) }
    var gesture by remember { mutableStateOf(BoardGesture.NONE) }
    var activeStart by remember { mutableStateOf<CardBox?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    // 缩放中的实时像素宽高：跟手变化，再由 resizeShape 逐轴取整成格子数
    var liveWidthPx by remember { mutableFloatStateOf(0f) }
    var liveHeightPx by remember { mutableFloatStateOf(0f) }
    var startWidthPx by remember { mutableFloatStateOf(0f) }
    var startHeightPx by remember { mutableFloatStateOf(0f) }
    // 上一次吸附到的规格：跨格时给一次轻微触感，让「吸附」这件事有反馈
    var lastSnap by remember { mutableStateOf(CardShape(0, 0)) }
    // 松手后还在滑向格子的那张卡：用它把「手指停下的位置 → 格子」的残差补间掉，
    // 这样松手是"啪嗒"归位，而不是瞬移
    var settlingKey by remember { mutableStateOf<String?>(null) }
    // 手势开始时的那一版布局。整个手势都用它当基准：
    // "这次拖动到底动了谁"因此是确定的——落库只会写这几张，
    // 不会因为期间数据有任何变化，把别的卡也一起改掉。
    var gestureBase by remember { mutableStateOf<List<CardBox>?>(null) }
    // 拖动中卡片当前落到哪一格。用状态而不是每次现算，是为了做滞回：
    // 手指停在格线上时不会在相邻两格之间反复横跳，邻居也就不会来回抖
    var moveCell by remember { mutableStateOf(IntOffset.Zero) }
    // 最近操作的卡片置顶：整理前先压在邻居上时，用户仍能完整看到自己刚调整的卡
    var foregroundKey by remember { mutableStateOf<String?>(null) }
    val spacingPx = with(density) { spacing.toPx() }

    fun boxKeyOf(box: CardBox): String = if (box.trip) "t${box.key}" else "p${box.key}"

    // 卡片 z 序同样放进 State：旧组合的函数不该按旧 cardZ 写回
    val zNow = remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    SideEffect {
        zNow.value =
            plans.associate { "p${it.plan.id}" to it.plan.cardZ } +
                trips.associate { "t${it.trip.id}" to it.trip.cardZ }
    }
    fun zOf(box: CardBox): Long = zNow.value[boxKeyOf(box)] ?: 0L

    fun commitOne(box: CardBox, z: Long) {
        pending = pending + (boxKeyOf(box) to box)
        if (box.trip) {
            tripLayoutNow.value(box.key, box.cols, box.rows, box.x, box.y, z)
        } else {
            planLayoutNow.value(box.key, box.cols, box.rows, box.x, box.y, z)
        }
    }

    // 这一帧真正要画的布局：数据库快照 + 还没追平的乐观值。
    // 画位置、算画布高度、落库全用它——三份数据各算各的，就会在松手那一帧
    // 出现"卡片跳一下""画布缩一行把卡片裁掉半截"这类怪事。
    val effective = packed.map { pending[boxKeyOf(it)] ?: it }
    // 手势回调不一定来自最新组合：Compose 可能跳过中间那层卡片的重组合，
    // pointerInput 里留下的仍是旧组合创建的函数。State 委托跨组合共享、读到的是
    // 最新值，但普通 val 是那一帧的死快照——把两者混用就会出现"松手后按旧布局
    // 重新算一遍"，落库结果和屏幕上预览的不一样。所以把有效布局也放进 State，
    // 所有手势回调一律从 State 取。
    val effectiveNow = remember { mutableStateOf(emptyList<CardBox>()) }
    SideEffect { effectiveNow.value = effective }

    // 松手后的归位补间：dragX/dragY 里存的是「格子位置与手指位置的差」，
    // 用弹簧把它推到 0，卡片的视觉位置就从手指处滑进格子。
    // 临界阻尼（dampingRatio = 1）保证不会冲过头压到邻居。
    LaunchedEffect(settlingKey) {
        if (settlingKey == null) return@LaunchedEffect
        coroutineScope {
            launch { animate(dragX, 0f, animationSpec = SettleSpring) { v, _ -> dragX = v } }
            launch { animate(dragY, 0f, animationSpec = SettleSpring) { v, _ -> dragY = v } }
        }
        dragX = 0f
        dragY = 0f
        settlingKey = null
    }

    // 缩放的目标规格：按当前像素尺寸**逐轴**取整到格子（横向只改列、纵向只改行）。
    // 卡片本体也按这个规格绘制，这样「画出来的大小」和「占的格子」永远一致——
    // 邻居被挤开时边缘才对得齐，也不会出现半个身位的重叠。
    val resizeBase = if (gesture == BoardGesture.RESIZE) activeStart else null
    val resizeShape: CardShape? = resizeBase?.let { start ->
        CardBoard.snapShape(
            cols = (liveWidthPx + spacingPx) / stepPx,
            rows = (liveHeightPx + spacingPx) / stepPx,
            maxCols = CardBoard.COLUMNS - start.x,
            maxRows = CardBoard.MAX_SPAN
        )
    }
    val resizeAnchor: CardBox? = if (resizeBase != null && resizeShape != null) {
        resizeBase.copy(cols = resizeShape.cols, rows = resizeShape.rows)
    } else {
        null
    }
    // 落库必须用「屏幕上最后一帧预览」的规格。手势回调可能来自旧组合，
    // 若 endResize 自己按最新 State 再算一遍 snapShape，预览是 2×2、
    // 落库却成 2×3，两次 arrange 结果不同，邻居就会在松手那帧被整体重排。
    val resizeShapeNow = remember { mutableStateOf<CardShape?>(null) }
    SideEffect { resizeShapeNow.value = resizeShape }
    // 移动中的目标格子：卡片视觉上跟手自由移动，但占位始终是它身下那个格子
    val moveAnchor: CardBox? = if (gesture == BoardGesture.MOVE) {
        activeStart?.copy(x = moveCell.x, y = moveCell.y)
    } else {
        null
    }
    val previewAnchor = moveAnchor ?: resizeAnchor
    // 实时整理：拿当前占位当锚点跑一遍 [CardBoard.arrange]，被压到的卡当场挪到最近空位。
    // 移动、缩放两种手势都走这条路——和手机桌面一样，邻居不用等松手就让开。
    // 这份结果既用于渲染，也**原样**用于落库（见 settle）。
    // 手势期间以手势开始时的布局为基准，手势之外就是当前布局
    val baseline = gestureBase ?: effective
    val previewArrangement: List<CardBox>? = previewAnchor?.let {
        CardBoard.arrange(baseline, it)
    }
    val pushed: Map<String, CardBox> = if (previewArrangement == null || previewAnchor == null) {
        emptyMap()
    } else {
        val anchorId = boxKeyOf(previewAnchor)
        val out = HashMap<String, CardBox>()
        baseline.forEachIndexed { index, box ->
            val id = boxKeyOf(box)
            if (id != anchorId && previewArrangement[index] != box) {
                out[id] = previewArrangement[index]
            }
        }
        out
    }

    /**
     * 松手收尾：以**手势开始时锁定的那一版布局**为唯一基准，按最终锚点重排一次。
     *
     * 以前这里优先用组合里的 `previewArrangement`，看着最省事，实际是 bug 源：
     * 手势回调可能来自旧组合，`previewArrangement` / `baseline` 是旧帧快照，
     * 于是松手按旧布局又算一遍，落库结果和屏幕上预览的不一致——
     * 表现就是"我明明放这儿，别的卡却跳到另一行"。
     *
     * `gestureBase` 和 `effectiveNow` 都是 State，任何组合创建的函数读到的都是
     * 当前值；而 `arrange` 是纯函数，同一份基准 + 同一个锚点必然得到预览那一版，
     * 所以这里直接重算，既确定又和屏幕一致。落库逐张写产生的中间态也影响不到它。
     *
     * @param anchor 刚被拖动 / 缩放过的卡片（已带最终位置与规格）
     */
    fun settle(anchor: CardBox) {
        val base = gestureBase ?: effectiveNow.value
        val arranged = CardBoard.arrange(base, anchor)
        val changed = arranged.indices.filter { arranged[it] != base[it] }
        if (changed.isEmpty()) return
        // 预览里被挤开的卡先用乐观值顶住。resetGesture 会立刻把 pushed 清空，
        // 这些卡若只依赖 DB 就会先弹回旧位置、等逐张写库完成再滑回来——
        // 用户看到的「松手瞬间其它卡突然自动整理一下」就是这段空窗。
        pending = pending + pushed + arranged.associateBy { boxKeyOf(it) }
        val anchorId = boxKeyOf(anchor)
        // 先写被挤走的卡，最后写锚点卡：锚点拿到最新时间戳，整理完仍在最上层。
        // 只有锚点允许改规格；邻居只改位置，规格一律沿用手势开始时的 DB 值。
        // arrange 理论上不动尺寸，但只要中间任何一帧基准不干净，把 arranged 的
        // 规格写回去就会让「没被碰过的卡」尺寸突变一次（且写进库后就成了永久值）。
        changed.filter { boxKeyOf(arranged[it]) != anchorId }
            .forEach { index ->
                val moved = arranged[index]
                val original = base.getOrNull(index)
                val safe = if (original != null && boxKeyOf(original) == boxKeyOf(moved)) {
                    moved.copy(cols = original.cols, rows = original.rows)
                } else {
                    moved
                }
                commitOne(safe, zOf(safe))
            }
        changed.firstOrNull { boxKeyOf(arranged[it]) == anchorId }
            ?.let { commitOne(arranged[it], System.currentTimeMillis()) }
    }

    fun startMove(box: CardBox) {
        if (manageMode) return
        // 缩放手势优先：手柄已经开拖了就别再被卡身的长按接管
        if (gesture == BoardGesture.RESIZE) return
        settlingKey = null
        gestureBase = effectiveNow.value
        foregroundKey = boxKeyOf(box)
        activeKey = boxKeyOf(box)
        gesture = BoardGesture.MOVE
        activeStart = box
        dragX = 0f
        dragY = 0f
        moveCell = IntOffset(box.x.coerceAtLeast(0), box.y.coerceAtLeast(0))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun startResize(box: CardBox) {
        if (manageMode) return
        if (gesture == BoardGesture.MOVE && activeKey != null) return
        settlingKey = null
        gestureBase = effectiveNow.value
        foregroundKey = boxKeyOf(box)
        activeKey = boxKeyOf(box)
        gesture = BoardGesture.RESIZE
        activeStart = box
        dragX = 0f
        dragY = 0f
        startWidthPx = box.cols * stepPx - spacingPx
        startHeightPx = box.rows * stepPx - spacingPx
        liveWidthPx = startWidthPx
        liveHeightPx = startHeightPx
        lastSnap = CardShape(box.cols, box.rows)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun moveBy(dx: Float, dy: Float) {
        if (gesture != BoardGesture.MOVE) return
        dragX += dx
        dragY += dy
        val start = activeStart ?: return
        // 滞回：只有离开当前格子中心超过 0.6 格才换格。
        // 否则手指停在格线上时会在相邻两格之间反复触发，邻居跟着抖。
        val fx = (start.x * stepPx + dragX) / stepPx
        val fy = (start.y * stepPx + dragY) / stepPx
        val cx = CardBoard.snapCell(moveCell.x, fx)
        val cy = CardBoard.snapCell(moveCell.y, fy)
        val cell = IntOffset(
            cx.coerceIn(0, CardBoard.COLUMNS - start.cols),
            cy.coerceAtLeast(0)
        )
        if (cell != moveCell) {
            moveCell = cell
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun resizeBy(dx: Float, dy: Float) {
        if (gesture != BoardGesture.RESIZE) return
        dragX += dx
        dragY += dy
        val start = activeStart ?: return
        // 右下角完全跟手：只夹在「最小 1 格、最大 4 格、不出右边界」内。
        // 具体落到几格由 resizeShape 取整决定，邻居会跟着立刻让位。
        val minSize = stepPx - spacingPx
        val maxWidth = (CardBoard.COLUMNS - start.x) * stepPx - spacingPx
        val maxHeight = CardBoard.MAX_SPAN * stepPx - spacingPx
        liveWidthPx = (startWidthPx + dragX).coerceIn(minSize, maxWidth)
        liveHeightPx = (startHeightPx + dragY).coerceIn(minSize, maxHeight)
        val shape = CardBoard.snapShape(
            cols = (liveWidthPx + spacingPx) / stepPx,
            rows = (liveHeightPx + spacingPx) / stepPx,
            maxCols = CardBoard.COLUMNS - start.x,
            maxRows = CardBoard.MAX_SPAN
        )
        if (shape != lastSnap && lastSnap.cols > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastSnap = shape
    }

    fun resetGesture() {
        gestureBase = null
        activeKey = null
        gesture = BoardGesture.NONE
        activeStart = null
        dragX = 0f
        dragY = 0f
        liveWidthPx = 0f
        liveHeightPx = 0f
    }

    /** 只有当前确实是移动手势时才收尾：别把正在进行的缩放一起清掉 */
    fun cancelMove() {
        if (gesture == BoardGesture.MOVE) resetGesture()
    }

    /** 同上，缩放版本 */
    fun cancelResize() {
        if (gesture == BoardGesture.RESIZE) resetGesture()
    }

    fun endMove() {
        val start = activeStart
        if (gesture == BoardGesture.MOVE && start != null) {
            // 用拖动过程中算好的格子：和预览完全一致，松手不会换目标
            val nx = moveCell.x
            val ny = moveCell.y
            // 残差 = 手指停下的位置 - 目标格子。落库后卡片会立刻画在格子上，
            // 把这段残差先留在 dragX/dragY 里，再由 LaunchedEffect 补间到 0，
            // 视觉上就是"从手指处滑进格子"，而不是瞬移半格。
            val restX = start.x * stepPx + dragX - nx * stepPx
            val restY = start.y * stepPx + dragY - ny * stepPx
            val id = boxKeyOf(start)
            settle(start.copy(x = nx, y = ny))
            resetGesture()
            if (abs(restX) > 0.5f || abs(restY) > 0.5f) {
                dragX = restX
                dragY = restY
                settlingKey = id
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else {
            resetGesture()
        }
    }

    fun endResize() {
        val start = activeStart
        if (gesture == BoardGesture.RESIZE && start != null) {
            // 松手就按当前规格落定。占位和画出来的大小本来就一致，不再二次吸附，
            // 因此松手瞬间卡片尺寸不会跳、被挤走的卡也不用再挪第二次。
            // 直接用最后一帧预览的规格：预览里邻居已经按它让好位了，
            // 落库再算一次只会得到另一套 arrange 结果，松手就会「自动整理」
            val shape = resizeShapeNow.value ?: CardBoard.snapShape(
                cols = (liveWidthPx + spacingPx) / stepPx,
                rows = (liveHeightPx + spacingPx) / stepPx,
                maxCols = CardBoard.COLUMNS - start.x,
                maxRows = CardBoard.MAX_SPAN
            )
            settle(start.copy(cols = shape.cols, rows = shape.rows))
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        resetGesture()
    }

    // 画布高度要同时容纳：拖动中卡片实际停的位置、手势锚点占位、以及被挤出去的卡。
    // 缩放时只按吸附后的规格算——用连续像素会多出一行空白，整页高度会跟着手指呼吸。
    val dragBottomPx = if (gesture == BoardGesture.MOVE && activeStart != null) {
        activeStart!!.y * stepPx + dragY + activeStart!!.rows * stepPx
    } else {
        0f
    }
    // 归位中的卡片带着残差，也得算进画布，否则画布会提前收缩把它裁掉
    val settleBottomPx = settlingKey?.let { id ->
        pending[id]?.let { box -> box.y * stepPx + dragY + box.rows * stepPx } ?: 0f
    } ?: 0f
    val previewBottomPx = previewAnchor?.let { (it.y + it.rows) * stepPx } ?: 0f
    val boardRows = maxOf(
        CardBoard.canvasRows(effective),
        ceil(maxOf(dragBottomPx, settleBottomPx, previewBottomPx) / stepPx).toInt(),
        // 被挤出去的卡可能落到更下面，画布得跟着长；松手后不再计入预览临时位，
        // 否则画布高度会在松手那一帧突变一下
        if (gesture != BoardGesture.NONE) {
            pushed.values.maxOfOrNull { it.y + it.rows } ?: 0
        } else {
            0
        },
        1
    )
    // 多留 12dp：最下面那张卡的外侧缩放手柄要画到卡片边界之外，不能被裁掉
    val boardHeight = cellWidth * boardRows + spacing * (boardRows - 1) + 12.dp

    // 网格提示淡入淡出：松手时跟着归位一起淡掉，而不是"啪"地消失
    val guidesAlpha by animateFloatAsState(
        targetValue = if (gesture != BoardGesture.NONE) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "gridGuides"
    )

    Box(modifier = modifier.fillMaxWidth().height(boardHeight)) {
        // 拖动时把"松手会落在哪一格"画出来：卡片跟手浮在上面，
        // 这个虚线框才是它真正的占位。不用猜，也就不会有"怎么又叠上了"的错觉。
        if (gesture == BoardGesture.MOVE && moveAnchor != null) {
            DropOutline(
                x = moveAnchor.x,
                y = moveAnchor.y,
                cols = moveAnchor.cols,
                rows = moveAnchor.rows,
                cellWidth = cellWidth,
                spacing = spacing,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
        }

        // 细网格提示：拖动 / 缩放时才显示，方便对齐
        if (guidesAlpha > 0.01f) {
            GridGuides(
                cellWidth = cellWidth,
                spacing = spacing,
                rows = boardRows,
                alpha = guidesAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }

        plans.indices.sortedBy { plans[it].plan.cardZ }.forEach { index ->
            val data = plans[index]
            // 按 id 取，绝不按 index：落库过程中列表只要有一次长度/顺序变化，
            // index 就会把别人的规格安到这张卡上，表现为「突然变大又缩回去」
            val box = packedByKey["p${data.plan.id}"] ?: return@forEach
            val key = "p${data.plan.id}"
            // 刚落库、列表还没刷新时先用乐观值顶上，避免松手后闪一下原位；
            // 缩放中还要把「已经被挤到新位置的卡」画在预览位上
            // 手势中：预览位优先，被挤的卡实时让位；松手后彻底不看 pushed——
            // 手指拖到空白处途中会路过别的格子，arrange 会临时把邻居挤到那些位置，
            // 但最终落库并不含它们。若松手那帧仍取 pushed，邻居会先跳到临时位再滑回。
            val shown = if (gesture != BoardGesture.NONE) {
                pushed[key] ?: pending[key] ?: box
            } else {
                pending[key] ?: box
            }
            val active = activeKey == key
            // 松手后还在滑向格子的那张：它虽然不再是 active，但偏移仍由 dragX/dragY 驱动
            val settling = settlingKey == key
            val resizing = active && gesture == BoardGesture.RESIZE
            // 尺寸只让「当前手势那张卡」跟随 shown（乐观值 / 预览规格）；
            // 其它卡一律用 packed 的规格。松手瞬间 shown 的来源会在
            // pushed → pending → box 之间切换，三者只要有一帧规格不一致，
            // 弹簧就会把整排卡的大小抖一下。arrange 本来就不改尺寸，
            // 所以这里锁死是安全且确定的。
            val faceCols = if (active) {
                if (resizing) resizeShape?.cols ?: shown.cols else shown.cols
            } else {
                box.cols
            }
            val faceRows = if (active) {
                if (resizing) resizeShape?.rows ?: shown.rows else shown.rows
            } else {
                box.rows
            }
            val dragging = (active && gesture == BoardGesture.MOVE) || settling
            val xPx = shown.x * stepPx + if (dragging) dragX else 0f
            val yPx = shown.y * stepPx + if (dragging) dragY else 0f
            val w = cellWidth * faceCols + spacing * (faceCols - 1)
            val h = cellWidth * faceRows + spacing * (faceRows - 1)
            // key()：卡片的组合身份必须跟着 id 走，而且**动画 State 也必须包进来**。
            // 落库置顶（cardZ 变化）会改变 forEach 顺序：动画若按循环位置复用，
            // 松手后 Room 刷新那一帧，每个位置的动画 State 就被错配给另一张卡——
            // 那张卡会从「别人的动画中间值」滑向自己家，整块板子看着就像自动整理乱动。
            // 包进 key 后动画身份跟卡走，顺序怎么变都不会串。
            key(key) {
                // 尺寸也走弹簧：跨格时和邻居一起弹过去，不会一格一格地"哆嗦"
                val animW by animateDpAsState(
                    targetValue = w,
                    animationSpec = CardSizeSpring,
                    label = "cardW"
                )
                val animH by animateDpAsState(
                    targetValue = h,
                    animationSpec = CardSizeSpring,
                    label = "cardH"
                )
                // 被挤走的卡用弹簧滑过去，正在跟手 / 归位的那张逐帧直给
                val cardOffset = rememberCardOffset(
                    target = IntOffset(xPx.roundToInt(), yPx.roundToInt()),
                    active = active || settling
                )
                val corner = if (animW < 100.dp || animH < 100.dp) 16.dp else 20.dp
                Box(
                    modifier = Modifier
                        .offset { cardOffset }
                        // 多出 8dp 容纳挂在圆角外侧的手柄，保证它仍在父节点命中范围内
                        .size(animW + 8.dp, animH + 8.dp)
                        .zIndex(if (active || settling) 10f else if (foregroundKey == key) 5f else 1f)
                ) {
                    PlanBoardCard(
                        data = data,
                        cols = faceCols,
                        rows = faceRows,
                        width = animW,
                        height = animH,
                        manageMode = manageMode,
                        selected = data.plan.id in selectedPlanIds,
                        active = active,
                        onToggleTimer = { onToggleTimer(data.plan.id) },
                        onClick = {
                            foregroundKey = key
                            if (manageMode) onToggleSelect(data.plan.id) else onPlanClick(data.plan)
                        },
                        onMoveStart = { startMove(shown) },
                        onMove = ::moveBy,
                        onMoveEnd = ::endMove,
                        onMoveCancel = ::cancelMove,
                        modifier = Modifier.size(animW, animH)
                    )
                    if (!manageMode) {
                        // 手柄是卡片的兄弟节点，不受圆角 clip 影响，挂在边沿外侧
                        ResizeGrip(
                            cornerRadius = corner,
                            onStart = { startResize(shown) },
                            onDrag = ::resizeBy,
                            onEnd = ::endResize,
                            onCancel = ::cancelResize,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .zIndex(2f)
                        )
                    }
                }
            }
        }

        trips.indices.sortedBy { trips[it].trip.cardZ }.forEach { index ->
            val data = trips[index]
            val box = packedByKey["t${data.trip.id}"] ?: return@forEach
            val key = "t${data.trip.id}"
            // 手势中：预览位优先，被挤的卡实时让位；松手后彻底不看 pushed——
            // 手指拖到空白处途中会路过别的格子，arrange 会临时把邻居挤到那些位置，
            // 但最终落库并不含它们。若松手那帧仍取 pushed，邻居会先跳到临时位再滑回。
            val shown = if (gesture != BoardGesture.NONE) {
                pushed[key] ?: pending[key] ?: box
            } else {
                pending[key] ?: box
            }
            val active = activeKey == key
            // 松手后还在滑向格子的那张：它虽然不再是 active，但偏移仍由 dragX/dragY 驱动
            val settling = settlingKey == key
            val resizing = active && gesture == BoardGesture.RESIZE
            // 尺寸只让「当前手势那张卡」跟随 shown（乐观值 / 预览规格）；
            // 其它卡一律用 packed 的规格。松手瞬间 shown 的来源会在
            // pushed → pending → box 之间切换，三者只要有一帧规格不一致，
            // 弹簧就会把整排卡的大小抖一下。arrange 本来就不改尺寸，
            // 所以这里锁死是安全且确定的。
            val faceCols = if (active) {
                if (resizing) resizeShape?.cols ?: shown.cols else shown.cols
            } else {
                box.cols
            }
            val faceRows = if (active) {
                if (resizing) resizeShape?.rows ?: shown.rows else shown.rows
            } else {
                box.rows
            }
            val dragging = (active && gesture == BoardGesture.MOVE) || settling
            val xPx = shown.x * stepPx + if (dragging) dragX else 0f
            val yPx = shown.y * stepPx + if (dragging) dragY else 0f
            val w = cellWidth * faceCols + spacing * (faceCols - 1)
            val h = cellWidth * faceRows + spacing * (faceRows - 1)
            // key()：同计划卡——动画 State 必须跟卡片 id 绑定，不能按循环位置复用，
            // 否则落库置顶改变顺序后，动画会错配到别的卡上（整块板子乱动）
            key(key) {
                // 尺寸也走弹簧：跨格时和邻居一起弹过去，不会一格一格地"哆嗦"
                val animW by animateDpAsState(
                    targetValue = w,
                    animationSpec = CardSizeSpring,
                    label = "cardW"
                )
                val animH by animateDpAsState(
                    targetValue = h,
                    animationSpec = CardSizeSpring,
                    label = "cardH"
                )
                // 被挤走的卡用弹簧滑过去，正在跟手 / 归位的那张逐帧直给
                val cardOffset = rememberCardOffset(
                    target = IntOffset(xPx.roundToInt(), yPx.roundToInt()),
                    active = active || settling
                )
                val corner = if (animW < 100.dp || animH < 100.dp) 16.dp else 20.dp
                Box(
                    modifier = Modifier
                        .offset { cardOffset }
                        // 多出 8dp 容纳挂在圆角外侧的手柄，保证它仍在父节点命中范围内
                        .size(animW + 8.dp, animH + 8.dp)
                        .zIndex(if (active || settling) 10f else if (foregroundKey == key) 5f else 1f)
                ) {
                    TripBoardCard(
                        trip = data.trip,
                        stops = data.stops,
                        legs = data.legs,
                        cols = faceCols,
                        rows = faceRows,
                        width = animW,
                        height = animH,
                        active = active,
                        manageMode = manageMode,
                        selected = data.trip.id in selectedTripIds,
                        onClick = {
                            foregroundKey = key
                            if (manageMode) onToggleTripSelect(data.trip.id) else onTripClick(data.trip)
                        },
                        onMoveStart = { startMove(shown) },
                        onMove = ::moveBy,
                        onMoveEnd = ::endMove,
                        onMoveCancel = ::cancelMove,
                        modifier = Modifier.size(animW, animH)
                    )
                    if (!manageMode) ResizeGrip(
                        cornerRadius = corner,
                        onStart = { startResize(shown) },
                        onDrag = ::resizeBy,
                        onEnd = ::endResize,
                        onCancel = ::cancelResize,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .zIndex(2f)
                    )
                }
            }
        }
    }
}

/**
 * 卡片偏移：手势进行中给非拖拽卡加一段弹簧补间，
 * 被挤走时是「弹」出去而不是瞬移；正在跟手的卡必须逐帧直给，否则会落后于手指。
 *
 * @param target 目标像素偏移
 * @param active 是否是当前正在拖拽 / 缩放的卡
 * @param gestureRunning 是否处于移动或缩放手势中
 * @return 实际用于布局的偏移
 */
@Composable
private fun rememberCardOffset(
    target: IntOffset,
    active: Boolean
): IntOffset {
    // 动画 State 必须常驻组合树。以前用 `if (active || !gestureRunning) return target`
    // 提前返回，松手那一帧 gestureRunning 变 false 会把 animateIntOffsetAsState
    // 整个节点销毁，返回值也从「动画中间值」瞬切到 target——邻居就抖一下。
    // 现在只有跟手/归位中的那张卡直给 target，其余永远走平滑动画。
    val animated by animateIntOffsetAsState(
        targetValue = target,
        animationSpec = CardMoveSpring,
        label = "cardOffset"
    )
    return if (active) target else animated
}

/**
 * 拖动中的落位虚框：显示卡片松手后会占哪几格。
 *
 * @param x 目标列
 * @param y 目标行
 * @param cols 占列数
 * @param rows 占行数
 * @param cellWidth 单格宽度
 * @param spacing 间距
 * @param color 线色
 */
@Composable
private fun DropOutline(
    x: Int,
    y: Int,
    cols: Int,
    rows: Int,
    cellWidth: Dp,
    spacing: Dp,
    color: Color
) {
    val step = cellWidth + spacing
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .offset(x = step * x, y = step * y)
            .size(
                width = cellWidth * cols + spacing * (cols - 1),
                height = cellWidth * rows + spacing * (rows - 1)
            )
    ) {
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(16.dp.toPx()),
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(9.dp.toPx(), 6.dp.toPx())
                )
            )
        )
    }
}

/**
 * 拖动时的 4 列细网格提示。
 *
 * @param cellWidth 单格宽度
 * @param spacing 间距
 * @param rows 行数
 * @param modifier 修饰
 */
@Composable
private fun GridGuides(
    cellWidth: Dp,
    spacing: Dp,
    rows: Int,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val step = (cellWidth + spacing).toPx()
        val cell = cellWidth.toPx()
        val color = Color.White.copy(alpha = 0.18f * alpha)
        for (row in 0 until rows) {
            for (col in 0..3) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(col * step, row * step),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
                    )
                )
            }
        }
    }
}

/**
 * 计划卡片的自由画布条目：背景、卡身手势、计时按钮与响应式内容。
 * 缩放手柄由外层 Box 贴在卡片外侧，不在这里渲染。
 */
@Composable
private fun PlanBoardCard(
    data: DayPlanCardData,
    cols: Int,
    rows: Int,
    width: Dp,
    height: Dp,
    manageMode: Boolean,
    selected: Boolean,
    active: Boolean,
    onToggleTimer: () -> Unit,
    onClick: () -> Unit,
    onMoveStart: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    onMoveCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = data.plan
    // 计划色多是 Material 600 这种高明度色（#FB8C00 橙、#00ACC1 青），
    // 直接按行程卡那套渲染会亮得发「荧光」；玻璃底统一压到 0.42 的亮度上限、
    // 白雾也收一半，这样和行程卡那抹深蓝是同一个亮度档，色相本身不变。
    val base = parseThemeColor(plan.colorHex)
    val deep = Color(base.red * 0.58f, base.green * 0.58f, base.blue * 0.58f)
    val cornerDp = if (width < 100.dp || height < 100.dp) 16.dp else 20.dp
    val shape = RoundedCornerShape(cornerDp)

    // 拿起时轻轻抬起来：放大一点点 + 一层投影，和手机桌面抓起图标的手感对齐
    val lift by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = CardLiftSpring,
        label = "lift"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = 1f + 0.035f * lift
                scaleY = 1f + 0.035f * lift
            }
            // iOS 通知那种半透明玻璃：彩色底 + 白雾 + 左上高光 + 彩色边缘光
            .shadow(
                elevation = 14.dp + 14.dp * lift,
                shape = shape,
                clip = false,
                ambientColor = base.copy(alpha = 0.70f),
                spotColor = base.copy(alpha = 0.60f)
            )
            .edgeGlow(dark = LocalIsDarkTheme.current)
            .clip(shape)
            .glassCard(
                base = base,
                deep = deep,
                cornerDp = cornerDp,
                // 暗色下换成深色玻璃，白字才压得住
                dark = LocalIsDarkTheme.current,
                // 计划卡的白雾收一半：压深之后再加那么多白会把橙色洗成土黄
                haze = 0.55f,
                // 亮度封顶 0.42：和行程卡那个深蓝落在同一档，青/橙不再显得「荧光」
                lumaCap = 0.42f
            )
            .cardBodyGestures(
                key = plan.id,
                enabled = !manageMode,
                onClick = onClick,
                onMoveStart = onMoveStart,
                onMove = onMove,
                onMoveEnd = onMoveEnd,
                onMoveCancel = onMoveCancel
            )
            // 管理态选中：整卡描一圈计划色，比塞按钮更直接，也不影响内容排版
            .then(
                if (manageMode && selected) {
                    Modifier.border(2.dp, base, shape)
                } else {
                    Modifier
                }
            )
    ) {
        // 玻璃拟态顶部高光
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.20f), Color.Transparent)
                    )
                )
        )

        // 融合装饰：把计划图标放大成一块同色系的半透明图形，压在右下角并出血裁切，
        // 让「图形—底色」是同一个色系里渐变过渡（参考稿那张卡的做法）。
        planIconVector(plan.icon)?.let { decor ->
            // 装饰尺寸按占几格走：1×1 要收着（不然整格都是图），宽扁卡横向有余地可以铺满右侧
            val decorFraction = when {
                cols == 1 && rows == 1 -> 0.82f
                rows == 1 -> 0.92f
                cols == 1 -> 0.66f
                else -> 0.74f
            }
            val decorAlpha = if (cols == 1 && rows == 1) 0.16f else 0.18f
            Icon(
                imageVector = decor,
                contentDescription = null,
                tint = base.copy(alpha = decorAlpha),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxHeight(decorFraction)
                    .aspectRatio(1f)
                    .offset(x = if (rows == 1) 18.dp else 28.dp, y = 16.dp)
            )
        }

        PlanFace(
            plan = plan,
            data = data,
            cols = cols,
            rows = rows,
            manageMode = manageMode,
            onToggleTimer = onToggleTimer
        )

        if (manageMode) {
            // 管理态不再往左上角塞按钮（会顶掉图标和标题的位置）：
            // 整张卡点击即切换选中，右上角只浮一个小勾做状态提示，选中时整卡描边。
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) base else Color.White.copy(alpha = 0.72f))
                    .border(1.dp, if (selected) base else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), CircleShape)
            ) {
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "已选择",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * 计划卡片的响应式正面内容。
 *
 * 分档只看「占几列几行」，不再用屏幕 dp 判断——同一规格在手机和宽屏上
 * 不该显示两套东西；每档内部再用宽高阈值决定次要信息是否出现。
 *
 * 四档共用同一套视觉层级，信息多但不抢位置：
 * 1. 头部：图标 + 标题（+ 节奏角标 / 备注，够大才显示）；
 * 2. 主数值：今日累计 **mm:ss**（计时中每秒跳动）+ 目标 / 剩余 / 百分比；
 * 3. 进度条；
 * 4. 底部计时状态栏：状态文字 + 大胶囊「开始 / 暂停」按钮。
 *
 * 计时按钮从右上角 20~28dp 的小圆点挪到底部整条状态栏：点击面积大得多、
 * 位置固定，也不会再和卡片中间的轻点 / 长按抢位置。右下角外侧挂着缩放
 * 手柄，所以底部栏右端统一留出 26dp。
 */
@Composable
private fun PlanFace(
    plan: PlanEntity,
    data: DayPlanCardData,
    cols: Int,
    rows: Int,
    manageMode: Boolean,
    onToggleTimer: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val goalSec = plan.dailyGoalMinutes * 60L
        val todaySec = data.todaySec.coerceAtLeast(0L)
        val percent = if (goalSec > 0) {
            (todaySec.toFloat() / goalSec.toFloat() * 100f).roundToInt()
        } else {
            0
        }
        val remain = goalSec - todaySec
        // 理财计划的目标是钱不是时间：卡片主数值、目标行都换成金额，
        // 否则一张"记账"卡片顶着 00:00 和一个开始计时按钮，怎么读都不对
        val financeCents = plan.dailyGoalCents.takeIf {
            PlanCategory.fromStorage(plan.category) == PlanCategory.FINANCE && it != 0L
        }
        val remainText = if (remain >= 0) "剩 ${clock(remain)}" else "超 ${clock(-remain)}"
        val elapsedText = financeCents?.let { Money.format(it) } ?: clock(todaySec)
        val goalText = if (financeCents != null) {
            // 单日的一笔就写「支出 ¥200」；老的范围型理财计划仍按「每日」读更准确
            val scope = if (plan.startDate == plan.endDate) "" else "每日"
            scope + (if (financeCents < 0) "支出 " else "收入 ") +
                Money.format(kotlin.math.abs(financeCents)).removePrefix("+")
        } else {
            "目标 ${clock(goalSec)} · $remainText"
        }
        val accent = parseThemeColor(plan.colorHex)
        // 理财卡不显示完成率：金额目标没有「今天完成了百分之多少」这回事
        val percentLabel = if (financeCents != null) "" else "$percent%"

        // 信息层级只看「占几格」，绝不用 dp 阈值：系统把「显示大小」调大后
        // density 变大、一格换算出的 dp 变小，那些 w >= 96.dp 之类的开关会
        // 瞬间把 1×N / N×1 卡砍成一个图标加一个 00:00。
        // 只有 1×1 是真紧凑（一格里横竖都放不下第二列）；2×1 / 3×1 / 4×1
        // 虽然只有一行高，但横向很宽，足够「标题 + 大数值 + 目标 + 进度条 + 按钮」。
        val dense = cols == 1 && rows == 1
        val narrow = cols == 1
        val stacked = rows >= 2
        // 一行高、横向很宽（2×1 / 3×1 / 4×1）：竖着堆「标题 + 数值 + 目标 + 进度条 + 按钮」
        // 必然超过一格的高度，Column 会把末尾的按钮量成 0 高——卡底只剩一条胶囊底边，
        // 图标和「开始」两个字全被裁掉。这类卡改横向分栏：左边信息，右边独立的按钮。
        val wideShort = rows == 1 && cols >= 2
        // 字号按真实可用高度缩放：一行高的卡高度才是瓶颈，按宽度算会把字撑爆；
        // 高卡则受宽度限制。1×1 还要再收一档，一格里横竖都只有一格。
        val shortSide = minOf(w.value, h.value)
        val scale = when {
            dense -> (shortSide / 120f).coerceIn(0.75f, 0.95f)
            rows == 1 -> (h.value / 88f).coerceIn(0.78f, 1.02f)
            else -> (shortSide / 148f).coerceIn(0.72f, 1.15f)
        }
        fun fs(base: Float) = (base * scale).sp

        // 标题 / 图标的字号跟行程卡走同一套「按占几格」的档位，不再跟着 scale 缩：
        // 1 列竖卡的 scale 只有 0.72，标题会被压到 9sp，看着像一行小字备注，
        // 和 2×2 大卡的 15sp 根本不是一套字号。
        val (headIconSize, headTitleSize) = when {
            // 1×1 也就一格，但标题和图标不能缩成「备注」：图标 18、标题 13，
            // 一格里刚好放得下「图标 + 三四个字」，和 1 列竖卡是同一眼的量级
            dense -> 18.sp to 13.sp
            cols == 1 -> 20.sp to 13.5.sp
            // 宽扁卡：宽 3 格以上左边够放（右边还挂着按钮），字号提到和行程卡一致
            rows == 1 -> if (cols >= 3) 20.sp to 15.sp else 18.sp to 14.sp
            else -> 24.sp to 15.sp
        }
        // 主数值：宽卡放大成「大字报」，窄卡宽度不够只能小一档（12:12:53 放不下更大）
        val valueSize = when {
            dense -> 13.sp
            cols == 1 -> 20.sp
            rows == 1 -> if (cols >= 3) 22.sp else 19.sp
            rows == 2 -> 26.sp
            else -> 28.sp
        }
        // 次要信息（日期 / 目标 / 剩余 / 周期）：按占格定档，1 列竖卡不再缩到 6sp
        val minorSize = when {
            dense -> 7.5.sp
            cols == 1 -> 8.5.sp
            else -> 9.5.sp
        }

        // 只有两行以上才有空间放节奏标签 / 日期 / 备注；一行高的宽扁卡让位给数值区
        val showChip = rows >= 2 && !manageMode && data.paceText != null
        val showNote = rows >= 3 && plan.note.isNotBlank()
        val hasRange = plan.startDate > 0 && plan.endDate >= plan.startDate
        val showRange = rows >= 2 && hasRange
        val showExtra = rows >= 3 && hasRange
        // 内容离卡片边框的距离：全尺寸统一用 1×1 卡那一套（左 10dp / 右 12dp），
        // 板子上 1×1 和 2×2 / 4×1 的标题、数值左边缘才对得齐。
        // 宽卡右下角挂着缩放手柄，右边多留一截，免得「开始 / 暂停」压在它下面。
        // 管理态不再往左上角塞按钮，左侧内边距和平时保持一致，内容不会横移
        // 所有规格共用同一条内边距：左 12 / 右 26（右边多出的 14dp 是给卡片右下角的缩放手柄让位，
        // 手柄挂在卡角外侧，如果不让位，按钮会被它压住）。上下也统一 12dp。
        val startPad = if (dense) 8.dp else 12.dp
        val endPad = if (dense) 10.dp else 26.dp
        // 1×1 一格高，上下留 12dp 会把内容挤爆，单独收一档
        val vertPad = if (dense) 6.dp else 12.dp
        // 标题 / 图标的位置微调（按屏幕像素量，只挪这一行，数值 / 进度条 / 按钮不动）：
        // 竖着排的卡下移（1×1 单独再下移一档）、一行高的宽扁卡上移（2×1 比 3/4×1 多一档）。
        val nudgeDown = with(LocalDensity.current) { 15f.toDp() }
        val nudgeDownOneByOne = with(LocalDensity.current) { 25f.toDp() }
        val nudgeUp = with(LocalDensity.current) { 10f.toDp() }
        val nudgeUpTwoByOne = with(LocalDensity.current) { 15f.toDp() }

        val today0 = remember { DateUtils.startOfDay(System.currentTimeMillis()) }
        val rangeFmt = remember { SimpleDateFormat("M/d", Locale.CHINA) }
        // 「第几天 / 共几天」按真实执行日算：只在周末执行时，周三不该显示成「第 3 天」。
        // 每天执行的老计划这里会退化成日历天数，数字与升级前一致。
        val scheduleDays = remember(plan.startDate, plan.endDate, plan.weekdaysMask, plan.dayRule) {
            PlanSchedule.countActive(plan) to PlanSchedule.activeIndexUntil(plan, today0)
        }
        val totalDays = if (hasRange) {
            scheduleDays.first.coerceAtLeast(1).toLong()
        } else {
            0L
        }
        val dayIndex = if (hasRange) {
            scheduleDays.second.coerceIn(1, totalDays.toInt()).toLong()
        } else {
            0L
        }
        val daysLeft = if (hasRange) {
            (totalDays - dayIndex).coerceAtLeast(0L)
        } else {
            0L
        }
        val cyclePercent = if (totalDays > 0) {
            (dayIndex * 100 / totalDays).toInt().coerceIn(0, 100)
        } else {
            0
        }
        // 窄卡放不下「第 N/M 天」，只留日期区间；宽卡才拼上进度
        val rangeText = if (narrow) {
            "${rangeFmt.format(Date(plan.startDate))}–${rangeFmt.format(Date(plan.endDate))}"
        } else {
            "${rangeFmt.format(Date(plan.startDate))}–" +
                "${rangeFmt.format(Date(plan.endDate))} · 第 $dayIndex/$totalDays 天"
        }

        CompositionLocalProvider(
            // MaterialTheme 的 bodyLarge 自带 24.sp 行高：只改 fontSize 不改 lineHeight，
            // 再小的字也会撑出 24dp 一行。1×1 / 2×1 / 3×1 就是被这个隐形的行高把按钮挤出卡片的。
            LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)
        ) {
            if (wideShort) {
                // ── 一行高的宽扁卡：横向分栏，按钮单独占一列，永远不会被内容挤掉 ──
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            // 与 1×1 计划卡用同一套边距，图标 / 标题离边框的距离一致
                            start = startPad,
                            end = endPad,
                            top = 5.dp,
                            bottom = 5.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            // 宽扁卡：图标 / 标题整体上移（2×1 比 3×1 / 4×1 再多 5px）
                            modifier = Modifier.offset(y = if (cols == 2) -nudgeUpTwoByOne else -nudgeUp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlanIconBadge(
                                icon = plan.icon,
                                side = headIconSize.value.dp * 1.25f,
                                tint = accent
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = plan.title,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                fontSize = headTitleSize,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = elapsedText,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                fontSize = valueSize,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = percentLabel,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                fontSize = minorSize,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = goalText,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.60f),
                            fontSize = minorSize,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ProgressBar(percent = percent, color = accent)
                    }
                    if (!manageMode && financeCents == null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        TimerBar(
                            running = data.running,
                            todaySec = todaySec,
                            accent = parseThemeColor(plan.colorHex),
                            showLabel = false,
                            buttonSize = if (cols <= 2) 34.dp else 38.dp,
                            onToggleTimer = onToggleTimer
                        )
                    }
                }
                return@CompositionLocalProvider
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = startPad,
                        end = endPad,
                        top = vertPad,
                        bottom = vertPad
                    ),
                verticalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 3.dp)
            ) {
                // ── 头部：图标 + 标题（字号跟行程卡同一套档位） ──
                Row(
                    // 靠左排版；1×1 下移 25px，其它竖卡下移 15px
                    modifier = Modifier.offset(y = if (dense) nudgeDownOneByOne else nudgeDown),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1×1 只有一格宽：徽章 + 标题并排放不下，直接把宽度让给标题
                    if (!dense) {
                        PlanIconBadge(
                            icon = plan.icon,
                            side = headIconSize.value.dp * 1.25f,
                            tint = accent
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = plan.title,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                        fontSize = headTitleSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (h >= 170.dp) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    // 节奏胶囊：宽卡挂在标题行右侧（和行程卡右上角标签同一条位置）；
                    // 竖卡宽度只有一格，放右边会被标题挤没，挪到下面单独一行
                    if (showChip && cols >= 2) {
                        Spacer(modifier = Modifier.width(6.dp))
                        PaceChip(text = data.paceText!!, fontSize = minorSize)
                    }
                }
                // 竖卡：胶囊单独占一行，紧跟在标题下面（下面本来就有一大块留白）
                if (showChip && cols < 2) {
                    Spacer(modifier = Modifier.height(2.dp))
                    PaceChip(text = data.paceText!!, fontSize = minorSize)
                }
                // 节奏标签和周期信息合并成一行，有「落后 N 天」时也不额外占行
                if (showRange) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = rangeText,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                        fontSize = minorSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showExtra) {
                    Text(
                        // 1 列卡只有 84dp 宽，「每日目标 20 分」会被截成「每日目…」，直接只留天数
                        text = if (cols == 1) {
                            "第 $dayIndex/$totalDays 天"
                        } else {
                            "第 $dayIndex/$totalDays 天 · 每日目标 ${plan.dailyGoalMinutes} 分"
                        },
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                        fontSize = minorSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showNote) {
                    Text(
                        text = plan.note,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.60f),
                        fontSize = minorSize,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // ── 主数值：今日累计 mm:ss（计时中每秒刷新） ──
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = elapsedText,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                        fontSize = valueSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // 1×1：按钮直接并进这一行右侧，省掉底部一整行，内容才不会挤在一起
                    // 理财卡没有"计时"这回事，按钮整个不出
                    if (dense && financeCents == null) {
                        Spacer(modifier = Modifier.weight(1f))
                        TimerCircleButton(
                            running = data.running,
                            accent = parseThemeColor(plan.colorHex),
                            size = 24.dp,
                            onToggleTimer = onToggleTimer
                        )
                    } else if (!narrow) {
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = percentLabel,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            fontSize = minorSize,
                            maxLines = 1
                        )
                    }
                }
                // 1×1 一格高，只留「时间 + 百分比 + 进度条 + 按钮」，目标数字交给进度条表达
                if (!dense) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = goalText,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.60f),
                            fontSize = minorSize,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (narrow) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = percentLabel,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                fontSize = minorSize,
                                maxLines = 1
                            )
                        }
                    }
                }
                ProgressBar(percent = percent, color = accent)
                if (showExtra) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "计划周期",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                                fontSize = minorSize,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                // 窄卡把「还剩 N 天」省掉，不然「计划周期」和它挤成一行会缺字
                                text = if (cols == 1) {
                                    "$cyclePercent%"
                                } else {
                                    "$cyclePercent% · 还剩 $daysLeft 天"
                                },
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                                fontSize = minorSize,
                                maxLines = 1
                            )
                        }
                        ProgressBar(percent = cyclePercent, color = Color.White.copy(alpha = 0.7f))
                    }
                }
                // 高卡：数值 / 进度条这一块居中，上下各留一段空白。
                // 只留上面那一段会让 1×3 / 1×4 的卡片中间空出一个大洞，
                // 分成两段反而看不出「空」，和标题贴顶的排法也更协调。
                if (stacked) {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // ── 底部计时状态栏（1×1 的按钮已并入数值行，这里不再重复） ──
                if (!manageMode && !dense && financeCents == null) {
                    TimerBar(
                        running = data.running,
                        todaySec = todaySec,
                        accent = parseThemeColor(plan.colorHex),
                        // 只有「够宽且有标题行」的卡才放状态文字，窄卡只留按钮
                        showLabel = !dense && !narrow,
                        // 按钮直径只跟「占几列」走：1×1 略小，2 列标准，3 列以上再大一档。
                        // 以前按 scale 缩，竖长 1×N 卡会被压成 20dp，几乎点不中。
                        buttonSize = when {
                            dense -> 30.dp
                            cols <= 2 -> 34.dp
                            else -> 38.dp
                        },
                        modifier = Modifier.fillMaxWidth(),
                        onToggleTimer = onToggleTimer
                    )
                } else if (!dense && financeCents == null) {
                    // 管理态隐藏了计时按钮，这里补上同样高度的占位，
                    // 让标题/数值/进度条留在原位，不会因为底部少了一块而被「挤走」
                    Spacer(
                        modifier = Modifier.height(
                            when {
                                dense -> 30.dp
                                cols <= 2 -> 34.dp
                                else -> 38.dp
                            }
                        )
                    )
                }
            }
        }
    }
}

/**
 * 底部计时状态栏：左边状态文字，右边一个带图标和文字的大胶囊按钮。
 *
 * 以前右上角那个 20~28dp 的小圆点既难点、又会误吞卡片中间的点击；
 * 现在按钮固定在底部、最小高度约 30dp、带「开始 / 暂停」文字，
 * 计时中整颗按钮变成白底实心 + 主题色文字，状态一眼可见。
 *
 * @param running 是否正在计时
 * @param todaySec 今日累计秒数（决定「未开始 / 已暂停」文案）
 * @param accent 计划主题色（计时中按钮的文字 / 图标色）
 * @param showLabel 是否显示左侧状态文字
 * @param alignEnd 按钮靠右；窄卡传 false 让按钮靠左，把右下角留给缩放手柄
 * @param compact 紧凑模式（更小的内边距与图标，但**始终保留文字**）
 * @param scale 字号 / 内边距的等比缩放系数
 * @param expand 撑满可用宽度（用 weight 占位把按钮顶到一侧）；横向分栏里必须传 false，
 *               否则 weight 子项会把整行撑满、把左边的信息列挤成 0 宽
 * @param stretch 胶囊按钮自己铺满整行（1×1 卡用它，把整个卡底变成点击区）
 * @param modifier 外部修饰符
 * @param onToggleTimer 开始 / 暂停回调
 */
/**
 * 计时圆形按钮：未运行是白底 + 计划色三角，运行中计划色实心 + 白色暂停条。
 *
 * @param running 是否正在计时
 * @param accent 计划色
 * @param size 直径
 * @param onToggleTimer 点击回调
 */
@Composable
private fun TimerCircleButton(
    running: Boolean,
    accent: Color,
    size: Dp,
    onToggleTimer: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .shadow(if (running) 8.dp else 5.dp, CircleShape)
            .clip(CircleShape)
            .background(if (running) accent else Color.White.copy(alpha = 0.96f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (running) 0.55f else 0.85f),
                shape = CircleShape
            )
            .clickable(onClick = onToggleTimer)
    ) {
        Icon(
            imageVector = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (running) "暂停计时" else "开始计时",
            tint = if (running) Color.White else accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
private fun TimerBar(
    running: Boolean,
    todaySec: Long,
    accent: Color,
    showLabel: Boolean,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
    onToggleTimer: () -> Unit
) {
    val pulse by rememberInfiniteTransition(label = "timerPulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )
    // 统一结构：整行铺满，状态文字靠左、圆形按钮靠右（没文字时按钮居右）
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (showLabel) Arrangement.SpaceBetween else Arrangement.End
    ) {
        if (showLabel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (running) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = pulse))
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = when {
                        running -> "计时中"
                        todaySec > 0 -> "已暂停"
                        else -> "未开始"
                    },
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }
        }
        TimerCircleButton(
            running = running,
            accent = accent,
            size = buttonSize,
            onToggleTimer = onToggleTimer
        )
    }
}

/**
 * 行程卡片的自由画布条目。
 */
@Composable
private fun TripBoardCard(
    trip: TripEntity,
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    cols: Int,
    rows: Int,
    width: Dp,
    height: Dp,
    active: Boolean,
    manageMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onMoveStart: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    onMoveCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val base = parseThemeColor(trip.colorHex)
    val deep = Color(base.red * 0.55f, base.green * 0.55f, base.blue * 0.55f)
    val cornerDp = if (width < 100.dp || height < 100.dp) 16.dp else 20.dp
    val shape = RoundedCornerShape(cornerDp)
    val dateFormat = remember { SimpleDateFormat("M/d", Locale.CHINA) }
    // 日期范围：窄卡只要「11/30–12/2」，大卡再带上出发时刻
    val shortDateText = if (trip.startDate > 0L && trip.endDate > 0L) {
        "${dateFormat.format(Date(trip.startDate))}–${dateFormat.format(Date(trip.endDate))}"
    } else {
        ""
    }
    val timeText = "%02d:%02d".format(trip.startMinuteOfDay / 60, trip.startMinuteOfDay % 60)
    val dateText = if (shortDateText.isEmpty()) {
        ""
    } else if (trip.startMinuteOfDay > 0) {
        "${dateFormat.format(Date(trip.startDate))} $timeText–${dateFormat.format(Date(trip.endDate))}"
    } else {
        shortDateText
    }
    // 进度要跟着时间走：每 30 秒重算一次，卡片放着不动也能看到进度往前挪
    var now by remember(trip.id) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(trip.id) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    // 第一站的开始时刻 = 行程日期 + 出发时间；有站点时按「停留 + 行驶」逐站推算
    val startAt = if (trip.startDate > 0L) {
        trip.startDate + trip.startMinuteOfDay * 60_000L
    } else {
        0L
    }
    // 站点时长全为 0 时不具备时间线（刚加站、还没填停留/交通），退回按行程日期算；
    // 出发时刻没设过（0）也按日期比例，避免把「没填时间」误当成 0 点已经走完
    val hasTimeline = stops.any { it.stayMinutes > 0 } || legs.any { it.durationMinutes > 0 }
    val cursor = if (stops.isNotEmpty() && trip.startDate > 0L && trip.startMinuteOfDay > 0 && hasTimeline) {
        tripCursor(stops, legs, startAt, now)
    } else {
        null
    }
    // 有时间线就用站点级进度（行驶中会落在两站之间）；
    // 没有站点 / 没设日期时退回「整段行程日期」的比例
    val progress = cursor?.overall
        ?: tripProgress(trip.startDate, trip.endDate, trip.startMinuteOfDay, now)

    // 拿起时轻轻抬起来：放大一点点 + 一层投影，和手机桌面抓起图标的手感对齐
    val lift by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = CardLiftSpring,
        label = "lift"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = 1f + 0.035f * lift
                scaleY = 1f + 0.035f * lift
            }
            // 与计划卡片一致的玻璃质感
            .shadow(
                elevation = 14.dp + 14.dp * lift,
                shape = shape,
                clip = false,
                ambientColor = base.copy(alpha = 0.70f),
                spotColor = base.copy(alpha = 0.60f)
            )
            .edgeGlow(dark = LocalIsDarkTheme.current)
            .clip(shape)
            .glassCard(
                base = base,
                deep = deep,
                cornerDp = cornerDp,
                dark = LocalIsDarkTheme.current
            )
            .cardBodyGestures(
                key = -trip.id,
                enabled = !manageMode,
                onClick = onClick,
                onMoveStart = onMoveStart,
                onMove = onMove,
                onMoveEnd = onMoveEnd,
                onMoveCancel = onMoveCancel
            )
            // 管理态选中：整卡描一圈行程色
            .then(
                if (manageMode && selected) Modifier.border(2.dp, base, shape) else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent))
                )
        )

        // 融合装饰：把行程用的大图标压成同色半透明图形，贴在右下角并出血裁切，
        // 让卡片不只是一块平整的渐变（和计划卡同一套做法）。
        Icon(
            imageVector = Icons.Outlined.Luggage,
            contentDescription = null,
            tint = base.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxHeight(0.74f)
                .aspectRatio(1f)
                .offset(x = 28.dp, y = 18.dp)
        )

        if (manageMode) {
            // 和计划卡一致：右上角浮一个小勾，不参与布局
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) base else Color.White.copy(alpha = 0.72f))
                    .border(
                        1.dp,
                        if (selected) base else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                        CircleShape
                    )
            ) {
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "已选择",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val h = maxHeight
            val tiny = w < 96.dp && h < 96.dp
            // 120dp 以下是「宽扁卡」：emoji + 标题 + 日期并成一行，否则日期会被卡片下沿切掉
            val short = h < 120.dp
            when {
                tiny -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        IconBadge(vector = Icons.Outlined.Luggage, side = 24.dp, tint = base)
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = trip.title.take(4),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        if (!manageMode) TripBadge(width = w)
                    }
                }

                short -> {
                    // 宽扁卡（1 行 2/3/4 列）空间够，标签仍浮在右上角；只有 1 列小卡才把标签排到正文下面
                    val wideShortCard = w >= 200.dp
                    Column(
                        // 高度 1 格的宽扁卡：标题/图标贴顶（和右上角标签几乎齐平），
                        // 四周边距和 1×1 保持一致（8dp），看起来是同一套卡片
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = if (wideShortCard) {
                            Arrangement.SpaceBetween
                        } else {
                            Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                        },
                        // 1×1 保持靠左：和 1×2 / 1×3 的左边缘对齐，读起来是一列
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // 高度只有 1 格的宽扁卡：图标和标题再大一号，整体往上靠；
                            // 1×1 也提一档（20 / 12.5），和计划卡 1×1 的 18 / 13 是同一眼的量级
                            IconBadge(vector = Icons.Outlined.Luggage, side = 26.dp, tint = base)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = trip.title,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                fontSize = if (wideShortCard) 15.sp else 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // 宽扁卡右上是「旅行规划」标签，标题不往那儿挤
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = if (wideShortCard) 74.dp else 0.dp)
                            )
                        }
                        // 日期单独占一行：和 emoji 挤在同一行时，1 列窄卡会把「11/30」截成「11/3」
                        // 宽扁卡还要放路线和横向进度，日期就不占这一行了（大卡里仍然有）
                        if (shortDateText.isNotEmpty() && w >= 96.dp && !wideShortCard) {
                            Text(
                                text = shortDateText,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                                fontSize = 8.5.sp,
                                maxLines = 1
                            )
                        }
                        // 宽扁卡（3×1 / 4×1）右边空着一大片，正好横着排一行站点 + 一条连着各站的进度
                        if (stops.isNotEmpty() && wideShortCard) {
                            HorizontalTripProgress(
                                stops = stops,
                                legs = legs,
                                progress = progress,
                                phase = cursor?.phase,
                                color = base,
                                maxWidth = w - 16.dp
                            )
                        }
                        // 1 列小卡：标签放在标题 / 日期下面，不跟正文抢上面那一条
                        if (!wideShortCard) if (!manageMode) TripBadge(width = w, minSp = 8.5f)
                    }
                }

                else -> {
                    // 1 列竖卡（1×2 / 1×3 / 1×4）：标题往上提、emoji 略收，给站点区多留一行；
                    // 宽 2 格以上（2×2 / 3×2 / …）空间够，图标和标题并到同一行，省下一整行高度
                    val narrowColumn = w < 150.dp
                    val wideCard = w >= 200.dp
                    Column(
                        // 四周边距和 1×1 卡完全一致（8dp）：同一张板子上，
                        // 大卡与 1×1 的图标/标题左边缘、离上下边框的距离才是同一条线
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (wideCard) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(vector = Icons.Outlined.Luggage, side = 28.dp, tint = base)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = trip.title,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    // 右上角浮着「旅行规划」标签，标题不往那儿顶
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 72.dp)
                                )
                            }
                        } else {
                            IconBadge(
                                vector = Icons.Outlined.Luggage,
                                side = if (narrowColumn) 26.dp else 30.dp,
                                tint = base
                            )
                            Text(
                                text = trip.title,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = if (h >= 160.dp) 3 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (shortDateText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            // 1 列窄卡放不下「11/21 08:00–11/22」，只留日期范围；宽卡才把出发时刻带上
                            Text(
                                text = if (w >= 150.dp) dateText else shortDateText,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // 卡片够大时把行程地点直接铺出来，不用点进去才知道去哪。
                        // 站点区吃掉头部以下的所有剩余高度，行数按**实际剩余空间**算：
                        // 宽扁卡（2×1）放不下就一行都不画，免得把上面的日期挤出去、下沿被圆角切掉。
                        if (stops.isNotEmpty()) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                // 宽度够就走蛇形路线：站点一行摆不下时弯一下折到下一行，
                                // 路线本身把卡面中间那一大片空白填满
                                if (maxWidth >= 150.dp && stops.size >= 2 && maxHeight >= 44.dp) {
                                    SnakeTripRoute(
                                        stops = stops,
                                        legs = legs,
                                        progress = progress,
                                        phase = cursor?.phase,
                                        color = base,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    VerticalTripTimeline(
                                        stops = stops,
                                        legs = legs,
                                        progress = progress,
                                        phase = cursor?.phase,
                                        color = base,
                                        showMeta = w >= 118.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 大卡、宽扁卡（≥200dp）的标签浮在右上角；1 列小卡的标签已经排进正文里了
            // 管理态右上角留给勾选标记，标签先收起来
            if (!manageMode && !tiny && (!short || w >= 200.dp)) {
                TripBadge(
                    width = w,
                    // 宽 2 格以上的卡和 1 列竖卡都提一档，别显得太小
                    minSp = when {
                        w >= 200.dp -> 10f
                        w < 150.dp -> 8.5f
                        else -> 0f
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 8.dp)
                )
            }
        }
    }
}

/**
 * 竖卡的直排站点列表：左边一条时间轴，右边站名 + 路程 / 停留。
 *
 * 只有 1 列宽的窄卡走这里；卡面宽到一行能摆两站时交给 [SnakeTripRoute]，
 * 让路线自己把中间那块空白填满。
 *
 * @param stops 站点
 * @param legs 站间交通，第 i 段连接第 i 站与第 i+1 站
 * @param progress 时间进度 0–1；null 表示没设行程时间，只画底轨
 * @param phase 当前阶段（停留 / 行驶），用来画当前位置
 * @param color 行程主题色：时间轴与已到达的节点用它
 * @param showMeta 卡够宽时才在站名右侧带「路程胶囊 + 停留时长」
 */
@Composable
private fun VerticalTripTimeline(
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    progress: Float?,
    phase: TripPhase?,
    color: Color,
    showMeta: Boolean,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    BoxWithConstraints(modifier = modifier) {
        // 每行固定 17dp + 3dp 间距，行数用同一个节拍反推，画出来的高度刚好等于可用高度，不会多出一行被裁掉
        val rows = ((maxHeight.value + 3f) / 20f).toInt()
        if (rows >= 1) {
            // 行数够多时留最后一行给「还有 N 站…」
            val showHint = stops.size > rows && rows >= 2
            val shown = if (showHint) rows - 1 else minOf(rows, stops.size)
            val lines = shown + if (showHint) 1 else 0
            // 站点少、卡很高时把多出来的空白摊进行距（大卡最多 26dp、小卡 12dp），
            // 不然 1×3 这种细高卡或 4×4 大卡会只剩顶上一小块有内容
            val gapDp = ((maxHeight.value - lines * 17f) / (lines - 1).coerceAtLeast(1))
                .coerceIn(3f, if (maxHeight >= 240.dp) 26f else 12f)
            Box(modifier = Modifier.fillMaxSize()) {
                // 左侧竖着的行程进度：一条时间轴 + 每个地点一枚小圆点，
                // 按「第一站开始时间 + 每站停留 + 行驶」逐站推进，
                // 行驶途中实心段会停在两站之间，替代原来的 1/2/3 序号
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            if (shown < 1) return@drawBehind
                            val pitch = 17.dp.toPx() + gapDp.dp.toPx()
                            val firstY = 8.5.dp.toPx()
                            val lastY = firstY + (shown - 1) * pitch
                            val x = 5.dp.toPx()
                            val stroke = 2.dp.toPx()
                            // 站点被截断时把比例折算进可见的这几行，线不会一下填满
                            val frac = progress?.let {
                                if (stops.size > shown) {
                                    (it * (stops.size - 1) / (shown - 1).toFloat())
                                        .coerceIn(0f, 1f)
                                } else {
                                    it
                                }
                            }
                            drawLine(
                                color = onSurface.copy(alpha = 0.16f),
                                start = Offset(x, firstY),
                                end = Offset(x, lastY),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            if (frac != null && shown > 1) {
                                drawLine(
                                    color = color.copy(alpha = 0.85f),
                                    start = Offset(x, firstY),
                                    end = Offset(x, firstY + (lastY - firstY) * frac),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                            repeat(shown) { i ->
                                val cy = firstY + i * pitch
                                // 节点是否「已到达」按整条行程的总站数折算，
                                // 这样站点没显示全（末尾有「还有 N 站…」）时位置也准
                                val reached = progress != null &&
                                    i.toFloat() / (stops.size - 1).coerceAtLeast(1) <= progress
                                drawCircle(
                                    color = if (reached) color else onSurface.copy(alpha = 0.28f),
                                    radius = 2.5.dp.toPx(),
                                    center = Offset(x, cy)
                                )
                            }
                            // 当前位置：停留时给该站套一圈光晕，行驶时在两站之间画一个行进点
                            if (frac != null && phase != null) {
                                val cy = firstY + (lastY - firstY) * frac
                                when (phase) {
                                    TripPhase.STAYING, TripPhase.FINISHED -> drawCircle(
                                        color = color.copy(alpha = 0.24f),
                                        radius = 5.5.dp.toPx(),
                                        center = Offset(x, cy)
                                    )

                                    TripPhase.MOVING -> drawCircle(
                                        color = onSurface,
                                        radius = 3.dp.toPx(),
                                        center = Offset(x, cy)
                                    )

                                    TripPhase.NOT_STARTED -> Unit
                                }
                            }
                        }
                )
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(gapDp.dp)
                ) {
                    stops.take(shown).forEachIndexed { index, stop ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().height(17.dp)
                        ) {
                            Text(
                                text = stop.name,
                                color = onSurface.copy(alpha = 0.92f),
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 14.dp)
                            )
                            // 从上一站过来的路程时长：竖卡的连接线在最左边、放不下字，
                            // 就把这段信息挂在「到达站」这一行，做成行程色小胶囊，
                            // 和右侧灰色的「停留」一眼分开（7.5sp 的 emoji 会糊成一团，索性只留数字）
                            val leg = legs.getOrNull(index - 1)
                            val legMinutes = if (index > 0) leg?.durationMinutes ?: 0 else 0
                            if (legMinutes > 0 && showMeta) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(color.copy(alpha = 0.15f))
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = TravelFormat.compact(legMinutes),
                                        color = color,
                                        fontSize = 7.sp,
                                        lineHeight = 9.sp,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            // 窄卡（1 列）里名称和分钟会挤在一起，只留名称
                            if (stop.stayMinutes > 0 && showMeta) {
                                Text(
                                    // 超过 1 小时不再写成「90分」，卡面统一用 h/m/d 短单位
                                    text = TravelFormat.compact(stop.stayMinutes),
                                    color = onSurface.copy(alpha = 0.56f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                    if (showHint) {
                        Text(
                            text = "还有 ${stops.size - shown} 站…",
                            modifier = Modifier.height(17.dp)
                                .padding(start = 14.dp),
                            color = onSurface.copy(alpha = 0.56f),
                            fontSize = 8.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * 蛇形行程路线：一行两站、行尾折返，用路线本身把竖卡中间那片空白填满。
 *
 * 走向就是站点顺序：第 1 行从左到右，到右边缘拐个弯往下，第 2 行再从右往左，依次折返。
 * 两站之间的线就是**路程**：线上挖一个缺口，缺口里写「交通方式图标 + 路程时长」；
 * 折返那一段的时长写在竖线内侧——那条带子夹在「上一行的线」和「下一行的站名」之间，天然空着。
 * 站名与停留时长一律压在线的上方，所以线上的字和站名永远不抢同一块地方。
 *
 * @param stops 站点，按行程顺序排列
 * @param legs 站间交通，第 i 段连接第 i 站与第 i+1 站
 * @param progress 时间进度 0–1；null 表示没设行程时间，只画底轨
 * @param phase 当前阶段（停留 / 行驶 / 结束），用来画当前位置
 * @param color 行程主题色：路线、已到达的站点与已走过的标签都用它
 */
@Composable
private fun SnakeTripRoute(
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    progress: Float?,
    phase: TripPhase?,
    color: Color,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val trackColor = color.copy(alpha = 0.22f)
    val fillColor = color.copy(alpha = 0.92f)
    val dotColor = onSurface.copy(alpha = 0.26f)
    val labelColor = onSurface.copy(alpha = 0.80f)
    val metaColor = onSurface.copy(alpha = 0.52f)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val plan = remember(stops, legs, wPx, hPx, onSurface) {
            buildSnakeRoute(
                stops = stops,
                legs = legs,
                wPx = wPx,
                hPx = hPx,
                density = density.density,
                nameColor = onSurface.copy(alpha = 0.90f),
                metaColor = metaColor,
                labelColor = labelColor,
                measurer = measurer
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (plan.pieces.isEmpty()) return@Canvas
            val stroke = 2.dp.toPx()
            val fillLength = progress?.let { it.coerceIn(0f, 1f) * plan.totalLength }
            // 先铺整条底轨，再把「已经走过」的那一段用行程色压上去
            plan.pieces.forEach { paintRoutePiece(it, trackColor, Float.MAX_VALUE, stroke) }
            if (fillLength != null) {
                plan.pieces.forEach { paintRoutePiece(it, fillColor, fillLength, stroke) }
            }
            // 线上的路程标签：走过的用行程色，没走到的用灰字
            plan.legLabels.forEach { label ->
                val passed = fillLength != null && label.distance <= fillLength
                drawText(
                    textLayoutResult = label.layout,
                    color = if (passed) color else labelColor,
                    topLeft = label.topLeft
                )
            }
            plan.nodes.forEach { node ->
                val reached = fillLength != null && node.distance <= fillLength
                drawCircle(
                    color = if (reached) color else dotColor,
                    radius = plan.dotRadius,
                    center = node.center
                )
                drawText(
                    textLayoutResult = node.name,
                    color = onSurface.copy(alpha = if (reached) 0.94f else 0.76f),
                    topLeft = node.nameTopLeft
                )
                node.meta?.let {
                    drawText(textLayoutResult = it, color = metaColor, topLeft = node.metaTopLeft)
                }
            }
            // 当前位置：停留时套一圈光晕，行驶时在路线上画一个行进点
            if (fillLength != null && phase != null) {
                val at = plan.pointAt(fillLength)
                when (phase) {
                    TripPhase.STAYING, TripPhase.FINISHED -> drawCircle(
                        color = color.copy(alpha = 0.22f),
                        radius = 5.5.dp.toPx(),
                        center = at
                    )

                    TripPhase.MOVING -> drawCircle(
                        color = onSurface,
                        radius = 3.dp.toPx(),
                        center = at
                    )

                    TripPhase.NOT_STARTED -> Unit
                }
            }
        }
    }
}

/**
 * 蛇形路线的一段：直线（[center] 为 null）或圆弧。
 *
 * [startAngle] / [sweep] 用角度制，圆弧上的点 = 圆心 + 半径 × (cos θ, sin θ)。
 * 折返处因此是一段**真正的圆**（半径给够时就是半个圆环），不是拼出来的折线，
 * 直线与圆弧在切点相接、切线连续，看起来才顺。
 * [from] 是这一段在整条路线上的起点距离。
 */
private class SnakePiece(
    val start: Offset,
    val end: Offset,
    val center: Offset?,
    val startAngle: Float,
    val sweep: Float,
    val from: Float
) {
    val radius: Float = if (center == null) 0f else (start - center).getDistance()

    val length: Float = if (center == null) {
        (end - start).getDistance()
    } else {
        abs(sweep) * (PI.toFloat() / 180f) * radius
    }

    /** 走过 [fraction] 之后落在哪；圆弧按角度插值，行进点不会离开弧线 */
    fun pointAt(fraction: Float): Offset {
        val f = fraction.coerceIn(0f, 1f)
        val c = center
        if (c == null) return start + (end - start) * f
        val angle = (startAngle + sweep * f) * (PI.toFloat() / 180f)
        return c + Offset(cos(angle) * radius, sin(angle) * radius)
    }
}

/** 蛇形路线上的一个站点：圆点位置 + 已经摆好位置的「名字 / 停留」文字 */
private class SnakeNode(
    val center: Offset,
    val name: TextLayoutResult,
    val meta: TextLayoutResult?,
    val nameTopLeft: Offset,
    val metaTopLeft: Offset,
    val distance: Float
)

/** 线上的一段路程标签（交通方式图标 + 时长），[distance] 是它在整条路线上的位置 */
private class SnakeLegLabel(
    val layout: TextLayoutResult,
    val topLeft: Offset,
    val distance: Float
)

/** [buildSnakeRoute] 排好的整条路线；绘制阶段只读它，不再做布局计算 */
private class SnakeRoutePlan(
    val pieces: List<SnakePiece>,
    val nodes: List<SnakeNode>,
    val legLabels: List<SnakeLegLabel>,
    val totalLength: Float,
    val dotRadius: Float
) {
    /** 沿路线走过 [length] 之后落到的点，用来画当前位置 */
    fun pointAt(length: Float): Offset {
        if (pieces.isEmpty()) return Offset.Zero
        val target = length.coerceIn(0f, totalLength)
        pieces.forEach { piece ->
            if (target <= piece.from + piece.length) {
                val f = if (piece.length <= 0f) 1f else (target - piece.from) / piece.length
                return piece.pointAt(f)
            }
        }
        return pieces.last().end
    }
}

/**
 * 把站点排成蛇形路线，并算好每段线、每个站点文字、每段路程标签的位置。
 *
 * **每行放几站不是写死的**：一行两站是最经典的大 S，但站点一多行数就上去了，
 * 行距被压扁之后折返半径也跟着变小、圆弧就不好看了。所以卡够宽、站点又多的时候
 * 自动改成一行 3~4 站（每行站数只影响排列，走向仍是逐站前进），
 * 行数压下来、行距变大，折返处才画得出大半径的圆弧。
 * 站名一律压在线的上方，线下面到下一行站名之间空出来的带子放折返段的时长。
 */
private fun buildSnakeRoute(
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    wPx: Float,
    hPx: Float,
    density: Float,
    nameColor: Color,
    metaColor: Color,
    labelColor: Color,
    measurer: TextMeasurer
): SnakeRoutePlan {
    fun dp(value: Float) = value * density

    val dotR = dp(3f)
    val edge = dotR + dp(2.5f)
    val pad = dp(3.5f)

    // 站点像文本换行一样排：一行能摆几站由宽度决定（一站约 40dp，字会跟着缩），
    // 一行摆满就弯一下折到下一行接着摆，下一行反向走 —— 不是「每行头尾各一个站点」。
    // 一行最多 4 站：5 站塞进 2×2 时每段只有 40dp 出头，站名、停留、路程图标全挤在一起，
    // 少放一站、多分一行，反而每个字都读得清
    val fitPerRow = (wPx / dp(40f)).toInt().coerceIn(2, 4)
    val rowsFitted = ceil(stops.size / fitPerRow.toFloat()).toInt().coerceAtLeast(1)
    // 一行就摆得下时还要看卡是什么形状：**近方的卡**（2×2）铺一行会上下空掉一大片，
    // 分成两行才把卡面用满；**宽扁卡**（3×2 / 4×2）本来就是一整条横线好看，
    // 硬拆两行反而每行只剩一两个点、中间空空荡荡
    val aspect = wPx / hPx.coerceAtLeast(1f)
    val rows = if (rowsFitted == 1 && stops.size >= 3 && aspect < 2.2f) 2 else rowsFitted
    // 行数定下来之后把站点**均分**到各行（6 站 2 行 → 3 + 3，不是 5 + 1）
    val baseCount = stops.size / rows
    val extra = stops.size % rows
    val rowCounts = IntArray(rows) { baseCount + if (it < extra) 1 else 0 }
    val rowH = hPx / rows

    // 字号两头都要让：行越高字越大（大卡上 9sp 看不清），但**站与站越挤字就得越小**，
    // 否则一行 4~5 站时名字必然压到隔壁。两个上限取小的那个
    val spByHeight = when {
        rowH >= dp(52f) -> 12f
        rowH >= dp(38f) -> 11f
        rowH >= dp(30f) -> 10f
        else -> 9f
    }
    val perStopW = if (rowCounts.max() <= 1) wPx else (wPx - 2f * edge) / (rowCounts.max() - 1)
    val spByWidth = when {
        perStopW >= dp(92f) -> 12f
        perStopW >= dp(66f) -> 11f
        perStopW >= dp(50f) -> 10f
        else -> 9f
    }
    val nameSp = minOf(spByHeight, spByWidth)
    val nameStyle = TextStyle(
        fontSize = nameSp.sp,
        fontWeight = FontWeight.SemiBold,
        color = nameColor
    )
    val metaStyle = TextStyle(
        fontSize = (nameSp * 0.78f).sp,
        fontWeight = FontWeight.Medium,
        color = metaColor
    )
    val legStyle = TextStyle(
        // 压在线上的一枚标签要占掉一段线，字太大整段线就只剩标签了，比站名小一档刚好
        fontSize = (nameSp * 0.82f).sp,
        fontWeight = FontWeight.SemiBold,
        color = labelColor
    )

    // 站名先按原样量一遍：短名字（2~3 字）一律不截断，只有真的比邻居的间距还宽时才省略，
    // 否则小卡上「广州」会被无缘无故截成「广…」
    val nameFull = stops.map {
        measurer.measure(text = AnnotatedString(it.name), style = nameStyle, maxLines = 1)
    }
    val widestName = (nameFull.maxOfOrNull { it.size.width } ?: 0).toFloat()
    val minSpacing = if (rowCounts.max() <= 1) wPx else (wPx - 2f * edge) / (rowCounts.max() - 1)
    val maxNameW = minOf(
        widestName,
        minOf(minSpacing * 0.72f, wPx / 2f - dp(24f)).coerceAtLeast(dp(24f))
    ).toInt()
    val nameLayouts = nameFull.mapIndexed { index, full ->
        if (full.size.width <= maxNameW) {
            full
        } else {
            measurer.measure(
                text = AnnotatedString(stops[index].name),
                style = nameStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = maxNameW)
            )
        }
    }
    // 行距被站点数量压到 34dp 以下时（2×2 塞进十几个站就是这样），
    // 「站名 + 停留」挤成一片、谁也读不出来 —— 这时候先舍停留，只留站名，
    // 信息少一半但每个字都分得清；卡够高就照常显示
    val denseRows = rowH < dp(34f)
    val metaLayouts = stops.map {
        if (!denseRows && it.stayMinutes > 0) {
            measurer.measure(
                text = AnnotatedString(TravelFormat.compact(it.stayMinutes)),
                style = metaStyle
            )
        } else {
            null
        }
    }
    // 每段路上写什么：交通方式图标 + 路程时长；图标单独放大一档，
    // 不然 9~10sp 的 emoji 在小卡上就是一块认不出的色斑；没填时长就只留图标
    val legLayouts = (0 until (stops.size - 1).coerceAtLeast(0)).map { index ->
        val leg = legs.getOrNull(index)
        val emoji = TravelMode.of(leg?.mode).emoji
        val minutes = leg?.durationMinutes ?: 0
        val label = buildAnnotatedString {
            withStyle(SpanStyle(fontSize = (nameSp * 0.95f).sp)) { append(emoji) }
            if (minutes > 0) {
                append(" ")
                withStyle(SpanStyle(fontSize = (nameSp * 0.86f).sp)) {
                    append(TravelFormat.compact(minutes))
                }
            }
        }
        measurer.measure(text = label, style = legStyle)
    }

    // 站名那一行的高度：所有站名都压在线的上方，线下面到下一行站名之间就空出一条带子，
    // 折返那段的「交通方式 + 时长」正好放在这条带子里
    val bandH = nameLayouts.maxOf { it.size.height }
    val legH = (legLayouts.maxOfOrNull { it.size.height } ?: 0).toFloat()
    // 一条线挂在最上面（站名贴住站点区顶部），最后一条挂到最下面，中间各行均分。
    // [topExtra] 是给「压在线上」的路程标签让出的半个字高（站名要再往上抬一点），
    // [bottomReserve] 是底部留给最后一行路程的字高 —— 后两者都只在真的要写标签时才留：
    // 站点一多（2×2 塞十几站）行距本来就挤，再白留一条字高，最后一行就被推到卡片圆角外面
    fun lineY(row: Int, topExtra: Float, bottomReserve: Float): Float {
        // 只有一行时不往 62% 压：站名在上、路程在下，线放正中上下才对称
        if (rows <= 1) return hPx * 0.5f
        val first = bandH + pad * 2f + topExtra
        val lastRaw = hPx - pad * 2f - bottomReserve
        val last = if (lastRaw > first) lastRaw else hPx - pad * 2f
        return first + (last - first) * row / (rows - 1)
    }

    val stopRow = IntArray(stops.size)
    val stopCol = IntArray(stops.size)
    var walk = 0
    for (row in 0 until rows) {
        for (col in 0 until rowCounts[row]) {
            stopRow[walk] = row
            stopCol[walk] = col
            walk++
        }
    }

    fun visualCol(index: Int): Int {
        val row = stopRow[index]
        return if (row % 2 == 0) stopCol[index] else rowCounts[row] - 1 - stopCol[index]
    }

    // 先按「上下都不留字高」量一遍，看看行距到底够不够把路程写在线上：
    // 够才把站名抬起来、底部留出半行字高；不够就整条路线铺满（宁可不要路程标签，
    // 也不能把站名顶到上一行的线上、或把末行顶出卡外）
    val lineYsBare = FloatArray(rows) { lineY(it, 0f, 0f) }
    val minGapBare =
        if (rows <= 1) 0f else (1 until rows).minOf { abs(lineYsBare[it] - lineYsBare[it - 1]) }
    val legRoom = if (rows <= 1) hPx else minGapBare
    // 标签压在线上、上下各占半个字高：站名要再抬 pad + 半字高，下一行站名同理
    val showLegLabels = legH > 0f && legRoom >= bandH + pad * 2f + legH + dp(2f)
    val nameLift = if (showLegLabels) legH / 2f else 0f
    val lineYs = FloatArray(rows) { lineY(it, nameLift, nameLift) }
    val minGap = if (rows <= 1) 0f else (1 until rows).minOf { abs(lineYs[it] - lineYs[it - 1]) }
    // 折返半径：不超过半个行距（超过两行就压到一起了），也不超过半个 arc 的观感上限。
    // 半径小到极限时竖直段会一路伸到下一行站名的正上方、弧从名字中间穿过去，
    // 所以行距挤的时候直接取半个行距，两段弧拼成一个小半圆、没有竖直段
    val turnR = if (rows <= 1) {
        0f
    } else {
        minOf(minGap * 0.5f, maxOf(wPx * 0.055f, dp(8f)), dp(17f))
    }

    // 每行按该行站数等分。**整行**只要有一端要折返，就把那一端统一让出 turnR，
    // 让圆弧正好从站点上弯出去：站点既落在切点上，又不会被圆弧挤得跟邻站贴脸
    // （逐站各让各的会让末两站的间距塌掉）
    val rowFirst = IntArray(rows) { -1 }
    val rowLast = IntArray(rows) { -1 }
    for (i in stops.indices) {
        val r = stopRow[i]
        if (rowFirst[r] < 0) rowFirst[r] = i
        rowLast[r] = i
    }
    // left / right 是**视觉**方向，而 rowFirst / rowLast 是按站点顺序排的：奇数行整行反向，
    // 两者正好对调。收缩必须认视觉那一端 —— 否则第 2、4 行（反向行）的右端会拿错站，
    // 折返弧从 w-edge-turnR 起弯、水平线却从 w-edge 开始，右边就多出一小截线头
    fun leftEnd(row: Int): Int = if (row % 2 == 0) rowFirst[row] else rowLast[row]
    fun rightEnd(row: Int): Int = if (row % 2 == 0) rowLast[row] else rowFirst[row]
    val positions = List(stops.size) { index ->
        val row = stopRow[index]
        val count = rowCounts[row]
        val col = visualCol(index)
        val left = edge + if (leftEnd(row) > 0) turnR else 0f
        val right = wPx - edge - if (rightEnd(row) < stops.size - 1) turnR else 0f
        val x = if (count <= 1) (left + right) / 2f else left + (right - left) * col / (count - 1)
        Offset(x, lineYs[row])
    }

    // 站名默认居中压在点的正上方；**参与折返的那一端要朝卡内收**（贴到圆点旁边），
    // 否则名字的半个身子正好压在折返弧的竖直段上。收进来之后与前站的间距就是
    // 「站距 − 名字宽」，一行 4 站时还留得出几 dp，够用了
    fun labelStartX(index: Int, centerX: Float, totalW: Float): Float {
        val row = stopRow[index]
        val col = visualCol(index)
        val turnLeft = col == 0 && leftEnd(row) > 0
        val turnRight = col == rowCounts[row] - 1 && rightEnd(row) < stops.size - 1
        val raw = when {
            turnLeft -> centerX + dotR + dp(1f)
            turnRight -> centerX - dotR - dp(1f) - totalW
            else -> centerX - totalW / 2f
        }
        val maxStart = (wPx - totalW - dp(3f)).coerceAtLeast(dp(2f))
        return raw.coerceIn(dp(2f), maxStart)
    }
    // 站名占线的上方，路程标签就全放到线的下方 —— 一条带子只放一种信息，永远不会互相压。
    // 能不能放得下，上面的 belowRoom / showLegLabels 已经算过了

    val pieces = ArrayList<SnakePiece>()
    val legLabels = ArrayList<SnakeLegLabel>()
    val nodeDistances = FloatArray(stops.size)
    // 站点的圆点默认落在折线的拐角上；折返那两站改落在弯的中间，
    // 弯一大圆点就不会浮在线外面（0.25 是二次曲线中点相对拐角的偏移）
    val dotCenters = ArrayList<Offset>(stops.size).apply { addAll(positions) }
    var cursor = 0f

    fun add(start: Offset, end: Offset) {
        val length = (end - start).getDistance()
        if (length <= 0.01f) return
        pieces += SnakePiece(start, end, null, 0f, 0f, cursor)
        cursor += length
    }

    fun addArc(start: Offset, end: Offset, center: Offset, startAngle: Float, sweep: Float) {
        val radius = (start - center).getDistance()
        val length = abs(sweep) * (PI.toFloat() / 180f) * radius
        if (length <= 0.01f) return
        pieces += SnakePiece(start, end, center, startAngle, sweep, cursor)
        cursor += length
    }

    for (index in 0 until stops.size - 1) {
        val sameRow = stopRow[index] == stopRow[index + 1]
        if (sameRow) {
            val y = positions[index].y
            val x0 = positions[index].x
            val x1 = positions[index + 1].x
            // 站点已经让过折返半径了，水平段就在两个圆点之间直连（线端被圆点盖住）
            val fromX = x0
            val toX = x1
            val dir = if (toX > fromX) 1f else -1f
            val mid = (fromX + toX) / 2f
            val layout = legLayouts.getOrNull(index)?.takeIf { showLegLabels }
            val segStart = cursor
            // 路程标签**直接压在这段线上**：线在中间断开、留出一个刚好容得下字的缺口，
            // 文字嵌进缺口里垂直居中，看起来就是「●──🚄 6h──●」这种一条线串起来的样子
            val gap = layout?.let { it.size.width / 2f + dp(2.5f) } ?: 0f
            if (layout != null && abs(toX - fromX) > gap * 2f + dp(4f)) {
                add(Offset(fromX, y), Offset(mid - gap * dir, y))
                legLabels += SnakeLegLabel(
                    layout = layout,
                    topLeft = Offset(mid - layout.size.width / 2f, y - layout.size.height / 2f),
                    distance = segStart + abs(mid - fromX)
                )
                add(Offset(mid + gap * dir, y), Offset(toX, y))
            } else {
                add(Offset(fromX, y), Offset(toX, y))
            }
        } else {
            // 折返：从站点上直接弯出去 —— 两段四分之一圆拼成半个调头，
            // 站点就落在两个切点上，线条从圆点平滑地起弯，不再「点在这、线在那」
            val xEdge = positions[index].x
            val y0 = positions[index].y
            val y1 = positions[index + 1].y
            // 往离得近的那一侧外缘鼓出去（行末在右就往右，行首在左就往左）
            val outward = if (xEdge > wPx * 0.5f) 1f else -1f
            val xOut = xEdge + outward * turnR
            val sweep = outward * 90f
            addArc(
                start = Offset(xEdge, y0),
                end = Offset(xOut, y0 + turnR),
                center = Offset(xEdge, y0 + turnR),
                startAngle = -90f,
                sweep = sweep
            )
            // 折返这一段：竖向的「腰」同样把路程压上去 —— 竖线在中间断开、留出标签的高度，
            // 文字横着嵌进缺口（宽出来的部分落在两行之间的空白里，不碰站名）。
            // 竖直段短到塞不下（行距被压得很紧）才退回弧朝卡内的一侧
            val legTop = y0 + turnR
            val legBottom = y1 - turnR
            val legMidY = (y0 + y1) / 2f
            val legLayout = legLayouts.getOrNull(index)?.takeIf { showLegLabels }
            val halfH = (legLayout?.size?.height ?: 0) / 2f + dp(1.5f)
            val onLine = legLayout != null && legBottom - legTop > halfH * 2f + dp(3f)
            if (onLine) {
                add(Offset(xOut, legTop), Offset(xOut, legMidY - halfH))
                legLabels += SnakeLegLabel(
                    layout = legLayout!!,
                    topLeft = Offset(
                        // 竖线贴着卡边，标签居中会被右边缘切掉，所以夹回卡内 ——
                        // 线从标签靠外的那一段穿过去，看着仍是「压在这段线上」
                        (xOut - legLayout.size.width / 2f).coerceIn(
                            dp(2f),
                            (wPx - legLayout.size.width - dp(3f)).coerceAtLeast(dp(2f))
                        ),
                        legMidY - legLayout.size.height / 2f
                    ),
                    distance = (nodeDistances[index] + cursor) / 2f
                )
                add(Offset(xOut, legMidY + halfH), Offset(xOut, legBottom))
            } else {
                add(Offset(xOut, legTop), Offset(xOut, legBottom))
                // 退回内侧：贴着两个圆点朝卡内的一侧写，位置取「这一行的线」到下一行站名顶部的中点
                val nextBandTop = lineYs[stopRow[index + 1]] - pad - bandH
                legLayout?.let { layout ->
                    val centerY = (y0 + nextBandTop) / 2f
                    val anchor = xEdge - outward * dp(6f)
                    val rawLeft = if (outward > 0) anchor - layout.size.width else anchor
                    legLabels += SnakeLegLabel(
                        layout = layout,
                        topLeft = Offset(
                            rawLeft.coerceIn(
                                dp(1f),
                                (wPx - layout.size.width - dp(1f)).coerceAtLeast(dp(1f))
                            ),
                            centerY - layout.size.height / 2f
                        ),
                        distance = (nodeDistances[index] + cursor) / 2f
                    )
                }
            }
            // 第二段圆弧：从竖直段底端再拐回站点（和第一段对称）
            addArc(
                start = Offset(xOut, y1 - turnR),
                end = Offset(xEdge, y1),
                center = Offset(xEdge, y1 - turnR),
                startAngle = if (outward > 0) 0f else 180f,
                sweep = sweep
            )
        }
        nodeDistances[index + 1] = cursor
    }

    val nodes = stops.mapIndexed { index, _ ->
        val center = dotCenters[index]
        val cx = center.x
        val cy = center.y
        val name = nameLayouts[index]
        val meta = metaLayouts[index]
        val metaH = meta?.size?.height ?: 0
        val nodeBandH = maxOf(name.size.height, metaH)
        // 站名一律压在线的上方：写了路程标签时再往上抬半个字高，两者各占线的一侧
        val bandTop = cy - pad - nameLift - nodeBandH
        val gap = if (meta != null) dp(3f) else 0f
        val totalW = name.size.width + (meta?.let { gap + it.size.width } ?: 0f)
        val startX = labelStartX(index, cx, totalW)
        SnakeNode(
            center = Offset(cx, cy),
            name = name,
            meta = meta,
            nameTopLeft = Offset(startX, bandTop + (nodeBandH - name.size.height) / 2f),
            metaTopLeft = Offset(
                startX + name.size.width + gap,
                bandTop + (nodeBandH - metaH) / 2f
            ),
            distance = nodeDistances[index]
        )
    }

    return SnakeRoutePlan(
        pieces = pieces,
        nodes = nodes,
        legLabels = legLabels,
        totalLength = cursor,
        dotRadius = dotR
    )
}

/**
 * 画蛇形路线的一段：没有 [visibleEnd] 限制就整段画；限制在某一段里就只画前面那一截，
 * 用来把「已经走过」的部分换成行程色。圆弧按角度截断，走一半就是半个圆环。
 */
private fun DrawScope.paintRoutePiece(
    piece: SnakePiece,
    color: Color,
    visibleEnd: Float,
    stroke: Float
) {
    if (visibleEnd <= piece.from) return
    val fraction = if (piece.length <= 0f) {
        1f
    } else {
        ((visibleEnd - piece.from) / piece.length).coerceIn(0f, 1f)
    }
    val center = piece.center
    if (center == null) {
        drawLine(color, piece.start, piece.pointAt(fraction), stroke, StrokeCap.Round)
    } else {
        val path = Path().apply {
            moveTo(piece.start.x, piece.start.y)
            arcTo(
                rect = Rect(center = center, radius = piece.radius),
                startAngleDegrees = piece.startAngle,
                sweepAngleDegrees = piece.sweep * fraction,
                forceMoveTo = false
            )
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

/**
 * 横向行程进度：一行站点 + 一条把各站串起来的进程线。
 *
 * 每站等宽居中，节点画在每一格的中心正下方；两站之间的那段线代表**路程**，
 * 所以路程时长直接标在这段线上（`广州 ──6h── 三亚`），停留时长挂在地名下面。
 * 行程色实心部分表示「按行程时间已经走过」的比例。
 * 宽度不够时保留前 N 站，末尾一格写「还有 N 站」，不硬挤成一团。
 *
 * @param stops 站点
 * @param legs 站间交通，第 i 段连接第 i 站与第 i+1 站
 * @param progress 时间进度 0–1；null 表示没设行程时间，只画底纹
 * @param phase 当前阶段（停留 / 行驶），用来画当前位置的亮点
 * @param color 行程主题色：连接线与节点用它，卡片本身是浅色玻璃，白色会看不见
 * @param maxWidth 可用宽度（扣掉卡片左右内边距）
 */
@Composable
private fun HorizontalTripProgress(
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    progress: Float?,
    phase: TripPhase?,
    color: Color,
    maxWidth: Dp,
    modifier: Modifier = Modifier
) {
    // 卡片底色是行程色的浅玻璃，文字与连线都不能再用白色（浅色主题下等于消失）
    val labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val trackColor = color.copy(alpha = 0.26f)
    val fillColor = color.copy(alpha = 0.90f)
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    // Canvas 的绘制 lambda 不是 @Composable，主题色得先在组合期取出来
    val movingDotColor = MaterialTheme.colorScheme.onSurface
    // 每站至少 40dp（站点名 + 点下面那行时长），塞不下就退成「前几站 + 剩余站数」
    val slots = (maxWidth / 40.dp).toInt().coerceAtLeast(2)
    val hasMore = stops.size > slots
    val shown = if (hasMore) (slots - 1).coerceAtLeast(1) else stops.size
    val cells = shown + if (hasMore) 1 else 0
    // 每段的「路程时长」文案；0 表示这段没填时长，线上就不写字
    val legLabels = remember(stops, legs, shown) {
        (0 until (shown - 1).coerceAtLeast(0)).map { i ->
            val minutes = legs.getOrNull(i)?.durationMinutes ?: 0
            if (minutes > 0) TravelFormat.compact(minutes) else ""
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        fontSize = 6.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = labelColor
    )
    val passedStyle = labelStyle.copy(color = color)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            stops.take(shown).forEach { stop ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stop.name,
                        color = labelColor,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    // 停留时长挂在名字下面，和线上那段「路程时长」分开认
                    if (stop.stayMinutes > 0) {
                        Text(
                            text = TravelFormat.compact(stop.stayMinutes),
                            color = labelColor.copy(alpha = 0.55f),
                            fontSize = 6.5.sp,
                            lineHeight = 8.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            if (hasMore) {
                Text(
                    text = "还有 ${stops.size - shown} 站",
                    color = labelColor.copy(alpha = 0.62f),
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(11.dp)
        ) {
            if (cells < 1 || shown < 1) return@Canvas
            val cellW = size.width / cells
            val y = size.height / 2f
            val firstX = cellW * 0.5f
            val lastX = cellW * (shown - 0.5f)
            val stroke = 2.dp.toPx()
            val dotR = 2.2.dp.toPx()
            val gapPad = 2.dp.toPx()
            // 时间比例折算到可见站点的跨度上，站点被截断时也不会一下填满
            val frac = progress?.let {
                if (stops.size > shown) {
                    (it * (stops.size - 1) / (shown - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                } else {
                    it
                }
            }
            val fillEnd = frac?.let { firstX + (lastX - firstX) * it }

            // 一段线：先铺底轨，再把已经走过的那部分用行程色压上去；标签会把线掏空一段
            fun piece(from: Float, to: Float) {
                if (to <= from) return
                drawLine(trackColor, Offset(from, y), Offset(to, y), stroke, StrokeCap.Round)
                if (fillEnd != null && fillEnd > from) {
                    drawLine(
                        fillColor,
                        Offset(from, y),
                        Offset(minOf(fillEnd, to), y),
                        stroke,
                        StrokeCap.Round
                    )
                }
            }

            if (shown > 1) {
                for (i in 0 until shown - 1) {
                    val x1 = firstX + i * cellW
                    val x2 = x1 + cellW
                    val mid = (x1 + x2) / 2f
                    val text = legLabels.getOrNull(i).orEmpty()
                    val layout = if (text.isEmpty()) {
                        null
                    } else {
                        measurer.measure(AnnotatedString(text), labelStyle)
                    }
                    val halfGap = layout?.let { it.size.width / 2f + gapPad } ?: 0f
                    val from = x1 + dotR
                    val to = x2 - dotR
                    if (layout != null && to - from > halfGap * 2f + 2.dp.toPx()) {
                        // 线在中间让位给「路程时长」，读起来就是「这一段的路上要多久」
                        piece(from, mid - halfGap)
                        piece(mid + halfGap, to)
                        drawText(
                            textMeasurer = measurer,
                            text = text,
                            style = if (fillEnd != null && fillEnd >= mid) passedStyle else labelStyle,
                            topLeft = Offset(mid - layout.size.width / 2f, y - layout.size.height / 2f)
                        )
                    } else {
                        piece(from, to)
                    }
                }
            }

            repeat(shown) { i ->
                val reached = when {
                    frac == null -> false
                    shown == 1 -> frac >= 0.5f
                    else -> i.toFloat() / (shown - 1) <= frac
                }
                drawCircle(
                    color = if (reached) color else dotColor,
                    radius = dotR,
                    center = Offset(firstX + i * cellW, y)
                )
            }
            // 当前位置：停留时套一圈光晕，行驶时在两站之间画一个行进点
            if (fillEnd != null && phase != null) {
                when (phase) {
                    TripPhase.STAYING, TripPhase.FINISHED -> drawCircle(
                        color = color.copy(alpha = 0.24f),
                        radius = 5.dp.toPx(),
                        center = Offset(fillEnd, y)
                    )

                    TripPhase.MOVING -> drawCircle(
                        color = movingDotColor,
                        radius = 2.8.dp.toPx(),
                        center = Offset(fillEnd, y)
                    )

                    TripPhase.NOT_STARTED -> Unit
                }
            }
        }
    }
}

/**
 * 行程卡上的「旅行规划」小标签。
 *
 * 字号按卡片宽度退三档，保证 1 列窄卡上也放得下。
 *
 * @param width 卡片宽度，用来决定字号与左右留白
 * @param minSp 最小字号（1 列竖卡传 8.5sp 提一档，1×1 小卡保持默认）
 */
@Composable
private fun TripBadge(width: Dp, modifier: Modifier = Modifier, minSp: Float = 0f) {
    val base = when {
        width >= 150.dp -> 8.5f
        width >= 110.dp -> 7.5f
        else -> 6.5f
    }
    val sp = maxOf(base, minSp)
    val padH = if (width >= 110.dp) 8.dp else 5.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            // 浅色卡上白底白字会彻底看不见，改成淡墨底 + 深墨字
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
            .padding(horizontal = padH, vertical = 2.dp)
    ) {
        Text(
            text = "旅行规划",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            fontSize = sp.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * 右下角白色光晕：只在卡片右下角亮起，向外逐渐淡出。
 *
 * 只有一团柔光，没有描边——卡片边缘保持干净。
 *
 * @param cornerDp 卡片圆角
 */
private fun Modifier.edgeGlow(dark: Boolean = false): Modifier = drawBehind {
    // 光源放在卡片外一点，避免在内侧形成一圈亮边
    val offset = 12.dp.toPx()
    val center = Offset(size.width + offset, size.height + offset)
    val radius = size.maxDimension * 0.72f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                // 暗色下白光是「脏亮」，压到几乎不可见
                Color.White.copy(alpha = if (dark) 0.05f else 0.22f),
                Color.White.copy(alpha = if (dark) 0.02f else 0.08f),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * 半透明玻璃卡片背景：彩色玻璃底 + 白色雾气 + 左上高光。
 *
 * 不做边缘描边，靠底色层次与右下角光晕体现玻璃质感；
 * Compose 没有逐卡片的 backdrop blur，这里用多层半透明渐变模拟毛玻璃：
 * - 底：计划色 80% → 66%，仍然透出壁纸；
 * - 雾：顶部白 18%，底部压暗 22%，让白字有对比；
 * - 光：左上角径向高光。
 *
 * @param base 计划主色
 * @param deep 计划深色
 * @param cornerDp 圆角大小
 * @param haze 白雾强度（1 = 标准，计划卡传 0.55：压深之后白雾太浓会把彩色洗成土色）
 * @param lumaCap 渐变底的亮度上限（1 = 不限；计划卡传 0.42，和行程卡那个深蓝同档）
 */
private fun Modifier.glassCard(
    base: Color,
    deep: Color,
    cornerDp: Dp,
    dark: Boolean = false,
    haze: Float = 1f,
    lumaCap: Float = 1f
): Modifier = drawBehind {
    val corner = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
    // 亮色：计划色往白里提成粉彩，深墨文字压上去。
    // 暗色：反过来往黑里压成深色玻璃——不然白字压在粉彩上根本看不清。
    val top: Color
    val bottom: Color
    if (dark) {
        top = androidx.compose.ui.graphics.lerp(base, Color(0xFF0B0B0E), 0.55f)
        bottom = androidx.compose.ui.graphics.lerp(base, Color(0xFF0B0B0E), 0.74f)
    } else {
        top = androidx.compose.ui.graphics.lerp(base, Color.White, 0.93f)
        bottom = androidx.compose.ui.graphics.lerp(base, Color.White, 0.60f)
    }
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(top, bottom)),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.34f), Color.Transparent)
        ),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.24f else 0.88f),
                Color.White.copy(alpha = if (dark) 0.06f else 0.26f)
            )
        ),
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx())
    )
}


@Composable
/**
 * 卡片主体的手势：轻点 / 长按拖动。
 *
 * 卡身只处理「轻点 / 长按拖动」；缩放交给贴在卡片外侧的独立 [ResizeGrip]。
 *
 * 以前在卡身右下角划了 56dp 见方的缩放区，手机上 1×1 卡才 76dp 宽，
 * 这个区盖掉了大半个卡面——「点卡片中间却触发调整大小」就是这么来的。
 * 现在缩放手柄整个挪到卡片圆角外侧，卡身内部无论点哪里都只走这里。
 *
 * 长按后移动超过 touch slop 才开始真正移动；**长按后原地松手不再弹操作菜单**，
 * 那些功能已搬进单击打开的统计弹层。这里只吃掉这次点击，避免松手又触发轻点。
 */

private fun Modifier.cardBodyGestures(
    key: Long,
    enabled: Boolean,
    onClick: () -> Unit,
    onMoveStart: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    onMoveCancel: () -> Unit
): Modifier {
    if (!enabled) {
        return this.clickable(onClick = onClick)
    }
    val scope = rememberCoroutineScope()
    var suppressClick by remember(key) { mutableStateOf(false) }
    // 手势块只跑一次，回调必须从最新组合里取
    val clickNow = rememberUpdatedState(onClick)
    val moveStartNow = rememberUpdatedState(onMoveStart)
    val moveNow = rememberUpdatedState(onMove)
    val moveEndNow = rememberUpdatedState(onMoveEnd)
    val moveCancelNow = rememberUpdatedState(onMoveCancel)

    fun suppressBriefly() {
        suppressClick = true
        scope.launch {
            delay(320)
            suppressClick = false
        }
    }

    return this
        .clickable {
            if (!suppressClick) clickNow.value()
        }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // 先等长按；500ms 内松手就是一次普通轻点（交给 clickable）
                awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                suppressBriefly()
                // 带 touch slop：长按后原地轻颤不算移动，也不打开任何菜单
                val slop = viewConfiguration.touchSlop
                var started = false
                var accX = 0f
                var accY = 0f
                var lifted = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        lifted = true
                        break
                    }
                    val dx = change.position.x - change.previousPosition.x
                    val dy = change.position.y - change.previousPosition.y
                    if (dx == 0f && dy == 0f) continue
                    change.consume()
                    if (!started) {
                        accX += dx
                        accY += dy
                        if (abs(accX) + abs(accY) > slop) {
                            started = true
                            moveStartNow.value()
                            moveNow.value(accX, accY)
                        }
                    } else {
                        moveNow.value(dx, dy)
                    }
                }
                if (started) {
                    if (lifted) moveEndNow.value() else moveCancelNow.value()
                }
                // 长按原地松手：什么都不做，只把这次点击吞掉
                suppressBriefly()
            }
        }
}

/**
 * 贴在卡片**右下角外侧**的缩放手柄。
 *
 * 它是卡片 Box 的兄弟节点（不是子节点），所以不受卡片的圆角 clip 影响，
 * 能画到边沿外面；热区 36dp 里只有靠角的一小块压在卡片上，1×1 小卡的
 * 中间完全留给轻点/长按。画的是一段与卡片圆角**同心、同半径**（零间隙）
 * 的白色四分之一圆弧，描边 6dp；中心线半径比卡片圆角小半个描边宽，
 * 因此角标**最外沿与卡片最外沿齐平**——既不突出到卡片外，也不留空隙。
 * 角上只有这一道弧，不再画圆点或深色垫边。
 *
 * 手势自己吃掉 down，不等长按、不与卡身的长按拖动抢；回调全部走
 * `rememberUpdatedState`，避免旧组合里留着过时的整理逻辑。
 */
@Composable
private fun ResizeGrip(
    cornerRadius: Dp,
    onStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startNow = rememberUpdatedState(onStart)
    val dragNow = rememberUpdatedState(onDrag)
    val endNow = rememberUpdatedState(onEnd)
    val cancelNow = rememberUpdatedState(onCancel)
    Box(
        modifier = modifier
            .size(36.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var started = false
                    var lifted = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            lifted = true
                            break
                        }
                        // 用原始坐标差：事件被别人消费过之后 positionChange() 会返回 0
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        if (dx != 0f || dy != 0f) {
                            if (!started) {
                                started = true
                                startNow.value()
                            }
                            change.consume()
                            dragNow.value(dx, dy)
                        }
                    }
                    if (started) {
                        if (lifted) endNow.value() else cancelNow.value()
                    }
                }
            }
    ) {
    }
}

/**
 * 小进度条。
 */
@Composable
private fun ProgressBar(percent: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color.copy(alpha = 0.95f))
        )
    }
}

/**
 * 节奏小胶囊。
 */
@Composable
private fun PaceChip(text: String, fontSize: TextUnit = 8.5.sp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
            fontSize = fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 秒数格式化为 mm:ss（超过一小时 h:mm:ss）。
 */
private fun clock(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    } else {
        String.format(Locale.US, "%02d:%02d", m, sec)
    }
}

/** 旧 cardSize 编码 → 列数 */
private fun legacyCols(code: Int): Int = when (code) {
    0 -> 1
    1 -> 1
    2 -> 2
    3 -> 2
    4 -> 1
    5 -> 3
    else -> 2
}

/** 旧 cardSize 编码 → 行数 */
private fun legacyRows(code: Int): Int = when (code) {
    0 -> 1
    1 -> 2
    2 -> 1
    3 -> 2
    4 -> 3
    5 -> 1
    else -> 2
}

/**
 * 提升颜色的鲜艳度：饱和度 +35%、亮度 +10%，保持色相不变。
 *
 * @param color 原始计划色
 * @return 更鲜艳的颜色
 */
private fun vibrantColor(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[1] = (hsv[1] * 1.35f).coerceAtMost(1f)
    hsv[2] = (hsv[2] * 1.10f).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * 把颜色的感知亮度（Rec.709 luma）压到上限以内，色相与饱和度比例不变。
 *
 * 计划卡和行程卡走同一套 [glassCard]，但计划色里的青（#00ACC1）、橙（#FB8C00）
 * 本身就是高明度色，渲染出来比行程卡那个深蓝亮一大截，看着像「荧光」。
 * 这里只压亮度、不调色相：[cap] ≥ 1 时原样返回（行程卡就传 1f）。
 *
 * @param color 待处理颜色
 * @param cap 亮度上限（0–1）
 * @return 亮度不高于上限的颜色
 */
private fun lumaCapColor(color: Color, cap: Float): Color {
    if (cap >= 1f) return color
    val luma = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    if (luma <= cap) return color
    val k = cap / luma
    return Color(color.red * k, color.green * k, color.blue * k, color.alpha)
}
