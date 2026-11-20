package com.focuslist.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * [Ics.parseEvents] 的简单导入解析测试。
 */
class IcsImportTest {

    private fun day(y: Int, m: Int, d: Int): Long {
        return LocalDate.of(y, m, d).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    @Test
    fun `parse all day event`() {
        val raw = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            SUMMARY:看书\,做笔记
            DTSTART;VALUE=DATE:20261120
            DTEND;VALUE=DATE:20261121
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val events = Ics.parseEvents(raw)
        assertEquals(1, events.size)
        assertEquals("看书,做笔记", events[0].title)
        assertEquals(day(2026, 11, 20), events[0].start)
        // DTEND 是开区间，11/21 表示只到 11/20
        assertEquals(day(2026, 11, 20), events[0].end)
    }

    @Test
    fun `parse multi day and timed event`() {
        val raw = """
            BEGIN:VEVENT
            SUMMARY:出差
            DTSTART:20261201T090000Z
            DTEND:20261204T180000Z
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:没有结束时间
            DTSTART:20261210
            END:VEVENT
        """.trimIndent()
        val events = Ics.parseEvents(raw)
        assertEquals(2, events.size)
        assertEquals(day(2026, 12, 1), events[0].start)
        assertEquals(day(2026, 12, 3), events[0].end)
        assertEquals(day(2026, 12, 10), events[1].start)
        assertEquals(day(2026, 12, 10), events[1].end)
    }

    @Test
    fun `event without start is skipped`() {
        val raw = """
            BEGIN:VEVENT
            SUMMARY:坏数据
            END:VEVENT
        """.trimIndent()
        assertTrue(Ics.parseEvents(raw).isEmpty())
    }
}
