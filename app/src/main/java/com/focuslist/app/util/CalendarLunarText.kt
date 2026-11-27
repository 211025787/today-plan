package com.focuslist.app.util

import android.icu.util.ChineseCalendar
import java.util.Calendar

/**
 * 日历副标题文案：使用系统中国农历日历生成星期、干支和农历月日。
 */
object CalendarLunarText {

    /** 十天干，与六十甲子中的天干序号一一对应。 */
    private val stems = listOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")

    /** 十二地支，与六十甲子中的地支序号一一对应。 */
    private val branches = listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

    /** 星期文案，下标比 Calendar.DAY_OF_WEEK 小 1。 */
    private val weekdays = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

    /**
     * 生成指定时间戳对应的完整日历副标题。
     *
     * @param timeMillis 任意时间戳，按设备默认时区解释
     * @return “周一 · 丙午年 九月廿一”格式的文案
     */
    fun subtitle(timeMillis: Long): String {
        val calendar = ChineseCalendar().apply {
            this.timeInMillis = timeMillis
        }
        val weekday = weekdays[(calendar.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
        return formatSubtitle(
            weekday = weekday,
            cycleYear = calendar.get(Calendar.YEAR),
            lunarMonth = calendar.get(Calendar.MONTH) + 1,
            lunarDay = calendar.get(Calendar.DAY_OF_MONTH),
            isLeapMonth = calendar.get(ChineseCalendar.IS_LEAP_MONTH) == 1
        )
    }

    /**
     * 组合星期、干支和农历月日。
     *
     * @param weekday 已格式化的中文星期
     * @param cycleYear 六十甲子年序号，1 表示甲子，允许超过 60 后循环
     * @param lunarMonth 农历月份，范围 1..12
     * @param lunarDay 农历日期，范围 1..30
     * @param isLeapMonth 是否闰月
     * @return 完整副标题
     */
    fun formatSubtitle(weekday: String, cycleYear: Int, lunarMonth: Int, lunarDay: Int, isLeapMonth: Boolean): String {
        val leap = if (isLeapMonth) "闰" else ""
        return "$weekday · ${ganzhiYear(cycleYear)}年 $leap${monthName(lunarMonth)}${dayName(lunarDay)}"
    }

    /**
     * 将六十甲子年序号格式化为干支。
     *
     * @param cycleYear 六十甲子年序号，1 表示甲子
     * @return 两个汉字的干支名称
     */
    fun ganzhiYear(cycleYear: Int): String {
        val index = (cycleYear - 1).mod(60)
        return stems[index % stems.size] + branches[index % branches.size]
    }

    /**
     * 将农历月份数字格式化为中文名称。
     *
     * @param month 农历月份，范围 1..12
     * @return 正月、冬月等名称；无效值返回“--”
     */
    fun monthName(month: Int): String {
        return when (month) {
            1 -> "正月"
            2 -> "二月"
            3 -> "三月"
            4 -> "四月"
            5 -> "五月"
            6 -> "六月"
            7 -> "七月"
            8 -> "八月"
            9 -> "九月"
            10 -> "十月"
            11 -> "冬月"
            12 -> "腊月"
            else -> "--"
        }
    }

    /**
     * 将农历日期数字格式化为中文名称。
     *
     * @param day 农历日期，范围 1..30
     * @return 初一、廿一等名称；无效值返回“--”
     */
    fun dayName(day: Int): String {
        return when (day) {
            1 -> "初一"
            2 -> "初二"
            3 -> "初三"
            4 -> "初四"
            5 -> "初五"
            6 -> "初六"
            7 -> "初七"
            8 -> "初八"
            9 -> "初九"
            10 -> "初十"
            11 -> "十一"
            12 -> "十二"
            13 -> "十三"
            14 -> "十四"
            15 -> "十五"
            16 -> "十六"
            17 -> "十七"
            18 -> "十八"
            19 -> "十九"
            20 -> "二十"
            21 -> "廿一"
            22 -> "廿二"
            23 -> "廿三"
            24 -> "廿四"
            25 -> "廿五"
            26 -> "廿六"
            27 -> "廿七"
            28 -> "廿八"
            29 -> "廿九"
            30 -> "三十"
            else -> "--"
        }
    }
}