package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/**
 * 首页玻璃月历的日/月统计测试，验证完成率、达标数、计时叠加与计划排行口径。
 */
class CalendarSummaryTest {

    /** 构造本地时区当天 0 点，避免测试日期受时分秒影响。 */
    private fun day(year: Int, month: Int, date: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(year, month, date, 0, 0, 0)
        }.timeInMillis
    }

    /** 构造一个默认每日执行的计划。 */
    private fun plan(
        id: Long,
        start: Long,
        end: Long,
        goalMinutes: Int = 30,
        title: String = "计划$id"
    ): PlanEntity {
        return PlanEntity(
            id = id,
            title = title,
            dailyGoalMinutes = goalMinutes,
            startDate = start,
            endDate = end
        )
    }

    /** 构造一条计划日投入记录。 */
    private fun log(planId: Long, date: Long, seconds: Long): PlanLogEntity {
        return PlanLogEntity(planId = planId, date = date, accumulatedSec = seconds)
    }

    @Test
    fun `日完成率按各计划封顶进度平均`() {
        val date = day(2026, Calendar.NOVEMBER, 23)
        val plans = listOf(
            plan(1L, date, date, goalMinutes = 30),
            plan(2L, date, date, goalMinutes = 60)
        )

        val result = CalendarSummary.day(
            plans = plans,
            secondsByPlan = mapOf(1L to 15 * 60L, 2L to 90 * 60L)
        )

        assertEquals(75, result.percent)
        assertEquals(1, result.completed)
        assertEquals(2, result.total)
    }

    @Test
    fun `零目标计划有投入即视为达标`() {
        val date = day(2026, Calendar.NOVEMBER, 23)
        val plans = listOf(plan(1L, date, date, goalMinutes = 0))

        val empty = CalendarSummary.day(plans, emptyMap())
        val done = CalendarSummary.day(plans, mapOf(1L to 1L))

        assertEquals(0, empty.percent)
        assertEquals(0, empty.completed)
        assertEquals(100, done.percent)
        assertEquals(1, done.completed)
    }

    @Test
    fun `月统计只计算本月内的有效计划日`() {
        val monthStart = day(2026, Calendar.JUNE, 1)
        val start = day(2026, Calendar.JUNE, 2)
        val end = day(2026, Calendar.JUNE, 3)
        val plans = listOf(plan(1L, start, end))
        val logs = listOf(
            log(1L, day(2026, Calendar.JUNE, 1), 60 * 60L),
            log(1L, start, 30 * 60L),
            log(1L, end, 15 * 60L),
            log(1L, day(2026, Calendar.JULY, 1), 60 * 60L)
        )

        val result = CalendarSummary.month(monthStart, plans, logs, day(2026, Calendar.JUNE, 20))

        assertEquals(75, result.percent)
        assertEquals(1, result.completed)
        assertEquals(2, result.total)
        assertEquals(2, result.plans.single().scheduledDays)
        assertEquals(1, result.plans.single().achievedDays)
        assertEquals(45 * 60L, result.plans.single().totalSeconds)
    }

    @Test
    fun `未落库计时只叠加到今天`() {
        val monthStart = day(2026, Calendar.JUNE, 1)
        val today = day(2026, Calendar.JUNE, 20)
        val yesterday = day(2026, Calendar.JUNE, 19)
        val monthEnd = day(2026, Calendar.JUNE, 30)
        val plans = listOf(plan(1L, monthStart, monthEnd))
        val logs = listOf(
            log(1L, yesterday, 30 * 60L),
            log(1L, today, 5 * 60L)
        )

        val result = CalendarSummary.month(
            monthStart = monthStart,
            plans = plans,
            logs = logs,
            todayStart = today,
            runningSecondsByPlan = mapOf(1L to 25 * 60L)
        )

        assertEquals(2, result.completed)
        assertEquals(30, result.total)
        assertEquals(60 * 60L, result.plans.single().totalSeconds)
        assertEquals(2, result.plans.single().achievedDays)
    }

    @Test
    fun `月排行按投入降序且最多保留四项`() {
        val monthStart = day(2026, Calendar.NOVEMBER, 1)
        val monthEnd = day(2026, Calendar.NOVEMBER, 30)
        val plans = (1L..5L).map { plan(it, monthStart, monthStart) }
        val logs = (1L..5L).map { log(it, monthStart, it * 60L) }

        val result = CalendarSummary.month(monthStart, plans, logs, monthEnd)

        assertEquals(listOf(5L, 4L, 3L, 2L), result.plans.map { it.planId })
        assertEquals(5, result.total)
    }

    @Test
    fun `没有计划时月度统计为零`() {
        val result = CalendarSummary.month(
            monthStart = day(2026, Calendar.NOVEMBER, 1),
            plans = emptyList(),
            logs = emptyList(),
            todayStart = day(2026, Calendar.NOVEMBER, 23)
        )

        assertEquals(0, result.percent)
        assertEquals(0, result.completed)
        assertEquals(0, result.total)
        assertEquals(emptyList<CalendarPlanSummary>(), result.plans)
    }
}