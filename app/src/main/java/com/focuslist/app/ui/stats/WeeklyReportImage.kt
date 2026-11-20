package com.focuslist.app.ui.stats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.focuslist.app.data.repo.StatsSummary
import com.focuslist.app.util.PlanCoach
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 每周回顾长图：不依赖 Compose 截图，直接用原生 Canvas 画一张 1080×1620 的分享图。
 *
 * 这样既不受当前滚动位置影响，也方便在后台线程生成；产物落在 cacheDir，
 * 由调用方通过 FileProvider 分享。
 */
object WeeklyReportImage {

    /** 图片宽度 */
    private const val W = 1080f

    /** 图片高度 */
    private const val H = 1620f

    /** 日期格式 */
    private val dateFormat = SimpleDateFormat("M月d日", Locale.CHINA)

    /**
     * 生成周报图片。
     *
     * @param context 上下文
     * @param summary 统计汇总
     * @param goalMinutes 每日目标分钟数
     * @return 生成的 PNG 文件
     */
    fun render(context: Context, summary: StatsSummary, goalMinutes: Int): File {
        val bitmap = Bitmap.createBitmap(W.toInt(), H.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas)
        drawPanel(canvas)
        drawHeader(canvas, summary)
        drawBigNumber(canvas, summary)
        drawBars(canvas, summary, goalMinutes)
        drawFooter(canvas, summary, goalMinutes)

        val file = File(context.cacheDir, "weekly_report.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }

    /**
     * 背景：淡紫到淡米的竖向渐变。
     *
     * @param canvas 画布
     */
    private fun drawBackground(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, W, H,
                intArrayOf(0xFFF3F4FD.toInt(), 0xFFFDF6EC.toInt(), 0xFFF7F0FA.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, W, H, paint)
    }

    /**
     * 白色玻璃面板。
     *
     * @param canvas 画布
     */
    private fun drawPanel(canvas: Canvas) {
        val rect = RectF(60f, 60f, W - 60f, H - 60f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1A4A3A66
            setShadowLayer(40f, 0f, 18f, 0x224A3A66)
        }
        canvas.drawRoundRect(rect, 56f, 56f, shadow)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2FFFFFF.toInt() }
        canvas.drawRoundRect(rect, 56f, 56f, paint)
    }

    /**
     * 顶部标题与日期范围。
     *
     * @param canvas 画布
     * @param summary 统计汇总
     */
    private fun drawHeader(canvas: Canvas, summary: StatsSummary) {
        // 与「本周回顾」一致：周一到周日，而不是滚动 7 天
        val start = PlanCoach.weekStart(summary.heatRangeEnd)
        val end = start + 6L * 86_400_000L
        canvas.drawText(
            "本周专注报告",
            120f, 220f,
            textPaint(64f, 0xFF2B2440.toInt(), Typeface.BOLD)
        )
        canvas.drawText(
            "${dateFormat.format(Date(start))} – ${dateFormat.format(Date(end))}",
            120f, 290f,
            textPaint(34f, 0x99342E4D.toInt(), Typeface.NORMAL)
        )
        // 右上角小圆点装饰
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x334772FA }
        canvas.drawCircle(W - 170f, 210f, 56f, dot)
        dot.color = 0x2243A047
        canvas.drawCircle(W - 230f, 290f, 32f, dot)
    }

    /**
     * 本周总分钟数与环比。
     *
     * @param canvas 画布
     * @param summary 统计汇总
     */
    private fun drawBigNumber(canvas: Canvas, summary: StatsSummary) {
        canvas.drawText(
            "${summary.weekMinutes}",
            120f, 470f,
            textPaint(150f, 0xFF2B2440.toInt(), Typeface.BOLD)
        )
        canvas.drawText("分钟", 380f, 470f, textPaint(44f, 0x99342E4D.toInt(), Typeface.NORMAL))
        val last = summary.lastWeekDaily.sum()
        val delta = summary.weekMinutes - last
        val deltaText = when {
            last == 0 && summary.weekMinutes > 0 -> "上周还没有记录，这周开张啦"
            delta > 0 -> "比上周多 $delta 分钟"
            delta < 0 -> "比上周少 ${-delta} 分钟"
            else -> "和上周持平"
        }
        canvas.drawText(deltaText, 120f, 536f, textPaint(34f, 0xFF6B6485.toInt(), Typeface.NORMAL))
    }

    /**
     * 七日柱状图，带目标虚线。
     *
     * @param canvas 画布
     * @param summary 统计汇总
     * @param goal 每日目标分钟
     */
    private fun drawBars(canvas: Canvas, summary: StatsSummary, goal: Int) {
        val left = 120f
        val right = W - 120f
        val top = 680f
        val bottom = 1130f
        val days = summary.weekDaily
        val maxValue = maxOf(days.maxOrNull() ?: 0, goal, 1).toFloat()
        val slot = (right - left) / 7f
        val barWidth = slot * 0.52f
        val labels = listOf("一", "二", "三", "四", "五", "六", "日")

        // 目标虚线
        val goalY = bottom - (goal / maxValue) * (bottom - top)
        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x554772FA
            strokeWidth = 3f
            style = Paint.Style.STROKE
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f, 12f), 0f)
        }
        canvas.drawLine(left, goalY, right, goalY, dash)

        days.forEachIndexed { index, minutes ->
            val x = left + slot * index + (slot - barWidth) / 2f
            val h = (minutes / maxValue) * (bottom - top)
            val rect = RectF(x, bottom - h, x + barWidth, bottom)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    x, bottom - h, x, bottom,
                    intArrayOf(0xFF6F8BFF.toInt(), 0xFF4772FA.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            val path = Path().apply { addRoundRect(rect, barWidth / 2f, barWidth / 2f, Path.Direction.CW) }
            canvas.drawPath(path, barPaint)
            canvas.drawText(
                labels[index],
                x + barWidth / 2f,
                bottom + 56f,
                centerTextPaint(30f, 0xFF6B6485.toInt())
            )
            if (minutes > 0) {
                canvas.drawText(
                    "$minutes",
                    x + barWidth / 2f,
                    bottom - h - 18f,
                    centerTextPaint(28f, 0xFF3B3557.toInt())
                )
            }
        }
    }

    /**
     * 底部三个指标 + 品牌。
     *
     * @param canvas 画布
     * @param summary 统计汇总
     * @param goal 每日目标分钟
     */
    private fun drawFooter(canvas: Canvas, summary: StatsSummary, goal: Int) {
        val reached = summary.weekDaily.count { it >= goal }
        val avg = summary.weekDaily.average().toInt()
        val items = listOf(
            "$reached/7" to "达标天数",
            "$avg" to "日均分钟",
            "${summary.bestDayMinutes}" to "最佳单日"
        )
        val left = 120f
        val slot = (W - 240f) / 3f
        items.forEachIndexed { index, (value, label) ->
            val cx = left + slot * index + slot / 2f
            canvas.drawText(value, cx, 1330f, centerTextPaint(56f, 0xFF2B2440.toInt(), Typeface.BOLD))
            canvas.drawText(label, cx, 1385f, centerTextPaint(30f, 0xFF8A84A2.toInt()))
        }
        canvas.drawText(
            "暖历 · 把每一天都过成想要的样子",
            W / 2f, 1490f,
            centerTextPaint(30f, 0x80342E4D.toInt())
        )
    }

    /**
     * 左对齐文字画笔。
     *
     * @param size 字号
     * @param color 颜色
     * @param style 字重
     * @return Paint
     */
    private fun textPaint(size: Float, color: Int, style: Int = Typeface.NORMAL): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create("sans-serif", style)
        }
    }

    /**
     * 居中对齐文字画笔。
     *
     * @param size 字号
     * @param color 颜色
     * @param style 字重
     * @return Paint
     */
    private fun centerTextPaint(size: Float, color: Int, style: Int = Typeface.NORMAL): Paint {
        return textPaint(size, color, style).apply { textAlign = Paint.Align.CENTER }
    }
}
