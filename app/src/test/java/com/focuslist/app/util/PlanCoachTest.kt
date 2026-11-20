package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * [PlanCoach] 的加减量 / 休息 / 降频规则测试。
 *
 * 固定「今天」为 2026-11-16（周一），便于构造最近 7 个执行日。
 */
class PlanCoachTest {

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun day(offsetDays: Long): Long {
        return LocalDate.of(2026, 11, 16).plusDays(offsetDays)
            .atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun plan(
        title: String = "读书",
        minutes: Int = 30,
        days: Int = 14,
        mask: Int = WeekdayMask.NONE,
        rule: Int = DayRule.EVERY_DAY
    ): PlanEntity = PlanEntity(
        title = title,
        dailyGoalMinutes = minutes,
        startDate = day(-days.toLong()),
        endDate = day(14),
        weekdaysMask = mask,
        dayRule = rule
    )

    private fun logs(vararg pairs: Pair<Long, Long>): List<PlanLogEntity> {
        return pairs.map { (date, seconds) -> PlanLogEntity(planId = 1, date = date, accumulatedSec = seconds) }
    }

    @Test
    fun `consistent overachievement suggests increase`() {
        val plan = plan(minutes = 30)
        val data = logs(
            day(-7) to 45 * 60L,
            day(-6) to 45 * 60L,
            day(-5) to 45 * 60L,
            day(-4) to 45 * 60L,
            day(-3) to 45 * 60L,
            day(-2) to 45 * 60L,
            day(-1) to 45 * 60L
        )
        val advice = PlanCoach.suggest(plan, day(0), data)!!
        assertEquals(PlanCoach.Kind.INCREASE, advice.kind)
        assertEquals(35, advice.newMinutes)
    }

    @Test
    fun `fitness with seven perfect days suggests rest`() {
        val plan = plan(title = "健身", minutes = 45)
        val data = (1L..7L).map { day(-it) to 45 * 60L }
        val advice = PlanCoach.suggest(plan, day(0), logs(*data.toTypedArray()))!!
        assertEquals(PlanCoach.Kind.REST, advice.kind)
        assertEquals(4, WeekdayMask.count(advice.newMask!!))
    }

    @Test
    fun `daily plan with low completion suggests five days`() {
        val plan = plan(minutes = 30)
        val data = logs(
            day(-6) to 0L,
            day(-5) to 5 * 60L,
            day(-4) to 0L,
            day(-3) to 5 * 60L,
            day(-2) to 0L,
            day(-1) to 5 * 60L
        )
        val advice = PlanCoach.suggest(plan, day(0), data)!!
        assertEquals(PlanCoach.Kind.SPREAD, advice.kind)
        assertEquals(WeekdayMask.WEEKDAYS, advice.newMask)
    }

    @Test
    fun `custom weekdays with low completion suggests fewer minutes`() {
        val plan = plan(minutes = 30, mask = WeekdayMask.MON or WeekdayMask.WED or WeekdayMask.FRI)
        val data = logs(
            day(-7) to 0L,
            day(-5) to 0L,
            day(-3) to 0L,
            day(-1) to 0L
        )
        val advice = PlanCoach.suggest(plan, day(0), data)!!
        assertEquals(PlanCoach.Kind.DECREASE, advice.kind)
        assertEquals(25, advice.newMinutes)
    }

    @Test
    fun `not enough days returns null`() {
        val plan = plan(days = 2)
        assertNull(PlanCoach.suggest(plan, day(0), logs(day(-1) to 30 * 60L)))
    }

    @Test
    fun `week start is monday`() {
        // 2026-11-16 是周一，weekStart 应等于今天
        assertEquals(day(0), PlanCoach.weekStart(day(0)))
        // 周日（11-22）回落到周一 11-16
        assertEquals(day(0), PlanCoach.weekStart(day(6)))
    }
}
