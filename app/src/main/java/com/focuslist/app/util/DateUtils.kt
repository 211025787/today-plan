package com.focuslist.app.util

import java.util.Calendar
import java.util.TimeZone

/**
 * 日期时间工具：统一处理"当天 0 点"等边界换算，避免各模块各自实现导致偏差。
 */
object DateUtils {

    /**
     * 计算指定时间戳所在天的 0 点时间戳。
     *
     * @param timeMillis 任意时间戳（毫秒）
     * @return 当天 00:00:00.000 的时间戳
     */
    fun startOfDay(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * 本地某天的 0 点 → 同一个「日历日」在 UTC 下的 0 点。
     *
     * Material3 的 DatePicker 内部按 **UTC 日历日** 取选中项：直接塞本地 0 点
     * （东八区 12 月 3 日 00:00 = UTC 12 月 2 日 16:00）会被显示成 12 月 2 日，
     * 点确定又把前一天的毫秒还回来——记账就记到昨天去了。跨时区往返都走这对函数。
     *
     * @param localMidnight 本地某天的 0 点（[startOfDay] 的结果）
     * @return 同一日历日在 UTC 下 0 点的时间戳
     */
    fun localDayToUtcDay(localMidnight: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = localMidnight }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /**
     * [localDayToUtcDay] 的反向换算：UTC 某个日历日的 0 点 → 本地那一天的 0 点。
     *
     * @param utcMillis DatePicker 返回的 UTC 0 点时间戳
     * @return 对应本地日期的 0 点时间戳
     */
    fun utcDayToLocalDay(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /**
     * 计算指定时间戳所在天的最后一刻（23:59:59.999）。
     *
     * @param timeMillis 任意时间戳（毫秒）
     * @return 当天结束时间戳
     */
    fun endOfDay(timeMillis: Long): Long {
        return startOfDay(timeMillis) + DAY_MILLIS - 1
    }

    /**
     * 计算指定时间戳是从当天 0 点起的第几分钟。
     *
     * 供「现在」建议判断早晚（如 22:30 之后建议收工）使用，
     * 只取时与分，秒与毫秒直接丢弃。
     *
     * @param timeMillis 任意时间戳（毫秒）
     * @return 0..1439 的分钟数
     */
    fun minuteOfDay(timeMillis: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeMillis
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * 计算本周周一 0 点时间戳。
     *
     * @param timeMillis 任意时间戳（毫秒）
     * @return 本周第一天 0 点时间戳
     */
    fun startOfWeek(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfDay(timeMillis)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offset = if (dow == Calendar.SUNDAY) {
            -6
        } else {
            Calendar.MONDAY - dow
        }
        cal.add(Calendar.DAY_OF_YEAR, offset)
        return cal.timeInMillis
    }

    /**
     * 计算本月 1 号 0 点时间戳。
     *
     * @param timeMillis 任意时间戳（毫秒）
     * @return 本月第一天 0 点时间戳
     */
    fun startOfMonth(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfDay(timeMillis)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    /**
     * 将秒数格式化为 "MM:SS" 倒计时文案；负值显示为 "-MM:SS"（超时计时）。
     *
     * @param totalSec 剩余秒数，可为负（超出目标后继续计时）
     * @return 格式化字符串，例如 "25:00" 或 "-03:20"
     */
    fun formatCountdown(totalSec: Long): String {
        if (totalSec < 0) {
            val sec = -totalSec
            val m = sec / 60
            val s = sec % 60
            return "-%02d:%02d".format(m, s)
        }
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    /**
     * 日期加减天数（按日历天计算，避免直接加减毫秒受时区/夏令时影响）。
     *
     * @param dayStart 某天 0 点时间戳
     * @param days 偏移天数，可为负
     * @return 偏移后当天 0 点时间戳
     */
    fun addDays(dayStart: Long, days: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dayStart
        cal.add(Calendar.DAY_OF_YEAR, days)
        return cal.timeInMillis
    }

    /** 一天的毫秒数 */
    const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000
}