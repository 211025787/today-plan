package com.focuslist.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 日历农历副标题的纯文本格式化测试。
 */
class CalendarLunarTextTest {

    @Test
    fun `干支按六十甲子周期取值`() {
        assertEquals("甲子", CalendarLunarText.ganzhiYear(1))
        assertEquals("丙午", CalendarLunarText.ganzhiYear(43))
        assertEquals("癸亥", CalendarLunarText.ganzhiYear(60))
        assertEquals("甲子", CalendarLunarText.ganzhiYear(61))
    }

    @Test
    fun `农历月份和日期使用常见中文叫法`() {
        assertEquals("正月", CalendarLunarText.monthName(1))
        assertEquals("九月", CalendarLunarText.monthName(9))
        assertEquals("冬月", CalendarLunarText.monthName(11))
        assertEquals("腊月", CalendarLunarText.monthName(12))
        assertEquals("初一", CalendarLunarText.dayName(1))
        assertEquals("十一", CalendarLunarText.dayName(11))
        assertEquals("廿一", CalendarLunarText.dayName(21))
        assertEquals("三十", CalendarLunarText.dayName(30))
    }

    @Test
    fun `副标题组合星期干支与农历日期`() {
        assertEquals(
            "周四 · 丙午年 九月初一",
            CalendarLunarText.formatSubtitle("周四", 43, 9, 1, false)
        )
        assertEquals(
            "周五 · 丙午年 闰九月初二",
            CalendarLunarText.formatSubtitle("周五", 43, 9, 2, true)
        )
    }
}