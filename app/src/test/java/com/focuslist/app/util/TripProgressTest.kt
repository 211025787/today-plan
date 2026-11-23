package com.focuslist.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 行程时间进度单元测试：出发时刻、跨天范围与边界夹取。
 */
class TripProgressTest {

    private val day = 86_400_000L

    /** 2026-11-20 00:00（只是任取一个 0 点，具体日期不影响比例） */
    private val day0 = 1_763_568_000_000L

    @Test
    fun progress_noStartDate() {
        assertNull(tripProgress(0L, 0L, 8 * 60, day0))
    }

    @Test
    fun progress_beforeDepartureIsZero() {
        val p = tripProgress(day0, day0, 8 * 60, day0 + 7 * 3_600_000L)
        assertEquals(0f, p!!, 0.0001f)
    }

    @Test
    fun progress_usesDepartureTime() {
        // 出发日 08:00 出发、当天结束：15:00 时正好走过 7/16
        val p = tripProgress(day0, day0, 8 * 60, day0 + 15 * 3_600_000L)
        assertEquals(7f / 16f, p!!, 0.0001f)
    }

    @Test
    fun progress_midnightDepartureUsedByDefault() {
        // 没设出发时刻（0）就从 0 点算，一天行程的 12:00 是 0.5
        val p = tripProgress(day0, day0, 0, day0 + 12 * 3_600_000L)
        assertEquals(0.5f, p!!, 0.0001f)
    }

    @Test
    fun progress_acrossMultipleDays() {
        // 3 天行程：11/20 08:00 → 11/23 0 点，共 64 小时；第二天 08:00 是 24/64
        val p = tripProgress(day0, day0 + 2 * day, 8 * 60, day0 + day + 8 * 3_600_000L)
        assertEquals(24f / 64f, p!!, 0.0001f)
    }

    @Test
    fun progress_neverExceedsOne() {
        val p = tripProgress(day0, day0 + 2 * day, 8 * 60, day0 + 30 * day)
        assertEquals(1f, p!!, 0.0001f)
    }

    @Test
    fun progress_endBeforeStartFallsBackToOneDay() {
        val p = tripProgress(day0, day0 - 3 * day, 0, day0 + 12 * 3_600_000L)
        assertTrue(p != null && p > 0f && p < 1f)
        assertEquals(0.5f, p!!, 0.0001f)
    }

    @Test
    fun progress_clampsBadMinute() {
        val p = tripProgress(day0, day0, 99_999, day0 + 23 * 3_600_000L)
        assertTrue(p != null && p in 0f..1f)
    }
}
