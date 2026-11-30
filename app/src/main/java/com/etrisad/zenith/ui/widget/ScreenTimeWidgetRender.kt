package com.etrisad.zenith.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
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

    // 轴标签 11sp，画在基线下方、间隔 6dp（标签在网格下面而不是上面）。
    private const val CHART_AXIS_SP = 11f
    private const val CHART_LABEL_GAP_DP = 6f

    // 绘图区（网格）钉死在位图里：顶部 18dp、基线 105dp（绘图区高 87dp）。
    // 卡顶到柱图 ImageView 顶是 62dp，所以网格顶 80dp、基线 167dp，与设计尺寸
    // 位图总高 125dp，基线以下的 20dp 只放
    // 11sp 的 0/6/12/18 时标签 —— 不再拿整张 125dp 当绘图区。
    private const val CHART_PLOT_TOP_DP = 18f
    private const val CHART_PLOT_BOTTOM_DP = 105f

    private const val MIN_HOUR_MINUTES = 60f
    private const val GOAL_STROKE_DP = 1.2f
    private const val GRID_STROKE_DP = 1f
    private const val BAR_WIDTH_DP = 10f

    // 图例一格（4×2 与 4×4 共用同一张 item 布局）：
    // 圆点 ⌀6dp、距左 3dp；类别名 13sp 紧贴圆点右侧 3dp、与圆点垂直居中；
    // 时长 9sp 在名字正下方、左对齐名字；项与项之间 14dp，整格 wrap_content。
    const val LEGEND_DOT_DP = 6f
    const val LEGEND_NAME_SP = 13f
    const val LEGEND_DURATION_SP = 9f
    private const val DOT_GAP_DP = 3f
    private const val LEGEND_START_PAD_DP = 3f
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
     * 24 小时堆叠柱 + 网格 + 目标线（几何按设计尺寸）：
     * - 绘图区（网格）钉死在位图上部 **18dp → 105dp**（高 87dp）；位图高 125dp，
     *   基线以下那 20dp 只放轴标签；
     * - 竖轴刻度标签（0时/6时/12时/18时）画在**网格下方**、距基线 6dp，11sp、次文字色，
     *   分别居中对齐到 0/6/12/18 点的竖线（最左那条贴边时把字整体右移，不裁字）；
     * - 竖向虚线从绘图区顶端画到基线，落在 0/6/12/18/24 点的位置上（与标签同 x，
     *   最后一条 24 点收右边的口，右侧同样合围）；
     * - 横向 3 条虚线：顶部 / 中间 / 基线；
     * - 目标线按每日目标均摊到每小时，绿色虚线（#6DD19A）。
     * 柱子宽 min(10dp, 0.72·slot)、柱顶圆角 = 柱宽四分之一，按小时堆叠，颜色取切片自带的固定类别色。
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

        val gridStroke = GRID_STROKE_DP * dp

        // 轴标签的墨迹上沿：基线下方 6dp 起画，字底线留在 20dp 那条带子里。
        val ticks = intArrayOf(0, 6, 12, 18)
        val tickText = ticks.map { tick ->
            axisLabel(if (tick == 0) "0" else String.format(java.util.Locale.US, "%02d", tick))
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = CHART_AXIS_SP * dp
            typeface = regularTypeface()
            textAlign = Paint.Align.CENTER
        }
        val ink = Rect()
        var inkTop = 0
        for (text in tickText) {
            labelPaint.getTextBounds(text, 0, text.length, ink)
            inkTop = minOf(inkTop, ink.top)
        }
        val labelGap = CHART_LABEL_GAP_DP * dp

        // 绘图区固定 18dp–105dp；位图比它高的那 20dp 是给基线下方的轴标签的。
        val plotTop = CHART_PLOT_TOP_DP * dp
        val plotBottom = CHART_PLOT_BOTTOM_DP * dp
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
            strokeWidth = gridStroke
            color = palette.grid
            pathEffect = DashPathEffect(floatArrayOf(3f * dp, 3f * dp), 0f)
        }

        // 横向 3 条：顶、中、基线。
        val midY = (plotTop + plotBottom) / 2f
        for (y in floatArrayOf(plotTop, midY, plotBottom)) {
            canvas.drawLine(0f, y, bitmap.width.toFloat(), y, gridPaint)
        }

        // 竖向 5 条（0/6/12/18/24 点）+ 基线下方 4 个标签，两者同 x。
        for (boundary in intArrayOf(0, 6, 12, 18, 24)) {
            val x = boundary * slot
            canvas.drawLine(x, plotTop, x, plotBottom, gridPaint)
        }
        val labelBaseline = plotBottom + labelGap - inkTop
        ticks.forEachIndexed { index, tick ->
            val text = tickText[index]
            val half = labelPaint.measureText(text) / 2f
            val centerX = tick * slot
            val x = centerX.coerceIn(half, (bitmap.width - half).coerceAtLeast(half))
            canvas.drawText(text, x, labelBaseline, labelPaint)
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
        val barWidth = minOf(BAR_WIDTH_DP * dp, slot * 0.72f).coerceAtLeast(1f)

        for (hour in 0 until 24) {
            val totalMinutes = hourTotals[hour]
            if (totalMinutes <= 0f) continue
            val barHeight = (totalMinutes / maxMinutes) * plotHeight
            if (barHeight < 1f) continue
            val left = hour * slot + (slot - barWidth) / 2f
            val right = left + barWidth

            // 先把该小时的分段按「从基线往上」的顺序收集起来
            val segTops = ArrayList<Float>(slices.size)
            val segBottoms = ArrayList<Float>(slices.size)
            val segColors = ArrayList<Int>(slices.size)
            var cursorY = plotBottom
            slices.forEachIndexed { index, slice ->
                val segmentMinutes = sliceMinutes[hour][index]
                if (segmentMinutes <= 0f) return@forEachIndexed
                val segmentHeight = (segmentMinutes / maxMinutes) * plotHeight
                if (segmentHeight <= 0f) return@forEachIndexed
                segTops += cursorY - segmentHeight
                segBottoms += cursorY
                segColors += slice.color
                cursorY -= segmentHeight
            }
            if (segColors.isEmpty()) continue

            // 整根柱先按分段画成方角矩形，最后统一套一层「顶部圆角」的面罩。
            // 这样圆角半径只跟柱宽/柱高有关，不再受「最上面那一段有多高」影响——
            // 之前半径会被最上段的高度夹住，顶部那段只有 1~2px 的柱子就成了直角。
            val barTop = segTops[segColors.size - 1]
            val saveCount = canvas.saveLayer(
                left - 1f,
                barTop - 1f,
                right + 1f,
                plotBottom + 1f,
                null
            )
            for (i in segColors.indices) {
                barPaint.color = segColors[i]
                canvas.drawRect(left, segTops[i], right, segBottoms[i], barPaint)
            }

            // 面罩：整根柱的轮廓，上面两个角圆角、底部方角（DST_IN 只保留面罩内像素）。
            val radius = minOf(barWidth / 4f, barHeight)
            val silhouette = Path().apply {
                addRoundRect(
                    RectF(left, barTop, right, plotBottom),
                    floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
                    Path.Direction.CW
                )
            }
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = 0xFFFFFFFF.toInt()
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            canvas.drawPath(silhouette, maskPaint)
            canvas.restoreToCount(saveCount)
        }
        return bitmap
    }

    /**
     * 图例（4×2 与 4×4 共用同一张 item 布局）：
     * 每一格 = 「左边距 3dp + 圆点 ⌀6dp + 3dp + 右侧两行」，两行是
     * 类别名 13sp（字色 = 该类别自己的固定色，与圆点垂直居中）/ 时长 9sp
     * （#89 次文字色，在名字正下方、左对齐名字）。整格 wrap_content、按内容
     * 自然宽度从 LEFT 紧排，项与项之间固定 [ITEM_GAP_DP]，右边留白。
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
        durationSp: Float = LEGEND_DURATION_SP,
        nameBaselineRatio: Float = 0.45f,
        durationBaselineRatio: Float = 0.90f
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
            color = palette.legendDuration
            typeface = regularTypeface()
            textAlign = Paint.Align.LEFT
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotSize = LEGEND_DOT_DP * dp
        val dotRadius = dotSize / 2f
        val dotGap = DOT_GAP_DP * dp
        val itemGap = ITEM_GAP_DP * dp
        val startPad = LEGEND_START_PAD_DP * dp
        // 圆点 + 间距 = 文字相对格左的偏移
        val textOffset = startPad + dotSize + dotGap

        val nameBaseline = bitmap.height * nameBaselineRatio
        val durationBaseline = bitmap.height * durationBaselineRatio
        // 圆点与名字的字面（不是行框）垂直居中
        val dotCenterY = nameBaseline - nameSp * 0.72f * dp / 2f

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
            canvas.drawCircle(x + startPad + dotRadius, dotCenterY, dotRadius, dotPaint)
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
