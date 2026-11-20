package com.focuslist.app.timer

/**
 * 专注期间的干扰记录：当前只统计「解锁屏幕」次数。
 *
 * 数据只放内存，进入下一个番茄时清零；不涉及任何权限或上传。
 */
object FocusInterruptionTracker {

    /** 本次番茄累计解锁次数 */
    @Volatile
    private var unlocks: Int = 0

    /** 开始新番茄时清零 */
    fun reset() {
        unlocks = 0
    }

    /** 记录一次解锁 */
    fun onUnlock() {
        unlocks++
    }

    /**
     * 本次番茄的解锁次数。
     *
     * @return 次数
     */
    fun unlockCount(): Int = unlocks
}
