package com.focuslist.app.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 计划金额的解析与展示。
 *
 * 金额一律以「分」为单位、用有符号 Long 存储：负数=支出，正数=收入，
 * 0 表示这个计划不用金额（普通按时长计的计划）。
 * 用分而不是浮点，是为了避免 0.1+0.2 这类误差一路带到统计里。
 */
object Money {

    /** 金额上限：1 亿元，够用且不会在界面上撑破布局。 */
    const val MAX_CENTS: Long = 100_000_000L * 100

    /**
     * 把用户输入的「元」文本解析成有符号的分。
     *
     * 接受 `200`、`200.5`、`-200`、`+1,200.50` 这些写法；无法解析返回 null。
     *
     * @param text 输入框里的文本
     * @param negative 是否按支出（负数）处理
     * @return 有符号的分；文本为空或非法时为 null
     */
    fun parseCents(text: String, negative: Boolean): Long? {
        val cleaned = text.trim().replace(",", "").replace("¥", "").replace("￥", "")
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "-") return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        val abs = value.abs().setScale(2, RoundingMode.HALF_UP)
        val cents = (abs * BigDecimal(100)).toLong()
        // 允许 0：理财计划可以设成「这一天不打算花/赚」，不该因为 0 就被判无效
        if (cents < 0L) return null
        return if (negative) -cents else cents
    }

    /**
     * 展示用金额：带正负号与货币符号，例如 `-¥200`、`+¥3,000`、`+¥19.90`。
     *
     * @param cents 有符号的分
     * @param grouped 整数部分是否加千分位；窄的地方（日历格）传 false 省宽度
     */
    fun format(cents: Long, grouped: Boolean = true): String {
        val sign = if (cents < 0) "-" else "+"
        val abs = kotlin.math.abs(cents)
        val yuan = abs / 100
        val fen = abs % 100
        val yuanText = if (grouped) {
            yuan.toString().reversed().chunked(3).joinToString(",").reversed()
        } else {
            yuan.toString()
        }
        val fenText = if (fen == 0L) "" else ".${fen.toString().padStart(2, '0')}"
        return "$sign¥$yuanText$fenText"
    }

    /**
     * 不带符号的紧凑金额，给统计卡这种一行只有 40dp 宽的地方用。
     *
     * 一万以上压成「万」（`¥1.2万`），其余最多保留两位小数；方向由调用方另外用
     * 「支 / 收」或正负号表达，所以这里不重复写符号。
     *
     * @param cents 金额（分），取绝对值
     */
    fun compact(cents: Long): String {
        val abs = kotlin.math.abs(cents)
        val yuan = abs / 100
        val fen = abs % 100
        if (yuan >= 10_000L) {
            // 一万以上按「万」计，最多两位小数再去掉尾零：12000 → 1.2万、100000 → 10万
            val wan = BigDecimal(yuan).divide(BigDecimal(10_000), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()
            return "¥${wan}万"
        }
        val yuanText = if (yuan >= 1_000L) {
            yuan.toString().reversed().chunked(3).joinToString(",").reversed()
        } else {
            yuan.toString()
        }
        return if (fen == 0L) "¥$yuanText" else "¥$yuanText.${fen.toString().padStart(2, '0')}"
    }
}
