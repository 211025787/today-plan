package com.focuslist.app.util

import kotlin.math.roundToInt

/**
 * 一句话加地点解析出的一站。
 *
 * @property name 清洗后的地点名（还没做校验，可能是「西湖」这种内置库里没有的地方）
 * @property stayMinutes 停留分钟数；0 表示没写时长，按「路过」处理
 * @property place 在内置目的地库里认出来的地点；null 表示没认出来
 */
data class QuickStopDraft(
    val name: String,
    val stayMinutes: Int = 0,
    val place: TravelPlace? = null
) {

    /** 是否在内置库里认出了这个地点 */
    val resolved: Boolean get() = place != null
}

/**
 * 「一句话加地点」的本地解析器。
 *
 * 和一句话建计划一样，不联网、不猜拼音：把一句中文拆成
 * 「去哪」+「待多久」，拆分规则全部写成常量，好读也好改。
 *
 * 支持的写法：
 * - 单站：`西湖玩 2 小时`、`去成都住 2 天`、`鼓浪屿半天`、`乌镇 1.5h`
 * - 多站：`西湖 3 小时，然后去乌镇住 1 天`、`成都 2 天 → 丽江 3 天`
 * - 时长单位：天 / 日 / d、小时 / 钟头 / h、分钟 / 分 / m，也能写「两个半小时」
 *
 * 解析不出地名时不会丢弃，仍返回一条 [QuickStopDraft]，交给上层提示去地图点选。
 */
object QuickStopParser {

    /** 中文数字（一句话输入里几乎不会超过十） */
    private val CN_DIGITS = mapOf(
        '一' to 1.0, '两' to 2.0, '二' to 2.0, '三' to 3.0, '四' to 4.0, '五' to 5.0,
        '六' to 6.0, '七' to 7.0, '八' to 8.0, '九' to 9.0, '十' to 10.0
    )

    /** 站与站之间的分隔：标点、箭头，或者「然后 / 再去」这类连接词 */
    private val SEPARATOR = Regex("""[，,、；;\n]|->|→|然后|接着|之后再?|再去|随后""")

    /** 一个时长片段：[数字][个][半][单位]；数字可以是阿拉伯数字，也可以是中文数字 */
    private val DURATION = Regex(
        """((?:\d+(?:\.\d+)?)|[一二两三四五六七八九十])\s*(?:个)?\s*(半)?\s*(天|日|d|D|小时|钟头|h|H|分钟|分|min|m|M)"""
    )

    /** 只有「半天 / 半个天」这种不带数字的写法 */
    private val HALF_ONLY = Regex("""半\s*(?:个)?\s*(天|日)""")

    /** 天数换算 */
    private const val MINUTES_PER_DAY = 24 * 60

    /** 「半天」的口径与站点时长预设保持一致：720 分钟 */
    private const val HALF_DAY_MINUTES = 720

    /** 句首常见动词，会把它们从句子里剥掉 */
    private val LEADING_WORDS = listOf(
        "出发去", "前往", "去往", "再到", "再去", "然后去", "接着去",
        "去", "到", "逛", "游", "玩", "爬", "住", "待", "停在", "停留", "在", "从"
    )

    /** 句尾常见动词（「乌镇住」「西湖玩」这种把动作写在名字后面的） */
    private val TRAILING_WORDS = listOf(
        "玩一会儿", "逛一逛", "走一走", "住一晚", "呆一会儿", "待一会儿",
        "逛逛", "看看", "停留", "休息", "打卡", "吃饭", "玩", "住", "待", "游", "逛", "呆"
    )

    /** 句首的日期 / 时段词，对「加哪一站」没意义 */
    private val TIME_WORDS = listOf(
        "大后天", "今天", "明天", "后天", "今晚", "明早", "明晚",
        "早上", "上午", "中午", "下午", "傍晚", "晚上", "夜里", "当天"
    )

    /** 句首的「第 N 天」 */
    private val DAY_INDEX = Regex("""第\s*\d+\s*[天日]""")

    /** 句子两端要去掉的标点与空白 */
    private val TRIM_CHARS = charArrayOf(
        ' ', '\u3000', '，', ',', '、', '。', '.', '！', '!', '？', '?', '；', ';',
        '：', ':', '～', '~', '、', '「', '」', '“', '”', '(', ')', '（', '）'
    )

    /**
     * 解析一句话，得到若干站。
     *
     * @param input 用户输入
     * @return 站点列表；输入为空时返回空列表
     */
    fun parse(input: String): List<QuickStopDraft> {
        return input.split(SEPARATOR)
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { segment -> parseSegment(segment) }
            .toList()
    }

    /**
     * 解析单个片段。
     *
     * @param segment 一段话，如「西湖玩 2 小时」
     * @return 解析结果；整段都是「然后」这类连接词时返回 null
     */
    private fun parseSegment(segment: String): QuickStopDraft? {
        var rest = segment
        var minutes = 0.0
        // 先把所有时长片段抠出来累加，剩下的才是地名
        DURATION.findAll(segment).forEach { match ->
            val amount = match.groupValues[1].toDoubleOrNull()
                ?: CN_DIGITS[match.groupValues[1].first()]
                ?: 1.0
            val half = match.groupValues[2].isNotEmpty()
            val unit = match.groupValues[3]
            val base = when {
                unit == "天" || unit == "日" || unit == "d" || unit == "D" -> amount * MINUTES_PER_DAY
                unit == "小时" || unit == "钟头" || unit == "h" || unit == "H" -> amount * 60
                else -> amount
            }
            minutes += base + if (half) unitMinutesOfHalf(unit) else 0.0
        }
        if (minutes == 0.0) {
            // 「半天」没有数字，单独认一次
            if (HALF_ONLY.containsMatchIn(segment)) minutes = HALF_DAY_MINUTES.toDouble()
        }
        rest = rest.replace(DURATION, " ").replace(HALF_ONLY, " ")

        val name = cleanName(rest)
        if (name.isEmpty()) return null
        return QuickStopDraft(
            name = name,
            stayMinutes = minutes.roundToInt().coerceAtLeast(0),
            place = resolve(name)
        )
    }

    /**
     * 「两个小时半」里的那个「半」值多少分钟。
     *
     * @param unit 单位
     * @return 分钟数
     */
    private fun unitMinutesOfHalf(unit: String): Double = when (unit) {
        "天", "日", "d", "D" -> HALF_DAY_MINUTES / 2.0
        "小时", "钟头", "h", "H" -> 30.0
        else -> 0.0
    }

    /**
     * 把动词、时间词、标点剥干净，留下地点名。
     *
     * @param raw 去掉时长之后的剩余文字
     * @return 地点名；剥完为空返回空串
     */
    private fun cleanName(raw: String): String {
        var text = raw.replace(DAY_INDEX, " ").trim(*TRIM_CHARS)
        var changed = true
        var guard = 0
        while (changed && guard < 8) {
            changed = false
            guard += 1
            (TIME_WORDS + LEADING_WORDS).forEach { word ->
                if (text.length > word.length && text.startsWith(word)) {
                    text = text.removePrefix(word).trim(*TRIM_CHARS)
                    changed = true
                }
            }
            TRAILING_WORDS.forEach { word ->
                if (text.length > word.length && text.endsWith(word)) {
                    text = text.removeSuffix(word).trim(*TRIM_CHARS)
                    changed = true
                }
            }
        }
        // 「杭州 西湖」这种用空格隔开的，只留最长的那段，别的当修饰
        return text.split(' ')
            .map { it.trim(*TRIM_CHARS) }
            .filter { it.isNotEmpty() }
            .maxByOrNull { it.length }
            .orEmpty()
    }

    /**
     * 在内置目的地库里认领这个名字。
     *
     * 只在「名字确实包含这段话」时才算认出，避免按省份乱配一个城市
     * （比如输入「西湖」，不该给出「杭州」）。
     *
     * @param name 地点名
     * @return 认出的地点；没认出返回 null
     */
    private fun resolve(name: String): TravelPlace? {
        val query = name.trim()
        if (query.length < 1) return null
        val hit = TravelPlaces.search(query, 8).firstOrNull() ?: return null
        val plain = query.removeSuffix("市").removeSuffix("县").removeSuffix("区")
        val matched = hit.name.contains(plain, ignoreCase = true) ||
            plain.contains(hit.name, ignoreCase = true) ||
            hit.alias.split('|').any { it.isNotBlank() && it == plain }
        return if (matched) hit else null
    }
}
