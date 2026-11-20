package com.focuslist.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.focuslist.app.data.backup.BackupAchievements
import com.focuslist.app.data.backup.BackupSettings
import com.focuslist.app.data.backup.toTimerSettings
import com.focuslist.app.util.Achievements
import com.focuslist.app.util.Goal
import com.focuslist.app.util.PlanLead
import com.focuslist.app.util.PlanTemplate
import com.focuslist.app.util.PlanTemplates
import com.focuslist.app.util.RingtoneClip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "focus_settings")

/** 计划提醒铃声来源：内置音色 */
const val PLAN_TONE_CHIME = "CHIME"

/** 计划提醒铃声来源：本地音频文件（在线热歌下载后的缓存，或系统铃声复制到应用目录） */
const val PLAN_TONE_FILE = "FILE"

/** 计划提醒铃声来源：系统铃声 URI */
const val PLAN_TONE_SYSTEM = "SYSTEM"

/** 合法的铃声来源取值 */
private val PLAN_TONE_KINDS = setOf(PLAN_TONE_CHIME, PLAN_TONE_FILE, PLAN_TONE_SYSTEM)

/**
 * 计时器与用户偏好设置，全部由 DataStore 离线持久化。
 *
 * @property focusMinutes 单个番茄专注时长（分钟），取值 5-120，默认 25
 * @property shortBreakMinutes 短休息时长（分钟），取值 1-30，默认 5
 * @property longBreakMinutes 长休息时长（分钟），取值 5-60，默认 15
 * @property longBreakInterval 每完成多少个番茄进入一次长休息，取值 2-8，默认 4
 * @property autoStartBreak 番茄结束后是否自动开始休息
 * @property autoStartNextPomo 休息结束后是否自动开始下一个番茄
 * @property soundEnabled 计时结束是否响铃
 * @property vibrateEnabled 计时结束是否震动
 * @property chimeType 计时结束提示音音色：BELL 清脆铃 / WOOD 木鱼 / DROP 水滴 / BOWL 颂钵 / SOFT 柔音
 * @property alertSoundSec 提醒响铃持续秒数，取值 1-20
 * @property alertVibrateSec 提醒震动持续秒数，取值 1-20
 * @property capsuleEnabled 是否在后台上方显示悬浮计时胶囊
 * @property capsuleColorHex 胶囊背景色，格式 "#RRGGBB"
 * @property capsuleAlpha 胶囊不透明度百分比，取值 10-100
 * @property capsuleWidthDp 胶囊宽度（dp），0 表示自适应内容，取值范围 0-300
 * @property capsuleRowHeightDp 胶囊单行高度（dp），0 表示自适应，取值范围 0-56
 * @property capsuleTextColorHex 胶囊文字颜色，格式 "#RRGGBB"
 * @property capsuleTextAlpha 文字不透明度百分比，取值 10-100
 * @property capsuleProgressColorHex 进度条颜色，格式 "#RRGGBB"
 * @property capsuleProgressAlpha 进度条不透明度百分比，取值 10-100
 * @property capsuleX 胶囊拖动后的 X 坐标（px）；-1 表示默认顶部居中
 * @property capsuleY 胶囊拖动后的 Y 坐标（px）；-1 表示默认顶部居中
 * @property capsulePet 胶囊右侧是否显示小桌宠
 * @property dndDuringFocus 专注时自动进入勿扰（需要系统勿扰权限）
 * @property focusAlertToneKind 番茄结束铃声来源：CHIME 内置音色 / FILE 本地音频 / SYSTEM 系统铃声
 * @property focusAlertToneValue 番茄结束铃声取值
 * @property focusAlertToneName 番茄结束铃声显示名
 * @property focusAlertToneStartMs 番茄结束铃声片段起点
 * @property focusAlertToneEndMs 番茄结束铃声片段终点，0 表示到结尾
 * @property focusAlertToneDurationMs 番茄结束铃声总时长
 * @property strictMode 严格模式：开启后计时期间离开页面视为放弃
 * @property themeMode 主题模式：SYSTEM 跟随系统、LIGHT 浅色、DARK 深色
 * @property themeColor 主题色，格式 "#RRGGBB"，默认滴答蓝 #4772FA
 * @property whiteNoiseType 专注时白噪音类型：NONE 关闭、WHITE 白噪声、BROWN 棕噪声
 * @property planReachGoalSound 计划倒计时到达目标时是否响铃
 * @property planReachGoalVibrate 计划倒计时到达目标时是否震动
 * @property planReachGoalLeadMinutes 计划还差多少分钟时提前提醒，0 表示关闭，取值 0-60，默认 5
 * @property planAlertToneKind 计划提醒铃声来源：CHIME 内置音色 / FILE 本地音频 / SYSTEM 系统铃声
 * @property planAlertToneValue 铃声取值：内置音色标识、本地音频绝对路径或系统铃声 URI
 * @property planAlertToneName 铃声显示名（用于设置页与通知摘要）
 * @property planAlertToneStartMs 铃声片段起点（毫秒）
 * @property planAlertToneEndMs 铃声片段终点（毫秒），0 表示到音频结尾
 * @property planAlertToneDurationMs 音频总时长（毫秒），0 表示未知
 * @property planAlertLoop 是否循环播放铃声
 * @property planAlertDurationSec 循环播放总时长（秒），0 配合 [planAlertLoop] 关闭表示只播一遍
 * @property dailyGoalMinutes 每日专注目标（分钟），取值 5-480 且为 5 的倍数，默认 30
 */
data class TimerSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val longBreakInterval: Int = 4,
    val autoStartBreak: Boolean = true,
    val autoStartNextPomo: Boolean = false,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val chimeType: String = "BELL",
    val alertSoundSec: Int = 4,
    val alertVibrateSec: Int = 3,
    val capsuleEnabled: Boolean = false,
    val capsuleColorHex: String = "#FCFDFF",
    val capsuleAlpha: Int = 65,
    val capsuleWidthDp: Int = 196,
    val capsuleRowHeightDp: Int = 34,
    val capsuleTextColorHex: String = "#1B1B2F",
    val capsuleTextAlpha: Int = 100,
    val capsuleProgressColorHex: String = "#4772FA",
    val capsuleProgressAlpha: Int = 100,
    val capsuleX: Int = -1,
    val capsuleY: Int = -1,
    val capsulePet: Boolean = true,
    val dndDuringFocus: Boolean = false,
    val focusAlertToneKind: String = PLAN_TONE_CHIME,
    val focusAlertToneValue: String = "",
    val focusAlertToneName: String = "",
    val focusAlertToneStartMs: Int = 0,
    val focusAlertToneEndMs: Int = 0,
    val focusAlertToneDurationMs: Int = 0,
    val strictMode: Boolean = false,
    val themeMode: String = "SYSTEM",
    val themeColor: String = "#4772FA",
    val whiteNoiseType: String = "NONE",
    val planReachGoalSound: Boolean = true,
    val planReachGoalVibrate: Boolean = true,
    val planReachGoalLeadMinutes: Int = PlanLead.DEFAULT_MINUTES,
    val planAlertToneKind: String = PLAN_TONE_CHIME,
    val planAlertToneValue: String = "",
    val planAlertToneName: String = "",
    val planAlertToneStartMs: Int = 0,
    val planAlertToneEndMs: Int = 0,
    val planAlertToneDurationMs: Int = 0,
    val planAlertLoop: Boolean = false,
    val planAlertDurationSec: Int = 0,
    val dailyGoalMinutes: Int = 30
)

/**
 * 设置读写仓库：封装 DataStore 的 key 与序列化细节。
 *
 * @property context 应用上下文
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        /** 番茄时长 key */
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")

        /** 短休息时长 key */
        val SHORT_BREAK = intPreferencesKey("short_break_minutes")

        /** 长休息时长 key */
        val LONG_BREAK = intPreferencesKey("long_break_minutes")

        /** 长休息间隔 key */
        val LONG_INTERVAL = intPreferencesKey("long_break_interval")

        /** 自动开始休息 key */
        val AUTO_BREAK = booleanPreferencesKey("auto_start_break")

        /** 自动开始下一番茄 key */
        val AUTO_POMO = booleanPreferencesKey("auto_start_next_pomo")

        /** 响铃开关 key */
        val SOUND = booleanPreferencesKey("sound_enabled")

        /** 震动开关 key */
        val VIBRATE = booleanPreferencesKey("vibrate_enabled")

        /** 提示音音色 key */
        val CHIME = stringPreferencesKey("chime_type")

        /** 响铃持续秒数 key */
        val ALERT_SOUND_SEC = intPreferencesKey("alert_sound_sec")

        /** 震动持续秒数 key */
        val ALERT_VIBRATE_SEC = intPreferencesKey("alert_vibrate_sec")

        /** 悬浮计时胶囊开关 key */
        val CAPSULE = booleanPreferencesKey("capsule_enabled")

        /** 胶囊背景色 key */
        val CAPSULE_COLOR = stringPreferencesKey("capsule_color")

        /** 胶囊不透明度 key */
        val CAPSULE_ALPHA = intPreferencesKey("capsule_alpha")

        /** 胶囊宽度 key */
        val CAPSULE_WIDTH = intPreferencesKey("capsule_width_dp")

        /** 胶囊单行高度 key */
        val CAPSULE_ROW_HEIGHT = intPreferencesKey("capsule_row_height_dp")

        /** 胶囊文字颜色 key */
        val CAPSULE_TEXT_COLOR = stringPreferencesKey("capsule_text_color")

        /** 胶囊文字不透明度 key */
        val CAPSULE_TEXT_ALPHA = intPreferencesKey("capsule_text_alpha")

        /** 胶囊进度条颜色 key */
        val CAPSULE_PROGRESS_COLOR = stringPreferencesKey("capsule_progress_color")

        /** 胶囊进度条不透明度 key */
        val CAPSULE_PROGRESS_ALPHA = intPreferencesKey("capsule_progress_alpha")

        /** 胶囊位置 X key */
        val CAPSULE_X = intPreferencesKey("capsule_x")

        /** 胶囊位置 Y key */
        val CAPSULE_Y = intPreferencesKey("capsule_y")

        /** 胶囊小桌宠开关 key */
        val CAPSULE_PET = booleanPreferencesKey("capsule_pet")

        /** 严格模式 key */
        val STRICT = booleanPreferencesKey("strict_mode")

        /** 主题模式 key */
        val THEME = stringPreferencesKey("theme_mode")

        /** 主题色 key */
        val THEME_COLOR = stringPreferencesKey("theme_color")

        /** 白噪音类型 key */
        val WHITE_NOISE = stringPreferencesKey("white_noise_type")

        /** 计划到目标响铃 key */
        val PLAN_REACH_SOUND = booleanPreferencesKey("plan_reach_goal_sound")

        /** 计划到目标震动 key */
        val PLAN_REACH_VIBRATE = booleanPreferencesKey("plan_reach_goal_vibrate")

        /** 计划提前提醒分钟 key */
        val PLAN_LEAD_MINUTES = intPreferencesKey("plan_reach_goal_lead_minutes")

        /** 计划提醒铃声来源 key */
        val PLAN_TONE_KIND = stringPreferencesKey("plan_alert_tone_kind")

        /** 计划提醒铃声取值 key */
        val PLAN_TONE_VALUE = stringPreferencesKey("plan_alert_tone_value")

        /** 计划提醒铃声显示名 key */
        val PLAN_TONE_NAME = stringPreferencesKey("plan_alert_tone_name")

        /** 铃声片段起点 key */
        val PLAN_TONE_START = intPreferencesKey("plan_alert_tone_start_ms")

        /** 铃声片段终点 key */
        val PLAN_TONE_END = intPreferencesKey("plan_alert_tone_end_ms")

        /** 铃声总时长 key */
        val PLAN_TONE_DURATION = intPreferencesKey("plan_alert_tone_duration_ms")

        /** 铃声循环开关 key */
        val PLAN_TONE_LOOP = booleanPreferencesKey("plan_alert_loop")

        /** 循环播放时长 key */
        val PLAN_TONE_LOOP_SEC = intPreferencesKey("plan_alert_loop_sec")

        /** 已忽略的计划教练建议（planId:weekStart;…） */
        val COACH_DISMISSED = stringPreferencesKey("plan_coach_dismissed")

        /** 专注时自动勿扰 key */
        val DND_FOCUS = booleanPreferencesKey("dnd_during_focus")

        /** 番茄结束铃声来源 key */
        val FOCUS_TONE_KIND = stringPreferencesKey("focus_alert_tone_kind")

        /** 番茄结束铃声取值 key */
        val FOCUS_TONE_VALUE = stringPreferencesKey("focus_alert_tone_value")

        /** 番茄结束铃声显示名 key */
        val FOCUS_TONE_NAME = stringPreferencesKey("focus_alert_tone_name")

        /** 番茄结束铃声片段起点 key */
        val FOCUS_TONE_START = intPreferencesKey("focus_alert_tone_start_ms")

        /** 番茄结束铃声片段终点 key */
        val FOCUS_TONE_END = intPreferencesKey("focus_alert_tone_end_ms")

        /** 番茄结束铃声总时长 key */
        val FOCUS_TONE_DURATION = intPreferencesKey("focus_alert_tone_duration_ms")

        /** 每日专注目标 key */
        val DAILY_GOAL = intPreferencesKey("daily_goal_minutes")

        /** 计划模板（JSON）key */
        val PLAN_TEMPLATES = stringPreferencesKey("plan_templates")

        /** 上次成功导出备份的时间戳（毫秒），0 表示从未备份 */
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")

        /** 成就解锁记录（JSON：`成就 id -> 解锁时刻`） */
        val ACHIEVEMENTS = stringPreferencesKey("achievements")
    }

    /** 成就解锁记录：`成就 id -> 解锁时刻` */
    val achievements: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        Achievements.decode(prefs[Keys.ACHIEVEMENTS] ?: "")
    }

    /** 上次成功导出备份的时间戳；从未备份时为 0 */
    val lastBackupAt: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_BACKUP_AT] ?: 0L
    }

    /** 计划模板流：已按「用得最多」排好序 */
    val planTemplates: Flow<List<PlanTemplate>> = context.dataStore.data.map { prefs ->
        PlanTemplates.sorted(PlanTemplates.decode(prefs[Keys.PLAN_TEMPLATES] ?: ""))
    }

    /** 设置流：任何字段变更都会发射最新完整快照 */
    val settings: Flow<TimerSettings> = context.dataStore.data.map { prefs ->
        TimerSettings(
            focusMinutes = prefs[Keys.FOCUS_MINUTES] ?: 25,
            shortBreakMinutes = prefs[Keys.SHORT_BREAK] ?: 5,
            longBreakMinutes = prefs[Keys.LONG_BREAK] ?: 15,
            longBreakInterval = prefs[Keys.LONG_INTERVAL] ?: 4,
            autoStartBreak = prefs[Keys.AUTO_BREAK] ?: true,
            autoStartNextPomo = prefs[Keys.AUTO_POMO] ?: false,
            soundEnabled = prefs[Keys.SOUND] ?: true,
            vibrateEnabled = prefs[Keys.VIBRATE] ?: true,
            chimeType = prefs[Keys.CHIME] ?: "BELL",
            alertSoundSec = prefs[Keys.ALERT_SOUND_SEC] ?: 4,
            alertVibrateSec = prefs[Keys.ALERT_VIBRATE_SEC] ?: 3,
            capsuleEnabled = prefs[Keys.CAPSULE] ?: false,
            capsuleColorHex = prefs[Keys.CAPSULE_COLOR] ?: "#FCFDFF",
            capsuleAlpha = prefs[Keys.CAPSULE_ALPHA] ?: 65,
            capsuleWidthDp = prefs[Keys.CAPSULE_WIDTH] ?: 196,
            capsuleRowHeightDp = prefs[Keys.CAPSULE_ROW_HEIGHT] ?: 34,
            capsuleTextColorHex = prefs[Keys.CAPSULE_TEXT_COLOR] ?: "#1B1B2F",
            capsuleTextAlpha = prefs[Keys.CAPSULE_TEXT_ALPHA] ?: 100,
            capsuleProgressColorHex = prefs[Keys.CAPSULE_PROGRESS_COLOR] ?: "#4772FA",
            capsuleProgressAlpha = prefs[Keys.CAPSULE_PROGRESS_ALPHA] ?: 100,
            capsuleX = prefs[Keys.CAPSULE_X] ?: -1,
            capsuleY = prefs[Keys.CAPSULE_Y] ?: -1,
            capsulePet = prefs[Keys.CAPSULE_PET] ?: true,
            dndDuringFocus = prefs[Keys.DND_FOCUS] ?: false,
            focusAlertToneKind = prefs[Keys.FOCUS_TONE_KIND]?.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME,
            focusAlertToneValue = prefs[Keys.FOCUS_TONE_VALUE] ?: "",
            focusAlertToneName = prefs[Keys.FOCUS_TONE_NAME] ?: "",
            focusAlertToneStartMs = (prefs[Keys.FOCUS_TONE_START] ?: 0).coerceAtLeast(0),
            focusAlertToneEndMs = (prefs[Keys.FOCUS_TONE_END] ?: 0).coerceAtLeast(0),
            focusAlertToneDurationMs = (prefs[Keys.FOCUS_TONE_DURATION] ?: 0).coerceAtLeast(0),
            strictMode = prefs[Keys.STRICT] ?: false,
            themeMode = prefs[Keys.THEME] ?: "SYSTEM",
            themeColor = prefs[Keys.THEME_COLOR] ?: "#4772FA",
            whiteNoiseType = prefs[Keys.WHITE_NOISE] ?: "NONE",
            planReachGoalSound = prefs[Keys.PLAN_REACH_SOUND] ?: true,
            planReachGoalVibrate = prefs[Keys.PLAN_REACH_VIBRATE] ?: true,
            planReachGoalLeadMinutes = PlanLead.coerce(
                prefs[Keys.PLAN_LEAD_MINUTES] ?: PlanLead.DEFAULT_MINUTES
            ),
            planAlertToneKind = prefs[Keys.PLAN_TONE_KIND]?.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME,
            planAlertToneValue = prefs[Keys.PLAN_TONE_VALUE] ?: "",
            planAlertToneName = prefs[Keys.PLAN_TONE_NAME] ?: "",
            planAlertToneStartMs = (prefs[Keys.PLAN_TONE_START] ?: 0).coerceAtLeast(0),
            planAlertToneEndMs = (prefs[Keys.PLAN_TONE_END] ?: 0).coerceAtLeast(0),
            planAlertToneDurationMs = (prefs[Keys.PLAN_TONE_DURATION] ?: 0).coerceAtLeast(0),
            planAlertLoop = prefs[Keys.PLAN_TONE_LOOP] ?: false,
            planAlertDurationSec = RingtoneClip.clampDurationSec(prefs[Keys.PLAN_TONE_LOOP_SEC] ?: 0),
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL] ?: 30
        )
    }

    /**
     * 更新计时相关参数。
     *
     * @param focus 番茄时长（分钟）
     * @param shortBreak 短休息时长（分钟）
     * @param longBreak 长休息时长（分钟）
     * @param interval 长休息间隔（个）
     */
    suspend fun updateDurations(focus: Int, shortBreak: Int, longBreak: Int, interval: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = focus.coerceIn(5, 120)
            prefs[Keys.SHORT_BREAK] = shortBreak.coerceIn(1, 30)
            prefs[Keys.LONG_BREAK] = longBreak.coerceIn(5, 60)
            prefs[Keys.LONG_INTERVAL] = interval.coerceIn(2, 8)
        }
    }

    /**
     * 更新开关类偏好。
     *
     * @param autoBreak 是否自动开始休息
     * @param autoPomo 是否自动开始下一番茄
     * @param sound 是否响铃
     * @param vibrate 是否震动
     * @param strict 是否严格模式
     */
    suspend fun updateSwitches(autoBreak: Boolean, autoPomo: Boolean, sound: Boolean, vibrate: Boolean, strict: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_BREAK] = autoBreak
            prefs[Keys.AUTO_POMO] = autoPomo
            prefs[Keys.SOUND] = sound
            prefs[Keys.VIBRATE] = vibrate
            prefs[Keys.STRICT] = strict
        }
    }

    /**
     * 更新计时结束提示音音色。
     *
     * @param type 音色标识：BELL / WOOD / DROP / BOWL / SOFT
     */
    suspend fun updateChime(type: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHIME] = type
        }
    }

    /**
     * 更新提醒的响铃与震动持续时长。
     *
     * @param soundSec 响铃秒数（1-20）
     * @param vibrateSec 震动秒数（1-20）
     */
    suspend fun updateAlertDurations(soundSec: Int, vibrateSec: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALERT_SOUND_SEC] = soundSec.coerceIn(1, 20)
            prefs[Keys.ALERT_VIBRATE_SEC] = vibrateSec.coerceIn(1, 20)
        }
    }

    /**
     * 更新悬浮计时胶囊开关。
     *
     * @param enabled 是否启用
     */
    suspend fun updateCapsule(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAPSULE] = enabled
        }
    }

    /**
     * 更新悬浮计时胶囊外观（背景 / 文字 / 进度条 / 尺寸）。
     *
     * @param colorHex 背景色，格式 "#RRGGBB"
     * @param alphaPercent 背景不透明度百分比（10-100）
     * @param widthDp 宽度（dp，0 表示自适应，0-300）
     * @param rowHeightDp 单行高度（dp，0 表示自适应，0-56）
     * @param textColorHex 文字颜色
     * @param textAlpha 文字不透明度百分比（10-100）
     * @param progressColorHex 进度条颜色
     * @param progressAlpha 进度条不透明度百分比（10-100）
     */
    suspend fun updateCapsuleStyle(
        colorHex: String,
        alphaPercent: Int,
        widthDp: Int,
        rowHeightDp: Int,
        textColorHex: String,
        textAlpha: Int,
        progressColorHex: String,
        progressAlpha: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAPSULE_COLOR] = colorHex
            prefs[Keys.CAPSULE_ALPHA] = alphaPercent.coerceIn(10, 100)
            prefs[Keys.CAPSULE_WIDTH] = widthDp.coerceIn(0, 300)
            prefs[Keys.CAPSULE_ROW_HEIGHT] = rowHeightDp.coerceIn(0, 56)
            prefs[Keys.CAPSULE_TEXT_COLOR] = textColorHex
            prefs[Keys.CAPSULE_TEXT_ALPHA] = textAlpha.coerceIn(10, 100)
            prefs[Keys.CAPSULE_PROGRESS_COLOR] = progressColorHex
            prefs[Keys.CAPSULE_PROGRESS_ALPHA] = progressAlpha.coerceIn(10, 100)
        }
    }

    /**
     * 更新悬浮胶囊拖动后的位置（-1 恢复默认顶部居中）。
     *
     * @param x X 坐标（px）
     * @param y Y 坐标（px）
     */
    /**
     * 更新胶囊右侧是否显示小桌宠。
     *
     * @param enabled 是否显示
     */
    suspend fun updateCapsulePet(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.CAPSULE_PET] = enabled }
    }

    suspend fun updateCapsulePosition(x: Int, y: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAPSULE_X] = x
            prefs[Keys.CAPSULE_Y] = y
        }
    }

    /**
     * 更新主题模式。
     *
     * @param mode SYSTEM / LIGHT / DARK
     */
    suspend fun updateTheme(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME] = mode
        }
    }

    /**
     * 更新主题色。
     *
     * @param colorHex 颜色值，格式 "#RRGGBB"
     */
    suspend fun updateThemeColor(colorHex: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_COLOR] = colorHex
        }
    }

    /**
     * 更新白噪音类型。
     *
     * @param type NONE / WHITE / BROWN
     */
    suspend fun updateWhiteNoise(type: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WHITE_NOISE] = type
        }
    }

    /**
     * 更新计划倒计时到达目标时的提醒开关。
     *
     * @param sound 是否响铃
     * @param vibrate 是否震动
     */
    suspend fun updatePlanReachGoal(sound: Boolean, vibrate: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_REACH_SOUND] = sound
            prefs[Keys.PLAN_REACH_VIBRATE] = vibrate
        }
    }

    /**
     * 更新计划「还差几分钟达标」的提前提醒分钟数。
     *
     * @param minutes 提前分钟数，0 表示关闭，越界值收敛到 0-60
     */
    suspend fun updatePlanLeadMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_LEAD_MINUTES] = PlanLead.coerce(minutes)
        }
    }

    /**
     * 更新计划提醒铃声。
     *
     * @param kind 来源：CHIME 内置音色 / FILE 本地音频 / SYSTEM 系统铃声
     * @param value 内置音色标识、本地音频路径或系统铃声 URI
     * @param name 显示名
     */
    suspend fun updatePlanAlertTone(kind: String, value: String, name: String, durationMs: Int = 0) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_TONE_KIND] = kind.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME
            prefs[Keys.PLAN_TONE_VALUE] = value
            prefs[Keys.PLAN_TONE_NAME] = name
            // 换铃声后旧的片段范围不再适用，重置为整首
            prefs[Keys.PLAN_TONE_START] = 0
            prefs[Keys.PLAN_TONE_END] = 0
            prefs[Keys.PLAN_TONE_DURATION] = durationMs.coerceAtLeast(0)
        }
    }

    /**
     * 更新铃声片段范围。
     *
     * @param startMs 起点毫秒
     * @param endMs 终点毫秒，0 表示到结尾
     * @param durationMs 音频总时长
     */
    suspend fun updatePlanAlertClip(startMs: Int, endMs: Int, durationMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_TONE_START] = startMs.coerceAtLeast(0)
            prefs[Keys.PLAN_TONE_END] = endMs.coerceAtLeast(0)
            prefs[Keys.PLAN_TONE_DURATION] = durationMs.coerceAtLeast(0)
        }
    }

    /**
     * 更新番茄结束铃声。
     *
     * @param kind 来源：CHIME / FILE / SYSTEM
     * @param value 音色标识、文件路径或系统铃声 URI
     * @param name 显示名
     * @param durationMs 音频总时长（毫秒）
     */
    /**
     * 更新「专注时自动勿扰」。
     *
     * @param enabled 是否开启
     */
    suspend fun updateDndDuringFocus(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.DND_FOCUS] = enabled }
    }

    suspend fun updateFocusAlertTone(kind: String, value: String, name: String, durationMs: Int = 0) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_TONE_KIND] = kind.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME
            prefs[Keys.FOCUS_TONE_VALUE] = value
            prefs[Keys.FOCUS_TONE_NAME] = name
            prefs[Keys.FOCUS_TONE_START] = 0
            prefs[Keys.FOCUS_TONE_END] = 0
            prefs[Keys.FOCUS_TONE_DURATION] = durationMs.coerceAtLeast(0)
        }
    }

    /**
     * 更新番茄结束铃声片段。
     *
     * @param startMs 起点毫秒
     * @param endMs 终点毫秒，0 表示到结尾
     * @param durationMs 音频总时长
     */
    suspend fun updateFocusAlertClip(startMs: Int, endMs: Int, durationMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_TONE_START] = startMs.coerceAtLeast(0)
            prefs[Keys.FOCUS_TONE_END] = endMs.coerceAtLeast(0)
            prefs[Keys.FOCUS_TONE_DURATION] = durationMs.coerceAtLeast(0)
        }
    }

    /**
     * 更新循环播放设置。
     *
     * @param loop 是否循环
     * @param durationSec 循环总时长（秒），0 表示只播一遍
     */
    suspend fun updatePlanAlertLoop(loop: Boolean, durationSec: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_TONE_LOOP] = loop
            prefs[Keys.PLAN_TONE_LOOP_SEC] = RingtoneClip.clampDurationSec(durationSec)
        }
    }

    /**
     * 更新每日专注目标（分钟）。
     *
     * 写入前统一约束到 5-480 且为 5 的倍数，避免非法值让进度环失真。
     *
     * @param minutes 目标分钟数
     */
    /**
     * 记录「本周忽略某条计划的教练建议」。
     *
     * @param planId 计划 ID
     * @param weekStart 本周一 0 点
     */
    suspend fun dismissPlanCoach(planId: Long, weekStart: Long) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.COACH_DISMISSED].orEmpty()
            val items = raw.split(';').filter { it.isNotBlank() }.toMutableList()
            val token = "$planId:$weekStart"
            if (token !in items) {
                items += token
            }
            prefs[Keys.COACH_DISMISSED] = items.joinToString(";")
        }
    }

    /**
     * 本周是否已忽略该计划的教练建议。
     *
     * @param planId 计划 ID
     * @param weekStart 本周一 0 点
     * @return true 表示已忽略
     */
    suspend fun isPlanCoachDismissed(planId: Long, weekStart: Long): Boolean {
        val raw = context.dataStore.data.first()[Keys.COACH_DISMISSED].orEmpty()
        return raw.split(';').any { it == "$planId:$weekStart" }
    }


    suspend fun updateDailyGoal(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL] = Goal.coerce(minutes)
        }
    }

    /**
     * 记住一条计划模板：已存在则复用次数 +1，超出上限时淘汰最不常用的。
     *
     * @param template 待记住的模板
     */
    suspend fun rememberPlanTemplate(template: PlanTemplate) {
        context.dataStore.edit { prefs ->
            val list = PlanTemplates.decode(prefs[Keys.PLAN_TEMPLATES] ?: "")
            prefs[Keys.PLAN_TEMPLATES] = PlanTemplates.encode(PlanTemplates.merge(list, template))
        }
    }

    /**
     * 删除一条计划模板。
     *
     * @param id 模板 id
     */
    suspend fun removePlanTemplate(id: String) {
        context.dataStore.edit { prefs ->
            val list = PlanTemplates.decode(prefs[Keys.PLAN_TEMPLATES] ?: "")
            prefs[Keys.PLAN_TEMPLATES] = PlanTemplates.encode(PlanTemplates.remove(list, id))
        }
    }

    /**
     * 记录一次成功的备份导出时间，供「备份体检」判断是否该再备份一次。
     *
     * @param at 导出时刻（毫秒），默认取当前时间
     */
    suspend fun markBackupExported(at: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = at
        }
    }

    /**
     * 读一次当前的成就解锁记录。
     *
     * 供「刷新统计 → 评估成就」这类一次性判断使用，避免为了取值去订阅流。
     *
     * @return 解锁记录
     */
    suspend fun readAchievements(): Map<String, Long> {
        return Achievements.decode(context.dataStore.data.first()[Keys.ACHIEVEMENTS] ?: "")
    }

    /**
     * 写入新解锁的成就：只补缺失的 id，已有解锁时间保持不变。
     *
     * @param ids 新解锁的成就 id
     * @param at 解锁时刻（毫秒），默认取当前时间
     */
    suspend fun unlockAchievements(ids: List<String>, at: Long = System.currentTimeMillis()) {
        if (ids.isEmpty()) {
            return
        }
        context.dataStore.edit { prefs ->
            val current = Achievements.decode(prefs[Keys.ACHIEVEMENTS] ?: "")
            prefs[Keys.ACHIEVEMENTS] = Achievements.encode(Achievements.merge(current, ids, at))
        }
    }

    /**
     * 把备份里的成就解锁记录写回本机。
     *
     * 覆盖式导入用备份记录整体替换；合并式导入只补本机没有的 id，已有解锁日期保持不变。
     * 备份里没有成就字段（schema 2 及更早）时**不动本机记录**，避免旧备份把徽章清空。
     *
     * @param incoming 备份中的解锁记录（`成就 id -> 解锁时刻`）
     * @param overwrite true 为覆盖式导入
     */
    suspend fun applyBackupAchievements(incoming: Map<String, Long>, overwrite: Boolean) {
        if (incoming.isEmpty()) {
            return
        }
        context.dataStore.edit { prefs ->
            val local = Achievements.decode(prefs[Keys.ACHIEVEMENTS] ?: "")
            val merged = BackupAchievements.restore(local, incoming, overwrite)
            prefs[Keys.ACHIEVEMENTS] = Achievements.encode(merged)
        }
    }

    /**
     * 用备份里的偏好设置整体覆盖本机设置。
     *
     * 所有数值都沿用各字段原有的取值范围约束，避免备份文件里的脏值让界面失真。
     *
     * @param settings 备份中的设置快照
     */
    suspend fun applyBackupSettings(settings: BackupSettings) {
        val safe = settings.toTimerSettings()
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = safe.focusMinutes.coerceIn(5, 120)
            prefs[Keys.SHORT_BREAK] = safe.shortBreakMinutes.coerceIn(1, 30)
            prefs[Keys.LONG_BREAK] = safe.longBreakMinutes.coerceIn(5, 60)
            prefs[Keys.LONG_INTERVAL] = safe.longBreakInterval.coerceIn(2, 8)
            prefs[Keys.AUTO_BREAK] = safe.autoStartBreak
            prefs[Keys.AUTO_POMO] = safe.autoStartNextPomo
            prefs[Keys.SOUND] = safe.soundEnabled
            prefs[Keys.VIBRATE] = safe.vibrateEnabled
            prefs[Keys.CHIME] = safe.chimeType.ifBlank { "BELL" }
            prefs[Keys.ALERT_SOUND_SEC] = safe.alertSoundSec.coerceIn(1, 20)
            prefs[Keys.ALERT_VIBRATE_SEC] = safe.alertVibrateSec.coerceIn(1, 20)
            prefs[Keys.CAPSULE] = safe.capsuleEnabled
            prefs[Keys.CAPSULE_COLOR] = safe.capsuleColorHex
            prefs[Keys.CAPSULE_ALPHA] = safe.capsuleAlpha.coerceIn(10, 100)
            prefs[Keys.CAPSULE_WIDTH] = safe.capsuleWidthDp.coerceIn(0, 300)
            prefs[Keys.CAPSULE_ROW_HEIGHT] = safe.capsuleRowHeightDp.coerceIn(0, 56)
            prefs[Keys.CAPSULE_TEXT_COLOR] = safe.capsuleTextColorHex
            prefs[Keys.CAPSULE_TEXT_ALPHA] = safe.capsuleTextAlpha.coerceIn(10, 100)
            prefs[Keys.CAPSULE_PROGRESS_COLOR] = safe.capsuleProgressColorHex
            prefs[Keys.CAPSULE_PROGRESS_ALPHA] = safe.capsuleProgressAlpha.coerceIn(10, 100)
            prefs[Keys.CAPSULE_X] = safe.capsuleX
            prefs[Keys.CAPSULE_Y] = safe.capsuleY
            prefs[Keys.CAPSULE_PET] = safe.capsulePet
            prefs[Keys.DND_FOCUS] = safe.dndDuringFocus
            prefs[Keys.FOCUS_TONE_KIND] = safe.focusAlertToneKind.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME
            prefs[Keys.FOCUS_TONE_VALUE] = safe.focusAlertToneValue
            prefs[Keys.FOCUS_TONE_NAME] = safe.focusAlertToneName
            prefs[Keys.FOCUS_TONE_START] = safe.focusAlertToneStartMs
            prefs[Keys.FOCUS_TONE_END] = safe.focusAlertToneEndMs
            prefs[Keys.FOCUS_TONE_DURATION] = safe.focusAlertToneDurationMs
            prefs[Keys.STRICT] = safe.strictMode
            prefs[Keys.THEME] = if (safe.themeMode in THEME_MODES) safe.themeMode else "SYSTEM"
            prefs[Keys.THEME_COLOR] = safe.themeColor
            prefs[Keys.WHITE_NOISE] = safe.whiteNoiseType
            prefs[Keys.PLAN_REACH_SOUND] = safe.planReachGoalSound
            prefs[Keys.PLAN_REACH_VIBRATE] = safe.planReachGoalVibrate
            prefs[Keys.PLAN_LEAD_MINUTES] = PlanLead.coerce(safe.planReachGoalLeadMinutes)
            prefs[Keys.PLAN_TONE_KIND] = safe.planAlertToneKind.takeIf { it in PLAN_TONE_KINDS } ?: PLAN_TONE_CHIME
            prefs[Keys.PLAN_TONE_VALUE] = safe.planAlertToneValue
            prefs[Keys.PLAN_TONE_NAME] = safe.planAlertToneName
            prefs[Keys.PLAN_TONE_START] = safe.planAlertToneStartMs
            prefs[Keys.PLAN_TONE_END] = safe.planAlertToneEndMs
            prefs[Keys.PLAN_TONE_DURATION] = safe.planAlertToneDurationMs
            prefs[Keys.PLAN_TONE_LOOP] = safe.planAlertLoop
            prefs[Keys.PLAN_TONE_LOOP_SEC] = RingtoneClip.clampDurationSec(safe.planAlertDurationSec)
            prefs[Keys.DAILY_GOAL] = Goal.coerce(safe.dailyGoalMinutes)
        }
    }

    /**
     * 整体替换本机计划模板（覆盖式导入用）。
     *
     * @param templates 备份中的模板列表
     */
    suspend fun replacePlanTemplates(templates: List<PlanTemplate>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAN_TEMPLATES] = PlanTemplates.encode(
                PlanTemplates.sorted(templates).take(PlanTemplates.MAX_COUNT)
            )
        }
    }

    /**
     * 把备份里的模板合并进本机（合并式导入用）：本机已有的按指纹去重，不覆盖本机配置。
     *
     * @param templates 备份中的模板列表
     */
    suspend fun mergePlanTemplates(templates: List<PlanTemplate>) {
        if (templates.isEmpty()) return
        context.dataStore.edit { prefs ->
            val local = PlanTemplates.decode(prefs[Keys.PLAN_TEMPLATES] ?: "")
            val known = local.map { it.id }.toSet()
            val incoming = templates.filter { it.id !in known }
            if (incoming.isEmpty()) return@edit
            prefs[Keys.PLAN_TEMPLATES] = PlanTemplates.encode(
                PlanTemplates.sorted(local + incoming).take(PlanTemplates.MAX_COUNT)
            )
        }
    }

    private companion object {
        /** 合法的主题模式取值 */
        val THEME_MODES = setOf("SYSTEM", "LIGHT", "DARK")
    }
}
