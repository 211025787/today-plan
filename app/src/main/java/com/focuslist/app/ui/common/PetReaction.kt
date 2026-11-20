package com.focuslist.app.ui.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 桌宠情绪事件：番茄完成 / 中断时由前台服务发一条，桌宠界面收到后播放对应动画。
 *
 * 用 SharedFlow 而不是直接持有界面引用，保证服务与 Composable 解耦；
 * 没有界面订阅时事件会被丢弃（tryEmit），不会堆积。
 */
object PetReaction {

    /** 成功事件名 */
    const val SUCCESS = "SUCCESS"

    /** 出错 / 中断事件名 */
    const val ERROR = "ERROR"

    /** 开始计时 */
    const val START = "START"

    /** 暂停计时 */
    const val PAUSE = "PAUSE"

    /** 删除计划 */
    const val DELETE = "DELETE"

    private val mutableEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** 只读事件流 */
    val events: SharedFlow<String> = mutableEvents.asSharedFlow()

    /** 番茄完成 */
    fun success() {
        mutableEvents.tryEmit(SUCCESS)
    }

    /** 专注被中断 */
    fun error() {
        mutableEvents.tryEmit(ERROR)
    }

    /** 开始计时（计划或番茄） */
    fun start() {
        mutableEvents.tryEmit(START)
    }

    /** 暂停计时 */
    fun pause() {
        mutableEvents.tryEmit(PAUSE)
    }

    /** 删除计划 */
    fun deleted() {
        mutableEvents.tryEmit(DELETE)
    }
}
