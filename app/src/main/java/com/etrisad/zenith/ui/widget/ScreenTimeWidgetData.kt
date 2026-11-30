package com.etrisad.zenith.ui.widget

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.flow.first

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

/**
 * 小部件的**映射层**：只做「采集结果 → [WidgetSnapshot] / [WidgetSlice]」的转换。
 *
 * 事件遍历、跨零点回看、裁剪、每小时聚合、总量上限防御一律在
 * [ScreenUsageHelper.fetchDayUsageUnits] 里 —— 这里是小部件的唯一数据来源，
 * 自己不再碰 `UsageStatsManager.queryEvents`。同一个事实只有一份采集实现。
 */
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

        if (!ScreenUsageHelper.hasUsageAccess(appContext)) {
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

        // 小部件口径的两条过滤在这里定：只算有 launcher 入口的应用、排除本包。
        // 过滤集合必须交给采集者（不是拿回结果再筛）：总量上限防御要按同一个集合算比例。
        val accepted = launcherPackages(appContext) - appContext.packageName
        val usage = ScreenUsageHelper.fetchDayUsageUnits(
            usm,
            dayStartHour = 0,
            dayStartMinute = 0,
            packageFilter = accepted
        )

        val labelCache = HashMap<String, String>()
        fun labelOf(pkg: String): String = labelCache.getOrPut(pkg) { appLabel(appContext, pkg) }

        // 每包总时长由采集者从同一份小时单元求和给出（不是独立口径）。
        val perPackage = usage.totalByPackage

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
            // 今日总量由采集者从同一份单元求和给出：= totalByPackage 之和 = 各小时之和。
            totalMillis = usage.totalMillis,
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
