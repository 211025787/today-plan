package com.focuslist.app.util

import com.focuslist.app.data.local.entity.TripLegEntity
import com.focuslist.app.data.local.entity.TripStopEntity

/**
 * 行程当前处在哪个阶段。
 */
enum class TripPhase {
    /** 还没到出发时间 */
    NOT_STARTED,

    /** 正在某一站停留 */
    STAYING,

    /** 正在两站之间赶路 */
    MOVING,

    /** 所有站点都走完了 */
    FINISHED
}

/**
 * 行程游标：按「第一站开始时刻 + 每站停留 + 每段行驶」推算当前走到哪儿。
 *
 * @property phase 当前阶段
 * @property stopIndex 当前站（行驶中为出发站）
 * @property nextStopIndex 行驶中的目的站；停留 / 未开始 / 结束时与 [stopIndex] 相同
 * @property fraction 当前阶段内部的比例 0–1
 * @property overall 连线整体填充比例：首站为 0、末站为 1，
 *   行驶中会在两站之间按行驶时间线性推进
 * @property remainingMinutes 行驶中距离下一站还剩多少分钟
 */
data class TripCursor(
    val phase: TripPhase,
    val stopIndex: Int,
    val nextStopIndex: Int,
    val fraction: Float,
    val overall: Float,
    val remainingMinutes: Int
)

private const val MINUTE_MS = 60_000L

/**
 * 按站点停留时长与站间行驶时长推算当前进度。
 *
 * 第一站从 [startAt] 开始停留（[startAt] 为行程日期 + 出发时刻），
 * 之后每站依次累加「停留 → 行驶 → 下一站」。
 * 行驶途中返回的 [TripCursor.overall] 会落在两站之间，
 * 卡片上的进度条因此能一格一格往前走，而不是只按整天比例跳。
 *
 * @param stops 按顺序排好的站点
 * @param legs 站间交通（sortIndex = 起点站顺序）
 * @param startAt 第一站开始的时间戳（毫秒）；<=0 表示没设开始时间
 * @param now 当前时间戳（毫秒）
 * @return 游标；没站点或没开始时间时返回未开始
 */
fun tripCursor(
    stops: List<TripStopEntity>,
    legs: List<TripLegEntity>,
    startAt: Long,
    now: Long
): TripCursor {
    if (stops.isEmpty() || startAt <= 0L) {
        return TripCursor(TripPhase.NOT_STARTED, 0, 0, 0f, 0f, 0)
    }
    val count = stops.size
    val span = (count - 1).coerceAtLeast(1).toFloat()
    if (now < startAt) {
        return TripCursor(TripPhase.NOT_STARTED, 0, 0, 0f, 0f, 0)
    }
    val legByIndex = legs.associateBy { it.sortIndex }
    var time = startAt
    for (i in 0 until count) {
        val stay = stops[i].stayMinutes.coerceAtLeast(0) * MINUTE_MS
        if (stay > 0L && now < time + stay) {
            val fraction = ((now - time).toFloat() / stay).coerceIn(0f, 1f)
            return TripCursor(
                phase = TripPhase.STAYING,
                stopIndex = i,
                nextStopIndex = i,
                fraction = fraction,
                overall = (i / span).coerceIn(0f, 1f),
                remainingMinutes = 0
            )
        }
        time += stay
        if (i < count - 1) {
            val travel = (legByIndex[i]?.durationMinutes ?: 0).coerceAtLeast(0) * MINUTE_MS
            if (travel > 0L && now < time + travel) {
                val fraction = ((now - time).toFloat() / travel).coerceIn(0f, 1f)
                return TripCursor(
                    phase = TripPhase.MOVING,
                    stopIndex = i,
                    nextStopIndex = i + 1,
                    fraction = fraction,
                    overall = ((i + fraction) / span).coerceIn(0f, 1f),
                    remainingMinutes = ((time + travel - now) / MINUTE_MS).toInt().coerceAtLeast(0)
                )
            }
            time += travel
        }
    }
    return TripCursor(TripPhase.FINISHED, count - 1, count - 1, 1f, 1f, 0)
}
