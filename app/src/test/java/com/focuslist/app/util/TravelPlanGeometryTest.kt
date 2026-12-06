package com.focuslist.app.util

import androidx.compose.ui.geometry.Offset
import com.focuslist.app.data.local.entity.TripLegEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * 行程几何映射测试：交通段折线来源、屏幕上的中点 / 弧长取点 / 点线距离、
 * 同方式位次与平行偏移。
 */
class TravelPlanGeometryTest {

    // ---------- legPoints ----------

    @Test
    fun legPoints_usesStoredPolylineWhenPresent() {
        val leg = TripLegEntity(
            tripId = 1,
            sortIndex = 0,
            mode = TravelMode.CAR.key,
            polyline = TravelGeo.encodePath(
                listOf(LatLon(30.0, 104.0), LatLon(30.1, 104.1), LatLon(30.2, 104.2))
            )
        )
        val points = TravelPlanGeometry.legPoints(leg, LatLon(30.0, 104.0), LatLon(30.2, 104.2))
        assertEquals(3, points.size)
        assertEquals(30.1, points[1].lat, 1e-6)
    }

    @Test
    fun legPoints_fallsBackToCurveForRail() {
        val leg = TripLegEntity(tripId = 1, sortIndex = 0, mode = TravelMode.HSR.key)
        val from = LatLon(30.0, 104.0)
        val to = LatLon(31.0, 105.0)
        val points = TravelPlanGeometry.legPoints(leg, from, to)
        assertEquals(29, points.size)
        assertEquals(from.lat, points.first().lat, 1e-6)
        assertEquals(from.lon, points.first().lon, 1e-6)
        assertEquals(to.lat, points.last().lat, 1e-6)
        assertEquals(to.lon, points.last().lon, 1e-6)
    }

    @Test
    fun legPoints_unknownModeStillConnects() {
        val leg = TripLegEntity(tripId = 1, sortIndex = 0, mode = "spaceship")
        val points = TravelPlanGeometry.legPoints(leg, LatLon(0.0, 0.0), LatLon(0.0, 1.0))
        assertTrue(points.size >= 2)
    }

    // ---------- pointAtFraction / screenMidpoint ----------

    @Test
    fun screenMidpoint_halfwayAlongPolyline() {
        val midpoint = TravelPlanGeometry.screenMidpoint(
            listOf(Offset(0f, 0f), Offset(0f, 10f))
        )!!
        assertEquals(0f, midpoint.x, 1e-4f)
        assertEquals(5f, midpoint.y, 1e-4f)
    }

    @Test
    fun screenMidpoint_handlesEmptyAndSingle() {
        assertEquals(null, TravelPlanGeometry.screenMidpoint(emptyList()))
        assertEquals(Offset(3f, 4f), TravelPlanGeometry.screenMidpoint(listOf(Offset(3f, 4f))))
    }

    @Test
    fun pointAtFraction_emptyAndSingle() {
        assertNull(TravelPlanGeometry.pointAtFraction(emptyList(), 0.5f))
        val only = Offset(3f, 4f)
        assertEquals(only, TravelPlanGeometry.pointAtFraction(listOf(only), 0.5f))
    }

    @Test
    fun pointAtFraction_endsAndMiddle() {
        val line = listOf(Offset(0f, 0f), Offset(10f, 0f))
        assertEquals(Offset(0f, 0f), TravelPlanGeometry.pointAtFraction(line, 0f))
        assertEquals(Offset(10f, 0f), TravelPlanGeometry.pointAtFraction(line, 1f))
        assertEquals(Offset(5f, 0f), TravelPlanGeometry.pointAtFraction(line, 0.5f))
        // 超出 [0, 1] 的比例夹回来，不会 extrapolate
        assertEquals(Offset(0f, 0f), TravelPlanGeometry.pointAtFraction(line, -1f))
        assertEquals(Offset(10f, 0f), TravelPlanGeometry.pointAtFraction(line, 2f))
    }

    @Test
    fun pointAtFraction_followsArcLengthNotIndex() {
        // 两段长度 8 和 2：按弧长一半（5）落在第一段内部，按下标一半会落在拐点 (8, 0)
        val line = listOf(Offset(0f, 0f), Offset(8f, 0f), Offset(8f, 2f))
        val mid = TravelPlanGeometry.pointAtFraction(line, 0.5f)!!
        assertEquals(5f, mid.x, 1e-4f)
        assertEquals(0f, mid.y, 1e-4f)
        // 0.9 处：弧长 9 = 8 + 1，落在竖直段中间
        val nine = TravelPlanGeometry.pointAtFraction(line, 0.9f)!!
        assertEquals(8f, nine.x, 1e-4f)
        assertEquals(1f, nine.y, 1e-4f)
    }

    @Test
    fun screenMidpoint_isHalfWayByArcLength() {
        val line = listOf(Offset(0f, 0f), Offset(8f, 0f), Offset(8f, 2f))
        assertEquals(TravelPlanGeometry.pointAtFraction(line, 0.5f), TravelPlanGeometry.screenMidpoint(line))
        assertNull(TravelPlanGeometry.screenMidpoint(emptyList()))
    }

    @Test
    fun pointAtFraction_degenerateAllSamePoint_returnsThatPoint() {
        val p = Offset(2f, 2f)
        assertEquals(p, TravelPlanGeometry.pointAtFraction(listOf(p, p, p), 0.5f))
    }

    // ---------- distanceToPolyline ----------

    @Test
    fun distanceToPolyline_pointToSegment() {
        val line = listOf(Offset(0f, 0f), Offset(10f, 0f))
        assertEquals(5f, TravelPlanGeometry.distanceToPolyline(Offset(5f, 5f), line), 1e-4f)
        assertEquals(0f, TravelPlanGeometry.distanceToPolyline(Offset(5f, 0f), line), 1e-4f)
        assertEquals(7.071f, TravelPlanGeometry.distanceToPolyline(Offset(15f, 5f), line), 1e-3f)
    }

    @Test
    fun distanceToPolyline_emptyIsHuge() {
        assertEquals(Float.MAX_VALUE, TravelPlanGeometry.distanceToPolyline(Offset.Zero, emptyList()), 0f)
    }

    // ---------- legRanks ----------

    @Test
    fun legRanks_sameMode_countsUpFromZero() {
        val ranks = TravelPlanGeometry.legRanks(listOf(TravelMode.HSR, TravelMode.HSR, TravelMode.HSR))
        assertEquals(listOf(0, 1, 2), ranks.map { it.rank })
        assertEquals(listOf(3, 3, 3), ranks.map { it.count })
    }

    @Test
    fun legRanks_mixedModes_countSeparately() {
        val ranks = TravelPlanGeometry.legRanks(
            listOf(TravelMode.CAR, TravelMode.HSR, TravelMode.CAR, TravelMode.CAR, TravelMode.HSR)
        )
        assertEquals(listOf(0, 0, 1, 2, 1), ranks.map { it.rank })
        assertEquals(listOf(3, 2, 3, 3, 2), ranks.map { it.count })
    }

    @Test
    fun legRanks_unsetMode_isAloneAndDoesNotAffectOthers() {
        val ranks = TravelPlanGeometry.legRanks(listOf(null, TravelMode.CAR, null, TravelMode.CAR))
        assertEquals(listOf(0, 0, 0, 1), ranks.map { it.rank })
        assertEquals(listOf(1, 2, 1, 2), ranks.map { it.count })
    }

    @Test
    fun legRanks_empty() {
        assertTrue(TravelPlanGeometry.legRanks(emptyList()).isEmpty())
    }

    // ---------- offsetPolyline ----------

    @Test
    fun offsetPolyline_noOpCases() {
        val line = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 10f))
        assertEquals(line, TravelPlanGeometry.offsetPolyline(line, 0f))
        val single = listOf(Offset(1f, 1f))
        assertEquals(single, TravelPlanGeometry.offsetPolyline(single, 3f))
        assertTrue(TravelPlanGeometry.offsetPolyline(emptyList(), 3f).isEmpty())
    }

    @Test
    fun offsetPolyline_shiftsEveryPointByDistance() {
        val line = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(20f, 5f))
        val shifted = TravelPlanGeometry.offsetPolyline(line, 2.5f)
        assertEquals(line.size, shifted.size)
        line.zip(shifted).forEach { (a, b) ->
            assertEquals(2.5f, hypot(b.x - a.x, b.y - a.y), 1e-3f)
        }
    }

    @Test
    fun offsetPolyline_reversedLine_goesToTheOtherSide() {
        // 去程 A→B 与回程 B→A 是同一条路：各自向行进方向一侧错开后，必须落在路的两侧
        val forward = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(20f, 0f))
        val backward = forward.reversed()
        val go = TravelPlanGeometry.offsetPolyline(forward, 2.5f)
        val back = TravelPlanGeometry.offsetPolyline(backward, 2.5f).reversed()
        go.zip(back).forEach { (g, b) ->
            assertEquals(5f, abs(g.y - b.y), 1e-3f)
            assertFalse(g == b)
        }
    }

    @Test
    fun offsetPolyline_keepsShapeLength() {
        val line = listOf(Offset(0f, 0f), Offset(30f, 0f))
        val shifted = TravelPlanGeometry.offsetPolyline(line, 4f)
        assertEquals(30f, (shifted[1] - shifted[0]).getDistance(), 1e-3f)
        // 水平线整体上下平移，x 不变
        assertEquals(0f, shifted[0].x, 1e-4f)
        assertEquals(30f, shifted[1].x, 1e-4f)
    }
}
