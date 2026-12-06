package com.focuslist.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.focuslist.app.data.local.dao.CategoryDao
import com.focuslist.app.data.local.dao.FocusRecordDao
import com.focuslist.app.data.local.dao.NoteDao
import com.focuslist.app.data.local.dao.PlanDao
import com.focuslist.app.data.local.dao.TagDao
import com.focuslist.app.data.local.dao.TaskDao
import com.focuslist.app.data.local.dao.TripDao
import com.focuslist.app.data.local.entity.CategoryEntity
import com.focuslist.app.data.local.entity.FocusRecordEntity
import com.focuslist.app.data.local.entity.NoteAttachmentEntity
import com.focuslist.app.data.local.entity.PlanEntity
import com.focuslist.app.data.local.entity.PlanLogEntity
import com.focuslist.app.data.local.entity.QuickNoteEntity
import com.focuslist.app.data.local.entity.SubTaskEntity
import com.focuslist.app.data.local.entity.TagEntity
import com.focuslist.app.data.local.entity.TaskEntity
import com.focuslist.app.data.local.entity.TripEntity
import com.focuslist.app.data.local.entity.TripLegEntity
import com.focuslist.app.data.local.entity.TripStopEntity

/**
 * v3 → v4：备注增加标题与关联日期字段，新增备注附件表。
 * 手写迁移保留既有数据（不走向破坏性重建）。
 */
private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE quick_notes ADD COLUMN title TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE quick_notes ADD COLUMN date INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `note_attachments` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`noteId` INTEGER NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`uri` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_attachments_noteId` ON `note_attachments` (`noteId`)")
    }
}

/**
 * v4 → v5：新增旅游规划——行程表、行程站点表、站间交通表。
 * 手写建表保留既有数据；站点顺序与交通顺序都从 0 开始。
 */
private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `trips` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`emoji` TEXT NOT NULL, " +
                "`colorHex` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `trip_stops` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`tripId` INTEGER NOT NULL, " +
                "`sortIndex` INTEGER NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`region` TEXT NOT NULL, " +
                "`lat` REAL NOT NULL, " +
                "`lon` REAL NOT NULL, " +
                "`stayMinutes` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_stops_tripId` ON `trip_stops` (`tripId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `trip_legs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`tripId` INTEGER NOT NULL, " +
                "`sortIndex` INTEGER NOT NULL, " +
                "`mode` TEXT NOT NULL, " +
                "`durationMinutes` INTEGER NOT NULL, " +
                "`fromStation` TEXT NOT NULL, " +
                "`toStation` TEXT NOT NULL, " +
                "`serviceNo` TEXT NOT NULL, " +
                "`lines` TEXT NOT NULL, " +
                "`distanceMeters` INTEGER NOT NULL, " +
                "`polyline` TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_legs_tripId` ON `trip_legs` (`tripId`)")
    }
}

/**
 * v5 → v6：行程增加起止日期字段，用于在首页日历上显示旅游规划。
 * 手写 ALTER 保留既有数据，旧行程 startDate/endDate 默认 0（不显示到日历）。
 */
private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN startDate INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE trips ADD COLUMN endDate INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v6 → v7：计划增加卡片尺寸字段，用于日历网格中每个计划卡片的自定义大小。
 * 手写 ALTER 保留既有数据，旧计划 cardSize 默认 3（2×2）。
 */
private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE plans ADD COLUMN cardSize INTEGER NOT NULL DEFAULT 3")
    }
}

/**
 * v7 → v8：行程增加卡片尺寸字段，让旅游规划卡片也能在日历网格中自定义大小。
 * 手写 ALTER 保留既有数据，旧行程 cardSize 默认 3（2×2）。
 */
private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN cardSize INTEGER NOT NULL DEFAULT 3")
    }
}

/**
 * v8 → v9：卡片从「网格自动流式排列」改为「自由画布」。
 * 计划与行程都补上占列/占行与左上角坐标；旧数据 cardCols/cardRows 为 0
 * （沿用 cardSize 对应的尺寸），cardX/cardY 为 -1（首次打开时自动补位并写回）。
 */
private val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("plans", "trips").forEach { table ->
            db.execSQL("ALTER TABLE $table ADD COLUMN cardCols INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $table ADD COLUMN cardRows INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $table ADD COLUMN cardX INTEGER NOT NULL DEFAULT -1")
            db.execSQL("ALTER TABLE $table ADD COLUMN cardY INTEGER NOT NULL DEFAULT -1")
        }
    }
}

/**
 * v9 → v10：卡片增加叠放时间戳，缩放/移动后最新操作的卡片保持在最上层；
 * 旧数据默认 0（按原顺序绘制）。
 */
/**
 * v10 → v11：移除习惯打卡功能，直接删掉习惯与打卡两张表，其余数据保留。
 */
private val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 每天记下"当时的目标"，改计划目标时只对今天起生效，历史完成度不被推翻
        db.execSQL("ALTER TABLE plan_logs ADD COLUMN goalMinutes INTEGER NOT NULL DEFAULT 0")
        // 已有记录一律按"此刻的目标"补上：此刻还没改过，所以这正是那几天的原目标
        db.execSQL(
            "UPDATE plan_logs SET goalMinutes = " +
                "(SELECT dailyGoalMinutes FROM plans WHERE plans.id = plan_logs.planId)"
        )
    }
}

private val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 理财的「实际记了多少」原来没有地方存，只能借 dailyGoalCents 充当目标兼实际。
        // 拆开：目标留在 plans 里，每天记的金额落到 plan_logs。
        db.execSQL("ALTER TABLE plan_logs ADD COLUMN amountCents INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `habit_checks`")
        db.execSQL("DROP TABLE IF EXISTS `habits`")
    }
}

private val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("plans", "trips").forEach { table ->
            db.execSQL("ALTER TABLE $table ADD COLUMN cardZ INTEGER NOT NULL DEFAULT 0")
        }
    }
}

/**
 * v11 → v12：计划增加执行日规则（周几掩码 + 工作日/休息日），
 * 让「只在周末」「每周一三五」这类计划不必每天都出现在日历上。
 * 旧计划掩码为 0（每天）、规则为 0，行为与升级前完全一致。
 */
private val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE plans ADD COLUMN weekdaysMask INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE plans ADD COLUMN dayRule INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v12 → v13：行程增加出发时刻（当天第几分钟），
 * 卡片上的行程进度条可以按真实出发时间推进，而不是一律从 0 点算。
 * 旧行程默认 0（0 点出发），进度表现与升级前一致。
 */
private val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN startMinuteOfDay INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v13 → v14：计划增加分类字段，日期单元格用于展示分类徽标和独立规划进度。
 * 新计划由创建表单选择分类；迁移时旧计划统一归入 other。
 */
private val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE plans ADD COLUMN category TEXT NOT NULL DEFAULT 'other'")
    }
}

/**
 * v14 → v15：计划增加每日目标金额（分，有符号）。
 *
 * 负数=支出、正数=收入、0=不用金额；旧计划全部为 0，行为与升级前完全一致。
 */
private val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE plans ADD COLUMN dailyGoalCents INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * 应用本地数据库（Room）：业务数据全部保存在设备。
 *
 * 除了旅游规划的底图瓦片与真实路线按需联网外，应用不发起其它网络请求，
 * 行程 / 站点 / 交通（含缓存的路线折线）同样只写本机数据库。
 *
 * 版本历史：
 * - v1：任务/子任务/专注记录/清单
 * - v2：任务增加标签、软删除（垃圾桶）、含时刻截止时间；新增标签表
 * - v3：新增计划表（时间范围 + 每日目标时长）、计划当日累计表、快速备注表
 * - v4：备注增加标题、关联日期；新增备注附件表（图片/视频）
 * - v5：新增旅游规划表：行程、行程站点、站间交通（含真实路线折线）
 * - v6：行程增加起止日期，用于首页日历显示旅游规划
 * - v7：计划增加卡片尺寸，日历网格中每个计划可自定义 1×1 / 1×2 / 2×1 / 2×2
 * - v8：行程增加卡片尺寸，旅游规划卡片同样可自定义大小
 * - v9：卡片改为自由画布：占列/占行（1-4）与左上角坐标（列/行）
 * - v10：卡片增加叠放时间戳，缩放/移动后保持最新卡片置顶
 * - v11：移除习惯打卡页，删除习惯与打卡表
 * - v12：计划增加执行日规则（周几多选 / 仅工作日 / 仅休息日）
 * - v13：行程增加出发时刻，行程进度条按真实开始时间推进
 * - v14：计划增加分类字段，日期单元格展示分类徽标和独立规划进度
 * - v15：计划增加每日目标金额（分，有符号），理财计划改为记正负金额而不是时长
 */
@Database(
    entities = [
        TaskEntity::class,
        SubTaskEntity::class,
        FocusRecordEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        PlanEntity::class,
        PlanLogEntity::class,
        QuickNoteEntity::class,
        NoteAttachmentEntity::class,
        TripEntity::class,
        TripStopEntity::class,
        TripLegEntity::class
    ],
    version = 17,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * 获取任务 DAO。
     *
     * @return 任务数据访问对象
     */
    abstract fun taskDao(): TaskDao

    /**
     * 获取专注记录 DAO。
     *
     * @return 专注记录数据访问对象
     */
    abstract fun focusRecordDao(): FocusRecordDao

    /**
     * 获取清单 DAO。
     *
     * @return 清单数据访问对象
     */
    abstract fun categoryDao(): CategoryDao

    /**
     * 获取标签 DAO。
     *
     * @return 标签数据访问对象
     */
    abstract fun tagDao(): TagDao

    /**
     * 获取计划 DAO。
     *
     * @return 计划数据访问对象
     */
    abstract fun planDao(): PlanDao

    /**
     * 获取快速备注 DAO。
     *
     * @return 备注数据访问对象
     */
    abstract fun noteDao(): NoteDao

    /**
     * 获取行程 DAO。
     *
     * @return 行程数据访问对象
     */
    abstract fun tripDao(): TripDao

    companion object {
        /** 数据库文件名 */
        private const val DB_NAME = "focus_list.db"

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * 获取数据库单例（双重检查锁）。
         *
         * @param context 上下文
         * @return 数据库实例
         */
        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                    .addMigrations(
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17
                    )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}