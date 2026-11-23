package com.focuslist.app.util

/** 一天的毫秒数 */
private const val DAY_MS = 86_400_000L

/**
 * 行程时间进度：当前时间落在「出发时刻 → 结束日 24 点」之间的比例。
 *
 * 起点用行程的出发日期加上 [startMinuteOfDay]（精确到分钟），
 * 这样卡片上的进度条才是跟着真实行程走的，而不是从当天 0 点一刀切。
 *
 * @param startDate 出发日 0 点时间戳（毫秒）
 * @param endDate 结束日 0 点时间戳（毫秒）；早于出发日时按出发日当天结束处理
 * @param startMinuteOfDay 出发时刻（当天第几分钟，0-1439）
 * @param now 当前时间戳（毫秒）
 * @return 0–1 的比例；没设日期时返回 null
 */
fun tripProgress(
    startDate: Long,
    endDate: Long,
    startMinuteOfDay: Int,
    now: Long
): Float? {
    if (startDate <= 0L) return null
    val minute = startMinuteOfDay.coerceIn(0, 1439)
    val from = startDate + minute * 60_000L
    val end = (if (endDate >= startDate) endDate else startDate) + DAY_MS
    if (end <= from) return null
    return ((now - from).toDouble() / (end - from)).toFloat().coerceIn(0f, 1f)
}
