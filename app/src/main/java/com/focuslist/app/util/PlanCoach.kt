package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import java.util.Calendar

/**
 * 计划教练：回看最近一周的执行情况，给出「加量 / 减量 / 加休息 / 降频」的建议。
 *
 * 只做建议，不自动改计划；界面以一张卡片呈现，用户可一键应用或本周忽略。
 * 规则刻意保守：至少 4 个执行日才开口，避免刚开始的计划被瞎指挥。
 */
object PlanCoach {

    /** 建议类型 */
    enum class Kind {
        /** 连续达标，建议加量 */
        INCREASE,

        /** 长期完成不了，建议减量 */
        DECREASE,

        /** 每天硬练，建议插入恢复日 */
        REST,

        /** 每天都排但完成率低，建议改成每周 5 天 */
        SPREAD
    }

    /**
     * 一条教练建议。
     *
     * @property kind 类型
     * @property headline 标题
     * @property detail 说明
     * @property newMinutes 应用后的每日分钟数；null 表示不变
     * @property newMask 应用后的周几掩码；null 表示不变
     * @property newRule 应用后的执行日类型；null 表示不变
     * @property actionLabel 按钮文案
     */
    data class Suggestion(
        val kind: Kind,
        val headline: String,
        val detail: String,
        val newMinutes: Int? = null,
        val newMask: Int? = null,
        val newRule: Int? = null,
        val actionLabel: String = "按建议调整"
    )

    /**
     * 计算本周一 0 点（用于「本周忽略」的去重键）。
     *
     * @param todayStart 今天 0 点
     * @return 本周一 0 点时间戳
     */
    fun weekStart(todayStart: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = todayStart }
        val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // 周一=0
        return todayStart - offset * DateUtils.DAY_MILLIS
    }

    /**
     * 根据最近执行情况给出建议。
     *
     * @param plan 计划
     * @param todayStart 今天 0 点
     * @param logs 计划的历史记录（只需覆盖最近两周）
     * @return 建议；数据不足或不需要调整时返回 null
     */
    fun suggest(plan: PlanEntity, todayStart: Long, logs: List<PlanLogEntity>): Suggestion? {
        val goalSec = (plan.dailyGoalMinutes * 60).coerceAtLeast(60)
        val active = PlanSchedule.activeDays(plan, 120)
            .filter { it < todayStart }
            .takeLast(7)
        if (active.size < 4) {
            return null
        }
        val map = logs.associate { it.date to it.accumulatedSec }
        val seconds = active.map { map[it] ?: 0L }
        val achieved = seconds.count { it >= goalSec }
        val avg = seconds.average()
        val rate = achieved.toFloat() / active.size
        val fitness = PlanAdvice.suggest(plan.title)?.category == "健身"
        val everyDay = plan.dayRule == DayRule.EVERY_DAY &&
            (plan.weekdaysMask == WeekdayMask.ALL || plan.weekdaysMask == WeekdayMask.NONE)

        // 1) 健身连续 7 天都达标：插恢复日
        if (fitness && achieved == 7) {
            return Suggestion(
                kind = Kind.REST,
                headline = "该安排恢复日了",
                detail = "最近 7 个执行日全部达标，肌肉需要时间恢复。建议改成每周 4 练（一、三、五、日），效果比每天硬练更好。",
                newMask = WeekdayMask.MON or WeekdayMask.WED or WeekdayMask.FRI or WeekdayMask.SUN,
                newRule = DayRule.EVERY_DAY,
                actionLabel = "改成每周 4 练"
            )
        }

        // 2) 完成得又多又轻松：加 5 分钟
        if (achieved >= 6 && avg >= goalSec * 1.35 && plan.dailyGoalMinutes < 480) {
            val next = (plan.dailyGoalMinutes + 5).coerceAtMost(480)
            return Suggestion(
                kind = Kind.INCREASE,
                headline = "状态很好，可以加一点",
                detail = "最近 ${active.size} 个执行日里有 $achieved 天达标，平均还多出 ${((avg - goalSec) / 60).toInt()} 分钟。建议把每日目标提到 $next 分钟。",
                newMinutes = next,
                actionLabel = "加到 $next 分钟"
            )
        }

        // 3) 每天都排但完成率很低：先降到每周 5 天
        if (everyDay && active.size >= 6 && rate <= 0.5f) {
            return Suggestion(
                kind = Kind.SPREAD,
                headline = "每天排太满了",
                detail = "最近 ${active.size} 天只完成 $achieved 天。与其每天补不上，不如改成每周 5 天，留出缓冲更容易坚持。",
                newMask = WeekdayMask.WEEKDAYS,
                newRule = DayRule.EVERY_DAY,
                actionLabel = "改成每周 5 天"
            )
        }

        // 4) 长期达不到：把目标降 5 分钟
        if (rate <= 0.4f && plan.dailyGoalMinutes > 5) {
            val next = (plan.dailyGoalMinutes - 5).coerceAtLeast(5)
            return Suggestion(
                kind = Kind.DECREASE,
                headline = "目标可以先降一点",
                detail = "最近 ${active.size} 天只完成 $achieved 天。完成比时长重要，建议先把每日目标降到 $next 分钟，找回节奏。",
                newMinutes = next,
                actionLabel = "降到 $next 分钟"
            )
        }
        return null
    }
}
