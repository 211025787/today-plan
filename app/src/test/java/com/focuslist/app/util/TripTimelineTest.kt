package com.focuslist.app.util

import com.focuslist.app.data.local.entity.TripLegEntity
import com.focuslist.app.data.local.entity.TripStopEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 行程时间线单元测试：按「停留 + 行驶」推算当前所处站点与段内进度。
 */
class TripTimelineTest {

    private val minute = 60_000L
    private val start = 1_763_568_000_000L

    private fun stop(index: Int, stay: Int) = TripStopEntity(
        id = index + 1L,
        tripId = 1L,
        sortIndex = index,
        name = "站$index",
        lat = 30.0 + index,
        lon = 104.0 + index,
        stayMinutes = stay
    )

    private fun leg(index: Int, travel: Int) = TripLegEntity(
        id = index + 1L,
        tripId = 1L,
        sortIndex = index,
        durationMinutes = travel
    )

    @Test
    fun cursor_emptyOrNoStart() {
        val stops = listOf(stop(0, 30))
        assertEquals(TripPhase.NOT_STARTED, tripCursor(emptyList(), emptyList(), start, start).phase)
        assertEquals(TripPhase.NOT_STARTED, tripCursor(stops, emptyList(), 0L, start).phase)
    }

    @Test
    fun cursor_beforeStart() {
        val c = tripCursor(listOf(stop(0, 30), stop(1, 30)), emptyList(), start, start - minute)
        assertEquals(TripPhase.NOT_STARTED, c.phase)
        assertEquals(0f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_stayingFirstStop() {
        // 第一站停留 60 分钟，走了 15 分钟 → 第一阶段 25%，整体还在首站（0）
        val c = tripCursor(listOf(stop(0, 60), stop(1, 30)), listOf(leg(0, 60)), start, start + 15 * minute)
        assertEquals(TripPhase.STAYING, c.phase)
        assertEquals(0, c.stopIndex)
        assertEquals(0.25f, c.fraction, 0.0001f)
        assertEquals(0f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_movingBetweenStops() {
        // 站1 停 60 分 → 行驶 120 分。走完停留再走 60 分，正好在路上一半
        val c = tripCursor(
            listOf(stop(0, 60), stop(1, 30)),
            listOf(leg(0, 120)),
            start,
            start + 120 * minute
        )
        assertEquals(TripPhase.MOVING, c.phase)
        assertEquals(0, c.stopIndex)
        assertEquals(1, c.nextStopIndex)
        assertEquals(0.5f, c.fraction, 0.0001f)
        assertEquals(0.5f, c.overall, 0.0001f)
        assertEquals(60, c.remainingMinutes)
    }

    @Test
    fun cursor_movingAcrossSecondLeg() {
        // 三站：停 30 / 行 60 / 停 30 / 行 60，总 180 分
        val stops = listOf(stop(0, 30), stop(1, 30), stop(2, 30))
        val legs = listOf(leg(0, 60), leg(1, 60))
        // 第 150 分钟：第二段行驶走了一半 → overall 在 1/2 与 1 之间 = 0.75
        val c = tripCursor(stops, legs, start, start + 150 * minute)
        assertEquals(TripPhase.MOVING, c.phase)
        assertEquals(1, c.stopIndex)
        assertEquals(2, c.nextStopIndex)
        assertEquals(0.5f, c.fraction, 0.0001f)
        assertEquals(0.75f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_stayingSecondStop() {
        val stops = listOf(stop(0, 30), stop(1, 30), stop(2, 30))
        val legs = listOf(leg(0, 60), leg(1, 60))
        // 第 100 分钟：站2 停留了 10 分钟
        val c = tripCursor(stops, legs, start, start + 100 * minute)
        assertEquals(TripPhase.STAYING, c.phase)
        assertEquals(1, c.stopIndex)
        assertEquals(0.5f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_finished() {
        val stops = listOf(stop(0, 30), stop(1, 30))
        val c = tripCursor(stops, listOf(leg(0, 60)), start, start + 10 * daytime() * minute)
        assertEquals(TripPhase.FINISHED, c.phase)
        assertEquals(1f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_zeroDurationSegmentsAreSkipped() {
        // 停留 0、行驶 0：一加第二站就应该直接算走完
        val stops = listOf(stop(0, 0), stop(1, 0))
        val c = tripCursor(stops, listOf(leg(0, 0)), start, start + minute)
        assertEquals(TripPhase.FINISHED, c.phase)
        assertEquals(1f, c.overall, 0.0001f)
    }

    @Test
    fun cursor_legsMatchedBySortIndex() {
        // 交通列表顺序打乱，也要按 sortIndex 对上
        val stops = listOf(stop(0, 10), stop(1, 10), stop(2, 10))
        val legs = listOf(leg(1, 60), leg(0, 60))
        val c = tripCursor(stops, legs, start, start + 80 * minute)
        // 10 停留 + 60 行驶 + 10 停留 = 80 → 正好在第二段行驶起点（站2 → 站3）
        assertEquals(TripPhase.MOVING, c.phase)
        assertEquals(1, c.stopIndex)
        assertEquals(2, c.nextStopIndex)
        assertEquals(0f, c.fraction, 0.0001f)
        assertTrue(c.overall in 0.4f..0.6f)
    }

    @Test
    fun cursor_singleStop() {
        val c = tripCursor(listOf(stop(0, 30)), emptyList(), start, start + 10 * minute)
        assertEquals(TripPhase.STAYING, c.phase)
        assertEquals(0f, c.overall, 0.0001f)
        val done = tripCursor(listOf(stop(0, 30)), emptyList(), start, start + 40 * minute)
        assertEquals(TripPhase.FINISHED, done.phase)
        assertEquals(1f, done.overall, 0.0001f)
    }

    /** 一天有多少分钟，用于「肯定走完了」的测试 */
    private fun daytime() = 24 * 60L
}
