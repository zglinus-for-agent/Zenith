package com.etrisad.zenith.ui.widget

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.hasUsageStatsPermission
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId

/**
 * 小部件配色。RemoteViews 跑不了 Compose 主题，所以只在 updater 里读
 * [android.content.res.Configuration.uiMode] 选一套：[LIGHT] 或 [DARK]。
 *
 * 类别色不跟主题变，也不绑类别本身 —— 掌心管家是「按名次取色」：
 * 第 1 名蓝、第 2 名橙、第 3 名绿、第 4 名及以后灰（见 [rankColor]）。
 */
internal class WidgetPalette(
    val textPrimary: Int,
    val textUnit: Int,
    val textSecondary: Int,
    val grid: Int,
    val goal: Int,
    /** 卡片背景 shape（12dp 圆角）；深色单独一张。 */
    val cardBackgroundRes: Int,
    /** 4×4 底部块背景 shape（只圆下面两角）。 */
    val panelBackgroundRes: Int
) {

    companion object {
        private val RANK_BLUE = 0xFF52A0EF.toInt()
        private val RANK_ORANGE = 0xFFFFCC68.toInt()
        private val RANK_GREEN = 0xFF6DD19A.toInt()
        private val RANK_GREY = 0xFFB2B2BF.toInt()

        /** 名次色：0 蓝、1 橙、2 绿，3 及以后灰。分段条、图例、柱状图都用这一份。 */
        fun rankColor(index: Int): Int = when (index) {
            0 -> RANK_BLUE
            1 -> RANK_ORANGE
            2 -> RANK_GREEN
            else -> RANK_GREY
        }

        /**
         * 浅色：卡 #FFFFFF、底块 #F4F4F4、主字 #D9000000、单位 #70000000、次字 #99000000。
         * 卡与底块的颜色在两张 shape drawable 里（背景不能用色值，得保留 12dp 圆角）。
         */
        val LIGHT = WidgetPalette(
            textPrimary = 0xD9000000.toInt(),
            textUnit = 0x70000000.toInt(),
            textSecondary = 0x99000000.toInt(),
            grid = 0xFFE0E0E0.toInt(),
            goal = 0xFF6DD19A.toInt(),
            cardBackgroundRes = R.drawable.bg_screen_time_widget_card,
            panelBackgroundRes = R.drawable.bg_screen_time_widget_apps
        )

        /**
         * 深色：卡 #373A4D、底块 #1B1B1B（比卡更暗）、主字 #FFFFFF、单位 #70FFFFFF、次字 #99FFFFFF。
         * 网格 #4A4D63（深色卡上唯一比卡亮的中性色，浅色用 #E0E0E0）。
         */
        val DARK = WidgetPalette(
            textPrimary = 0xFFFFFFFF.toInt(),
            textUnit = 0x70FFFFFF.toInt(),
            textSecondary = 0x99FFFFFF.toInt(),
            grid = 0xFF4A4D63.toInt(),
            goal = 0xFF6DD19A.toInt(),
            cardBackgroundRes = R.drawable.bg_screen_time_widget_card_dark,
            panelBackgroundRes = R.drawable.bg_screen_time_widget_apps_dark
        )

        fun resolve(context: Context): WidgetPalette {
            val uiMode = context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
            return if (uiMode == android.content.res.Configuration.UI_MODE_NIGHT_YES) DARK else LIGHT
        }
    }
}

/**
 * 有序切片：分段条、图例、柱状图共用的**同一份**列表（同一次排序、同一次 Top4 +
 * 「其余」合并、同一套名次色）。key 是类别 id，合并项固定用 [MERGED_KEY]。
 */
internal data class WidgetSlice(
    val key: String,
    val label: String,
    val color: Int,
    val millis: Long,
    val durationText: String,
    /** 参与这一片的原始类别 key；合并项含多个。 */
    val memberKeys: Set<String>
) {
    companion object {
        const val MERGED_KEY = "MERGED"
    }
}

/**
 * 一个类别在今日的用量。key 是类别 id（"UNCATEGORIZED" 表示「其他」）。
 * 这里不带颜色：颜色按名次在 [WidgetSlice] 上给，避免数据层和图例各带一套色。
 */
internal data class WidgetCategory(
    val key: String,
    val label: String,
    val millis: Long
)

internal data class WidgetApp(
    val packageName: String,
    val label: String,
    val millis: Long
)

internal data class WidgetSnapshot(
    val hasUsageAccess: Boolean,
    val totalMillis: Long,
    /** 今日有用量的类别，按时长降序。 */
    val categories: List<WidgetCategory>,
    /** hour(0..23) -> categoryKey -> 时长(ms)。 */
    val hourly: Map<Int, Map<String, Long>>,
    /** 今日使用最多的应用（已按降序，最多 6 个）。 */
    val apps: List<WidgetApp>,
    /** 每日屏幕时间目标（分钟）；0 表示未设置。 */
    val dailyTargetMinutes: Int
) {
    val hasData: Boolean get() = hasUsageAccess && totalMillis > 0L
}

internal object ScreenTimeWidgetData {

    private const val MAX_APPS = 6
    private const val LAUNCHER_QUERY_FLAGS = 0

    suspend fun load(context: Context): WidgetSnapshot {
        val appContext = context.applicationContext
        val prefs = runCatching {
            UserPreferencesRepository(appContext).userPreferencesFlow.first()
        }.getOrNull()
        val targetMinutes = prefs?.screenTimeTargetMinutes ?: 0
        val catalog = prefs?.let { CategoryCatalog(it) } ?: CategoryCatalog(UserPreferences())

        if (!hasUsageStatsPermission(appContext)) {
            return WidgetSnapshot(
                hasUsageAccess = false,
                totalMillis = 0L,
                categories = emptyList(),
                hourly = emptyMap(),
                apps = emptyList(),
                dailyTargetMinutes = targetMinutes
            )
        }

        val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return WidgetSnapshot(false, 0L, emptyList(), emptyMap(), emptyList(), targetMinutes)

        val now = System.currentTimeMillis()
        val dayStart = DateTimeUtils.getDayStartTime(now, 0, 0)
        val launcherPackages = launcherPackages(appContext)
        val selfPackage = appContext.packageName

        val perPackage = queryDailyTotals(usm, dayStart, now)
            .filterKeys { it in launcherPackages && it != selfPackage }

        if (perPackage.isEmpty()) {
            return WidgetSnapshot(true, 0L, emptyList(), emptyMap(), emptyList(), targetMinutes)
        }

        val labelCache = HashMap<String, String>()
        fun labelOf(pkg: String): String = labelCache.getOrPut(pkg) { appLabel(appContext, pkg) }

        val totalsByKey = LinkedHashMap<String, Long>()
        for ((pkg, millis) in perPackage) {
            val key = bucketKey(catalog.resolve(pkg, labelOf(pkg)))
            totalsByKey[key] = (totalsByKey[key] ?: 0L) + millis
        }

        val categories = totalsByKey.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .map { (key, millis) ->
                val category = catalog.get(key)
                WidgetCategory(
                    key = key,
                    label = if (key == AppCategory.UNCATEGORIZED.id) {
                        appContext.getString(R.string.screen_time_widget_uncategorized)
                    } else {
                        category.label
                    },
                    millis = millis
                )
            }

        // 逐小时分布：按 same bucket 归类，供 24 小时堆叠柱使用。
        val hourlyByKey = HashMap<Int, HashMap<String, Long>>()
        val packageKey = HashMap<String, String>()
        for (pkg in perPackage.keys) {
            packageKey[pkg] = bucketKey(catalog.resolve(pkg, labelOf(pkg)))
        }
        hourlyUsage(usm, dayStart, now, packageKey).forEach { (hour, map) ->
            val target = hourlyByKey.getOrPut(hour) { HashMap() }
            for ((key, millis) in map) {
                target[key] = (target[key] ?: 0L) + millis
            }
        }

        val apps = perPackage.entries
            .sortedByDescending { it.value }
            .take(MAX_APPS)
            .map { (pkg, millis) -> WidgetApp(pkg, labelOf(pkg), millis) }

        return WidgetSnapshot(
            hasUsageAccess = true,
            totalMillis = perPackage.values.sum(),
            categories = categories,
            hourly = hourlyByKey,
            apps = apps,
            dailyTargetMinutes = targetMinutes
        )
    }

    /** 内置四类各占一段；未分类自己一段；自定义类别与其余情况归到各自 id / 未分类。 */
    private fun bucketKey(category: AppCategory): String = when (category.id) {
        AppCategory.PRODUCTIVE.id,
        AppCategory.SOCIAL.id,
        AppCategory.LEISURE.id,
        AppCategory.UTILITIES.id,
        AppCategory.UNCATEGORIZED.id -> category.id

        else -> if (category.isCustom) category.id else AppCategory.UNCATEGORIZED.id
    }

    private fun launcherPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, LAUNCHER_QUERY_FLAGS)
        } catch (_: Exception) {
            emptyList()
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun appLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    private fun queryDailyTotals(usm: UsageStatsManager, start: Long, end: Long): Map<String, Long> {
        val stats = try {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        } catch (_: Exception) {
            null
        } ?: return emptyMap()
        val result = HashMap<String, Long>()
        for (entry in stats) {
            val millis = entry.totalTimeInForeground
            if (millis > 0L && !entry.packageName.isNullOrEmpty()) {
                result[entry.packageName] = (result[entry.packageName] ?: 0L) + millis
            }
        }
        return result
    }

    /**
     * 由 usage events 还原逐小时用量：queryUsageStats 只有日汇总，
     * 柱状图的小时切分只能靠事件配对。
     */
    private fun hourlyUsage(
        usm: UsageStatsManager,
        start: Long,
        end: Long,
        packageKeys: Map<String, String>
    ): Map<Int, Map<String, Long>> {
        val events = try {
            usm.queryEvents(start, end)
        } catch (_: Exception) {
            null
        } ?: return emptyMap()

        val result = HashMap<Int, HashMap<String, Long>>()
        val zone = ZoneId.systemDefault()
        var activeKey: String? = null
        var activeStart = 0L
        val event = UsageEvents.Event()

        fun flush(upto: Long) {
            val key = activeKey ?: return
            val from = maxOf(activeStart, start)
            val to = minOf(upto, end)
            if (to > from) addSegments(result, key, from, to, zone)
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val stamp = event.timeStamp
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    flush(stamp)
                    val pkg = event.packageName
                    val key = pkg?.let { packageKeys[it] }
                    if (key != null) {
                        activeKey = key
                        activeStart = stamp
                    } else {
                        activeKey = null
                        activeStart = 0L
                    }
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val pkg = event.packageName
                    if (pkg != null && activeKey != null && packageKeys[pkg] == activeKey) {
                        flush(stamp)
                        activeKey = null
                        activeStart = 0L
                    }
                }
            }
        }
        flush(end)
        return result
    }

    private fun addSegments(
        target: HashMap<Int, HashMap<String, Long>>,
        key: String,
        from: Long,
        to: Long,
        zone: ZoneId
    ) {
        var cursor = from
        while (cursor < to) {
            val zoned = Instant.ofEpochMilli(cursor).atZone(zone)
            val nextHour = zoned.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
                .plusHours(1)
                .toInstant()
                .toEpochMilli()
            val segmentEnd = minOf(nextHour, to)
            val hour = zoned.hour
            val bucket = target.getOrPut(hour) { HashMap() }
            bucket[key] = (bucket[key] ?: 0L) + (segmentEnd - cursor)
            cursor = segmentEnd
        }
    }
}

/** 「X 小时 Y 分」，不足 1 分钟显示「小于 1 分钟」，绝不用 0 或破折号充数。 */
internal fun formatWidgetDuration(context: Context, millis: Long): String {
    if (millis <= 0L) return ""
    if (millis < 60_000L) return context.getString(R.string.screen_time_widget_less_than_minute)
    val minutes = millis / 60_000L
    val hours = minutes / 60
    val restMinutes = minutes % 60
    return when {
        hours > 0 && restMinutes > 0 -> context.getString(
            R.string.screen_time_widget_duration_hours_minutes, hours, restMinutes
        )

        hours > 0 -> context.getString(R.string.screen_time_widget_duration_hours, hours)
        else -> context.getString(R.string.screen_time_widget_duration_minutes, restMinutes)
    }
}
