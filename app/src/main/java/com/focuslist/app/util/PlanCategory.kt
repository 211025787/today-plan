package com.focuslist.app.util

/**
 * 计划分类：数据库存英文 key，界面使用中文标签和单字徽标。
 *
 * @property storageKey 持久化到数据库的稳定英文键
 * @property label 界面展示的中文分类名
 * @property badge 日期单元格内使用的单字分类徽标
 * @property colorHex 分类徽标与独立进度条的强调色，格式为 #RRGGBB
 */
enum class PlanCategory(
    val storageKey: String,
    val label: String,
    val badge: String,
    val colorHex: String
) {
    /** 运动、健身等身体活动。 */
    SPORT("sport", "运动", "运", "#EF6B9A"),

    /** 学习、阅读、课程等输入型规划。 */
    STUDY("study", "学习", "学", "#668CFF"),

    /** 理财、记账等财务规划。 */
    FINANCE("finance", "理财", "财", "#F2A24A"),

    /** 工作、写作、项目推进。 */
    WORK("work", "工作", "工", "#7E83C7"),

    /** 阅读、书籍与资料整理。 */
    READING("reading", "阅读", "阅", "#9B8AFB"),

    /** 无法归入其它预设分类的计划。 */
    OTHER("other", "其他", "其", "#8FA0B8");

    companion object {
        /**
         * 把数据库中的分类键转换为分类枚举。
         *
         * @param value 数据库分类键；未知值和 null 都回退到 [OTHER]
         * @return 对应分类
         */
        fun fromStorage(value: String?): PlanCategory {
            return entries.firstOrNull { it.storageKey == value } ?: OTHER
        }

        /**
         * 把标题识别结果映射到分类枚举。
         *
         * @param adviceCategory PlanAdvice 返回的中文分类；null 或未知值回退到 [OTHER]
         * @return 对应计划分类
         */
        fun fromAdvice(adviceCategory: String?): PlanCategory {
            return when (adviceCategory) {
                "健身" -> SPORT
                "学习" -> STUDY
                "写作" -> WORK
                "阅读" -> READING
                else -> OTHER
            }
        }
    }
}