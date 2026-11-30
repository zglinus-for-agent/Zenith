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
 * 小部件配色：四个内置类别固定色，未分类「其他」单列一项，
 * 自定义类别优先用自己的 colorArgb，没有就从后备色板按 id 序取。
 */
internal object WidgetPalette {
    val SOCIAL = 0xFF52A0EF.toInt()        // 社交 · 蓝
    val LEISURE = 0xFFFFCC68.toInt()       // 娱乐 · 橙
    val PRODUCTIVE = 0xFF6DD19A.toInt()    // 高效 · 绿
    val UTILITIES = 0xFFB2B2BF.toInt()     // 工具 · 灰
    val UNCATEGORIZED = 0xFFB2B2BF.toInt() // 未分类（其他）· 灰
    val MERGED = 0xFF8E8E93.toInt()        // 「其余」· 深灰

    // 掌心管家的真实字色：标题/数字 #D9000000、单位 #70000000、时长 #99000000。
    val TEXT_PRIMARY = 0xD9000000.toInt()
    val TEXT_UNIT = 0x70000000.toInt()
    val TEXT_DURATION = 0x99000000.toInt()
    val TEXT_MUTED = 0x9E9E9E.toInt()
    val GRID = 0xFFEDEDED.toInt()
    val CARD = 0xFFFFFFFF.toInt()
    val PANEL = 0xFFF4F4F4.toInt()

    val FALLBACK = intArrayOf(
        0xFFA78BFA.toInt(),
        0xFFF472B6.toInt(),
        0xFF38BDF8.toInt(),
        0xFFFBBF24.toInt(),
        0xFF34D399.toInt(),
        0xFF94A3B8.toInt()
    )
}

/** 一个类别在今日的用量。key 是类别 id（"UNCATEGORIZED" 表示「其他」）。 */
internal data class WidgetCategory(
    val key: String,
    val label: String,
    val color: Int,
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

        val fallbackIndex = HashMap<String, Int>()
        catalog.categories
            .filter { it.isCustom }
            .sortedBy { it.id }
            .forEachIndexed { index, category -> fallbackIndex[category.id] = index }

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
                    color = colorFor(category, fallbackIndex[category.id] ?: 0),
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

    private fun colorFor(category: AppCategory, fallbackIndex: Int): Int = when (category.id) {
        AppCategory.PRODUCTIVE.id -> WidgetPalette.PRODUCTIVE
        AppCategory.SOCIAL.id -> WidgetPalette.SOCIAL
        AppCategory.LEISURE.id -> WidgetPalette.LEISURE
        AppCategory.UTILITIES.id -> WidgetPalette.UTILITIES
        AppCategory.UNCATEGORIZED.id -> WidgetPalette.UNCATEGORIZED
        else -> category.colorArgb?.takeIf { it != 0 }
            ?: WidgetPalette.FALLBACK[fallbackIndex % WidgetPalette.FALLBACK.size]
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
