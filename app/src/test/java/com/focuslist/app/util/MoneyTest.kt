package com.focuslist.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 金额解析与展示的单元测试。
 *
 * 这一层的口径是「分 + 符号」：负数=支出、正数=收入，0 不用金额。
 * 一旦这里出错，日历行尾、日卡片和备份文件会同时跟着错，所以边界都钉住。
 */
class MoneyTest {

    @Test
    fun parse_usesSignForDirection() {
        assertEquals(-20000L, Money.parseCents("200", negative = true))
        assertEquals(20000L, Money.parseCents("200", negative = false))
    }

    @Test
    fun parse_acceptsCurrencyNoise() {
        assertEquals(120050L, Money.parseCents("¥1,200.50", negative = false))
        assertEquals(120050L, Money.parseCents(" ￥1,200.50 ", negative = false))
        assertEquals(50L, Money.parseCents("0.5", negative = false))
        assertEquals(5L, Money.parseCents(".05", negative = false))
        assertEquals(-300000L, Money.parseCents("3000", negative = true))
    }

    @Test
    fun parse_roundsToCents() {
        // 多写的小数位四舍五入到分，而不是直接截断
        assertEquals(20056L, Money.parseCents("200.555", negative = false))
        assertEquals(201L, Money.parseCents("2.005", negative = false))
    }

    @Test
    fun parse_rejectsEmptyOrJunk() {
        assertNull(Money.parseCents("", negative = true))
        assertNull(Money.parseCents("  ", negative = true))
        assertNull(Money.parseCents(".", negative = true))
        assertNull(Money.parseCents("-", negative = true))
        assertNull(Money.parseCents("abc", negative = true))
    }

    @Test
    fun parse_acceptsZero() {
        // 理财计划允许把每日额度设成 0（这天不打算花/赚），
        // 以前 0 会被判成无效输入、保存按钮一直是灰的
        assertEquals(0L, Money.parseCents("0", negative = true))
        assertEquals(0L, Money.parseCents("0.00", negative = false))
        assertEquals(-40L, Money.parseCents("0.4", negative = true))
    }

    @Test
    fun format_keepsSignAndCurrency() {
        assertEquals("-¥200", Money.format(-20000))
        assertEquals("+¥200", Money.format(20000))
        assertEquals("+¥0", Money.format(0))
    }

    @Test
    fun format_groupsThousands() {
        assertEquals("+¥3,000", Money.format(300000))
        assertEquals("-¥1,234.50", Money.format(-123450))
        assertEquals("+¥99,999", Money.format(9999900))
        assertEquals("+¥100,000", Money.format(10000000))
        // 三位数不加千分位，免得日历格里多一个没必要的逗号
        assertEquals("+¥999", Money.format(99900))
        // 窄格子用 grouped=false 省宽度
        assertEquals("-¥1234.50", Money.format(-123450, grouped = false))
    }

    @Test
    fun format_keepsTwoDecimalsForFen() {
        assertEquals("+¥19.90", Money.format(1990))
        assertEquals("+¥0.05", Money.format(5))
        assertEquals("+¥1.50", Money.format(150))
    }

    @Test
    fun compact_dropsSignAndCompressesWan() {
        assertEquals("¥200", Money.compact(-20000))
        assertEquals("¥1,200", Money.compact(120000))
        assertEquals("¥19.90", Money.compact(1990))
        assertEquals("¥0", Money.compact(0))
        // 一万以上压成「万」，去掉尾零
        assertEquals("¥1.2万", Money.compact(1_200_000))
        assertEquals("¥10万", Money.compact(10_000_000))
        assertEquals("¥99.99万", Money.compact(99_990_000))
    }

    @Test
    fun roundTrip_throughParseAndFormat() {
        listOf("200", "0.05", "1234.56", "99999.99").forEach { text ->
            val cents = Money.parseCents(text, negative = true)!!
            // 去掉负号与货币符号后，数值本身应当能原样解析回去（不多不少一分）
            val shown = Money.format(cents, grouped = false).removePrefix("-").removePrefix("¥")
            assertEquals(cents, Money.parseCents(shown, negative = true))
        }
    }
}
