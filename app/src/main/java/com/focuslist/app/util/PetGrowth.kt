package com.focuslist.app.util

import android.content.Context
import android.content.SharedPreferences

/**
 * 桌宠成长：完成番茄积累经验，用来给桌宠升级。
 *
 * 数据只存在本机 SharedPreferences，不联网；每 100 经验升一级，等级会影响点击时
 * 桌宠报出的台词（等级越高越"老练"）。
 */
object PetGrowth {

    /** 每级所需经验 */
    const val XP_PER_LEVEL = 100

    /** 偏好文件名 */
    private const val PREFS = "pet_progress"

    /** 经验键 */
    private const val KEY_XP = "xp"

    /**
     * 桌宠当前状态。
     *
     * @property level 等级，从 1 开始
     * @property xp 总经验
     * @property progress 当前等级内经验（0-99）
     */
    data class State(val level: Int, val xp: Int, val progress: Int)

    /**
     * 读取当前成长状态。
     *
     * @param context 上下文
     * @return 状态
     */
    fun state(context: Context): State {
        val xp = prefs(context).getInt(KEY_XP, 0).coerceAtLeast(0)
        return State(level = xp / XP_PER_LEVEL + 1, xp = xp, progress = xp % XP_PER_LEVEL)
    }

    /**
     * 增加经验并返回是否升级。
     *
     * @param context 上下文
     * @param amount 经验值（完成一个番茄默认由调用方按 10 + 时长加成传入）
     * @return 升级后的新等级；未升级返回 0
     */
    fun addXp(context: Context, amount: Int): Int {
        if (amount <= 0) return 0
        val store = prefs(context)
        val before = store.getInt(KEY_XP, 0).coerceAtLeast(0)
        val after = before + amount
        store.edit().putInt(KEY_XP, after).apply()
        val oldLevel = before / XP_PER_LEVEL + 1
        val newLevel = after / XP_PER_LEVEL + 1
        return if (newLevel > oldLevel) newLevel else 0
    }

    /**
     * 计算一个番茄应得的经验。
     *
     * @param durationMinutes 本轮番茄分钟数
     * @return 经验值
     */
    fun xpForPomodoro(durationMinutes: Int): Int {
        return 10 + (durationMinutes.coerceAtLeast(1) / 5) * 2
    }

    /**
     * 取偏好存储。
     *
     * @param context 上下文
     * @return SharedPreferences
     */
    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
