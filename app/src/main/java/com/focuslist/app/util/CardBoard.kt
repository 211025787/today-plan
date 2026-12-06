package com.focuslist.app.util

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 日历日卡片在自由画布上的占位。
 *
 * 坐标以「格子」为单位：左上角 (x, y)，宽 [cols] 格、高 [rows] 格。
 * 4 列固定；y 可以一直向下长。x/y 为 -1 表示还没有手动摆放，
 * 由 [CardBoard.pack] 自动补一个不重叠的位置。
 *
 * @property key 计划 / 行程 ID
 * @property trip true 表示旅游行程卡
 * @property cols 占用列数（1-4）
 * @property rows 占用行数（1-4）
 * @property x 左上角列（0 起）；-1 表示未摆放
 * @property y 左上角行（0 起）；-1 表示未摆放
 * @property z 最近一次手动挪动的时间戳；越大越新。落位冲突时新的赢（它才是用户刚放下的那张）
 */
data class CardBox(
    val key: Long,
    val trip: Boolean,
    val cols: Int,
    val rows: Int,
    val x: Int = -1,
    val y: Int = -1,
    val z: Long = 0L
)

/**
 * 卡片尺寸，单位是格子。
 *
 * @property cols 占列数
 * @property rows 占行数
 */
data class CardShape(val cols: Int, val rows: Int) {
    /** 展示用标签，如 "2×2" */
    val label: String get() = "${cols}×$rows"
}

/**
 * 日卡片的自由排版算法。
 *
 * 关键约定：
 * - 卡片尺寸就是它占的格子数（1..4），画出来的大小和占位永远一一对应——
 *   这是「缩放时邻居实时被挤开」能对得上的前提；
 * - 手动摆放过的卡片位置不会因为别人变化而漂移，只有 [arrange] 会挪动被压到的卡；
 * - 任意时刻允许的最大占位是 4 列 × 4 行，x 必须满足 x + cols ≤ 4。
 *
 * 纯函数，不依赖 Compose / Android，方便单测。
 */
object CardBoard {

    /** 固定列数 */
    const val COLUMNS = 4

    /** 单张卡最大跨列 / 跨行 */
    const val MAX_SPAN = 4

    /**
     * 把列数、行数夹到合法范围；未摆放的卡片保持 -1。
     *
     * @param card 原始占位
     * @return 规整后的占位
     */
    fun normalize(card: CardBox): CardBox {
        val cols = card.cols.coerceIn(1, MAX_SPAN)
        val rows = card.rows.coerceIn(1, MAX_SPAN)
        if (card.x < 0 || card.y < 0) {
            return card.copy(cols = cols, rows = rows, x = -1, y = -1)
        }
        return card.copy(
            cols = cols,
            rows = rows,
            x = card.x.coerceIn(0, COLUMNS - cols),
            y = card.y.coerceAtLeast(0)
        )
    }

    /**
     * 把数据库里的占位整理成当天可直接绘制的一版布局。
     *
     * 卡片坐标是**全局**存的（一张计划只有一份 cardX/cardY），但每天看到的卡片集合不同。
     * 一张只在今天执行的计划被拖到第一格时，被挤开的邻居**不能**把让位后的坐标写回库——
     * 那些坐标是「这张卡在」时算出来的，换到没有它的日期就成了空洞（「第一个位置空着」）。
     * 所以松手只落库锚点、邻居保留原位，由这里的 pack 在**视图**里让位：
     *
     * 1. 未摆放（x/y 为 -1）的卡先按「最上、最左」补位（补位结果会被写回，从此有固定位置）；
     * 2. 全部卡片按「最近挪过的先落位，其余先上后下、先左后右」逐张处理：
     *    自己家还空着就原地不动；被压到的从顶部按行扫描落进第一个放得下的空位。
     *
     * 落位规则与 [arrange] 完全相同，所以拖动时预览到的那一版，松手后每天画出来的就是同一版；
     * 最后再跑一遍 [compactUp]：把「今天没有那张卡」留下的空洞收掉，卡片一律从顶上排下来。
     *
     * @param cards 全部卡片（数据库原样坐标，允许互相重叠）
     * @return 每张卡片都带合法 x/y、互不重叠、且垂直方向不留空洞的列表（顺序与输入一致）
     */
    fun pack(cards: List<CardBox>): List<CardBox> {
        if (cards.isEmpty()) return emptyList()
        val normalized = cards.map(::normalize)
        val occupancy = ArrayList<BooleanArray>()

        fun ensure(rows: Int) {
            while (occupancy.size < rows) occupancy.add(BooleanArray(COLUMNS))
        }

        fun isFree(x: Int, y: Int, cols: Int, rows: Int): Boolean {
            ensure(y + rows)
            for (row in y until y + rows) {
                for (col in x until x + cols) {
                    if (occupancy[row][col]) return false
                }
            }
            return true
        }

        fun occupy(x: Int, y: Int, cols: Int, rows: Int) {
            ensure(y + rows)
            for (row in y until y + rows) {
                for (col in x until x + cols) occupancy[row][col] = true
            }
        }

        // 先占住用户手动摆好的位置，补位时才不会压上去
        normalized.forEach { card ->
            if (card.x >= 0 && card.y >= 0) {
                occupy(card.x, card.y, card.cols, card.rows)
            }
        }

        // 未摆放的卡：按输入顺序逐张找「最上面、最左边」的空位。
        // 这样旧数据第一次打开时的默认排版也是稳定的，之后写入数据库就不会再变。
        val seeded = normalized.map { card ->
            if (card.x >= 0 && card.y >= 0) return@map card
            var placedX = 0
            var placedY = 0
            var found = false
            var y = 0
            while (!found) {
                val maxX = COLUMNS - card.cols
                for (x in 0..maxX) {
                    if (isFree(x, y, card.cols, card.rows)) {
                        placedX = x
                        placedY = y
                        found = true
                        break
                    }
                }
                if (!found) y++
            }
            occupy(placedX, placedY, card.cols, card.rows)
            card.copy(x = placedX, y = placedY)
        }

        // 落位顺序：最近挪过的（z 大）先——它才是用户刚放下的那张，冲突时必须它赢；
        // 其余先上后下、先左后右；补位的卡排在已有位置的卡之后。
        val order = seeded.indices.sortedWith(
            compareByDescending<Int> { seeded[it].z }
                .thenBy { if (normalized[it].x < 0 || normalized[it].y < 0) 1 else 0 }
                .thenBy { seeded[it].y }
                .thenBy { seeded[it].x }
        )
        val placed = LinkedHashMap<Pair<Boolean, Long>, CardBox>()
        settleInto(placed, seeded, order)
        // 最后收掉垂直空洞：坐标是全局存的，一张只在今天执行的卡被拖到第一格之后，
        // 换到「没有它」的日期，下面那些卡的 y 还是当初给它让位时算的值 ——
        // 前面就空出一块。压紧之后每个日期看到的都是「从顶上排下来」的一版
        return compactUp(seeded.map { placed[it.trip to it.key] ?: it })
    }

    /**
     * 往上压实：每张卡在自己的列里尽量往上靠，把「今天没有那张卡」留下的空洞收掉。
     *
     * 只动 y、不动 x，左右关系一格不变；处理顺序是先上后下，
     * 已经压好的卡不会再被后面的卡推下去。用户拖到下面的卡，只要上方确实空着，
     * 就会被整理到前面 —— 这正是「前面有空缺时应该自动整理到前面」。
     *
     * @param cards 已互不重叠的布局
     * @return 互不重叠、且每张卡都顶到上方最近一张卡下的布局，顺序与输入一致
     */
    fun compactUp(cards: List<CardBox>): List<CardBox> {
        if (cards.isEmpty()) return cards
        val result = cards.toMutableList()
        val order = result.indices.sortedWith(compareBy({ result[it].y }, { result[it].x }))
        order.forEach { index ->
            var y = result[index].y.coerceAtLeast(0)
            while (y > 0) {
                val candidate = result[index].copy(y = y - 1)
                val blocked = result.indices.any { other ->
                    other != index && overlaps(candidate, result[other])
                }
                if (blocked) break
                y--
            }
            result[index] = result[index].copy(y = y)
        }
        return result
    }

    /**
     * 拖动到新格子：x 限制在 0..4-cols，y 不小于 0。
     *
     * @param card 原占位
     * @param x 目标列
     * @param y 目标行
     * @return 新占位
     */
    fun move(card: CardBox, x: Int, y: Int): CardBox {
        val base = normalize(card)
        return base.copy(
            x = x.coerceIn(0, COLUMNS - base.cols),
            y = y.coerceAtLeast(0)
        )
    }

    /**
     * 调整大小：列/行夹到 1..4；右边界超出时把 x 往左推，而不是缩回去。
     *
     * @param card 原占位
     * @param cols 新列数
     * @param rows 新行数
     * @return 新占位
     */
    fun resize(card: CardBox, cols: Int, rows: Int): CardBox {
        val base = normalize(card)
        val c = cols.coerceIn(1, MAX_SPAN)
        val r = rows.coerceIn(1, MAX_SPAN)
        return base.copy(
            cols = c,
            rows = r,
            x = base.x.coerceIn(0, COLUMNS - c),
            y = base.y.coerceAtLeast(0)
        )
    }

    /**
     * 画布需要多少行，至少 1 行。
     *
     * @param cards 全部卡片
     * @return 行数
     */
    fun canvasRows(cards: List<CardBox>): Int {
        if (cards.isEmpty()) return 1
        return cards.maxOf { it.y.coerceAtLeast(0) + it.rows }.coerceAtLeast(1)
    }

    /**
     * 两张卡片是否占用了同一个格子。
     *
     * @param a 卡片 A
     * @param b 卡片 B
     * @return 是否重叠
     */
    fun overlaps(a: CardBox, b: CardBox): Boolean {
        if (a.x < 0 || b.x < 0 || a.y < 0 || b.y < 0) return false
        return a.x < b.x + b.cols && b.x < a.x + a.cols &&
            a.y < b.y + b.rows && b.y < a.y + a.rows
    }

    /**
     * 整块板子上是否还有任意两张卡叠在一起。
     *
     * 渲染前的兜底用：只要还叠着就先整理一遍再画，
     * 屏幕上永远不该出现两张压在一起的卡。
     *
     * @param cards 全部卡片
     * @return 存在重叠时为 true
     */
    fun hasOverlap(cards: List<CardBox>): Boolean {
        for (i in cards.indices) {
            for (j in i + 1 until cards.size) {
                if (overlaps(cards[i], cards[j])) return true
            }
        }
        return false
    }

    /**
     * 目标位置是否和除自己以外的卡片都不重叠。
     *
     * @param cards 当前全部卡片
     * @param candidate 目标占位
     * @return 是否放得下
     */
    fun fitsAt(cards: List<CardBox>, candidate: CardBox): Boolean {
        if (candidate.x < 0 || candidate.y < 0) return false
        return cards.none { other ->
            !(other.trip == candidate.trip && other.key == candidate.key) &&
                overlaps(candidate, other)
        }
    }

    /**
     * 把卡片挪到离目标最近的空位，避免盖住别人。
     *
     * 拖动过程中允许视觉上经过别的卡，松手时在这里吸附到最近空位。
     * 若附近都没有位置，就放到所有卡片下方的最左边。
     *
     * @param cards 当前全部卡片（含移动中的卡片）
     * @param moving 移动前的占位
     * @param targetX 目标列
     * @param targetY 目标行
     * @return 不会重叠的落点
     */
    fun resolveMove(cards: List<CardBox>, moving: CardBox, targetX: Int, targetY: Int): CardBox {
        val base = normalize(moving)
        val target = move(base, targetX, targetY)
        if (fitsAt(cards, target)) return target

        var best: CardBox? = null
        var bestScore = Int.MAX_VALUE
        val maxY = cards.maxOfOrNull { it.y.coerceAtLeast(0) + it.rows } ?: 0
        // 在目标周围找最近的空位：先看上下左右，再看更远的行
        for (y in 0..(maxY + 2)) {
            for (x in 0..(COLUMNS - base.cols)) {
                val candidate = base.copy(x = x, y = y, cols = base.cols, rows = base.rows)
                if (!fitsAt(cards, candidate)) continue
                val score = abs(x - target.x) + abs(y - target.y)
                if (score < bestScore) {
                    bestScore = score
                    best = candidate
                }
            }
        }
        if (best != null) return best

        // 理论上上一轮一定找得到；兜底放到最下面
        val fallbackY = maxY
        return base.copy(x = target.x.coerceIn(0, COLUMNS - base.cols), y = fallbackY)
    }

    /**
     * 把实时拖动的浮点尺寸吸附成格子数。
     *
     * 逐轴四舍五入、互不影响——横向拖动只改列、纵向只改行。
     * 早先版本是「在六种预设里找最近的二维点」，会出现「往宽了拖反而变窄」
     * 的怪现象，也让缩放时无法预测；这里改成独立取整。
     *
     * @param cols 实时列数（可带小数）
     * @param rows 实时行数（可带小数）
     * @param maxCols 列数上限（受卡片所在列限制，最多 4）
     * @param maxRows 行数上限
     * @return 合法规格
     */
    fun snapShape(
        cols: Float,
        rows: Float,
        maxCols: Int = COLUMNS,
        maxRows: Int = MAX_SPAN
    ): CardShape = CardShape(
        cols = cols.roundToInt().coerceIn(1, maxCols.coerceAtLeast(1)),
        rows = rows.roundToInt().coerceIn(1, maxRows.coerceAtLeast(1))
    )

    /**
     * 拖动时卡片落到哪一格：带滞回的取整。
     *
     * 直接用 round 的话，手指停在格线上时会左右反复跳，
     * 被推着让位的邻居就跟着抖。这里只有离开当前格中心超过 [threshold] 才换格，
     * 阈值取 0.6 格——足够稳，又不至于让跟手感变钝。
     *
     * @param current 当前所在的格子
     * @param position 手指（卡片左上角）现在的浮点位置，单位是格
     * @param threshold 换格阈值，单位是格
     * @return 新的格子
     */
    fun snapCell(current: Int, position: Float, threshold: Float = 0.6f): Int =
        if (abs(position - current) > threshold) position.roundToInt() else current

    /**
     * 整理：锚点卡留在原地；其余卡**自己家还空着就不动**，被压到的卡
     * 从顶部按行扫描、落进**第一个放得下的空位**，直到互不重叠。
     *
     * 两条能被眼睛验证的性质：
     * - 挪一张卡到空白处，其它卡一张都不动（自己家空着就原地保留）；
     * - 被挤走的卡**往上收**：锚点刚腾出来的上方空洞会被最先补上，
     *   实在没有空位才往下面的新行去——和手机桌面的自动整理方向一致。
     *   结果同样是构造性无重叠的（每张卡落位前都和已落位的全部卡比对过，
     *   落位后不再移动）。
     *
     * @param cards 当前全部卡片
     * @param anchor 刚被拖动 / 缩放过的卡片（已带最终位置）
     * @return 整理后的全部卡片（顺序与输入一致）
     */
    fun arrange(cards: List<CardBox>, anchor: CardBox): List<CardBox> {
        if (cards.isEmpty()) return emptyList()
        val anchorId = anchor.trip to anchor.key
        val placed = LinkedHashMap<Pair<Boolean, Long>, CardBox>()
        placed[anchorId] = normalize(anchor)

        // 处理顺序固定「先上后下、先左后右」，同一局面结果唯一
        val order = cards.indices
            .filter { (cards[it].trip to cards[it].key) != anchorId }
            .sortedWith(compareBy({ cards[it].y }, { cards[it].x }))

        settleInto(placed, cards, order)
        return cards.map { placed[it.trip to it.key] ?: it }
    }

    /**
     * 按 [order] 逐张落位到 [placed]：自己家还空着就不动，否则从顶部按行扫描落进
     * 第一个放得下的空位。未摆放（x/y 为 -1）的卡没有家，直接走扫描。
     * [pack] 与 [arrange] 共用这一套规则，两边的局面才对得上。
     *
     * @param placed 已落位的卡（可预先钉住锚点），原地追加
     * @param cards 全部卡片
     * @param order 处理顺序（卡片下标）
     */
    private fun settleInto(
        placed: LinkedHashMap<Pair<Boolean, Long>, CardBox>,
        cards: List<CardBox>,
        order: List<Int>
    ) {
        order.forEach { index ->
            val base = normalize(cards[index])
            val home = base.copy(
                x = base.x.coerceIn(0, (COLUMNS - base.cols).coerceAtLeast(0)),
                y = base.y.coerceAtLeast(0)
            )
            // 自己家还空着就不动：「挪一张卡到空白处，别的卡不动」由这句保证
            if (base.x >= 0 && base.y >= 0 && placed.values.none { overlaps(home, it) }) {
                placed[base.trip to base.key] = home
                return@forEach
            }
            // 被挤走了：从顶部开始按行扫描（行优先、从左到右），落进第一个
            // 放得下的空位。锚点刚腾出来的上方空洞会被最先补上——自动整理
            // 是「往上收」，而不是一路往下掉。行号没有上界，循环必然终止。
            var spot: CardBox? = null
            var y = 0
            val maxX = (COLUMNS - base.cols).coerceAtLeast(0)
            // 同一行里先试原本那一列，再往两边找：被挤的卡尽量只上下移动，
            // 不会从最右列瞬间横跳到最左列（那看着就像"自己跑掉了"）。
            val columns = (0..maxX).sortedWith(compareBy({ abs(it - base.x) }, { it }))
            while (spot == null) {
                for (x in columns) {
                    val candidate = base.copy(x = x, y = y)
                    if (placed.values.none { overlaps(candidate, it) }) {
                        spot = candidate
                        break
                    }
                }
                y++
            }
            placed[base.trip to base.key] = spot!!
        }
    }
}
