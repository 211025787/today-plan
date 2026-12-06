package com.focuslist.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 计划实体：一段时间范围内每天都要执行的目标，例如"健身""学习 Java 技术"。
 *
 * @property id 主键，自增；0 表示未插入
 * @property title 计划名称，最长 50 字
 * @property icon 图标（emoji），卡片左上角展示
 * @property category 计划分类键，使用 PlanCategory.storageKey，数据库默认 other
 * @property colorHex 计划主题色，格式 "#RRGGBB"，用于卡片色条与进度条
 * @property dailyGoalMinutes 每日目标投入时长（分钟），取值 5-480
 * @property dailyGoalCents 每日目标金额（分，有符号）：负数=支出、正数=收入，0=不用金额。
 *   只有「理财」分类会写入它，此时 [dailyGoalMinutes] 不参与计算与展示
 * @property startDate 生效起始日期（当天 0 点时间戳，含）
 * @property endDate 生效截止日期（当天 0 点时间戳，含）
 * @property weekdaysMask 周几执行掩码：bit0=周一 … bit6=周日；0 表示每天
 * @property dayRule 执行日类型：0=按周几（掩码全选即每天）, 1=仅工作日, 2=仅休息日
 * @property note 计划备注说明，可为空串
 * @property archived 是否归档（归档后不再出现在首页）
 * @property sortOrder 排序权重，数值越小越靠前
 * @property cardSize 旧版卡片尺寸编码：0=1×1, 1=1×2, 2=2×1, 3=2×2；仅用于旧数据兜底
 * @property cardCols 卡片占列数（1-4，自由调整后写入；0 表示沿用 cardSize）
 * @property cardRows 卡片占行数（1-4，自由调整后写入；0 表示沿用 cardSize）
 * @property cardX 卡片左上角列（0 起）；-1 表示还没手动摆放
 * @property cardY 卡片左上角行（0 起）；-1 表示还没手动摆放
 * @property cardZ 最近一次移动/缩放的叠放时间戳；越大越靠上
 * @property createdAt 创建时间戳（毫秒）
 */
@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val icon: String = "🎯",
    val category: String = "other",
    val colorHex: String = "#4772FA",
    val dailyGoalMinutes: Int = 30,
    val dailyGoalCents: Long = 0,
    val startDate: Long,
    val endDate: Long,
    val weekdaysMask: Int = 0,
    val dayRule: Int = 0,
    val note: String = "",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val cardSize: Int = 3,
    val cardCols: Int = 0,
    val cardRows: Int = 0,
    val cardX: Int = -1,
    val cardY: Int = -1,
    val cardZ: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 计划当日投入记录：同一计划同一天仅一条，秒数字段随多次计时不断累加。
 *
 * @property id 主键，自增
 * @property planId 所属计划 ID
 * @property date 日期（当天 0 点时间戳）
 * @property accumulatedSec 当日累计投入秒数（多次开始累加，不重置）
 * @property updatedAt 最近一次更新时间戳（毫秒）
 */
@Entity(
    tableName = "plan_logs",
    indices = [Index(value = ["planId", "date"], unique = true)]
)
data class PlanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val date: Long,
    val accumulatedSec: Long = 0,
    /**
     * 那一天记下的金额（分，有符号：负=支出、正=收入）。
     *
     * 和 [PlanEntity.dailyGoalCents] 不是一回事：那个是「打算花/赚多少」的**目标**，
     * 这个是「实际记了多少」。理财卡主数值看的是这个，目标只写在下面一行。
     */
    val amountCents: Long = 0,
    /**
     * 那一天的**目标时长快照**（分钟），落库时点记下当时的 [PlanEntity.dailyGoalMinutes]。
     *
     * 之后把计划目标从 30 改成 60，历史那几天仍然按 30 判定，
     * 不会因为改了目标就把以前的达标记录一起推翻。
     */
    val goalMinutes: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)