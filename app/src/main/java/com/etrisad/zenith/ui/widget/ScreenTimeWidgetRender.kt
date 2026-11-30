package com.etrisad.zenith.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint

/**
 * RemoteViews 不能在宿主里动态设宽高或画图，所以分段条 / 柱状图 / 图例
 * 全部先画成 Bitmap，再用 setImageViewBitmap 塞进 ImageView。
 *
 * 位图宽度按 widget options 的宽度算，ImageView 用 fitXY 1:1 贴回去。
 */
internal object ScreenTimeWidgetRender {

    /** 图例里的一格：圆点 + 类别名 + 时长。 */
    internal data class LegendItem(val label: String, val color: Int, val durationText: String)

    private const val CHART_LABEL_DP = 13f
    private const val CHART_BOTTOM_PAD_DP = 2f
    private const val MIN_HOUR_MINUTES = 60f

    fun segmentBar(categories: List<WidgetCategory>, widthPx: Int, heightPx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(
            widthPx.coerceAtLeast(1),
            heightPx.coerceAtLeast(1),
            Bitmap.Config.RGB_565
        )
        val canvas = Canvas(bitmap)
        canvas.drawColor(WidgetPalette.CARD)
        if (categories.isEmpty()) return bitmap
        val total = categories.sumOf { it.millis }
        if (total <= 0L) return bitmap

        val radius = bitmap.height / 2f
        val path = Path().apply {
            addRoundRect(
                RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
                radius,
                radius,
                Path.Direction.CW
            )
        }
        canvas.save()
        canvas.clipPath(path)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        var cursor = 0f
        categories.forEachIndexed { index, category ->
            paint.color = category.color
            val end = if (index == categories.lastIndex) {
                bitmap.width.toFloat()
            } else {
                cursor + bitmap.width * (category.millis.toFloat() / total)
            }
            canvas.drawRect(cursor, 0f, end, bitmap.height.toFloat(), paint)
            cursor = end
        }
        canvas.restore()
        return bitmap
    }

    /**
     * 24 小时堆叠柱。目标线只在设置了每日目标时画：把目标按 24 小时均摊成
     * 每小时的「准点上限」，横向一条虚线。
     */
    fun hourlyChart(
        snapshot: WidgetSnapshot,
        widthPx: Int,
        heightPx: Int,
        dp: Float,
        axisLabel: (String) -> String
    ): Bitmap {
        val safeWidth = widthPx.coerceAtLeast(1)
        val safeHeight = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(WidgetPalette.CARD)

        val labelHeight = CHART_LABEL_DP * dp * 1.6f
        val plotTop = labelHeight
        val plotBottom = safeHeight - CHART_BOTTOM_PAD_DP * dp
        val plotHeight = (plotBottom - plotTop).coerceAtLeast(1f)
        val slot = safeWidth / 24f

        // 只统计会在柱里画出来的类别，避免柱高与色块总高对不上。
        val categoryKeys = snapshot.categories.map { it.key }.toSet()
        val hourMinutes = FloatArray(24)
        for (hour in 0 until 24) {
            val millis = snapshot.hourly[hour]
                ?.filterKeys { it in categoryKeys }
                ?.values
                ?.sum() ?: 0L
            hourMinutes[hour] = millis / 60_000f
        }
        val maxMinutes = maxOf(MIN_HOUR_MINUTES, hourMinutes.maxOrNull() ?: 0f)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = WidgetPalette.GRID
            pathEffect = DashPathEffect(floatArrayOf(2f * dp, 2f * dp), 0f)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WidgetPalette.TEXT_MUTED
            textSize = 11f * dp
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        for (tick in intArrayOf(0, 6, 12, 18)) {
            val centerX = (tick + 0.5f) * slot
            canvas.drawLine(centerX, plotTop, centerX, plotBottom, gridPaint)
            val label = if (tick == 0) "0" else String.format(java.util.Locale.US, "%02d", tick)
            canvas.drawText(
                axisLabel(label),
                centerX,
                labelHeight - 4f * dp,
                labelPaint
            )
        }

        // 每日目标：按 24 小时均摊，画一条水平虚线；没设置就不画。
        val targetMinutes = snapshot.dailyTargetMinutes
        if (targetMinutes > 0) {
            val perHour = targetMinutes / 24f
            val ratio = (perHour / maxMinutes).coerceIn(0f, 1f)
            if (ratio > 0f && ratio < 1f) {
                val y = plotBottom - ratio * plotHeight
                val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1f * dp
                    color = WidgetPalette.PRODUCTIVE
                    pathEffect = DashPathEffect(floatArrayOf(4f * dp, 3f * dp), 0f)
                }
                canvas.drawLine(0f, y, safeWidth.toFloat(), y, goalPaint)
            }
        }

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val barWidth = minOf(6f * dp, slot * 0.62f).coerceAtLeast(1f)
        val corner = 2f * dp

        for (hour in 0 until 24) {
            val totalMinutes = hourMinutes[hour]
            if (totalMinutes <= 0f) continue
            val barHeight = (totalMinutes / maxMinutes) * plotHeight
            if (barHeight < 1f) continue
            val left = hour * slot + (slot - barWidth) / 2f
            val right = left + barWidth
            val top = plotBottom - barHeight

            canvas.save()
            val clip = Path().apply {
                addRoundRect(
                    RectF(left, top - corner, right, plotBottom + corner),
                    corner,
                    corner,
                    Path.Direction.CW
                )
            }
            canvas.clipPath(clip)

            val segments = snapshot.hourly[hour].orEmpty()
            var cursorY = plotBottom
            for (category in snapshot.categories) {
                val millis = segments[category.key] ?: 0L
                if (millis <= 0L) continue
                val segmentMinutes = millis / 60_000f
                val segmentHeight = (segmentMinutes / maxMinutes) * plotHeight
                if (segmentHeight <= 0f) continue
                barPaint.color = category.color
                canvas.drawRect(left, cursorY - segmentHeight, right, cursorY, barPaint)
                cursorY -= segmentHeight
            }
            canvas.restore()
        }
        return bitmap
    }

    /** 图例：一行最多 [columns] 项，每项「圆点 + 类别名 + 时长」。 */
    fun legendRow(
        items: List<LegendItem>,
        widthPx: Int,
        heightPx: Int,
        columns: Int,
        dp: Float
    ): Bitmap {
        val safeWidth = widthPx.coerceAtLeast(1)
        val safeHeight = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(WidgetPalette.CARD)
        if (items.isEmpty()) return bitmap
        val columnWidth = safeWidth.toFloat() / columns.coerceAtLeast(1)
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 14f * dp
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val durationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f * dp
            color = WidgetPalette.TEXT_SECONDARY
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotRadius = 3f * dp
        val nameBaseline = safeHeight * 0.42f
        val durationBaseline = safeHeight * 0.86f
        val nameLeftPadding = 12f * dp

        items.forEachIndexed { index, item ->
            val left = index * columnWidth
            val maxNameWidth = columnWidth - nameLeftPadding - 2f * dp
            val maxDurationWidth = columnWidth - 2f * dp
            dotPaint.color = item.color
            canvas.drawCircle(
                left + 3f * dp,
                nameBaseline - 4f * dp,
                dotRadius,
                dotPaint
            )
            namePaint.color = item.color
            canvas.drawText(
                ellipsize(item.label, namePaint, maxNameWidth),
                left + nameLeftPadding,
                nameBaseline,
                namePaint
            )
            canvas.drawText(
                ellipsize(item.durationText, durationPaint, maxDurationWidth),
                left,
                durationBaseline,
                durationPaint
            )
        }
        return bitmap
    }

    /** 应用图标：圆角 10dp，按需缩放。 */
    fun appIcon(context: Context, packageName: String, sizePx: Int, cornerDp: Float, dp: Float): Bitmap? {
        val raw = try {
            val pm = context.packageManager
            pm.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        } ?: return null

        val size = sizePx.coerceAtLeast(1)
        val source = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val sourceCanvas = Canvas(source)
        raw.setBounds(0, 0, size, size)
        raw.draw(sourceCanvas)

        val rounded = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val roundedCanvas = Canvas(rounded)
        val radius = cornerDp * dp
        val path = Path().apply {
            addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW)
        }
        roundedCanvas.save()
        roundedCanvas.clipPath(path)
        roundedCanvas.drawBitmap(source, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        roundedCanvas.restore()
        source.recycle()
        return rounded
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f || text.isEmpty()) return text
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellipsisWidth = paint.measureText(ellipsis)
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + ellipsisWidth > maxWidth) {
            end--
        }
        return if (end <= 0) "" else text.substring(0, end) + ellipsis
    }
}
