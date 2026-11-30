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
 * 所有位图都是 ARGB_8888 且底色透明 —— 深浅两套配色下都不会在白卡/深卡之间露出白底。
 *
 * 分段条、图例、柱状图吃的都是同一份 [WidgetSlice] 列表（颜色也在里面，按名次给）。
 */
internal object ScreenTimeWidgetRender {

    private const val CHART_LABEL_DP = 13f
    private const val CHART_BOTTOM_PAD_DP = 2f
    private const val MIN_HOUR_MINUTES = 60f
    private const val GOAL_STROKE_DP = 1.2f
    private const val GRID_STROKE_DP = 1f
    private const val BAR_WIDTH_DP = 6f
    private const val BAR_CORNER_DP = 2f

    // 图例几何（对着掌心管家裁图量的）：圆点 ⌀4dp、类别名 14sp、时长 12sp、
    // 圆点与名字之间 4dp、项与项之间 14dp（名字到下一个名字约 24dp）。
    const val LEGEND_DOT_DP = 4f
    const val LEGEND_NAME_SP = 14f
    const val LEGEND_DURATION_SP = 12f
    private const val DOT_GAP_DP = 4f
    private const val ITEM_GAP_DP = 14f

    private fun bitmapOf(widthPx: Int, heightPx: Int): Bitmap =
        Bitmap.createBitmap(
            widthPx.coerceAtLeast(1),
            heightPx.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )

    private fun regularTypeface(): Typeface =
        Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    /**
     * 分段条：只画有效分段，不铺底 track；整条裁成圆角矩形（半径 = 高/2），
     * 所以两端是圆头、中间的分界是直角，最后一段的右端自然收圆。
     */
    fun segmentBar(slices: List<WidgetSlice>, widthPx: Int, heightPx: Int): Bitmap {
        val bitmap = bitmapOf(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val total = slices.sumOf { it.millis }
        if (slices.isEmpty() || total <= 0L) return bitmap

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
        slices.forEachIndexed { index, slice ->
            paint.color = slice.color
            val end = if (index == slices.lastIndex) {
                bitmap.width.toFloat()
            } else {
                cursor + bitmap.width * (slice.millis.toFloat() / total)
            }
            canvas.drawRect(cursor, 0f, end, bitmap.height.toFloat(), paint)
            cursor = end
        }
        canvas.restore()
        return bitmap
    }

    /**
     * 24 小时堆叠柱 + 网格 + 目标线：
     * - 竖向 4 条虚线，画在轴标签（0时/6时/12时/18时）正下方，跟标签同 x；
     * - 横向 3 条虚线：顶部 / 中间 / 基线；
     * - 目标线按每日目标均摊到每小时，绿色虚线（#6DD19A）。
     * 柱子宽 6dp、圆角 2dp，按小时堆叠，颜色仍取 [slices] 的名次色。
     */
    fun hourlyChart(
        snapshot: WidgetSnapshot,
        slices: List<WidgetSlice>,
        palette: WidgetPalette,
        widthPx: Int,
        heightPx: Int,
        dp: Float,
        axisLabel: (String) -> String
    ): Bitmap {
        val bitmap = bitmapOf(widthPx, heightPx)
        val canvas = Canvas(bitmap)

        val labelHeight = CHART_LABEL_DP * dp * 1.6f
        val plotTop = labelHeight
        val plotBottom = bitmap.height - CHART_BOTTOM_PAD_DP * dp
        val plotHeight = (plotBottom - plotTop).coerceAtLeast(1f)
        val slot = bitmap.width / 24f

        // 每个切片能吃到的原始类别：合并项含多个 key。
        val keyToSlice = HashMap<String, Int>()
        slices.forEachIndexed { index, slice ->
            slice.memberKeys.forEach { key -> keyToSlice[key] = index }
        }
        val sliceMinutes = Array(24) { FloatArray(slices.size) }
        for (hour in 0 until 24) {
            snapshot.hourly[hour]?.forEach { (key, millis) ->
                val index = keyToSlice[key] ?: return@forEach
                sliceMinutes[hour][index] += millis / 60_000f
            }
        }
        val hourTotals = FloatArray(24) { hour -> sliceMinutes[hour].sum() }
        val maxMinutes = maxOf(MIN_HOUR_MINUTES, hourTotals.maxOrNull() ?: 0f)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = GRID_STROKE_DP * dp
            color = palette.grid
            pathEffect = DashPathEffect(floatArrayOf(3f * dp, 3f * dp), 0f)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 11f * dp
            typeface = regularTypeface()
            textAlign = Paint.Align.CENTER
        }

        // 横向 3 条：顶、中、基线。
        val midY = (plotTop + plotBottom) / 2f
        for (y in floatArrayOf(plotTop, midY, plotBottom)) {
            canvas.drawLine(0f, y, bitmap.width.toFloat(), y, gridPaint)
        }

        // 竖向 4 条 + 轴标签，x 用标签自己的位置（6 小时一格里居中）。
        for (tick in intArrayOf(0, 6, 12, 18)) {
            val centerX = (tick + 0.5f) * slot
            canvas.drawLine(centerX, plotTop, centerX, plotBottom, gridPaint)
            val label = if (tick == 0) "0" else String.format(java.util.Locale.US, "%02d", tick)
            val text = axisLabel(label)
            val half = labelPaint.measureText(text) / 2f
            val x = centerX.coerceIn(half, (bitmap.width - half).coerceAtLeast(half))
            canvas.drawText(text, x, labelHeight - 4f * dp, labelPaint)
        }

        // 每日目标：按 24 小时均摊成每小时的「准点上限」，绿色虚线。
        val targetMinutes = snapshot.dailyTargetMinutes
        if (targetMinutes > 0) {
            val ratio = ((targetMinutes / 24f) / maxMinutes).coerceIn(0f, 1f)
            if (ratio > 0f && ratio < 1f) {
                val y = plotBottom - ratio * plotHeight
                val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = GOAL_STROKE_DP * dp
                    color = palette.goal
                    pathEffect = DashPathEffect(floatArrayOf(4f * dp, 3f * dp), 0f)
                }
                canvas.drawLine(0f, y, bitmap.width.toFloat(), y, goalPaint)
            }
        }

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val barWidth = minOf(BAR_WIDTH_DP * dp, slot * 0.62f).coerceAtLeast(1f)
        val corner = BAR_CORNER_DP * dp

        for (hour in 0 until 24) {
            val totalMinutes = hourTotals[hour]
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

            var cursorY = plotBottom
            slices.forEachIndexed { index, slice ->
                val segmentMinutes = sliceMinutes[hour][index]
                if (segmentMinutes <= 0f) return@forEachIndexed
                val segmentHeight = (segmentMinutes / maxMinutes) * plotHeight
                if (segmentHeight <= 0f) return@forEachIndexed
                barPaint.color = slice.color
                canvas.drawRect(left, cursorY - segmentHeight, right, cursorY, barPaint)
                cursorY -= segmentHeight
            }
            canvas.restore()
        }
        return bitmap
    }

    /**
     * 图例：[slices] 从左往右按内容自然宽度紧排，项与项之间固定 [ITEM_GAP_DP]，
     * 每项 = 「圆点（⌀4dp，与名字中线对齐）+ 右侧两行：类别名 14sp（字色 = 名次色）、
     * 时长 12sp（次文字色）」，时长与名字左对齐。整行靠左，右边留白。
     *
     * 内容总宽超过位图宽度时才按比例截断（名字与时长都 ellipsize end），
     * 保证任何时候都不会压到下一项。
     */
    fun legendRow(
        slices: List<WidgetSlice>,
        palette: WidgetPalette,
        widthPx: Int,
        heightPx: Int,
        dp: Float,
        nameSp: Float = LEGEND_NAME_SP,
        durationSp: Float = LEGEND_DURATION_SP
    ): Bitmap {
        val bitmap = bitmapOf(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        if (slices.isEmpty()) return bitmap

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = nameSp * dp
            typeface = regularTypeface()
            textAlign = Paint.Align.LEFT
        }
        val durationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = durationSp * dp
            color = palette.textSecondary
            typeface = regularTypeface()
            textAlign = Paint.Align.LEFT
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotSize = LEGEND_DOT_DP * dp
        val dotRadius = dotSize / 2f
        val dotGap = DOT_GAP_DP * dp
        val itemGap = ITEM_GAP_DP * dp
        val textOffset = dotSize + dotGap

        val nameBaseline = bitmap.height * 0.45f
        val durationBaseline = bitmap.height * 0.90f
        val dotCenterY = nameBaseline - nameSp * 0.42f * dp

        val width = bitmap.width.toFloat()
        val totalGap = itemGap * (slices.size - 1)
        val naturalText = slices.map {
            maxOf(namePaint.measureText(it.label), durationPaint.measureText(it.durationText))
        }
        val naturalTotal = naturalText.sum() + textOffset * slices.size + totalGap
        // 放得下就自然宽度；放不下就整体按比例收，绝不越界压到下一项。
        val scale = if (naturalTotal > width && naturalTotal > 0f) {
            val available = (width - totalGap - textOffset * slices.size).coerceAtLeast(1f)
            val naturalTextTotal = naturalText.sum().coerceAtLeast(1f)
            (available / naturalTextTotal).coerceAtMost(1f)
        } else {
            1f
        }

        var x = 0f
        slices.forEachIndexed { index, slice ->
            val textWidth = naturalText[index] * scale
            dotPaint.color = slice.color
            canvas.drawCircle(x + dotRadius, dotCenterY, dotRadius, dotPaint)
            namePaint.color = slice.color
            canvas.drawText(
                ellipsize(slice.label, namePaint, textWidth),
                x + textOffset,
                nameBaseline,
                namePaint
            )
            canvas.drawText(
                ellipsize(slice.durationText, durationPaint, textWidth),
                x + textOffset,
                durationBaseline,
                durationPaint
            )
            x += textOffset + textWidth + itemGap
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
