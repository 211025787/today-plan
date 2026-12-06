package com.focuslist.app.util

import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import java.util.Calendar

/**
 * 某一天的计划完成概览。
 *
 * @property percent 各计划封顶完成百分比的平均值，范围 0..100
 * @property completed 已达到当日目标的计划数量
 * @property total 当日生效计划总数
 */
data class CalendarDaySummary(
    val percent: Int,
    val completed: Int,
    val total: Int
)

/**
 * 日期单元格中单个规划当日的独立展示数据。
 *
 * @property planId 计划 ID
 * @property title 计划完整名称，用于无障碍与省略展示
 * @property icon 计划 emoji 图标
 * @property category 计划分类，用于徽标和进度条配色
 * @property colorHex 计划主题色，格式为 #RRGGBB
 * @property percent 该计划当日封顶完成百分比，范围 0..100
 * @property achieved 该计划当日是否达到目标
 * @property seconds 该计划当日累计投入秒数，不为负数
 * @property goalCents 理财计划的每日目标金额（分，有符号）；非理财为 0
 */
data class CalendarPlanDayProgress(
    val planId: Long,
    val title: String,
    val icon: String,
    val category: PlanCategory,
    val colorHex: String,
    val percent: Int,
    val achieved: Boolean,
    val seconds: Long,
    /** 计划的每日目标额度（分）；理财计划专用 */
    val goalCents: Long = 0,
    /** 当天实际记下的金额（分）；理财计划专用，和 [goalCents] 不是一回事 */
    val amountCents: Long = 0
)

/**
 * 单个计划在一个自然月内的完成概览。
 *
 * @property planId 计划 ID
 * @property title 计划名称
 * @property icon 计划图标
 * @property colorHex 计划主题色，格式为 #RRGGBB
 * @property achievedDays 月内达到每日目标的天数
 * @property scheduledDays 月内计划生效的天数
 * @property totalSeconds 月内有效计划日的累计投入秒数，不为负数
 */
data class CalendarPlanSummary(
    val planId: Long,
    val title: String,
    val icon: String,
    val colorHex: String,
    val achievedDays: Int,
    val scheduledDays: Int,
    val totalSeconds: Long
) {
    /** 达标天数占计划生效天数的百分比，范围 0..100。 */
    val achievedPercent: Int
        get() = if (scheduledDays > 0) achievedDays * 100 / scheduledDays else 0
}

/**
 * 单个分类在一个自然月内的完成概览。
 *
 * 只保留首页顶部卡片需要的四个桶：运动 / 学习 / 理财 / 其他；
 * 工作、阅读等分类统一归到「其他」，避免顶部一行塞太多列。
 *
 * **理财桶不按「完成 / 总数」统计**：金额计划没有时长目标，也就没有达不达标，
 * 硬塞进完成率里只会让整月数字一直是 0。理财改看当月金额合计，
 * 由 [expenseCents] / [incomeCents] 给出；其余三个桶仍走 [completed] / [total]。
 *
 * @property category 分类桶
 * @property completed 月内该分类达到目标的计划日数量
 * @property total 月内该分类的有效计划日总数量
 * @property expenseCents 月内理财计划的支出合计（分，正数）
 * @property incomeCents 月内理财计划的收入合计（分，正数）
 */
data class CalendarCategorySummary(
    val category: PlanCategory,
    val completed: Int,
    val total: Int,
    val expenseCents: Long = 0,
    val incomeCents: Long = 0
) {
    /** 该分类的达标率，0..100。 */
    val percent: Int
        get() = if (total > 0) completed * 100 / total else 0

    /** 该分类是否用金额展示（理财且当月有金额计划）。 */
    val isMoney: Boolean
        get() = category == PlanCategory.FINANCE && (expenseCents != 0L || incomeCents != 0L)
}

/**
 * 一个自然月的计划完成概览。
 *
 * @property percent 全部有效计划日的封顶完成百分比平均值，范围 0..100
 * @property completed 月内达到目标的计划日数量
 * @property total 月内有效计划日总数量
 * @property categories 固定四桶分类统计（运动 / 学习 / 理财 / 其他）
 * @property plans 按月投入秒数降序排列的计划摘要，最多 4 项
 */
data class CalendarMonthSummary(
    val percent: Int,
    val completed: Int,
    val total: Int,
    val categories: List<CalendarCategorySummary> = emptyList(),
    val plans: List<CalendarPlanSummary>
)

/**
 * 首页月历统计：统一日卡片与月度摘要的完成率、达标数量和计划排行口径。
 */
object CalendarSummary {

    /**
     * 计算一天内每个规划自己的完成进度，供日期单元格逐条展示。
     *
     * @param plans 当日生效计划
     * @param secondsByPlan 计划 ID 到当日投入秒数的映射
     * @return 与输入顺序一致的计划独立进度列表
     */
    fun dayPlans(
        plans: List<PlanEntity>,
        secondsByPlan: Map<Long, Long>,
        amountByPlan: Map<Long, Long> = emptyMap(),
        /** 当天记录里存的目标时长快照；缺的那天回落到计划当前目标 */
        goalByPlan: Map<Long, Int> = emptyMap()
    ): List<CalendarPlanDayProgress> {
        return plans.map { plan ->
            val seconds = secondsByPlan[plan.id]?.coerceAtLeast(0L) ?: 0L
            val goalMinutes = goalByPlan[plan.id]?.takeIf { it > 0 } ?: plan.dailyGoalMinutes
            CalendarPlanDayProgress(
                planId = plan.id,
                title = plan.title,
                icon = plan.icon,
                category = PlanCategory.fromStorage(plan.category),
                colorHex = plan.colorHex,
                percent = progressPercent(goalMinutes, seconds),
                achieved = isAchieved(goalMinutes, seconds),
                seconds = seconds,
                goalCents = plan.dailyGoalCents,
                amountCents = amountByPlan[plan.id] ?: 0L
            )
        }
    }

    /**
     * 汇总一天内的计划完成情况。
     *
     * @param plans 当日生效计划
     * @param secondsByPlan 计划 ID 到当日投入秒数的映射
     * @return 日完成概览；没有计划时各项均为 0
     */
    fun day(plans: List<PlanEntity>, secondsByPlan: Map<Long, Long>): CalendarDaySummary {
        val progresses = dayPlans(plans, secondsByPlan)
        if (progresses.isEmpty()) {
            return CalendarDaySummary(percent = 0, completed = 0, total = 0)
        }
        return CalendarDaySummary(
            percent = averagePercent(progresses.sumOf { it.percent.toLong() }, progresses.size),
            completed = progresses.count { it.achieved },
            total = progresses.size
        )
    }

    /**
     * 汇总一个自然月内的计划完成情况，仅统计计划在本月内实际生效的日期。
     *
     * @param monthStart 展示月份 1 号的当天 0 点时间戳
     * @param plans 可参与统计的计划列表
     * @param logs 已落库的计划投入记录，允许包含月份范围外的数据
     * @param todayStart 今天 0 点时间戳，用于叠加尚未落库的计时
     * @param runningSecondsByPlan 计划 ID 到今天未落库秒数的映射
     * @return 月完成概览及投入最多的 4 个计划
     */
    fun month(
        monthStart: Long,
        plans: List<PlanEntity>,
        logs: List<PlanLogEntity>,
        todayStart: Long,
        runningSecondsByPlan: Map<Long, Long> = emptyMap()
    ): CalendarMonthSummary {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = DateUtils.startOfMonth(monthStart)
        }
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val logsByPlanAndDay = logs.groupBy { it.planId to it.date }
        val scheduledDays = mutableMapOf<Long, Int>()
        val achievedDays = mutableMapOf<Long, Int>()
        val totalSeconds = mutableMapOf<Long, Long>()
        val categoryTotals = mutableMapOf<PlanCategory, Int>()
        val categoryCompleted = mutableMapOf<PlanCategory, Int>()
        val categoryExpense = mutableMapOf<PlanCategory, Long>()
        val categoryIncome = mutableMapOf<PlanCategory, Long>()
        var progressTotal = 0L
        var completed = 0
        var total = 0

        repeat(daysInMonth) {
            val dayStart = calendar.timeInMillis
            plans.forEach { plan ->
                if (!PlanSchedule.isActive(plan, dayStart)) {
                    return@forEach
                }
                val planCategory = PlanCategory.fromStorage(plan.category)
                val moneyCents = if (planCategory == PlanCategory.FINANCE) plan.dailyGoalCents else 0L
                if (moneyCents != 0L) {
                    // 理财计划记的是钱：没有时长目标，也就没有「达标 / 未达标」，
                    // 所以不进完成率的分母和分子，只把当天的金额累进当月收支。
                    if (moneyCents < 0) {
                        categoryExpense[PlanCategory.FINANCE] =
                            (categoryExpense[PlanCategory.FINANCE] ?: 0L) - moneyCents
                    } else {
                        categoryIncome[PlanCategory.FINANCE] =
                            (categoryIncome[PlanCategory.FINANCE] ?: 0L) + moneyCents
                    }
                    // 仍然记下生效天数，供「投入最多」排行知道这个月它确实在跑
                    scheduledDays[plan.id] = (scheduledDays[plan.id] ?: 0) + 1
                    return@forEach
                }
                val savedSeconds = logsByPlanAndDay[plan.id to dayStart].orEmpty().sumOf {
                    it.accumulatedSec.coerceAtLeast(0L)
                }
                val runningSeconds = if (dayStart == todayStart) {
                    runningSecondsByPlan[plan.id]?.coerceAtLeast(0L) ?: 0L
                } else {
                    0L
                }
                val seconds = savedSeconds + runningSeconds
                val achieved = isAchieved(plan.dailyGoalMinutes, seconds)
                progressTotal += progressPercent(plan.dailyGoalMinutes, seconds)
                total++
                val bucket = categoryBucket(planCategory)
                categoryTotals[bucket] = (categoryTotals[bucket] ?: 0) + 1
                if (achieved) {
                    completed++
                    categoryCompleted[bucket] = (categoryCompleted[bucket] ?: 0) + 1
                    achievedDays[plan.id] = (achievedDays[plan.id] ?: 0) + 1
                }
                scheduledDays[plan.id] = (scheduledDays[plan.id] ?: 0) + 1
                totalSeconds[plan.id] = (totalSeconds[plan.id] ?: 0L) + seconds
            }
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val rankedPlans = plans
            .filter { (scheduledDays[it.id] ?: 0) > 0 }
            .sortedWith(compareByDescending<PlanEntity> { totalSeconds[it.id] ?: 0L }.thenBy { it.id })
            .take(4)
            .map { plan ->
                CalendarPlanSummary(
                    planId = plan.id,
                    title = plan.title,
                    icon = plan.icon,
                    colorHex = plan.colorHex,
                    achievedDays = achievedDays[plan.id] ?: 0,
                    scheduledDays = scheduledDays[plan.id] ?: 0,
                    totalSeconds = totalSeconds[plan.id] ?: 0L
                )
            }
        // 固定四桶，顺序与首页顶部卡片一致
        val categories = listOf(
            PlanCategory.SPORT,
            PlanCategory.STUDY,
            PlanCategory.FINANCE,
            PlanCategory.OTHER
        ).map { bucket ->
            CalendarCategorySummary(
                category = bucket,
                completed = categoryCompleted[bucket] ?: 0,
                total = categoryTotals[bucket] ?: 0,
                expenseCents = categoryExpense[bucket] ?: 0L,
                incomeCents = categoryIncome[bucket] ?: 0L
            )
        }
        return CalendarMonthSummary(
            percent = averagePercent(progressTotal, total),
            completed = completed,
            total = total,
            categories = categories,
            plans = rankedPlans
        )
    }

    /**
     * 把细分分类合并进首页顶部卡片的四个桶。
     *
     * 工作 / 阅读 / 未知分类统一归到「其他」，运动、学习、理财各自独立。
     *
     * @param category 计划分类
     * @return 四桶之一
     */
    private fun categoryBucket(category: PlanCategory): PlanCategory = when (category) {
        PlanCategory.SPORT -> PlanCategory.SPORT
        PlanCategory.STUDY -> PlanCategory.STUDY
        PlanCategory.FINANCE -> PlanCategory.FINANCE
        else -> PlanCategory.OTHER
    }

    /** 计算单个计划的封顶完成百分比，零目标计划有投入即按 100% 处理。 */
    private fun progressPercent(goalMinutes: Int, seconds: Long): Int {
        if (goalMinutes <= 0) {
            return if (seconds > 0L) 100 else 0
        }
        val goalSeconds = goalMinutes * 60L
        return (seconds * 100L / goalSeconds).coerceIn(0L, 100L).toInt()
    }

    /** 判断投入是否达到计划目标，零目标计划有投入即达标。 */
    private fun isAchieved(goalMinutes: Int, seconds: Long): Boolean {
        return if (goalMinutes <= 0) seconds > 0L else seconds >= goalMinutes * 60L
    }

    /** 计算整数平均百分比并四舍五入，空集合返回 0。 */
    private fun averagePercent(total: Long, count: Int): Int {
        return if (count > 0) ((total + count / 2L) / count).toInt() else 0
    }
}