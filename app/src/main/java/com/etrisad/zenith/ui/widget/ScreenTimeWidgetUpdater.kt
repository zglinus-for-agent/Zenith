package com.etrisad.zenith.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.etrisad.zenith.MainActivity
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.util.ScreenUsageHelper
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
 * 几何全部按设计尺寸 dp/sp，位图按同样的 dp × density 生成，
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

    // 4×4：柱状图 125dp（位图里绘图区 18–105dp），左 13dp / 右 16dp；图例一行 36dp，左右各 13dp
    private const val CHART_INSET_DP = 29f
    private const val CHART_HEIGHT_DP = 125f
    private const val LEGEND_4X4_INSET_DP = 26f
    private const val LEGEND_4X4_HEIGHT_DP = 36f

    // 图例字号不在这里定：4×2 与 4×4 共用同一张 item，
    // 名称 13sp / 时长 9sp 只在 ScreenTimeWidgetRender 里有一份（legendRow 的默认值）。

    // 4×4 底部块：图标 27dp、圆角 10dp
    private const val APP_ICON_DP = 27f
    private const val APP_ICON_CORNER_DP = 10f

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastFullRefreshAt = 0L

    /**
     * 上一轮扫描看到的前台包名；是「回到桌面」判定的另一半。
     * `null` = 还不知道（进程刚起来），此时第一次探测只要数据变了就照画，不算「回来」。
     */
    @Volatile
    private var lastForegroundPkg: String? = null

    /** 已画出去的那份数据的指纹，用来判断「这一分钟有没有新东西可画」。 */
    @Volatile
    private var lastDrawnFingerprint: Int? = null

    /** 桌面包集合，解析一次就够（换桌面/装新桌面时才需要重来，代价可忽略）。 */
    @Volatile
    private var homePackages: Set<String>? = null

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

    /**
     * 刷新两个 provider 的全部实例（应用启动 / 回到前台 / 换机重启等）。
     * [force] = true 时先丢掉采集器的**结果缓存**再重算：用户刚在应用里看过数字、
     * 切回桌面却发现小部件没变，多半就是吃了这份缓存。
     *
     * 这里用的是 [ScreenUsageHelper.invalidateResultCache] 而不是 `clearCache()`：
     * 前者只丢结果、保留增量账本（下一次从上次扫描截止点接着累加，代价≈这一分钟的事件），
     * 后者是口径变更用的「连增量状态一起丢、下次全量重扫」。force 只表示「现在就要新数」，
     * 口径没变，没有理由把整天的账本扔掉重扫 —— 那正是「越到晚上每次越贵」的来源。
     */
    fun refreshAsync(context: Context, ids: IntArray? = null, force: Boolean = false) {
        launch(context, null, ids, force)
    }

    /** 只刷新某一个尺寸的全部实例（AppWidgetProvider.onUpdate / options 变化）。 */
    fun refreshAsync(
        context: Context,
        variant: ScreenTimeWidgetVariant,
        ids: IntArray? = null,
        force: Boolean = false
    ) {
        launch(context, variant, ids, force)
    }

    /**
     * 60 秒一次的**探针**：只重扫一遍「前台是谁 + 今天的数」，**不再无条件重绘**。
     *
     * 重绘条件（见方法体）：
     * - 刚刚从别的应用回到桌面 —— 这是用户真正会看小部件的时刻，必须是最新值；
     * - 或者人已经在桌面、而数据确实变了（比如上一段会话迟到的收口）。
     *
     * 其余情况（人还在别的应用里、或一直停在桌面且数没变）只扫描不重绘：小部件看不见，
     * 画了也是白画。用 [ScreenUsageHelper.invalidateResultCache] 而不是缓存，
     * 是为了让「前台」和「时长」都来自本轮扫描，而不是上一分钟的旧账。
     */
    fun probeAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                // 没装小部件就别扫：探针的全部意义是「回到桌面时那张图要是新的」。
                val manager = AppWidgetManager.getInstance(appContext)
                val installed = ScreenTimeWidgetVariant.entries.any { variant ->
                    manager.getAppWidgetIds(ComponentName(appContext, variant.providerClass)).isNotEmpty()
                }
                if (!installed) {
                    Log.i(TAG, "probe: no widget installed, skip")
                    trace(appContext, "probe: no widget installed, skip")
                    return@launch
                }
                ScreenUsageHelper.invalidateResultCache()
                val snapshot = ScreenTimeWidgetData.load(appContext)
                val foreground = ScreenUsageHelper.lastForegroundPackage()
                val previous = lastForegroundPkg
                val onHome = isHomeForeground(appContext, foreground)
                val cameHome = onHome && previous != null && !isHomeForeground(appContext, previous)
                val dataChanged = snapshot.hashCode() != lastDrawnFingerprint
                lastForegroundPkg = foreground
                if (!cameHome && !(onHome && dataChanged)) {
                    Log.i(
                        TAG,
                        "probe: no redraw foreground=${foreground ?: "-"} onHome=$onHome changed=$dataChanged"
                    )
                    trace(
                        appContext,
                        "skip fg=$foreground prev=$previous onHome=$onHome came=$cameHome " +
                            "changed=$dataChanged homes=${homePackagesSnapshot(appContext)}"
                    )
                    return@launch
                }
                trace(
                    appContext,
                    "DRAW fg=$foreground prev=$previous onHome=$onHome came=$cameHome changed=$dataChanged"
                )
                Log.i(
                    TAG,
                    "probe: redraw cameHome=$cameHome onHome=$onHome changed=$dataChanged"
                )
                refreshInternal(appContext, null, null, force = false)
            } catch (t: Throwable) {
                Log.w(TAG, "probe failed", t)
            }
        }
    }

    private fun launch(
        context: Context,
        variant: ScreenTimeWidgetVariant?,
        ids: IntArray?,
        force: Boolean = false
    ) {
        val appContext = context.applicationContext
        val explicitIds = ids?.takeIf { it.isNotEmpty() }?.copyOf()
        scope.launch {
            try {
                refreshInternal(appContext, variant, explicitIds, force)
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
        ids: IntArray?,
        force: Boolean = false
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
            if (!force && now - lastFullRefreshAt < COALESCE_WINDOW_MS) return
            lastFullRefreshAt = now
        }

        if (force) {
            // force = 「现在就要新数」，不是「口径变了」：只丢结果缓存，增量账本接着用。
            // 口径变更（隐私包 / 排除应用 / 日切时间）走 ScreenUsageHelper.clearCache()。
            ScreenUsageHelper.invalidateResultCache()
        }

        // 采集只走 ScreenUsageHelper 这一条口径；小部件允许吃它的 60s 缓存，
        // 所以这里拿到的数据最多比「此刻」旧 60s（30 分钟定时刷新和回前台刷新都不受影响）。
        val snapshot = ScreenTimeWidgetData.load(appContext)
        // 顺手记下「这一轮扫描看到的真实前台」，给 [probeAsync] 的「回到桌面」判定用。
        lastForegroundPkg = ScreenUsageHelper.lastForegroundPackage()
        trace(appContext, "refresh force=$force fg=$lastForegroundPkg")
        // 口径出问题时不许静默：事件流读失败、总量超上限被裁剪等都会落一条 notes。
        for (note in snapshot.notes) {
            Log.w(TAG, "data note: $note")
        }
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
        lastDrawnFingerprint = snapshot.hashCode()
    }

    /** 前台是不是桌面。桌面包集合解析失败时按「不是」处理：宁可少刷，不可乱刷。 */
    private fun isHomeForeground(context: Context, pkg: String?): Boolean {
        if (pkg.isNullOrEmpty()) return false
        val cached = homePackages ?: resolveHomePackages(context).also { homePackages = it }
        return pkg in cached
    }

    private fun resolveHomePackages(context: Context): Set<String> {
        val out = LinkedHashSet<String>(2)
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        // 1) 默认桌面：最准的一路
        try {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { out += it }
        } catch (t: Throwable) {
            Log.w(TAG, "resolve default home failed", t)
        }
        // 2) 所有声明过 HOME 的包（不少 ROM 的默认标记不落在 MATCH_DEFAULT_ONLY 上）
        try {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { out += it }
        } catch (t: Throwable) {
            Log.w(TAG, "query home packages failed", t)
        }
        if (out.isEmpty()) Log.w(TAG, "home packages empty: 回桌面判定会失效")
        return out
    }

    /** 采样时把桌面包集合带出去，便于现场核对（只在诊断日志里用）。 */
    private fun homePackagesSnapshot(context: Context): Set<String> =
        homePackages ?: resolveHomePackages(context).also { homePackages = it }

    /**
     * 现场取证：把探针每轮的判定写到**外部私有目录**，`adb pull` 就能看。
     * 本机 logcat 对第三方应用不可读（连 shell 的 log 都进不了缓冲区），只能落文件。
     */
    private fun trace(context: Context, line: String) {
        try {
            val dir = context.getExternalFilesDir(null) ?: return
            val file = java.io.File(dir, "widget_probe.log")
            if (file.length() > 512 * 1024) file.delete()
            file.appendText(
                java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US)
                    .format(java.util.Date()) + " " + line + "\n"
            )
        } catch (_: Throwable) {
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
     * 颜色不再运行时下发：卡片/底块/字色全部走 @color 资源（values-night 自动反色），
     * 布局里就是 @color/widget_card_bg 这类引用。原因：RemoteViews 的
     * setInt("setBackgroundResource") 依赖方法是否 @RemotableViewMethod，
     * 在真机上不生效（卡片变透明、底块留白），所以改成资源层解决。
     */
    @Suppress("UNUSED_PARAMETER")
    private fun applyPalette(
        views: RemoteViews,
        palette: WidgetPalette,
        variant: ScreenTimeWidgetVariant
    ) {
        // 故意留空：配色由 XML 资源按 night 配置解析。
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
                dp = scale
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
                    // 4×4 图例行只有 36dp，文字按 0.34 / 0.79 基线整体上移约 4dp，
                    // 与卡片其余部分的光学重心对齐（4×2 的 38dp 行不动）。
                    nameBaselineRatio = 0.34f,
                    durationBaselineRatio = 0.79f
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
     * 4. 颜色**不按名次**：每项都用它自己类别的固定色（WidgetCategoryColor），
     *    「其余」固定浅灰。排名只影响顺序，不影响颜色。
     */
    private fun orderedSlices(
        context: Context,
        snapshot: WidgetSnapshot,
        limit: Int
    ): List<WidgetSlice> {
        val all = snapshot.categories
        if (all.isEmpty()) return emptyList()

        fun sliceOf(category: WidgetCategory): WidgetSlice = WidgetSlice(
            key = category.key,
            label = category.label,
            color = category.color,
            millis = category.millis,
            durationText = formatWidgetDuration(context, category.millis),
            memberKeys = setOf(category.key)
        )

        if (all.size <= limit) return all.map { category -> sliceOf(category) }

        // 只按时间取前 limit-1 名，剩下的并成「其余」。
        // 之前是「先保未分类、再保内置四类、最后才轮到自定义类别」，
        // 结果自定义类别（比如「游戏」）时长再长也会被并进「其余」——那是错的。
        val budget = (limit - 1).coerceAtLeast(0)
        val kept = ArrayList<WidgetCategory>(limit)
        all.take(budget).forEach { kept.add(it) }

        val keptKeys = kept.map { it.key }.toSet()
        val merged = all.filter { it.key !in keptKeys }
        val mergedMillis = merged.sumOf { it.millis }

        val result = ArrayList<WidgetSlice>(limit)
        kept.sortedByDescending { it.millis }
            .forEach { result.add(sliceOf(it)) }
        if (merged.isNotEmpty() && mergedMillis > 0L) {
            result.add(
                WidgetSlice(
                    key = WidgetSlice.MERGED_KEY,
                    label = context.getString(R.string.screen_time_widget_merged),
                    color = WidgetCategoryColor.MERGED,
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
