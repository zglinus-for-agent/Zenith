package com.etrisad.zenith.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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

/**
 * 「屏幕时间」桌面小部件（经典 RemoteViews，不用 Glance）。
 *
 * 同一个 provider 按 AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT 切两套布局：
 * >= 250dp 用 4×4（24 小时堆叠柱 + 应用榜），否则 4×2（分段条 + 图例）。
 */
class ScreenTimeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ScreenTimeWidgetUpdater.refreshAsync(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        ScreenTimeWidgetUpdater.refreshAsync(context, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ScreenTimeWidgetUpdater.refreshAsync(context)
        }
    }
}

internal object ScreenTimeWidgetUpdater {

    private const val TAG = "ScreenTimeWidget"
    private const val LARGE_MIN_HEIGHT_DP = 250
    private const val DEFAULT_WIDTH_DP = 276
    private const val HORIZONTAL_PADDING_DP = 16f
    private const val MIN_CONTENT_WIDTH_DP = 180f
    private const val COALESCE_WINDOW_MS = 3_000L

    private const val SMALL_LEGEND_LIMIT = 4
    private const val LARGE_LEGEND_LIMIT = 8
    private const val LEGEND_COLUMNS = 4

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastFullRefreshAt = 0L

    fun refreshAsync(context: Context, ids: IntArray? = null) {
        val appContext = context.applicationContext
        val explicitIds = ids?.takeIf { it.isNotEmpty() }?.copyOf()
        scope.launch {
            try {
                refreshNow(appContext, explicitIds)
            } catch (t: Throwable) {
                Log.w(TAG, "widget refresh failed", t)
            }
        }
    }

    suspend fun refreshNow(context: Context, ids: IntArray? = null) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val component = ComponentName(appContext, ScreenTimeWidgetProvider::class.java)
        val targetIds = ids?.takeIf { it.isNotEmpty() } ?: manager.getAppWidgetIds(component)
        if (targetIds.isEmpty()) return

        if (ids == null) {
            val now = System.currentTimeMillis()
            if (now - lastFullRefreshAt < COALESCE_WINDOW_MS) return
            lastFullRefreshAt = now
        }

        val snapshot = ScreenTimeWidgetData.load(appContext)
        for (id in targetIds) {
            try {
                val options = manager.getAppWidgetOptions(id)
                val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                val large = minHeight >= LARGE_MIN_HEIGHT_DP
                manager.updateAppWidget(id, buildViews(appContext, snapshot, large, minWidth))
            } catch (t: Throwable) {
                Log.w(TAG, "update widget $id failed", t)
            }
        }
    }

    private fun buildViews(
        context: Context,
        snapshot: WidgetSnapshot,
        large: Boolean,
        widthDp: Int
    ): RemoteViews {
        val layout = if (large) {
            R.layout.screen_time_widget_4x4
        } else {
            R.layout.screen_time_widget_4x2
        }
        val views = RemoteViews(context.packageName, layout)
        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
        bindHeader(context, views, snapshot)
        val density = context.resources.displayMetrics.density
        val bitmapScale = density.coerceIn(1.0f, 2.0f)
        val widthPx = contentWidthPx(widthDp, bitmapScale)
        if (large) {
            bindLargeBody(context, views, snapshot, widthPx, bitmapScale)
        } else {
            bindSmallBody(context, views, snapshot, widthPx, bitmapScale)
        }
        return views
    }

    private fun contentWidthPx(widthDp: Int, scale: Float): Int {
        val rawDp = widthDp.takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
        val contentDp = (rawDp - HORIZONTAL_PADDING_DP * 2).coerceAtLeast(MIN_CONTENT_WIDTH_DP)
        return (contentDp * scale).toInt().coerceAtLeast(1)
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

    private fun bindSmallBody(
        context: Context,
        views: RemoteViews,
        snapshot: WidgetSnapshot,
        widthPx: Int,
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
                snapshot.categories,
                widthPx,
                (12f * scale).toInt().coerceAtLeast(1)
            )
        )
        val items = legendItems(context, snapshot, SMALL_LEGEND_LIMIT)
        if (items.isEmpty()) {
            views.setViewVisibility(R.id.widget_legend, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_legend, View.VISIBLE)
            views.setImageViewBitmap(
                R.id.widget_legend,
                ScreenTimeWidgetRender.legendRow(
                    items,
                    widthPx,
                    (38f * scale).toInt().coerceAtLeast(1),
                    LEGEND_COLUMNS,
                    scale
                )
            )
        }
    }

    private fun bindLargeBody(
        context: Context,
        views: RemoteViews,
        snapshot: WidgetSnapshot,
        widthPx: Int,
        scale: Float
    ) {
        val legendRowHeight = (36f * scale).toInt().coerceAtLeast(1)
        if (!snapshot.hasUsageAccess) {
            // 没授权就什么都不画，避免用 0 或「暂无数据」把授权问题盖过去。
            views.setViewVisibility(R.id.widget_chart, View.GONE)
            views.setViewVisibility(R.id.widget_legend_row1, View.GONE)
            views.setViewVisibility(R.id.widget_legend_row2, View.GONE)
            views.setViewVisibility(R.id.widget_apps_block, View.GONE)
            return
        }
        if (!snapshot.hasData) {
            views.setViewVisibility(R.id.widget_chart, View.GONE)
            views.setViewVisibility(R.id.widget_legend_row1, View.GONE)
            views.setViewVisibility(R.id.widget_legend_row2, View.GONE)
            views.setViewVisibility(R.id.widget_apps_grid, View.GONE)
            views.setViewVisibility(R.id.widget_apps_empty, View.VISIBLE)
            return
        }

        views.setViewVisibility(R.id.widget_chart, View.VISIBLE)
        views.setImageViewBitmap(
            R.id.widget_chart,
            ScreenTimeWidgetRender.hourlyChart(
                snapshot,
                widthPx,
                (82f * scale).toInt().coerceAtLeast(1),
                scale
            ) { label -> context.getString(R.string.screen_time_widget_axis_hour, label) }
        )

        val items = legendItems(context, snapshot, LARGE_LEGEND_LIMIT)
        val firstRow = items.take(LEGEND_COLUMNS)
        val secondRow = items.drop(LEGEND_COLUMNS).take(LEGEND_COLUMNS)
        bindLegendRow(views, R.id.widget_legend_row1, firstRow, widthPx, legendRowHeight, scale)
        bindLegendRow(views, R.id.widget_legend_row2, secondRow, widthPx, legendRowHeight, scale)

        bindApps(context, views, snapshot, scale)
    }

    private fun bindLegendRow(
        views: RemoteViews,
        viewId: Int,
        items: List<ScreenTimeWidgetRender.LegendItem>,
        widthPx: Int,
        heightPx: Int,
        dp: Float
    ) {
        if (items.isEmpty()) {
            views.setViewVisibility(viewId, View.GONE)
            return
        }
        views.setViewVisibility(viewId, View.VISIBLE)
        views.setImageViewBitmap(
            viewId,
            ScreenTimeWidgetRender.legendRow(items, widthPx, heightPx, LEGEND_COLUMNS, dp)
        )
    }

    private fun bindApps(context: Context, views: RemoteViews, snapshot: WidgetSnapshot, scale: Float) {
        if (snapshot.apps.isEmpty()) {
            views.setViewVisibility(R.id.widget_apps_grid, View.GONE)
            views.setViewVisibility(R.id.widget_apps_empty, View.VISIBLE)
            return
        }
        views.setViewVisibility(R.id.widget_apps_grid, View.VISIBLE)
        views.setViewVisibility(R.id.widget_apps_empty, View.GONE)

        val iconSizePx = (40f * scale).toInt().coerceAtLeast(1)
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
                val icon = ScreenTimeWidgetRender.appIcon(context, app.packageName, iconSizePx, 10f, scale)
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
     * 图例按时长降序；超过上限时：
     * 1. 先保住「其他」（未分类）这一项；
     * 2. 内置四类优先保留，自定义类别先被合并（最小的先合并）；
     * 3. 合并出来的那一项叫「其余」，时长是剩余各项之和。
     */
    private fun legendItems(
        context: Context,
        snapshot: WidgetSnapshot,
        limit: Int
    ): List<ScreenTimeWidgetRender.LegendItem> {
        val all = snapshot.categories
        if (all.isEmpty()) return emptyList()
        val mapped = { category: WidgetCategory ->
            ScreenTimeWidgetRender.LegendItem(
                label = category.label,
                color = category.color,
                durationText = formatWidgetDuration(context, category.millis)
            )
        }
        if (all.size <= limit) return all.map(mapped)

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

        val result = ArrayList<ScreenTimeWidgetRender.LegendItem>(limit)
        kept.sortedByDescending { it.millis }.forEach { result.add(mapped(it)) }
        if (merged.isNotEmpty() && mergedMillis > 0L) {
            result.add(
                ScreenTimeWidgetRender.LegendItem(
                    label = context.getString(R.string.screen_time_widget_merged),
                    color = WidgetPalette.MERGED,
                    durationText = formatWidgetDuration(context, mergedMillis)
                )
            )
        }
        return result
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
