package com.etrisad.zenith.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.etrisad.zenith.MainActivity
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.AppCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 「屏幕时间」桌面小部件的共用刷新器（经典 RemoteViews，不用 Glance）。
 *
 * 一次刷新只采集一份 [WidgetSnapshot]，然后按 [ScreenTimeWidgetVariant] 分别渲染
 * 4×2（General）与 4×4（Details）两个入口。
 *
 * 几何全部照抄掌心管家布局 XML 的 dp/sp，位图按同样的 dp × density 生成，
 * ImageView 用 fitXY 1:1 贴回，所以不会被拉伸。
 *
 * 深浅配色在 [WidgetPalette.resolve] 里按系统 uiMode 选一套，这里负责把
 * 背景 shape 与各 TextView 的字色都改成那套 —— RemoteViews 拿不到 Compose 主题。
 */
internal object ScreenTimeWidgetUpdater {

    private const val TAG = "ScreenTimeWidget"
    private const val DEFAULT_WIDTH_DP = 276f
    private const val MIN_CONTENT_WIDTH_DP = 120f
    private const val COALESCE_WINDOW_MS = 3_000L
    private const val LEGEND_COLUMNS = 4

    // 头部的 13dp 内边距在布局 XML 里，这里只放位图宽度要用到的左右合计

    // 4×2：分段条 6dp，左右各 16dp；图例 38dp，左 13dp / 右 16dp
    private const val SEGMENT_BAR_INSET_DP = 32f
    private const val SEGMENT_BAR_HEIGHT_DP = 6f
    private const val LEGEND_4X2_INSET_DP = 29f
    private const val LEGEND_4X2_HEIGHT_DP = 38f

    // 4×4：柱状图 125dp，左 13dp / 右 16dp；图例一行 24dp，左右各 13dp
    private const val CHART_INSET_DP = 29f
    private const val CHART_HEIGHT_DP = 125f
    private const val LEGEND_4X4_INSET_DP = 26f
    private const val LEGEND_4X4_HEIGHT_DP = 24f

    // 图例字号：4×2 的 38dp 行用 14 / 12，4×4 的 24dp 行用 12 / 10（否则会裁字）
    private const val LEGEND_4X2_NAME_SP = 14f
    private const val LEGEND_4X2_DURATION_SP = 12f
    private const val LEGEND_4X4_NAME_SP = 12f
    private const val LEGEND_4X4_DURATION_SP = 10f

    // 4×4 底部块：图标 40dp、圆角 10dp
    private const val APP_ICON_DP = 40f
    private const val APP_ICON_CORNER_DP = 10f

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastFullRefreshAt = 0L

    /** 两个布局都有的主文字控件。 */
    private val BASE_PRIMARY_IDS = intArrayOf(
        R.id.widget_header_title,
        R.id.widget_value_hours,
        R.id.widget_value_minutes
    )

    /** 4×4 独有：应用名也是主文字色。 */
    private val APP_NAME_IDS = intArrayOf(
        R.id.widget_app1_name,
        R.id.widget_app2_name,
        R.id.widget_app3_name,
        R.id.widget_app4_name,
        R.id.widget_app5_name,
        R.id.widget_app6_name
    )

    private val BASE_UNIT_IDS = intArrayOf(
        R.id.widget_value_hours_unit,
        R.id.widget_value_minutes_unit
    )

    /** 两个布局都有的次文字控件。 */
    private val BASE_SECONDARY_IDS = intArrayOf(
        R.id.widget_value_placeholder
    )

    /** 4×4 独有：时长与「暂无数据」用次文字色。 */
    private val APP_SECONDARY_IDS = intArrayOf(
        R.id.widget_app1_time,
        R.id.widget_app2_time,
        R.id.widget_app3_time,
        R.id.widget_app4_time,
        R.id.widget_app5_time,
        R.id.widget_app6_time,
        R.id.widget_apps_empty
    )

    // ---------------------------------------------------------------- 入口

    /** 刷新两个 provider 的全部实例（应用启动 / 回到前台 / 换机重启等）。 */
    fun refreshAsync(context: Context, ids: IntArray? = null) {
        launch(context, null, ids)
    }

    /** 只刷新某一个尺寸的全部实例（AppWidgetProvider.onUpdate / options 变化）。 */
    fun refreshAsync(context: Context, variant: ScreenTimeWidgetVariant, ids: IntArray? = null) {
        launch(context, variant, ids)
    }

    private fun launch(context: Context, variant: ScreenTimeWidgetVariant?, ids: IntArray?) {
        val appContext = context.applicationContext
        val explicitIds = ids?.takeIf { it.isNotEmpty() }?.copyOf()
        scope.launch {
            try {
                refreshInternal(appContext, variant, explicitIds)
            } catch (t: Throwable) {
                Log.w(TAG, "widget refresh failed", t)
            }
        }
    }

    suspend fun refreshNow(context: Context) {
        refreshInternal(context, null, null)
    }

    suspend fun refreshNow(context: Context, variant: ScreenTimeWidgetVariant, ids: IntArray?) {
        refreshInternal(context, variant, ids)
    }

    private suspend fun refreshInternal(
        context: Context,
        variant: ScreenTimeWidgetVariant?,
        ids: IntArray?
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return

        val candidates: List<ScreenTimeWidgetVariant> = if (variant != null) {
            listOf(variant)
        } else {
            ScreenTimeWidgetVariant.entries
        }
        val targets = ArrayList<Pair<ScreenTimeWidgetVariant, IntArray>>(candidates.size)
        for (candidate in candidates) {
            val idList = if (ids != null && ids.isNotEmpty()) {
                ids
            } else {
                manager.getAppWidgetIds(ComponentName(appContext, candidate.providerClass))
            }
            if (idList.isNotEmpty()) targets.add(candidate to idList)
        }
        if (targets.isEmpty()) return

        // 全量刷新做一个 3s 合并窗口：两个 provider 各自的 MY_PACKAGE_REPLACED、
        // 或前台回调连点，都只真正刷一次。
        if (variant == null) {
            val now = System.currentTimeMillis()
            if (now - lastFullRefreshAt < COALESCE_WINDOW_MS) return
            lastFullRefreshAt = now
        }

        val snapshot = ScreenTimeWidgetData.load(appContext)
        val palette = WidgetPalette.resolve(appContext)
        for ((targetVariant, targetIds) in targets) {
            // 同一次刷新里，分段条 / 图例 / 柱状图共用这一份有序切片。
            val slices = orderedSlices(appContext, snapshot, targetVariant.legendLimit)
            for (id in targetIds) {
                try {
                    val options = manager.getAppWidgetOptions(id)
                    val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                    manager.updateAppWidget(
                        id,
                        buildViews(appContext, snapshot, slices, palette, targetVariant, widthDp)
                    )
                } catch (t: Throwable) {
                    Log.w(TAG, "update widget $id failed", t)
                }
            }
        }
    }

    // ---------------------------------------------------------------- 渲染

    private fun buildViews(
        context: Context,
        snapshot: WidgetSnapshot,
        slices: List<WidgetSlice>,
        palette: WidgetPalette,
        variant: ScreenTimeWidgetVariant,
        widthDp: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, variant.layoutRes)
        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
        applyPalette(views, palette, variant)
        bindHeader(context, views, snapshot)
        // 位图按真实 density 生成、ImageView 用 fitXY 1:1 贴回。以前钳到 2x 再被拉伸到
        // 3x，字被「加粗」、圆点看着变大、分段条看着变粗 —— 就是这个原因。
        val scale = context.resources.displayMetrics.density
        when (variant) {
            ScreenTimeWidgetVariant.GENERAL ->
                bindGeneral(views, snapshot, slices, palette, widthDp, scale)

            ScreenTimeWidgetVariant.DETAILS ->
                bindDetails(context, views, snapshot, slices, palette, widthDp, scale)
        }
        return views
    }

    /**
     * 深色卡 / 深色底块 / 两套字色，全在这一处落到 RemoteViews 上。
     * 字色走 setInt("setTextColor") 而不是 RemoteViews.setTextColor —— 后者 API 31 才有，
     * 本工程 minSdk 30，走反射式 setInt 在 30/31+ 上行为一致。
     */
    private fun applyPalette(
        views: RemoteViews,
        palette: WidgetPalette,
        variant: ScreenTimeWidgetVariant
    ) {
        views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardBackgroundRes)
        BASE_PRIMARY_IDS.forEach { views.setInt(it, "setTextColor", palette.textPrimary) }
        BASE_UNIT_IDS.forEach { views.setInt(it, "setTextColor", palette.textUnit) }
        BASE_SECONDARY_IDS.forEach { views.setInt(it, "setTextColor", palette.textSecondary) }
        if (variant == ScreenTimeWidgetVariant.DETAILS) {
            views.setInt(
                R.id.widget_apps_block,
                "setBackgroundResource",
                palette.panelBackgroundRes
            )
            APP_NAME_IDS.forEach { views.setInt(it, "setTextColor", palette.textPrimary) }
            APP_SECONDARY_IDS.forEach { views.setInt(it, "setTextColor", palette.textSecondary) }
        }
    }

    private fun bindHeader(context: Context, views: RemoteViews, snapshot: WidgetSnapshot) {
        val numbers = intArrayOf(
            R.id.widget_value_hours,
            R.id.widget_value_hours_unit,
            R.id.widget_value_minutes,
            R.id.widget_value_minutes_unit
        )
        if (!snapshot.hasUsageAccess) {
            numbers.forEach { views.setViewVisibility(it, View.GONE) }
            views.setViewVisibility(R.id.widget_value_placeholder, View.VISIBLE)
            views.setTextViewText(
                R.id.widget_value_placeholder,
                context.getString(R.string.screen_time_widget_no_permission)
            )
            return
        }

        val totalMinutes = snapshot.totalMillis / 60_000L
        if (totalMinutes <= 0L) {
            numbers.forEach { views.setViewVisibility(it, View.GONE) }
            views.setViewVisibility(R.id.widget_value_placeholder, View.VISIBLE)
            val text = if (snapshot.totalMillis > 0L) {
                context.getString(R.string.screen_time_widget_less_than_minute)
            } else {
                context.getString(R.string.screen_time_widget_no_data)
            }
            views.setTextViewText(R.id.widget_value_placeholder, text)
            return
        }

        views.setViewVisibility(R.id.widget_value_placeholder, View.GONE)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        if (hours > 0L) {
            views.setViewVisibility(R.id.widget_value_hours, View.VISIBLE)
            views.setViewVisibility(R.id.widget_value_hours_unit, View.VISIBLE)
            views.setTextViewText(R.id.widget_value_hours, hours.toString())
        } else {
            views.setViewVisibility(R.id.widget_value_hours, View.GONE)
            views.setViewVisibility(R.id.widget_value_hours_unit, View.GONE)
        }
        if (minutes > 0L) {
            views.setViewVisibility(R.id.widget_value_minutes, View.VISIBLE)
            views.setViewVisibility(R.id.widget_value_minutes_unit, View.VISIBLE)
            views.setTextViewText(R.id.widget_value_minutes, minutes.toString())
        } else {
            views.setViewVisibility(R.id.widget_value_minutes, View.GONE)
            views.setViewVisibility(R.id.widget_value_minutes_unit, View.GONE)
        }
    }

    /** 4×2：分段条 + 图例（同一份 [slices]）。 */
    private fun bindGeneral(
        views: RemoteViews,
        snapshot: WidgetSnapshot,
        slices: List<WidgetSlice>,
        palette: WidgetPalette,
        widthDp: Int,
        scale: Float
    ) {
        if (!snapshot.hasData) {
            views.setViewVisibility(R.id.widget_segment_bar, View.GONE)
            views.setViewVisibility(R.id.widget_legend, View.GONE)
            return
        }

        views.setViewVisibility(R.id.widget_segment_bar, View.VISIBLE)
        views.setImageViewBitmap(
            R.id.widget_segment_bar,
            ScreenTimeWidgetRender.segmentBar(
                slices,
                contentWidthPx(widthDp, SEGMENT_BAR_INSET_DP, scale),
                dpPx(SEGMENT_BAR_HEIGHT_DP, scale)
            )
        )

        if (slices.isEmpty()) {
            views.setViewVisibility(R.id.widget_legend, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_legend, View.VISIBLE)
        views.setImageViewBitmap(
            R.id.widget_legend,
            ScreenTimeWidgetRender.legendRow(
                slices,
                palette = palette,
                widthPx = contentWidthPx(widthDp, LEGEND_4X2_INSET_DP, scale),
                heightPx = dpPx(LEGEND_4X2_HEIGHT_DP, scale),
                dp = scale,
                nameSp = LEGEND_4X2_NAME_SP,
                durationSp = LEGEND_4X2_DURATION_SP
            )
        )
    }

    /** 4×4：柱状图 + 图例（同一份 [slices]）+ 3 列应用网格。 */
    private fun bindDetails(
        context: Context,
        views: RemoteViews,
        snapshot: WidgetSnapshot,
        slices: List<WidgetSlice>,
        palette: WidgetPalette,
        widthDp: Int,
        scale: Float
    ) {
        val chartId = R.id.widget_chart
        val row1Id = R.id.widget_legend_row1
        val blockId = R.id.widget_apps_block

        if (!snapshot.hasUsageAccess) {
            // 没授权就什么都不画，避免用 0 或「暂无数据」把授权问题盖过去。
            listOf(chartId, row1Id, blockId).forEach {
                views.setViewVisibility(it, View.GONE)
            }
            return
        }

        if (!snapshot.hasData) {
            listOf(chartId, row1Id).forEach { views.setViewVisibility(it, View.GONE) }
            views.setViewVisibility(blockId, View.VISIBLE)
            views.setViewVisibility(R.id.widget_apps_grid, View.GONE)
            views.setViewVisibility(R.id.widget_apps_empty, View.VISIBLE)
            return
        }

        views.setViewVisibility(chartId, View.VISIBLE)
        // 柱状图是最大的一张位图（3x 下约 1.5MB，RemoteViews 走 Binder 不划算），
        // 仍旧压在 2x 以内；它只有细线和 11sp 轴标签，被拉伸看不出来。
        val chartScale = scale.coerceAtMost(2f)
        views.setImageViewBitmap(
            chartId,
            ScreenTimeWidgetRender.hourlyChart(
                snapshot,
                slices,
                palette,
                contentWidthPx(widthDp, CHART_INSET_DP, chartScale),
                dpPx(CHART_HEIGHT_DP, chartScale),
                chartScale
            ) { label -> context.getString(R.string.screen_time_widget_axis_hour, label) }
        )

        // 图例固定一行 4 项；类别不足 4 个时只画出来的那几格，整行高度保留、底块仍贴底。
        views.setViewVisibility(
            row1Id,
            if (slices.isEmpty()) View.INVISIBLE else View.VISIBLE
        )
        if (slices.isNotEmpty()) {
            views.setImageViewBitmap(
                row1Id,
                ScreenTimeWidgetRender.legendRow(
                    slices.take(LEGEND_COLUMNS),
                    palette = palette,
                    widthPx = contentWidthPx(widthDp, LEGEND_4X4_INSET_DP, scale),
                    heightPx = dpPx(LEGEND_4X4_HEIGHT_DP, scale),
                    dp = scale,
                    nameSp = LEGEND_4X4_NAME_SP,
                    durationSp = LEGEND_4X4_DURATION_SP
                )
            )
        }

        views.setViewVisibility(blockId, View.VISIBLE)
        bindApps(context, views, snapshot, scale)
    }

    private fun bindApps(
        context: Context,
        views: RemoteViews,
        snapshot: WidgetSnapshot,
        scale: Float
    ) {
        if (snapshot.apps.isEmpty()) {
            views.setViewVisibility(R.id.widget_apps_grid, View.GONE)
            views.setViewVisibility(R.id.widget_apps_empty, View.VISIBLE)
            return
        }
        views.setViewVisibility(R.id.widget_apps_grid, View.VISIBLE)
        views.setViewVisibility(R.id.widget_apps_empty, View.GONE)

        val iconSizePx = dpPx(APP_ICON_DP, scale)
        val cells = arrayOf(
            Triple(R.id.widget_app1_icon, R.id.widget_app1_name, R.id.widget_app1_time),
            Triple(R.id.widget_app2_icon, R.id.widget_app2_name, R.id.widget_app2_time),
            Triple(R.id.widget_app3_icon, R.id.widget_app3_name, R.id.widget_app3_time),
            Triple(R.id.widget_app4_icon, R.id.widget_app4_name, R.id.widget_app4_time),
            Triple(R.id.widget_app5_icon, R.id.widget_app5_name, R.id.widget_app5_time),
            Triple(R.id.widget_app6_icon, R.id.widget_app6_name, R.id.widget_app6_time)
        )
        cells.forEachIndexed { index, (iconId, nameId, timeId) ->
            val app = snapshot.apps.getOrNull(index)
            if (app == null) {
                views.setViewVisibility(iconId, View.INVISIBLE)
                views.setTextViewText(nameId, "")
                views.setTextViewText(timeId, "")
            } else {
                val icon = ScreenTimeWidgetRender.appIcon(
                    context,
                    app.packageName,
                    iconSizePx,
                    APP_ICON_CORNER_DP,
                    scale
                )
                if (icon != null) {
                    views.setImageViewBitmap(iconId, icon)
                } else {
                    views.setImageViewResource(iconId, R.mipmap.ic_launcher)
                }
                views.setViewVisibility(iconId, View.VISIBLE)
                views.setTextViewText(nameId, app.label)
                views.setTextViewText(timeId, formatWidgetDuration(context, app.millis))
            }
        }
    }

    /**
     * 分段条 / 图例 / 柱状图共用的**唯一**有序列表：
     * 1. 数据层已按时长降序；
     * 2. 超过上限时先保住「其他」（未分类），再保内置四类，自定义类别里最小的先被合并；
     * 3. 合并出来的那一项叫「其余」，时长是剩余各项之和，排在最后；
     * 4. 最后按位置给色：第 1 名蓝、第 2 名橙、第 3 名绿、第 4 名及以后灰。
     */
    private fun orderedSlices(
        context: Context,
        snapshot: WidgetSnapshot,
        limit: Int
    ): List<WidgetSlice> {
        val all = snapshot.categories
        if (all.isEmpty()) return emptyList()

        fun sliceOf(category: WidgetCategory, index: Int): WidgetSlice = WidgetSlice(
            key = category.key,
            label = category.label,
            color = WidgetPalette.rankColor(index),
            millis = category.millis,
            durationText = formatWidgetDuration(context, category.millis),
            memberKeys = setOf(category.key)
        )

        if (all.size <= limit) return all.mapIndexed { index, category -> sliceOf(category, index) }

        val budget = (limit - 1).coerceAtLeast(0)
        val builtInIds = setOf(
            AppCategory.PRODUCTIVE.id,
            AppCategory.SOCIAL.id,
            AppCategory.LEISURE.id,
            AppCategory.UTILITIES.id
        )
        val kept = ArrayList<WidgetCategory>(limit)
        all.firstOrNull { it.key == AppCategory.UNCATEGORIZED.id }?.let { kept.add(it) }
        all.filter { it.key in builtInIds }.forEach { if (kept.size < budget) kept.add(it) }
        all.filter { it.key !in builtInIds && it.key != AppCategory.UNCATEGORIZED.id }
            .forEach { if (kept.size < budget) kept.add(it) }

        val keptKeys = kept.map { it.key }.toSet()
        val merged = all.filter { it.key !in keptKeys }
        val mergedMillis = merged.sumOf { it.millis }

        val result = ArrayList<WidgetSlice>(limit)
        kept.sortedByDescending { it.millis }
            .forEach { result.add(sliceOf(it, result.size)) }
        if (merged.isNotEmpty() && mergedMillis > 0L) {
            result.add(
                WidgetSlice(
                    key = WidgetSlice.MERGED_KEY,
                    label = context.getString(R.string.screen_time_widget_merged),
                    color = WidgetPalette.rankColor(result.size),
                    millis = mergedMillis,
                    durationText = formatWidgetDuration(context, mergedMillis),
                    memberKeys = merged.map { it.key }.toSet()
                )
            )
        }
        return result
    }

    // ---------------------------------------------------------------- 尺寸

    private fun dpPx(dp: Float, scale: Float): Int = (dp * scale).roundToInt().coerceAtLeast(1)

    private fun contentWidthPx(widthDp: Int, insetDp: Float, scale: Float): Int {
        val raw = widthDp.takeIf { it > 0 }?.toFloat() ?: DEFAULT_WIDTH_DP
        val contentDp = (raw - insetDp).coerceAtLeast(MIN_CONTENT_WIDTH_DP)
        return (contentDp * scale).roundToInt().coerceAtLeast(1)
    }

    private fun launchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
