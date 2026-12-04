package com.focuslist.app.data.backup

/** 备份文件结构版本；结构变更时递增，导入时据此判断是否兼容 */
const val BACKUP_SCHEMA_VERSION: Int = 5

/** 任务 */
data class BackupTask(
    val id: Long = 0,
    val title: String = "",
    val note: String = "",
    val categoryId: Long? = null,
    val tags: String = "",
    val priority: Int = 0,
    val dueDate: Long? = null,
    val hasTime: Boolean = false,
    val reminderAt: Long? = null,
    val repeatRule: String = "NONE",
    val estimatedPomos: Int = 0,
    val completedPomos: Int = 0,
    val isDone: Boolean = false,
    val doneAt: Long? = null,
    val deletedAt: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

/** 子任务 */
data class BackupSubTask(
    val id: Long = 0,
    val taskId: Long = 0,
    val title: String = "",
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

/** 专注记录 */
data class BackupFocusRecord(
    val id: Long = 0,
    val taskId: Long? = null,
    val startAt: Long = 0,
    val endAt: Long = 0,
    val durationSec: Int = 0,
    val phase: String = "WORK",
    val completed: Boolean = false
)

/** 清单 */
data class BackupCategory(
    val id: Long = 0,
    val name: String = "",
    val colorHex: String = "#E94B3C",
    val sortOrder: Int = 0,
    val isDefault: Boolean = false
)

/** 标签 */
data class BackupTag(
    val id: Long = 0,
    val name: String = "",
    val colorHex: String = "#4772FA",
    val createdAt: Long = 0
)

/** 计划 */
data class BackupPlan(
    val id: Long = 0,
    val title: String = "",
    val icon: String = "🎯",
    /** 计划分类键，对应 PlanCategory.storageKey */
    val category: String = "other",
    val colorHex: String = "#4772FA",
    val dailyGoalMinutes: Int = 30,
    /** 每日目标金额（分，有符号），负数=支出；老备份没有这个字段，按 0 恢复 */
    val dailyGoalCents: Long = 0,
    val startDate: Long = 0,
    val endDate: Long = 0,
    /** 周几执行掩码，0 表示每天；老备份文件没有这个字段，按每天恢复 */
    val weekdaysMask: Int = 0,
    /** 执行日类型：0=按周几, 1=仅工作日, 2=仅休息日 */
    val dayRule: Int = 0,
    val note: String = "",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val cardSize: Int = 3,
    val cardCols: Int = 0,
    val cardRows: Int = 0,
    val cardX: Int = -1,
    val cardY: Int = -1,
    val createdAt: Long = 0
)

/** 计划当日投入 */
data class BackupPlanLog(
    val id: Long = 0,
    val planId: Long = 0,
    val date: Long = 0,
    val accumulatedSec: Long = 0,
    val updatedAt: Long = 0
)

/** 备注 */
data class BackupNote(
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val date: Long = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

/** 备注附件 */
data class BackupAttachment(
    val id: Long = 0,
    val noteId: Long = 0,
    val type: String = "IMAGE",
    val uri: String = "",
    val createdAt: Long = 0
)

/**
 * 偏好设置快照（schema 2 起纳入备份）。
 *
 * 字段与 `TimerSettings` 一一对应，但独立定义在备份包内，
 * 保证备份结构不依赖 Android 的 DataStore，单元测试可直接使用。
 */
data class BackupSettings(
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
    val strictMode: Boolean = false,
    val themeMode: String = "SYSTEM",
    val themeColor: String = "#4772FA",
    val whiteNoiseType: String = "NONE",
    val planReachGoalSound: Boolean = true,
    val planReachGoalVibrate: Boolean = true,
    val planReachGoalLeadMinutes: Int = 5,
    val planAlertToneKind: String = "CHIME",
    val planAlertToneValue: String = "",
    val planAlertToneName: String = "",
    val planAlertToneStartMs: Int = 0,
    val planAlertToneEndMs: Int = 0,
    val planAlertToneDurationMs: Int = 0,
    val planAlertLoop: Boolean = false,
    val planAlertDurationSec: Int = 0,
    val focusAlertToneKind: String = "CHIME",
    val dndDuringFocus: Boolean = false,
    val focusAlertToneValue: String = "",
    val focusAlertToneName: String = "",
    val focusAlertToneStartMs: Int = 0,
    val focusAlertToneEndMs: Int = 0,
    val focusAlertToneDurationMs: Int = 0,
    val dailyGoalMinutes: Int = 30
)

/** 计划模板快照（schema 2 起纳入备份） */
data class BackupTemplate(
    val id: String = "",
    val title: String = "",
    val icon: String = "🎯",
    val dailyMinutes: Int = 30,
    val durationDays: Int = 30,
    val colorHex: String = "#4772FA",
    val useCount: Int = 0,
    val createdAt: Long = 0
)

/**
 * 成就解锁记录快照（schema 3 起纳入备份）。
 *
 * 只保存「哪枚徽章、什么时候点亮」，解锁条件本身仍由历史专注数据重新结算，
 * 因此换机恢复后徽章与解锁日期都能原样保留。
 *
 * @property id 成就 id（见 `Achievements.ALL`）
 * @property unlockedAt 解锁时刻（毫秒）
 */
data class BackupAchievement(
    val id: String = "",
    val unlockedAt: Long = 0
)

/**
 * 行程快照（schema 4 起纳入备份；schema 5 补齐日历日期与卡片排版）。
 *
 * @property id 行程 ID
 * @property title 名称
 * @property emoji 封面
 * @property colorHex 主题色
 * @property note 备注
 * @property startDate 起始日 0 点时间戳；0 表示未设置
 * @property endDate 结束日 0 点时间戳；0 表示未设置
 * @property startMinuteOfDay 出发时刻（当天第几分钟）
 * @property cardSize 旧版卡片尺寸编码
 * @property cardCols 占列数（1-4）
 * @property cardRows 占行数（1-4）
 * @property cardX 左上角列；-1 表示未摆放
 * @property cardY 左上角行；-1 表示未摆放
 * @property cardZ 最近一次移动/缩放的叠放时间戳
 * @property createdAt 创建时间
 * @property updatedAt 更新时间
 */
data class BackupTrip(
    val id: Long = 0,
    val title: String = "",
    val emoji: String = "🗺",
    val colorHex: String = "#4772FA",
    val note: String = "",
    val startDate: Long = 0L,
    val endDate: Long = 0L,
    val startMinuteOfDay: Int = 0,
    val cardSize: Int = 3,
    val cardCols: Int = 0,
    val cardRows: Int = 0,
    val cardX: Int = -1,
    val cardY: Int = -1,
    val cardZ: Long = 0L,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

/**
 * 行程站点快照。
 *
 * @property id 站点 ID
 * @property tripId 所属行程
 * @property sortIndex 顺序
 * @property name 名称
 * @property region 地区
 * @property lat 纬度
 * @property lon 经度
 * @property stayMinutes 停留分钟
 * @property note 备注
 */
data class BackupTripStop(
    val id: Long = 0,
    val tripId: Long = 0,
    val sortIndex: Int = 0,
    val name: String = "",
    val region: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val stayMinutes: Int = 0,
    val note: String = ""
)

/**
 * 站间交通快照（含真实道路折线）。
 *
 * @property id 记录 ID
 * @property tripId 所属行程
 * @property sortIndex 起点站顺序
 * @property mode 交通方式 key
 * @property durationMinutes 时长
 * @property fromStation 出发站
 * @property toStation 到达站
 * @property serviceNo 班次 / 线路
 * @property lines 地铁线路（`|` 分隔）
 * @property distanceMeters 里程
 * @property polyline 真实折线
 */
data class BackupTripLeg(
    val id: Long = 0,
    val tripId: Long = 0,
    val sortIndex: Int = 0,
    val mode: String = "hsr",
    val durationMinutes: Int = 0,
    val fromStation: String = "",
    val toStation: String = "",
    val serviceNo: String = "",
    val lines: String = "",
    val distanceMeters: Long = 0,
    val polyline: String = ""
)

/**
 * 备份文件整体结构：一份 JSON 就是一个 [BackupPayload]。
 *
 * @property schemaVersion 结构版本，导入时校验
 * @property appVersion 导出时的应用版本名，仅作记录
 * @property exportedAt 导出时间戳（毫秒）
 * @property settings 偏好设置快照；schema 1 的旧备份没有这一项，导入时跳过
 * @property templates 计划模板快照；schema 1 的旧备份没有这一项，导入时跳过
 * @property achievements 成就解锁记录快照；schema 2 及更早的备份没有这一项，导入时保留本机记录
 * @property trips 行程快照；schema 3 及更早的备份没有这一项，导入时为空；schema 5 起带日历日期与卡片排版
 * @property tripStops 行程站点快照
 * @property tripLegs 站间交通快照
 */
data class BackupPayload(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val appVersion: String = "",
    val exportedAt: Long = 0,
    val tasks: List<BackupTask> = emptyList(),
    val subTasks: List<BackupSubTask> = emptyList(),
    val focusRecords: List<BackupFocusRecord> = emptyList(),
    val categories: List<BackupCategory> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val plans: List<BackupPlan> = emptyList(),
    val planLogs: List<BackupPlanLog> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val noteAttachments: List<BackupAttachment> = emptyList(),
    val settings: BackupSettings? = null,
    val templates: List<BackupTemplate> = emptyList(),
    val achievements: List<BackupAchievement> = emptyList(),
    val trips: List<BackupTrip> = emptyList(),
    val tripStops: List<BackupTripStop> = emptyList(),
    val tripLegs: List<BackupTripLeg> = emptyList()
) {

    /** 备份中包含的记录总条数（用于导出结果提示）。 */
    fun totalCount(): Int = tasks.size + subTasks.size + focusRecords.size + categories.size + tags.size + plans.size + planLogs.size +
        notes.size + noteAttachments.size + templates.size + achievements.size +
        trips.size + tripStops.size + tripLegs.size

    /** 备份中是否带偏好设置快照 */
    fun hasSettings(): Boolean = settings != null

    /** 备份中是否带成就解锁记录 */
    fun hasAchievements(): Boolean = achievements.isNotEmpty()

    /**
     * 生成人类可读的摘要，只列出非空的分类。
     *
     * @return 形如「计划 2 · 投入记录 30 · 备注 5」的文案
     */
    fun describe(): String {
        val parts = buildList {
            if (plans.isNotEmpty()) add("计划 ${plans.size}")
            if (planLogs.isNotEmpty()) add("投入记录 ${planLogs.size}")
            if (focusRecords.isNotEmpty()) add("番茄 ${focusRecords.size}")
            if (notes.isNotEmpty()) add("备注 ${notes.size}")
            if (noteAttachments.isNotEmpty()) add("附件 ${noteAttachments.size}")
            if (tasks.isNotEmpty()) add("任务 ${tasks.size}")
            if (subTasks.isNotEmpty()) add("子任务 ${subTasks.size}")
            if (categories.isNotEmpty()) add("清单 ${categories.size}")
            if (tags.isNotEmpty()) add("标签 ${tags.size}")
            if (templates.isNotEmpty()) add("模板 ${templates.size}")
            if (achievements.isNotEmpty()) add("成就 ${achievements.size}")
            if (trips.isNotEmpty()) add("行程 ${trips.size}")
            if (tripStops.isNotEmpty()) add("行程地点 ${tripStops.size}")
            if (tripLegs.isNotEmpty()) add("行程交通 ${tripLegs.size}")
            if (settings != null) add("设置")
        }
        return parts.joinToString(" · ").ifEmpty { "空备份" }
    }
}
