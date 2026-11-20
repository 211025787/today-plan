package com.focuslist.app.ui.common

import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 桌宠拖动位移的共享状态。
 *
 * 桌宠已经独立于 Dock 渲染，但 Dock 需要根据桌宠离原位多远来决定是否往中间靠，
 * 因此用一个轻量 StateFlow 把位移从桌宠传给 Dock。
 */
object PetDragState {

    private val mutableOffset = MutableStateFlow(Offset.Zero)

    /** 只读位移（px，相对右下角原位） */
    val offset: StateFlow<Offset> = mutableOffset.asStateFlow()

    /**
     * 更新位移。
     *
     * @param value 新位移
     */
    fun update(value: Offset) {
        mutableOffset.value = value
    }
}
