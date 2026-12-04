package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    /** 构造一个理财计划（目标是金额，不是分钟）。 */
    private fun moneyPlan(id: Long, start: Long, end: Long, cents: Long): PlanEntity {
        return PlanEntity(
            id = id,
            title = "记账$id",
            category = PlanCategory.FINANCE.storageKey,
            dailyGoalMinutes = 30,
            dailyGoalCents = cents,
            startDate = start,
            endDate = end
        )
    }

    @Test
    fun `理财按当月收支合计且不参与完成率`() {
        val monthStart = day(2026, Calendar.NOVEMBER, 1)
        val monthEnd = day(2026, Calendar.NOVEMBER, 30)
        // 11 月 1-3 日支出 200、收入 3000；再加一个普通学习计划作对照
        val plans = listOf(
            moneyPlan(1L, monthStart, day(2026, Calendar.NOVEMBER, 3), -20_000L),
            moneyPlan(2L, monthStart, day(2026, Calendar.NOVEMBER, 3), 300_000L),
            PlanEntity(
                id = 3L,
                title = "背书",
                category = PlanCategory.STUDY.storageKey,
                dailyGoalMinutes = 30,
                startDate = monthStart,
                endDate = monthStart
            )
        )
        val logs = listOf(log(3L, monthStart, 30 * 60L))

        val result = CalendarSummary.month(monthStart, plans, logs, monthEnd)

        val finance = result.categories.first { it.category == PlanCategory.FINANCE }
        assertEquals(60_000L, finance.expenseCents) // 200 × 3 天
        assertEquals(900_000L, finance.incomeCents) // 3000 × 3 天
        assertEquals(0, finance.completed)
        assertEquals(0, finance.total)
        assertTrue(finance.isMoney)

        // 理财整类不进分母：只剩那个 1 天的学习计划
        assertEquals(1, result.total)
        assertEquals(1, result.completed)
        assertEquals(100, result.percent)
        val study = result.categories.first { it.category == PlanCategory.STUDY }
        assertEquals(1, study.total)
        assertFalse(study.isMoney)
    }

    @Test
    fun `金额为零的理财计划仍按普通计划统计`() {
        // v15 之前建的理财计划 dailyGoalCents 是 0，不能因此从统计里消失
        val monthStart = day(2026, Calendar.NOVEMBER, 1)
        val plans = listOf(
            PlanEntity(
                id = 1L,
                title = "老理财",
                category = PlanCategory.FINANCE.storageKey,
                dailyGoalMinutes = 30,
                startDate = monthStart,
                endDate = monthStart
            )
        )
        val logs = listOf(log(1L, monthStart, 30 * 60L))

        val result = CalendarSummary.month(monthStart, plans, logs, monthStart)

        val finance = result.categories.first { it.category == PlanCategory.FINANCE }
        assertEquals(1, finance.total)
        assertEquals(1, finance.completed)
        assertFalse(finance.isMoney)
        assertEquals(1, result.total)
    }

    @Test
    fun `理财只算生效日且不受周末规则影响`() {
        // 11 月 2 日（周一）到 11 月 8 日（周日），只在周末执行：应只累计 2 天
        val monthStart = day(2026, Calendar.NOVEMBER, 1)
        val plans = listOf(
            PlanEntity(
                id = 1L,
                title = "周末记账",
                category = PlanCategory.FINANCE.storageKey,
                dailyGoalCents = -10_000L,
                startDate = day(2026, Calendar.NOVEMBER, 2),
                endDate = day(2026, Calendar.NOVEMBER, 8),
                dayRule = 2
            )
        )

        val result = CalendarSummary.month(monthStart, plans, emptyList(), monthStart)

        val finance = result.categories.first { it.category == PlanCategory.FINANCE }
        assertEquals(20_000L, finance.expenseCents)
        assertEquals(0L, finance.incomeCents)
    }
}