package com.focuslist.app.util

import androidx.compose.ui.geometry.Offset
import com.focuslist.app.data.local.entity.TripLegEntity
import kotlin.math.hypot

/**
 * 行程几何：把一段交通变成地图上的折线。
 *
 * 有真实道路折线就直接用；没有就按交通方式画一条平滑弧线，
 * 飞机弧度最大、步行几乎是一条直线，这样即使没联网也能一眼分出交通方式。
 */
object TravelPlanGeometry {

    /**
     * 一段路线在「同交通方式」里的位次。
     *
     * @property rank 第几段同方式路线（从 0 起）
     * @property count 行程里同方式的路线总段数
     */
    data class LegRank(val rank: Int, val count: Int)

    /**
     * 一段交通的地图折线（WGS-84）。
     *
     * @param leg 交通实体
     * @param from 起点（上一站）
     * @param to 终点（下一站）
     * @return 折线坐标；起终点缺失时为空
     */
    fun legPoints(leg: TripLegEntity, from: LatLon, to: LatLon): List<LatLon> {
        val decoded = TravelGeo.decodePath(leg.polyline)
        if (decoded.size >= 2) return decoded
        val mode = TravelMode.of(leg.mode)
        val samples = when (mode) {
            TravelMode.FLIGHT -> 48
            TravelMode.CRUISE -> 40
            else -> 28
        }
        return TravelGeo.curve(from, to, mode.bend, samples)
    }

    /**
     * 每段路线在各自交通方式里的位次：同方式的第 0、1、2… 段。
     *
     * 地图据此给同方式的路线分档配色，并沿行进方向把线错开一点——
     * 去程 / 回程走同一条路时，两段线落在路的两侧，不再叠成一条。
     * 未设置交通方式的段一律记 (0, 1)。
     *
     * @param modes 每段路线的交通方式；null 表示还没设置
     * @return 与入参等长的位次列表
     */
    fun legRanks(modes: List<TravelMode?>): List<LegRank> {
        val counts = HashMap<TravelMode, Int>()
        modes.filterNotNull().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        val seen = HashMap<TravelMode, Int>()
        return modes.map { mode ->
            if (mode == null) {
                LegRank(0, 1)
            } else {
                val rank = seen[mode] ?: 0
                seen[mode] = rank + 1
                LegRank(rank, counts.getValue(mode))
            }
        }
    }

    /**
     * 折线的屏幕中点：按长度取一半，标签才会落在真正的中点。
     *
     * @param points 屏幕坐标点
     * @return 中点；空列表为 null
     */
    fun screenMidpoint(points: List<Offset>): Offset? = pointAtFraction(points, 0.5f)

    /**
     * 折线上按弧长比例取的点：0 是起点、0.5 是中点、1 是终点。
     *
     * @param points 屏幕坐标点
     * @param fraction 弧长比例，自动夹到 [0, 1]
     * @return 对应的点；空列表为 null
     */
    fun pointAtFraction(points: List<Offset>, fraction: Float): Offset? {
        if (points.isEmpty()) return null
        if (points.size == 1) return points.first()
        var total = 0f
        for (i in 0 until points.size - 1) {
            total += (points[i + 1] - points[i]).getDistance()
        }
        if (total <= 0f) return points.first()
        var target = total * fraction.coerceIn(0f, 1f)
        for (i in 0 until points.size - 1) {
            val segment = (points[i + 1] - points[i]).getDistance()
            if (target <= segment) {
                val t = if (segment <= 0f) 0f else target / segment
                return Offset(
                    points[i].x + (points[i + 1].x - points[i].x) * t,
                    points[i].y + (points[i + 1].y - points[i].y) * t
                )
            }
            target -= segment
        }
        return points.last()
    }

    /**
     * 把折线整体向行进方向的一侧平移（每个点沿局部法线挪 [distance] 像素）。
     *
     * 反向走的同一条路（去程 / 回程）行进方向相反，法线也相反，于是落到另一侧——
     * 两段同样颜色的线就不再严丝合缝地叠在一起。中间点的方向取前后两段的平均，
     * 转角处不会突然跳一下。
     *
     * @param points 屏幕坐标点
     * @param distance 平移距离（像素）；0 或点数不足时原样返回
     * @return 平移后的折线
     */
    fun offsetPolyline(points: List<Offset>, distance: Float): List<Offset> {
        if (points.size < 2 || distance == 0f) return points
        val last = points.lastIndex
        return points.mapIndexed { i, p ->
            val prev = points[maxOf(0, i - 1)]
            val next = points[minOf(last, i + 1)]
            val dx = next.x - prev.x
            val dy = next.y - prev.y
            val len = hypot(dx, dy)
            if (len < 1e-3f) p else Offset(p.x - dy / len * distance, p.y + dx / len * distance)
        }
    }

    /**
     * 点到折线的最短距离（屏幕像素），用于点击线段打开交通编辑。
     *
     * @param point 点击位置
     * @param line 折线
     * @return 最短距离；空折线返回 [Float.MAX_VALUE]
     */
    fun distanceToPolyline(point: Offset, line: List<Offset>): Float {
        if (line.isEmpty()) return Float.MAX_VALUE
        if (line.size == 1) return (point - line.first()).getDistance()
        var best = Float.MAX_VALUE
        for (i in 0 until line.size - 1) {
            best = minOf(best, distanceToSegment(point, line[i], line[i + 1]))
        }
        return best
    }

    /**
     * 点到线段的距离。
     *
     * @param p 点
     * @param a 线段起点
     * @param b 线段终点
     * @return 距离（像素）
     */
    private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lengthSq = abx * abx + aby * aby
        if (lengthSq <= 1e-6f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lengthSq).coerceIn(0f, 1f)
        return hypot(p.x - (a.x + abx * t), p.y - (a.y + aby * t))
    }
}
