package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 日期单元格按规划独立展示进度与分类的测试。
 */
class CalendarPlanProgressTest {

    @Test
    fun `每个规划返回独立分类进度和完成状态`() {
        val plans = listOf(
            PlanEntity(
                id = 1L,
                title = "健身",
                category = PlanCategory.SPORT.storageKey,
                dailyGoalMinutes = 30,
                startDate = 0L,
                endDate = 0L
            ),
            PlanEntity(
                id = 2L,
                title = "读书",
                category = PlanCategory.STUDY.storageKey,
                dailyGoalMinutes = 60,
                startDate = 0L,
                endDate = 0L
            )
        )

        val result = CalendarSummary.dayPlans(
            plans = plans,
            secondsByPlan = mapOf(1L to 15 * 60L, 2L to 60 * 60L)
        )

        assertEquals(2, result.size)
        assertEquals(PlanCategory.SPORT, result[0].category)
        assertEquals(50, result[0].percent)
        assertFalse(result[0].achieved)
        assertEquals(PlanCategory.STUDY, result[1].category)
        assertEquals(100, result[1].percent)
        assertTrue(result[1].achieved)
    }

    @Test
    fun `未知分类存储值回退到其他`() {
        assertEquals(PlanCategory.OTHER, PlanCategory.fromStorage("unknown"))
        assertEquals("其他", PlanCategory.fromStorage("").label)
        assertEquals(PlanCategory.SPORT, PlanCategory.fromStorage(PlanCategory.SPORT.storageKey))
    }
}