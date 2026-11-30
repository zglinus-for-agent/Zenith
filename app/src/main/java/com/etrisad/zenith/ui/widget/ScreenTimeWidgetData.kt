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
 * 类别色不在这里 —— 它跟主题无关、也不跟名次有关，见 [WidgetCategoryColor]。
 */
internal class WidgetPalette(
    val textPrimary: Int,
    val textUnit: Int,
    val textSecondary: Int,
    /** 图例里「时长」那一行：掌心管家是 #89000000 / #89FFFFFF，比次文字色淡一档。 */
    val legendDuration: Int,
    val grid: Int,
    val goal: Int,
    /** 卡片背景 shape（12dp 圆角）；深色单独一张。 */
    val cardBackgroundRes: Int,
    /** 4×4 底部块背景 shape（只圆下面两角）。 */
    val panelBackgroundRes: Int
) {

    companion object {
        /**
         * 浅色：卡 #FFFFFF、底块 #F4F4F4、主字 #D9000000、单位 #70000000、次字 #99000000。
         * 卡与底块的颜色在两张 shape drawable 里（背景不能用色值，得保留 12dp 圆角）。
         */
        val LIGHT = WidgetPalette(
            textPrimary = 0xD9000000.toInt(),
            textUnit = 0x70000000.toInt(),
            textSecondary = 0x99000000.toInt(),
            legendDuration = 0x89000000.toInt(),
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
            legendDuration = 0x89FFFFFF.toInt(),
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
 * 类别色：**固定绑类别，不绑名次**。名次只决定展示顺序（时长降序），
 * 分段条、图例、4×4 柱状图三处都取这一份，所以同一个类别任何时候都是同一个颜色。
 *
 * - 内置四类固定：社交 #52A0EF、娱乐 #FFCC68、高效 #6DD19A、工具 #B2B2BF；
 * - 未分类「其他」#8E8E93；
 * - 图例溢出合并出来的「其余」#C7C7CC；
 * - 自定义类别优先用 `colorArgb`，没有就按 id 稳定散列到 [FALLBACK] 里取一个
 *   （用 `String.hashCode()`，同一 id 每次都是同一个颜色）。
 */
internal object WidgetCategoryColor {

    // 0xFFxxxxxx 是 Long 字面量，得 .toInt()，所以只能是 val 不能是 const val。
    private val PRODUCTIVE = 0xFF6DD19A.toInt()
    private val SOCIAL = 0xFF52A0EF.toInt()
    private val LEISURE = 0xFFFFCC68.toInt()
    private val UTILITIES = 0xFFB2B2BF.toInt()
    private val UNCATEGORIZED = 0xFF8E8E93.toInt()

    /** 图例里被合并掉的那些类别，统一用这个浅灰。 */
    val MERGED = 0xFFC7C7CC.toInt()

    /** 自定义类别没有自带色时的后备板。 */
    private val FALLBACK = intArrayOf(
        0xFFA78BFA.toInt(),
        0xFFF472B6.toInt(),
        0xFF38BDF8.toInt(),
        0xFFFBBF24.toInt(),
        0xFF34D399.toInt(),
        0xFF94A3B8.toInt()
    )

    fun of(category: AppCategory): Int = when (category.id) {
        AppCategory.PRODUCTIVE.id -> PRODUCTIVE
        AppCategory.SOCIAL.id -> SOCIAL
        AppCategory.LEISURE.id -> LEISURE
        AppCategory.UTILITIES.id -> UTILITIES
        AppCategory.UNCATEGORIZED.id -> UNCATEGORIZED
        else -> custom(category)
    }

    /** 自定义类别：自带色优先（alpha 为 0 视为没有），否则按 id 散列到后备板。 */
    private fun custom(category: AppCategory): Int {
        val own = category.colorArgb
        if (own != null && (own ushr 24) != 0) return own
        val slot = ((category.id.hashCode() % FALLBACK.size) + FALLBACK.size) % FALLBACK.size
        return FALLBACK[slot]
    }
}

/**
 * 有序切片：分段条、图例、柱状图共用的**同一份**列表（同一次排序、同一次 Top4 +
 * 「其余」合并、同一套固定类别色）。key 是类别 id，合并项固定用 [MERGED_KEY]。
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
 * color 是类别自己的固定色（见 [WidgetCategoryColor]），跟排名无关；
 * 合并出来的「其余」不在数据层，由 updater 在 [WidgetSlice] 上给。
 */
internal data class WidgetCategory(
    val key: String,
    val label: String,
    val millis: Long,
    val color: Int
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
    val dailyTargetMinutes: Int,
    /**
     * 数据异常说明（事件流读失败、总量超上限被裁剪等）。不参与渲染，
     * 由 updater 落到 logcat —— 口径出问题时宁可留痕，不许静默。
     */
    val notes: List<String> = emptyList()
) {
    val hasData: Boolean get() = hasUsageAccess && totalMillis > 0L
}

internal object ScreenTimeWidgetData {

    private const val MAX_APPS = 6
    private const val LAUNCHER_QUERY_FLAGS = 0

    /**
     * 事件查询在「今日 0 点」之前多拉一段：跨零点的会话（昨晚 23:50 起的视频）它的
     * RESUMED 在昨天，只查 [今日0点, now] 会整段漏掉。多拉 12 小时再按 [0点, now]
     * 裁剪 —— 裁剪那一步保证只算零点之后的部分，不会把昨天的量算进来。
     */
    private const val EVENT_LOOKBACK_MS = 12L * 60L * 60L * 1_000L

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
        val accepted = launcherPackages - selfPackage

        // 只走一条路：UsageEvents 配对 RESUMED/PAUSED，每段裁到 [今日0点, now]。
        // 一次遍历同时得到「每包总时长」与「每小时×每包时长」，下面的总量、分类、
        // 应用榜、柱状图全部从这一份单元派生 —— 所以四处之和必然相等。
        val usage = collectDayUsage(usm, dayStart, now, accepted)

        val labelCache = HashMap<String, String>()
        fun labelOf(pkg: String): String = labelCache.getOrPut(pkg) { appLabel(appContext, pkg) }

        // 每包总时长 = 它各小时单元之和（不是独立口径）。
        val perPackage = LinkedHashMap<String, Long>()
        for ((pkg, hours) in usage.hourlyByPackage) {
            val millis = hours.values.sum()
            if (millis > 0L) perPackage[pkg] = millis
        }

        if (perPackage.isEmpty()) {
            return WidgetSnapshot(
                true, 0L, emptyList(), emptyMap(), emptyList(), targetMinutes, usage.notes
            )
        }

        val packageKey = HashMap<String, String>(perPackage.size)
        for (pkg in perPackage.keys) {
            packageKey[pkg] = bucketKey(catalog.resolve(pkg, labelOf(pkg)))
        }

        val totalsByKey = LinkedHashMap<String, Long>()
        for ((pkg, millis) in perPackage) {
            val key = packageKey.getValue(pkg)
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
                    millis = millis,
                    color = WidgetCategoryColor.of(category)
                )
            }

        // 逐小时分布：同一份单元按类别归并，供 24 小时堆叠柱使用。
        val hourlyByKey = HashMap<Int, HashMap<String, Long>>()
        for ((pkg, hours) in usage.hourlyByPackage) {
            val key = packageKey[pkg] ?: continue
            for ((hour, millis) in hours) {
                val target = hourlyByKey.getOrPut(hour) { HashMap() }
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
            dailyTargetMinutes = targetMinutes,
            notes = usage.notes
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

    /** 一次遍历的结果：每包 × 每小时的用量单元，外加数据异常说明。 */
    private class DayUsage(
        val hourlyByPackage: Map<String, Map<Int, Long>>,
        val notes: List<String>
    )

    /**
     * 用 `queryEvents` 还原今日用量：把 RESUMED/PAUSED 配成会话，每段裁到
     * [start, end] 再按小时切开。返回「每包 × 每小时」这一份单元，
     * 总量 / 分类 / 应用榜 / 柱状图都从它派生，所以四处之和必然相等。
     *
     * 不再用 `queryUsageStats(INTERVAL_DAILY)` 求总量：它的桶按自然日切、
     * `totalTimeInForeground` 覆盖整桶，跨到昨天的桶会被整块算进「今天」，
     * 凌晨看着就像把昨天的量也吞了。
     */
    private fun collectDayUsage(
        usm: UsageStatsManager,
        start: Long,
        end: Long,
        accepted: Set<String>
    ): DayUsage {
        val notes = ArrayList<String>(2)
        val events = try {
            usm.queryEvents((start - EVENT_LOOKBACK_MS).coerceAtLeast(0L), end)
        } catch (_: Exception) {
            null
        }
        if (events == null) {
            notes += "UsageEvents 读取失败，今日用量按无数据处理"
            return DayUsage(emptyMap(), notes)
        }

        val cells = HashMap<String, HashMap<Int, Long>>()
        // 未闭合会话：包名 -> 开始时刻。前台只有一个，但这里按包记录，
        // 这样「A 还没 PAUSED 就被 B 的 RESUMED 顶掉」也能正确收口。
        val open = HashMap<String, Long>()
        val zone = ZoneId.systemDefault()

        fun closeSession(pkg: String, upto: Long) {
            val from = open.remove(pkg) ?: return
            if (pkg !in accepted) return
            val from2 = maxOf(from, start)
            val to2 = minOf(upto, end)
            if (to2 > from2) addSegments(cells, pkg, from2, to2, zone)
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val stamp = minOf(maxOf(event.timeStamp, start), end)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    // 前台切换：其它包的未闭合会话按此刻收口。
                    for (other in open.keys.toList()) {
                        if (other != pkg) closeSession(other, stamp)
                    }
                    // 同一包重复 RESUMED：先收口旧会话，不重复计时。
                    closeSession(pkg, stamp)
                    open[pkg] = stamp
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> closeSession(pkg, stamp)
            }
        }
        // 收尾：遍历结束时仍在前台的会话，按 now 截断计入。
        for (pkg in open.keys.toList()) closeSession(pkg, end)

        // 防御：今天还没过完，总量不可能超过「当前时刻距零点」。
        val elapsed = (end - start).coerceAtLeast(0L)
        val raw = cells.values.sumOf { hours -> hours.values.sum() }
        if (raw > elapsed && elapsed > 0L) {
            val ratio = elapsed.toDouble() / raw.toDouble()
            val scaled = HashMap<String, HashMap<Int, Long>>(cells.size)
            for ((pkg, hours) in cells) {
                val scaledHours = HashMap<Int, Long>(hours.size)
                for ((hour, millis) in hours) {
                    val value = (millis * ratio).toLong()
                    if (value > 0L) scaledHours[hour] = value
                }
                if (scaledHours.isNotEmpty()) scaled[pkg] = scaledHours
            }
            notes += "事件流合计 ${raw / 60_000} 分钟超过今日已过 ${elapsed / 60_000} 分钟，" +
                "已按比例裁到上限（数据异常）"
            return DayUsage(scaled, notes)
        }
        return DayUsage(cells, notes)
    }

    /** 把一段 [from, to) 按自然小时切开，累加到 `包 -> 小时 -> 时长` 的单元里。 */
    private fun addSegments(
        target: HashMap<String, HashMap<Int, Long>>,
        packageName: String,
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
            val bucket = target.getOrPut(packageName) { HashMap() }
            bucket[hour] = (bucket[hour] ?: 0L) + (segmentEnd - cursor)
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
