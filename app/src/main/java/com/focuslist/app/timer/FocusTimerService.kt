package com.focuslist.app.timer

import android.app.Service
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Build
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.focuslist.app.FocusListApp
import com.focuslist.app.data.local.entity.FocusRecordEntity
import com.focuslist.app.notify.Notifier
import com.focuslist.app.notify.TimerActions
import com.focuslist.app.ui.common.AlertPlayer
import com.focuslist.app.ui.common.PetReaction
import com.focuslist.app.ui.plan.PlanTimerHolder
import com.focuslist.app.util.DateUtils
import com.focuslist.app.util.PetGrowth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 番茄钟前台服务：负责倒计时状态机、阶段切换、记录落库、响铃震动与小组件联动。
 *
 * 支持动作：[ACTION_START] 开始专注、[ACTION_PAUSE] 暂停、[ACTION_RESUME] 继续、
 * [ACTION_STOP] 结束当前阶段（中断）、[ACTION_SKIP] 跳过当前休息。
 */
class FocusTimerService : Service() {

    /** 服务级协程作用域 */
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 秒级滴答任务 */
    private var tickJob: Job? = null

    /** 是否已经把系统切到勿扰（避免误恢复用户自己的勿扰状态） */
    private var dndActive = false

    /** 亮屏解锁监听：专注期间统计被打断次数 */
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val state = TimerStateHolder.current()
            if (state.phase == TimerPhase.WORK && state.running) {
                FocusInterruptionTracker.onUnlock()
            }
        }
    }

    /** 当前阶段起点时间戳（用于落库） */
    private var phaseStartAt: Long = 0L

    /** 当前番茄关联的计划 ID（完成时给计划累计时长）；null 表示未关联 */
    private var currentPlanId: Long? = null

    /** 当前番茄的自定义时长（分钟）；0 表示用设置默认值 */
    private var currentDurationMin: Int = 0

    /** 暂停时刻（wall clock 换算用）；运行中为 0 */
    private var pausedAtMs: Long = 0L

    /** 已累计的暂停秒数（从总时长里扣除） */
    private var pausedAccumSec: Long = 0L

    private val notifier by lazy { Notifier(this) }
    private val container by lazy { (application as FocusListApp).container }

    /** 今日专注摘要（通知副文本，进入计时时刷新一次） */
    private var todaySummaryText: String = ""

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // Android 12+ 要求 startForegroundService 后 5 秒内调用 startForeground，
                // 必须先同步挂一个占位前台通知，再去协程里读设置初始化状态；
                // ColorOS 等定制 ROM 对 specialUse 前台服务可能抛 SecurityException，降级后继续计时
                try {
                    startForeground(Notifier.NOTIFY_TIMER_RUNNING, notifier.buildTimerNotification("准备专注", "--:--"))
                } catch (e: Exception) {
                    // 降级：无前台通知继续运行（前台页面内计时可用）
                }
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L).takeIf { it > 0 }
                val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: ""
                // 自定义时长（分钟）：>0 时覆盖设置里的默认番茄时长
                val durationMin = intent.getIntExtra(EXTRA_DURATION_MINUTES, 0)
                // 关联计划 ID：番茄完成时给计划当日累计加时长
                val planId = intent.getLongExtra(EXTRA_PLAN_ID, 0L).takeIf { it > 0 }
                startWork(taskId, title, durationMin, planId)
            }
            TimerActions.ACTION_START_BREAK -> {
                // 从完成通知点「开始休息」：先挂占位通知，再进短休息
                try {
                    startForeground(
                        Notifier.NOTIFY_TIMER_RUNNING,
                        notifier.buildTimerNotification("准备休息", "--:--")
                    )
                } catch (_: Exception) {
                }
                val taskId = intent.getLongExtra(TimerActions.EXTRA_TASK_ID, 0L)
                val taskTitle = intent.getStringExtra(TimerActions.EXTRA_TASK_TITLE).orEmpty()
                val cycle = intent.getIntExtra(TimerActions.EXTRA_CYCLE, 0)
                serviceScope.launch {
                    val settings = container.settingsStore.settings.first()
                    startBreak(
                        TimerPhase.SHORT_BREAK,
                        settings.shortBreakMinutes,
                        settings.longBreakMinutes,
                        cycle,
                        TimerUiState(
                            taskId = taskId.takeIf { it > 0 },
                            taskTitle = taskTitle,
                            cyclePomos = cycle
                        )
                    )
                }
            }
            TimerActions.ACTION_START_NEXT -> {
                // 从完成通知点「再来一个」：沿用上一个任务与时长
                try {
                    startForeground(
                        Notifier.NOTIFY_TIMER_RUNNING,
                        notifier.buildTimerNotification("准备专注", "--:--")
                    )
                } catch (_: Exception) {
                }
                val taskId = intent.getLongExtra(TimerActions.EXTRA_TASK_ID, 0L).takeIf { it > 0 }
                val taskTitle = intent.getStringExtra(TimerActions.EXTRA_TASK_TITLE).orEmpty()
                val durationMin = intent.getIntExtra(TimerActions.EXTRA_DURATION, 0)
                val planId = intent.getLongExtra(TimerActions.EXTRA_PLAN_ID, 0L).takeIf { it > 0 }
                startWork(taskId, taskTitle, durationMin, planId)
            }
            ACTION_PAUSE -> pauseTick()
            ACTION_RESUME -> resumeTick()
            ACTION_STOP -> stopPhase(interrupted = true)
            ACTION_SKIP -> skipBreak()
        }
        return START_STICKY
    }

    /**
     * 进入专注阶段并开始倒计时。
     *
     * @param taskId 关联任务 ID；null 表示自由专注
     * @param title 任务/计划标题
     * @param durationMin 自定义时长（分钟）；<=0 时使用设置里的番茄时长
     * @param planId 关联计划 ID；番茄完成时给该计划当日累计加时长
     */
    private fun startWork(taskId: Long?, title: String, durationMin: Int = 0, planId: Long? = null) {
        // 记录本次关联计划与自定义时长，供完成时累计与后续番茄沿用
        if (planId != null) {
            currentPlanId = planId
        }
        if (durationMin > 0) {
            currentDurationMin = durationMin
        }
        serviceScope.launch {
            val settings = container.settingsStore.settings.first()
            FocusInterruptionTracker.reset()
            if (settings.dndDuringFocus) {
                enableDnd()
            }
            // 番茄总时长：绑定计划时取计划剩余（目标-已落库-未落库段），<=0 时用目标开新一轮
            val totalSec = when {
                currentPlanId != null -> {
                    val pid = currentPlanId!!
                    val plan = container.planRepository.getPlan(pid)
                    val goalSec = (plan?.dailyGoalMinutes ?: settings.focusMinutes) * 60L
                    val savedSec = container.planRepository.getTodaySeconds(pid)
                    val extraSec = PlanTimerHolder.timers.value[pid]?.sessionSec ?: 0L
                    val remain = goalSec - (savedSec + extraSec)
                    if (remain > 0) remain else goalSec
                }
                currentDurationMin > 0 -> currentDurationMin * 60L
                else -> settings.focusMinutes * 60L
            }
            phaseStartAt = System.currentTimeMillis()
            pausedAtMs = 0L
            pausedAccumSec = 0L
            TimerStateHolder.set(
                TimerUiState(
                    phase = TimerPhase.WORK,
                    remainSec = totalSec,
                    totalSec = totalSec,
                    running = true,
                    taskId = taskId,
                    taskTitle = title,
                    cyclePomos = TimerStateHolder.current().cyclePomos
                )
            )
            // 绑定计划时同步启动计划计时（番茄走 = 计划剩余减）
            currentPlanId?.let {
                PlanTimerHolder.start(it)
                PlanTimerHolder.persist(this@FocusTimerService)
            }
            refreshTodaySummary()
            // 占位通知更新为真实倒计时（带进度条与今日摘要）
            notifier.updateTimerNotification(
                "专注中",
                DateUtils.formatCountdown(totalSec),
                progressMax = totalSec.toInt(),
                progress = totalSec.toInt(),
                subText = todaySummaryText
            )
            startTick()
        }
    }

    /**
     * 计算当前阶段剩余秒数（wall clock 基准，息屏休眠不影响准确性）。
     *
     * @param current 当前计时状态
     * @return 剩余秒数
     */
    private fun remainSecOf(current: TimerUiState): Long {
        val elapsedWallSec = (System.currentTimeMillis() - phaseStartAt) / 1000L
        val pausedSec = pausedAccumSec + (if (pausedAtMs > 0) (System.currentTimeMillis() - pausedAtMs) / 1000L else 0L)
        return current.totalSec - (elapsedWallSec - pausedSec)
    }

    /**
     * 启动秒级滴答循环：按 wall clock 刷新剩余时间（息屏亮屏后自动追平）、通知与小组件。
     */
    private fun startTick() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                val current = TimerStateHolder.current()
                if (!current.running) {
                    continue
                }
                val remain = remainSecOf(current)
                if (remain <= 0) {
                    TimerStateHolder.update { it.copy(remainSec = 0) }
                    onPhaseFinished()
                    break
                }
                TimerStateHolder.update { it.copy(remainSec = remain) }
                notifyTick()
            }
        }
    }

    /**
     * 暂停倒计时（wall clock 记账：记录暂停时刻）。
     */
    private fun pauseTick() {
        if (pausedAtMs == 0L) {
            pausedAtMs = System.currentTimeMillis()
        }
        TimerStateHolder.update { it.copy(running = false) }
        notifyTick()
    }

    /**
     * 继续倒计时（wall clock 记账：把暂停段累加进扣除项）。
     */
    private fun resumeTick() {
        val current = TimerStateHolder.current()
        if (current.phase == TimerPhase.IDLE) {
            return
        }
        // 把刚结束的暂停段计入累计
        if (pausedAtMs > 0) {
            pausedAccumSec += (System.currentTimeMillis() - pausedAtMs) / 1000L
            pausedAtMs = 0L
        }
        TimerStateHolder.update { it.copy(running = true) }
        if (tickJob?.isActive != true) {
            startTick()
        }
        notifyTick()
    }

    /**
     * 当前阶段被手动结束：专注中断会落库一条未完成记录，随后回到空闲。
     *
     * @param interrupted 是否为用户主动中断
     */
    private fun stopPhase(interrupted: Boolean) {
        val current = TimerStateHolder.current()
        if (interrupted && current.phase == TimerPhase.WORK) {
            PetReaction.error()
            val elapsed = (current.totalSec - current.remainSec).toInt()
            if (elapsed > 0) {
                serviceScope.launch {
                    container.focusRepository.addRecord(
                        FocusRecordEntity(
                            taskId = current.taskId,
                            startAt = phaseStartAt,
                            endAt = System.currentTimeMillis(),
                            durationSec = elapsed,
                            phase = "WORK",
                            completed = false
                        )
                    )
                }
            }
        }
        // 中断时暂停计划计时（保留已跑段）
        currentPlanId?.let {
            PlanTimerHolder.pause(it)
            PlanTimerHolder.persist(this)
        }
        tickJob?.cancel()
        TimerStateHolder.set(TimerUiState(cyclePomos = current.cyclePomos))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * 跳过当前休息，直接回到空闲等待下一次专注。
     */
    private fun skipBreak() {
        val current = TimerStateHolder.current()
        if (current.phase == TimerPhase.SHORT_BREAK || current.phase == TimerPhase.LONG_BREAK) {
            tickJob?.cancel()
            TimerStateHolder.set(TimerUiState(cyclePomos = current.cyclePomos))
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            }
    }

    /**
     * 倒计时自然走完：落库、提醒、按设置衔接下一阶段。
     */
    private fun onPhaseFinished() {
        val finished = TimerStateHolder.current()
        val now = System.currentTimeMillis()
        serviceScope.launch {
            val settings = container.settingsStore.settings.first()

            if (finished.phase == TimerPhase.WORK) {
                // 完整番茄落库并累计到任务
                container.focusRepository.addRecord(
                    FocusRecordEntity(
                        taskId = finished.taskId,
                        startAt = phaseStartAt,
                        endAt = now,
                        durationSec = finished.totalSec.toInt(),
                        phase = "WORK",
                        completed = true
                    )
                )
                finished.taskId?.let { container.taskRepository.incPomo(it) }
                // 完成番茄给桌宠加经验：基础 10 点 + 每 5 分钟 2 点
                PetGrowth.addXp(
                    this@FocusTimerService,
                    PetGrowth.xpForPomodoro((finished.totalSec / 60).toInt())
                )
                PetReaction.success()
                // 番茄联动计划：PlanTimerHolder 已实时累加，此处暂停保留未落库段
                currentPlanId?.let {
                    PlanTimerHolder.pause(it)
                    PlanTimerHolder.persist(this@FocusTimerService)
                }
            }

            playAlarm(
                sound = settings.soundEnabled,
                vibrate = settings.vibrateEnabled,
                chime = settings.chimeType,
                soundSec = settings.alertSoundSec,
                vibrateSec = settings.alertVibrateSec,
                toneKind = settings.focusAlertToneKind,
                toneValue = settings.focusAlertToneValue,
                toneStartMs = settings.focusAlertToneStartMs.toLong(),
                toneEndMs = settings.focusAlertToneEndMs.toLong(),
                toneDurationMs = settings.focusAlertToneDurationMs.toLong()
            )

            val newCycle = if (finished.phase == TimerPhase.WORK) {
                finished.cyclePomos + 1
            } else {
                finished.cyclePomos
            }

            when (finished.phase) {
                TimerPhase.WORK -> {
                    notifier.showTimerFinished(
                        title = "番茄完成",
                        text = "休息一下，喝口水吧" + FocusInterruptionTracker.unlockCount().let {
                            if (it > 0) " · 本轮解锁 $it 次" else ""
                        },
                        primary = TimerActions.PRIMARY_BREAK,
                        taskId = finished.taskId ?: 0L,
                        taskTitle = finished.taskTitle.orEmpty(),
                        durationMin = currentDurationMin,
                        planId = currentPlanId ?: 0L,
                        cycle = newCycle
                    )
                    if (settings.autoStartBreak) {
                        startBreak(
                            TimerPhase.SHORT_BREAK,
                            settings.shortBreakMinutes,
                            settings.longBreakMinutes,
                            newCycle,
                            finished
                        )
                    } else {
                        idleWithCycle(newCycle)
                    }
                }
                TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> {
                    notifier.showTimerFinished(
                        title = "休息结束",
                        text = "开始下一个番茄吧",
                        primary = TimerActions.PRIMARY_NEXT,
                        taskId = finished.taskId ?: 0L,
                        taskTitle = finished.taskTitle.orEmpty(),
                        durationMin = currentDurationMin,
                        planId = currentPlanId ?: 0L,
                        cycle = newCycle
                    )
                    if (settings.autoStartNextPomo) {
                        startWork(finished.taskId, finished.taskTitle, currentDurationMin, currentPlanId)
                    } else {
                        idleWithCycle(newCycle)
                    }
                }
                TimerPhase.IDLE -> idleWithCycle(newCycle)
            }
        }
    }

    /**
     * 进入休息阶段。
     *
     * @param phase 休息类型
     * @param shortMin 短休息分钟数
     * @param longMin 长休息分钟数
     * @param cyclePomos 连续番茄数
     * @param prev 上一阶段状态（保留任务信息）
     */
    private fun startBreak(phase: TimerPhase, shortMin: Int, longMin: Int, cyclePomos: Int, prev: TimerUiState) {
        restoreDnd()
        val totalSec = (if (phase == TimerPhase.LONG_BREAK) longMin else shortMin) * 60L
        phaseStartAt = System.currentTimeMillis()
        pausedAtMs = 0L
        pausedAccumSec = 0L
        TimerStateHolder.set(
            TimerUiState(
                phase = phase,
                remainSec = totalSec,
                totalSec = totalSec,
                running = true,
                taskId = prev.taskId,
                taskTitle = prev.taskTitle,
                cyclePomos = cyclePomos
            )
        )
        // 进入休息：暂停计划计时（保留未落库段）
        currentPlanId?.let {
            PlanTimerHolder.pause(it)
            PlanTimerHolder.persist(this)
        }
        try {
            startForeground(
                Notifier.NOTIFY_TIMER_RUNNING,
                notifier.buildTimerNotification(
                    "休息中",
                    DateUtils.formatCountdown(totalSec),
                    progressMax = totalSec.toInt(),
                    progress = totalSec.toInt(),
                    subText = todaySummaryText
                )
            )
        } catch (e: Exception) {
            // ColorOS 兼容降级
        }
        startTick()
    }

    /**
     * 回到空闲态并保留连续番茄计数。
     *
     * @param cyclePomos 连续番茄数
     */
    private fun idleWithCycle(cyclePomos: Int) {
        restoreDnd()
        tickJob?.cancel()
        TimerStateHolder.set(TimerUiState(cyclePomos = cyclePomos))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * 每秒刷新常驻通知与计时小组件。
     */
    private fun notifyTick() {
        val state = TimerStateHolder.current()
        val phaseText = when (state.phase) {
            TimerPhase.WORK -> if (state.running) "专注中" else "已暂停"
            TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> if (state.running) "休息中" else "已暂停"
            TimerPhase.IDLE -> "准备专注"
        }
        notifier.updateTimerNotification(
            phaseText,
            DateUtils.formatCountdown(state.remainSec),
            progressMax = state.totalSec.toInt(),
            progress = state.remainSec.toInt(),
            subText = todaySummaryText
        )
    }

    /**
     * 刷新今日专注摘要，用于通知副文本。
     */
    private suspend fun refreshTodaySummary() {
        todaySummaryText = runCatching {
            val summary = container.focusRepository.summary()
            "今日 ${summary.todayMinutes} 分钟 · ${summary.todayPomos} 个番茄"
        }.getOrDefault("")
    }

    /**
     * 阶段结束后的响铃与震动提醒。
     *
     * @param sound 是否响铃
     * @param vibrate 是否震动
     * @param chime 提示音音色标识（BELL / WOOD / DROP / BOWL / SOFT）
     * @param soundSec 响铃持续秒数
     * @param vibrateSec 震动持续秒数
     */
    private fun playAlarm(
        sound: Boolean,
        vibrate: Boolean,
        chime: String,
        soundSec: Int,
        vibrateSec: Int,
        toneKind: String,
        toneValue: String,
        toneStartMs: Long,
        toneEndMs: Long,
        toneDurationMs: Long
    ) {
        AlertPlayer.play(
            context = this,
            chime = chime,
            sound = sound,
            vibrate = vibrate,
            soundSec = soundSec,
            vibrateSec = vibrateSec,
            toneKind = toneKind,
            toneValue = toneValue,
            toneStartMs = toneStartMs,
            toneEndMs = toneEndMs,
            toneDurationMs = toneDurationMs
        )
    }

    override fun onDestroy() {
        tickJob?.cancel()
        runCatching { unregisterReceiver(unlockReceiver) }
        restoreDnd()
        super.onDestroy()
    }

    /**
     * 专注开始时如果用户开启「专注勿扰」且系统已授权，就切到仅优先提醒。
     */
    private fun enableDnd() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (!manager.isNotificationPolicyAccessGranted) return
        runCatching {
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            dndActive = true
        }
    }

    /**
     * 结束专注 / 休息 / 服务销毁时恢复系统原有的勿扰状态。
     */
    private fun restoreDnd() {
        if (!dndActive) return
        runCatching {
            getSystemService(NotificationManager::class.java)
                ?.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        dndActive = false
    }

    companion object {
        /** 开始专注动作 */
        const val ACTION_START = "com.focuslist.app.action.TIMER_START"

        /** 暂停动作 */
        const val ACTION_PAUSE = "com.focuslist.app.action.TIMER_PAUSE"

        /** 继续动作 */
        const val ACTION_RESUME = "com.focuslist.app.action.TIMER_RESUME"

        /** 停止（中断）动作 */
        const val ACTION_STOP = "com.focuslist.app.action.TIMER_STOP"

        /** 跳过休息动作 */
        const val ACTION_SKIP = "com.focuslist.app.action.TIMER_SKIP"

        /** 附加字段：任务 ID */
        const val EXTRA_TASK_ID = "extra_task_id"

        /** 附加字段：任务标题 */
        const val EXTRA_TASK_TITLE = "extra_task_title"

        /** 附加字段：自定义时长（分钟），0 表示用设置默认值 */
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"

        /** 附加字段：关联计划 ID（番茄完成时累计到计划） */
        const val EXTRA_PLAN_ID = "extra_plan_id"

        /**
         * 便捷启动：以服务方式开始一个番茄。
         * ColorOS 等定制 ROM 对前台服务有额外限制，失败时降级普通服务（前台页面内计时不受影响）。
         *
         * @param context 上下文
         * @param taskId 关联任务 ID；null 表示自由专注
         * @param title 任务标题
         * @param durationMin 自定义时长（分钟）；0 表示用设置里的番茄时长
         * @param planId 关联计划 ID；番茄完成时给计划当日累计加时长
         */
        fun startPomodoro(context: Context, taskId: Long?, title: String, durationMin: Int = 0, planId: Long? = null) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TASK_ID, taskId ?: 0L)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_DURATION_MINUTES, durationMin)
                putExtra(EXTRA_PLAN_ID, planId ?: 0L)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // 降级：普通服务启动（App 在前台时可用）
                try {
                    context.startService(intent)
                } catch (e2: Exception) {
                    // 双降级也失败时静默，UI 保持空闲态
                }
            }
        }

        /**
         * 便捷控制：向服务发送控制动作。
         *
         * @param context 上下文
         * @param action 控制动作
         */
        fun sendAction(context: Context, action: String) {
            try {
                context.startService(Intent(context, FocusTimerService::class.java).setAction(action))
            } catch (e: Exception) {
                // 服务未运行时忽略
            }
        }
    }
}
