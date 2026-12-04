package com.focuslist.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 一句话加地点的解析测试：时长单位、地名清洗、多站拆分与内置库认领。
 */
class QuickStopParserTest {

    @Test
    fun parse_hoursAndPlace() {
        val drafts = QuickStopParser.parse("西湖玩 2 小时")
        assertEquals(1, drafts.size)
        assertEquals("西湖", drafts[0].name)
        assertEquals(120, drafts[0].stayMinutes)
    }

    @Test
    fun parse_daysAndLeadingVerb() {
        val drafts = QuickStopParser.parse("去成都住 2 天")
        assertEquals(1, drafts.size)
        assertEquals("成都", drafts[0].name)
        assertEquals(2880, drafts[0].stayMinutes)
        // 成都在内置库里，能拿到坐标
        assertTrue(drafts[0].resolved)
        assertEquals("成都", drafts[0].place?.name)
    }

    @Test
    fun parse_halfDayKeepsPresetValue() {
        val drafts = QuickStopParser.parse("鼓浪屿半天")
        assertEquals("鼓浪屿", drafts[0].name)
        // 与站点时长预设的「半天 = 720 分钟」保持一致
        assertEquals(720, drafts[0].stayMinutes)
        assertTrue(drafts[0].resolved)
    }

    @Test
    fun parse_multipleStopsWithConnector() {
        val drafts = QuickStopParser.parse("杭州 2 天 → 乌镇 1 天")
        assertEquals(2, drafts.size)
        assertEquals("杭州", drafts[0].name)
        assertEquals(2880, drafts[0].stayMinutes)
        assertEquals("乌镇", drafts[1].name)
        assertEquals(1440, drafts[1].stayMinutes)
        assertTrue(drafts[1].resolved)
    }

    @Test
    fun parse_thenKeywordSplitsStops() {
        val drafts = QuickStopParser.parse("西湖 3 小时，然后去乌镇住 1 天")
        assertEquals(2, drafts.size)
        assertEquals("西湖", drafts[0].name)
        assertEquals(180, drafts[0].stayMinutes)
        assertEquals("乌镇", drafts[1].name)
        assertEquals(1440, drafts[1].stayMinutes)
    }

    @Test
    fun parse_hoursPlusMinutes() {
        val drafts = QuickStopParser.parse("西湖 1 小时 30 分")
        assertEquals("西湖", drafts[0].name)
        assertEquals(90, drafts[0].stayMinutes)
    }

    @Test
    fun parse_shortUnitLetters() {
        assertEquals(90, QuickStopParser.parse("西湖 1.5h")[0].stayMinutes)
        assertEquals(45, QuickStopParser.parse("西湖 45m")[0].stayMinutes)
        assertEquals(2880, QuickStopParser.parse("丽江 2d")[0].stayMinutes)
    }

    @Test
    fun parse_chineseNumeralWithHalf() {
        val drafts = QuickStopParser.parse("丽江待两个半小时")
        assertEquals("丽江", drafts[0].name)
        assertEquals(150, drafts[0].stayMinutes)
    }

    @Test
    fun parse_withoutDurationIsPassingBy() {
        val drafts = QuickStopParser.parse("丽江")
        assertEquals("丽江", drafts[0].name)
        assertEquals(0, drafts[0].stayMinutes)
    }

    @Test
    fun parse_unknownPlaceIsNotResolved() {
        val drafts = QuickStopParser.parse("西湖 2 小时")
        // 内置库里只有「乌镇」这类地点，西湖认不出来，交给地图选点补
        assertFalse(drafts[0].resolved)
        assertNull(drafts[0].place)
    }

    @Test
    fun parse_blankInputYieldsNothing() {
        assertTrue(QuickStopParser.parse("").isEmpty())
        assertTrue(QuickStopParser.parse("   ").isEmpty())
        assertTrue(QuickStopParser.parse("，然后，").isEmpty())
    }

    @Test
    fun parse_dropsWeekdayWords() {
        val drafts = QuickStopParser.parse("明天去乌镇玩 3 小时")
        assertEquals("乌镇", drafts[0].name)
        assertEquals(180, drafts[0].stayMinutes)
    }
}
