package com.focuslist.app.ui.plan

/**
 * 计划卡片色系预置（顺序即添加计划弹层中选择器的顺序）。
 */
val PlanColorPool: List<String> = listOf(
    "#4772FA", "#E94B3C", "#43A047", "#8E44AD",
    "#FB8C00", "#00ACC1", "#EC407A", "#5C6BC0"
)

/** 计划图标池：存的是 [PlanIconOptions] 里的 key，渲染走 [planIconVector] / [PlanIconView]。 */
val PlanIconPool: List<String> = PlanIconOptions.map { it.key }