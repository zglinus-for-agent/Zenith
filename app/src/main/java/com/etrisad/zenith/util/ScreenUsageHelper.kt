package com.etrisad.zenith.util

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.service.SharedMonitoringState
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object ScreenUsageHelper {
    data class UsageResult(
        val appUsageMap: Map<String, Long>,
        val hourlyUsageMap: Map<Int, Map<String, Long>>,
        /** 会话次数，来自 [DayUsageUnits.sessionCounts]（同一次事件遍历顺手数出，不是另一套解析）。 */
        val sessionCounts: Map<String, Int>,
        /** 最后使用时间，来自 [DayUsageUnits.lastUsedByPackage]。 */
        val lastUsedMap: Map<String, Long> = emptyMap(),
        val totalGlobalUsage: Long = 0L
    )

    /**
     * 「今日用量单元」：一份 `pkg -> hour -> 时长` 的表，外加由它派生的每包总时长与今日总量。
     * 小部件的总量 / 分类 / 应用榜 / 柱状图全部从这一份单元派生，所以四者之和必然相等；
     * 会话次数与最后使用时间也是**同一轮事件遍历**里顺手记下的，不额外扫事件。
     */
    data class DayUsageUnits(
        /** 包名 -> 小时(0..23) -> 时长(ms)。 */
        val hourlyByPackage: Map<String, Map<Int, Long>>,
        /** 每包总时长 = 该包各小时之和（不是独立口径）。 */
        val totalByPackage: Map<String, Long>,
        /** 今日总量 = 每包总时长之和 = 各小时之和。 */
        val totalMillis: Long,
        /** 数据异常说明（事件流读失败、总量超上限被裁剪等），不参与计算，只留痕。 */
        val notes: List<String> = emptyList(),
        /** 包名 -> 会话次数：每次 RESUMED→PAUSED（含收尾时的未闭合会话）记 1 次。 */
        val sessionCounts: Map<String, Int> = emptyMap(),
        /** 包名 -> 该包最后一次 RESUMED 或 PAUSED 的时间戳。 */
        val lastUsedByPackage: Map<String, Long> = emptyMap()
    )

    /** 应用内页面结果（[UsageResult]）的缓存，与今日单元同源、同寿命。 */
    @Volatile
    private var lastResult: UsageResult? = null
    @Volatile
    private var lastQueryTime = 0L

    /** [lastResult] 对应的「今日 0 点」；日切后必须重算（不再维护日期字符串）。 */
    @Volatile
    private var lastResultTodayStart = 0L

    /** [lastResult] 是用哪份包集合算出来的；集合变了（隐私包增删）必须重算。 */
    @Volatile
    private var lastResultFilterHash: Int? = null
    @Volatile
    var cacheDuration = 60000L
        private set

    fun updateCacheDuration(durationMs: Long) {
        cacheDuration = durationMs
    }
    private val refreshLock = Any()

    /**
     * 今日单元的事件查询在「今日 0 点」之前多拉一段：跨零点的会话（昨晚 23:50 起的视频）
     * 它的 RESUMED 在昨天，只查 [今日0点, now] 会整段漏掉。多拉 12 小时再按 [0点, now]
     * 裁剪 —— 裁剪那一步保证只算零点之后的部分，不会把昨天的量算进来。
     */
    private const val EVENT_LOOKBACK_MS = 12L * 60L * 60L * 1_000L

    /** 全量扫描的事件查询起点：今日 0 点再往前 [EVENT_LOOKBACK_MS]（跨零点会话的 RESUMED 在昨天）。 */
    private fun fullScanQueryFrom(todayStart: Long): Long = (todayStart - EVENT_LOOKBACK_MS).coerceAtLeast(0L)

    /**
     * 增量扫描的重叠窗口：从「上次扫描截止 T」再往前多问 1 秒。
     *
     * 上一轮问的是 [.., T]，各平台/各版本对 `queryEvents` 的 endTime 开闭并不一致，正好落在 T
     * 的事件可能上一轮没读到。重叠 1 秒把它捡回来；重叠窗口里**重复**读到的事件靠
     * `countFrom = 上次 T` 幂等吃掉（见 [scanDayUsageEvents]：stamp ≤ T 的收口既不写时长也不计数，
     * 因为那段时长上一轮已经入账了）。所以这里不需要额外的去重表。
     */
    private const val INCREMENTAL_OVERLAP_MS = 1_000L

    /**
     * 今日单元缓存的上限：`min(cacheDuration, 60s)`。
     *
     * 性能设置里的 `usageStatsCacheMs`（默认 600s、最长 2h）是给应用内页面用的，
     * 小部件 30 分钟才刷一次，不该被它拖成「10 分钟前的数」；所以这一份缓存自己
     * 封在 60s —— 小部件最多读到 60s 之前的用量，也永远不会比页面更旧。
     */
    private const val DAY_UNITS_MAX_CACHE_MS = 60_000L

    /**
     * 应用内页面结果缓存的上限：与今日单元同一条寿命（[DAY_UNITS_MAX_CACHE_MS]）。
     *
     * 两条路径现在读的是同一份今日单元，页面结果的寿命就不能比单元更长 —— 否则页面
     * 抱着 10 分钟前的数、小部件读的是 1 分钟内的数，「同一时刻两个数」会以缓存不同步
     * 的形式回来。`cacheDuration` 仍然生效，只是在这里封顶到 60s。
     */
    private const val PAGE_RESULT_MAX_CACHE_MS = DAY_UNITS_MAX_CACHE_MS

    /**
     * 会话计数的门槛，沿用旧页面实现（`SESSION_MIN_DURATION = 4s`）：只有超过 4 秒的一段
     * 前台才算「一次使用」。不设门槛的话，快速切换会把使用次数刷上天。
     * 想严格「每对 RESUMED→PAUSED 都算 1 次」，把它改成 0 即可。
     */
    private const val SESSION_MIN_DURATION_MS = 4000L

    // 今日单元（小部件与页面共用的唯一口径）自己的缓存槽：与页面结果互不覆盖，
    // 只在「清缓存」这件事上同步（见 clearCache），TTL 见 DAY_UNITS_MAX_CACHE_MS。
    @Volatile
    private var lastUnitsResult: DayUsageUnits? = null
    @Volatile
    private var lastUnitsQueryTime = 0L
    @Volatile
    private var lastUnitsTodayStart = 0L
    @Volatile
    private var lastUnitsFilterHash: Int? = null
    private val unitsLock = Any()

    /**
     * 今日用量的**原始账本**：还没做「总量不超过距零点时长」那道防御性缩放的累计值。
     *
     * 全量扫描从一个空账本开始；增量扫描把上一轮账本 [deepCopy] 出来接着累加 —— 这样
     * 「今日总量」永远是 `各包 × 各小时` 这一份账本的和，增量与全量落在同一个出口上。
     *
     * 只保留**未缩放**的原始值是有意的：缩放比例依赖 `now`，如果每轮都把缩放后的结果当成
     * 下一轮的基数，增量与全量在触发防御（数据异常）时会越走越偏；留着原始值，每次出口
     * 现算，增量结果就始终等于「同一时刻重扫一遍」的结果。
     */
    private class DayAccumulator(
        val cells: HashMap<String, HashMap<Int, Long>> = HashMap(),
        val sessions: HashMap<String, Int> = HashMap(),
        val lastUsed: HashMap<String, Long> = HashMap(),
        /** 扫描结束时仍然开着的前台会话（包名 + 开始时刻），下一轮从它接着算。 */
        var openPackage: String? = null,
        var openStart: Long = 0L
    ) {
        fun deepCopy(): DayAccumulator {
            val copiedCells = HashMap<String, HashMap<Int, Long>>(cells.size)
            for ((pkg, hours) in cells) copiedCells[pkg] = HashMap(hours)
            return DayAccumulator(
                cells = copiedCells,
                sessions = HashMap(sessions),
                lastUsed = HashMap(lastUsed),
                openPackage = openPackage,
                openStart = openStart
            )
        }
    }

    /**
     * 增量采集状态：上一轮扫描的截止时刻 [scannedEnd] + 当时的原始账本。
     *
     * 只有在「今日 0 点没变（[todayStart]）、过滤集合 hash 没变（[filterHash]）、且
     * `scannedEnd ≤ now`（时钟没回拨）」时才用它做增量；否则丢弃它退回全量。
     * 它是内存态，进程重启 / [clearCache] / 日切 / 隐私包变更都会让它失效。
     */
    private class UsageScanState(
        val todayStart: Long,
        val filterHash: Int?,
        val scannedEnd: Long,
        val acc: DayAccumulator
    )

    /** 增量状态槽：`null` = 下一次必须全量。 */
    @Volatile
    private var incrementalState: UsageScanState? = null

    /**
     * 应用上下文。由 [com.etrisad.zenith.ZenithApplication.onCreate] 调 [install] 注入，
     * 只用来构造「今日包集合」—— [fetchDetailedUsageToday] 的签名里没有 Context，而它必须
     * 和小部件用同一个集合，所以这里存一份 applicationContext。
     */
    @Volatile
    private var appContext: Context? = null

    /** 见 [appContext]。 */
    fun install(context: Context) {
        appContext = context.applicationContext
    }

    @Volatile
    private var filterCache: Set<String>? = null
    @Volatile
    private var filterCacheTime = 0L
    @Volatile
    private var filterCachePrivacyHash = 0
    private val filterLock = Any()

    /** 包集合缓存的寿命：`queryIntentActivities` 不贵，但页面刷新很频繁。 */
    private const val PACKAGE_FILTER_TTL_MS = 60_000L

    /**
     * 「今日」包集合 —— 页面与小部件共用的**唯一**构造。
     *
     * = 有 launcher 入口的包 − 本包 − 用户标记的隐私包。
     * 今日总量是 `fetchDayUsageUnits(packageFilter=...)` 按这个集合累计出来的；两边各写一遍
     * 集合构造，数字就会「差一点」，所以只留这一个函数，页面与小部件都从这里取。
     *
     * 隐私包（[SharedMonitoringState.privatePackages]）在这里一并剔掉：页面与小部件都不把它
     * 算进总量，Shield / Goal 覆盖层的「今日总时长」也就不会因为隐私包而虚高。
     */
    fun todayPackageFilter(context: Context): Set<String> {
        val app = context.applicationContext
        val privacyHash = SharedMonitoringState.privatePackages.hashCode()
        val now = System.currentTimeMillis()

        filterCache?.let { cached ->
            if (now - filterCacheTime < PACKAGE_FILTER_TTL_MS && filterCachePrivacyHash == privacyHash) {
                return cached
            }
        }

        synchronized(filterLock) {
            filterCache?.let { cached ->
                if (now - filterCacheTime < PACKAGE_FILTER_TTL_MS && filterCachePrivacyHash == privacyHash) {
                    return cached
                }
            }
            val launcherPackages = try {
                app.packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                    0
                ).mapNotNull { it.activityInfo?.packageName }.toSet()
            } catch (e: Exception) {
                emptySet()
            }
            val set = launcherPackages - app.packageName - SharedMonitoringState.privatePackages
            filterCache = set
            filterCacheTime = now
            filterCachePrivacyHash = privacyHash
            return set
        }
    }

    /** [fetchDetailedUsageToday] 用：没注入 [install] 时返回 null（退化成不过滤）。 */
    private fun todayPackageFilterOrNull(): Set<String>? = appContext?.let { todayPackageFilter(it) }

    /**
     * 应用内页面的「今日用量」—— 现在是 [fetchDayUsageUnits] 的**映射层**。
     *
     * 页面与小部件共用的那个「今日总量」只有一份实现（[scanDayUsageEvents]）：这里不再
     * 自己扫事件、不做二次取整，只把同一份今日单元换成 [UsageResult] 的形状，
     * 所以同一时刻两边的总量 / 每包 / 每小时必然相等（相等的是本函数的返回值；调用点
     * 自己的后处理，比如与历史库取 max，不在此列）。全量/增量的选择也在采集者内部，
     * 页面这边不感知。
     *
     * 缓存：与今日单元同一段寿命（`min(cacheDuration, 60s)`，见 [PAGE_RESULT_MAX_CACHE_MS]），
     * 页面最多读到 60s 之前的用量，小部件读的是同一份单元。
     */
    fun fetchDetailedUsageToday(
        usageStatsManager: UsageStatsManager,
        includeHourly: Boolean = false,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): UsageResult {
        val now = System.currentTimeMillis()
        val todayStart = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
        val ttl = minOf(cacheDuration, PAGE_RESULT_MAX_CACHE_MS)
        // 包集合也进缓存键：用户把某个应用标成隐私后，「今日总量」必须立刻按新集合算。
        val filter = todayPackageFilterOrNull()
        val filterHash = filter?.hashCode()

        fun cached(): UsageResult? {
            val result = lastResult ?: return null
            return if (now - lastQueryTime < ttl &&
                lastResultTodayStart == todayStart &&
                lastResultFilterHash == filterHash &&
                (!includeHourly || result.hourlyUsageMap.isNotEmpty())
            ) {
                result
            } else {
                null
            }
        }

        cached()?.let { return it }

        synchronized(refreshLock) {
            cached()?.let { return it }
            val units = fetchDayUsageUnitsAt(
                usageStatsManager,
                now,
                dayStartHour = dayStartHour,
                dayStartMinute = dayStartMinute,
                // 与小部件同一份包集合（唯一构造见 todayPackageFilter）。
                packageFilter = filter
            )
            val mapped = mapToUsageResult(units, includeHourly)
            lastResult = mapped
            lastQueryTime = now
            lastResultTodayStart = todayStart
            lastResultFilterHash = filterHash
            return mapped
        }
    }

    /**
     * [DayUsageUnits] → [UsageResult] 的唯一映射，只换形状、不重算任何时长。
     *
     * - `appUsageMap` = `totalByPackage`（每包总时长 = 该包各小时之和）
     * - `totalGlobalUsage` = `totalMillis`（= 各包之和 = 各小时之和）
     * - `hourlyUsageMap` = `hourlyByPackage` 的转置（单元按「包 → 小时」，这里按「小时 → 包」）
     * - `sessionCounts` / `lastUsedMap` = 单元在同一轮事件遍历里顺手记下的
     *   `sessionCounts` / `lastUsedByPackage`（不是另扫一遍事件）
     */
    private fun mapToUsageResult(units: DayUsageUnits, includeHourly: Boolean): UsageResult {
        val hourlyByHour: Map<Int, Map<String, Long>> = if (includeHourly) {
            val byHour = HashMap<Int, MutableMap<String, Long>>(48)
            for ((pkg, hours) in units.hourlyByPackage) {
                for ((hour, millis) in hours) {
                    if (millis <= 0L) continue
                    byHour.getOrPut(hour) { HashMap() }[pkg] = millis
                }
            }
            byHour
        } else {
            emptyMap()
        }
        return UsageResult(
            appUsageMap = units.totalByPackage,
            hourlyUsageMap = hourlyByHour,
            sessionCounts = units.sessionCounts,
            lastUsedMap = units.lastUsedByPackage,
            totalGlobalUsage = units.totalMillis
        )
    }

    /**
     * 「今日」用量单元 —— 本类对小部件的**唯一**采集入口。
     *
     * 一轮 `queryEvents` 把 RESUMED/PAUSED 配成会话，每段裁到 [今日0点, now] 再按小时切开，
     * 返回 `pkg -> hour -> 时长` 这一份单元；每包总时长、今日总量都是它的派生量，
     * 所以「总量 = 各包之和 = 各小时之和」是构造出来的，不是各算一遍凑上的。
     *
     * **增量**：默认只扫「上次扫描之后新增的事件」（[INCREMENTAL_OVERLAP_MS] 重叠），
     * 把增量累加进上一轮的账本；结果与同时刻全量重扫**逐字段相等**（等价性见
     * [scanDayUsageEvents] 的注释）。日切 / 过滤集合变了 / [clearCache] / 进程重启 /
     * 时钟回拨 / 上一次读事件失败，都会退回全量。
     *
     * @param packageFilter 只累计这些包（null = 不过滤）。**过滤必须发生在这里**：下面那条
     *   「总量不超过距零点时长」的防御要按同一个集合算比例，拿回结果再筛会让裁剪比例变。
     *
     * 缓存：结果按 `min(cacheDuration, 60s)` 缓存（见 [DAY_UNITS_MAX_CACHE_MS]），
     * 键 = 今日 0 点 + 过滤集合。也就是说小部件读到的数据**最多旧 60s**；
     * 排除应用等口径变更后调 [clearCache] 会把这一份一起作废。
     */
    fun fetchDayUsageUnits(
        usageStatsManager: UsageStatsManager,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0,
        packageFilter: Set<String>? = null
    ): DayUsageUnits = fetchDayUsageUnitsAt(
        usageStatsManager,
        System.currentTimeMillis(),
        dayStartHour = dayStartHour,
        dayStartMinute = dayStartMinute,
        packageFilter = packageFilter
    )

    /**
     * [fetchDayUsageUnits] 的可注入时钟版本：生产调用点只走上面那个。
     * 把 `now` 提出来是为了让离线断言能按「每 60 秒一次」推进时间轴，逐轮比对增量与全量。
     */
    internal fun fetchDayUsageUnitsAt(
        usageStatsManager: UsageStatsManager,
        now: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0,
        packageFilter: Set<String>? = null
    ): DayUsageUnits {
        val todayStart = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
        val filterHash = packageFilter?.hashCode()
        val ttl = minOf(cacheDuration, DAY_UNITS_MAX_CACHE_MS)

        fun cached(): DayUsageUnits? {
            val result = lastUnitsResult ?: return null
            return if (now - lastUnitsQueryTime < ttl &&
                lastUnitsTodayStart == todayStart &&
                lastUnitsFilterHash == filterHash
            ) {
                result
            } else {
                null
            }
        }

        cached()?.let { return it }

        synchronized(unitsLock) {
            cached()?.let { return it }
            val prev = incrementalState
            val notes = ArrayList<String>(2)
            // 增量只在这几件事都没变时才成立：上一轮存了状态、日切没发生、过滤集合没变、
            // 且上次截止点落在 (今日0点, now) 内（时钟回拨就不增量）。
            val acc: DayAccumulator = if (prev != null &&
                prev.todayStart == todayStart &&
                prev.filterHash == filterHash &&
                prev.scannedEnd > todayStart &&
                prev.scannedEnd <= now
            ) {
                val next = scanDayUsageEvents(
                    usageStatsManager,
                    dayStart = todayStart,
                    // 只问「上次扫描截止点往后」的事件（往前留 1 秒重叠，见 INCREMENTAL_OVERLAP_MS）。
                    queryFrom = (prev.scannedEnd - INCREMENTAL_OVERLAP_MS).coerceAtLeast(0L),
                    // 计时从上次截止点起算：重叠窗口里重复读到的事件因此不会重复计时。
                    countFrom = prev.scannedEnd,
                    end = now,
                    packageFilter = packageFilter,
                    acc = prev.acc.deepCopy(),
                    notes = notes
                )
                if (next == null) {
                    // 事件读失败：不推进增量状态、不写缓存（下一次重试），先把手上的上一份交出去。
                    return lastUnitsResult ?: unitsOf(emptyMap(), notes)
                }
                next
            } else {
                val fresh = scanDayUsageEvents(
                    usageStatsManager,
                    dayStart = todayStart,
                    queryFrom = fullScanQueryFrom(todayStart),
                    countFrom = todayStart,
                    end = now,
                    packageFilter = packageFilter,
                    acc = DayAccumulator(),
                    notes = notes
                )
                if (fresh == null) {
                    // 保持原有全量语义：读不到事件就按无数据处理，并且让增量状态失效。
                    val empty = unitsOf(emptyMap(), notes)
                    lastUnitsResult = empty
                    lastUnitsQueryTime = now
                    lastUnitsTodayStart = todayStart
                    lastUnitsFilterHash = filterHash
                    incrementalState = null
                    return empty
                }
                fresh
            }

            val units = assembleDayUsage(acc, todayStart, now, notes)
            lastUnitsResult = units
            lastUnitsQueryTime = now
            lastUnitsTodayStart = todayStart
            lastUnitsFilterHash = filterHash
            incrementalState = UsageScanState(todayStart, filterHash, now, acc)
            return units
        }
    }

    /** 是否已授予「使用情况访问」权限（小部件只从这里问，不再自己查 AppOps）。 */
    fun hasUsageAccess(context: Context): Boolean = hasUsageStatsPermission(context)

    fun fetchAppUsageTodayTillNow(usageStatsManager: UsageStatsManager, dayStartHour: Int = 0, dayStartMinute: Int = 0): Map<String, Long> {
        return fetchDetailedUsageToday(usageStatsManager, dayStartHour = dayStartHour, dayStartMinute = dayStartMinute).appUsageMap
    }

    fun fetchAppUsageSince(
        usageStatsManager: UsageStatsManager,
        startTime: Long
    ): Map<String, Long> {
        val currentTime = System.currentTimeMillis()
        if (startTime >= currentTime) return emptyMap()

        val usageMap = mutableMapOf<String, Long>()
        var activePkg: String? = null
        var activeStartTime = 0L
        var isScreenOn = false

        val events = queryUsageEvents(usageStatsManager, startTime - 300000L, currentTime)
        val event = UsageEvents.Event()

        while (events?.hasNextEvent() == true) {
            events.getNextEvent(event)
            val pkg = event.packageName
            val time = event.timeStamp

            when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> isScreenOn = true
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    isScreenOn = false
                    activePkg?.let { p ->
                        val segmentStart = maxOf(activeStartTime, startTime)
                        val segmentEnd = minOf(time, currentTime)
                        if (segmentStart < segmentEnd) {
                            usageMap[p] = (usageMap[p] ?: 0L) + (segmentEnd - segmentStart)
                        }
                    }
                    activePkg = null
                    activeStartTime = 0L
                }
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (isScreenOn) {
                        if (activePkg != null) {
                            val pkg = activePkg
                            val segmentStart = maxOf(activeStartTime, startTime)
                            val segmentEnd = minOf(time, currentTime)
                            if (segmentStart < segmentEnd) {
                                usageMap[pkg] = (usageMap[pkg] ?: 0L) + (segmentEnd - segmentStart)
                            }
                        }
                        activePkg = pkg
                        activeStartTime = time
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (activePkg == pkg) {
                        val segmentStart = maxOf(activeStartTime, startTime)
                        val segmentEnd = minOf(time, currentTime)
                        if (segmentStart < segmentEnd) {
                            usageMap[pkg] = (usageMap[pkg] ?: 0L) + (segmentEnd - segmentStart)
                        }
                        activePkg = null
                        activeStartTime = 0L
                    }
                }
            }
        }

        if (isScreenOn && activePkg != null) {
            val segmentStart = maxOf(activeStartTime, startTime)
            val segmentEnd = currentTime
            if (segmentStart < segmentEnd) {
                usageMap[activePkg!!] = (usageMap[activePkg!!] ?: 0L) + (segmentEnd - segmentStart)
            }
        }

        return usageMap.filterKeys { !SharedMonitoringState.isPrivatePackage(it) }
    }

    /**
     * 全类唯一的 `queryEvents` 调用点：统一兜异常，读失败返回 null，
     * 由调用方决定退化方式（今日单元按无数据处理 / 增量状态原地不动）。
     */
    private fun queryUsageEvents(
        usageStatsManager: UsageStatsManager,
        beginTime: Long,
        endTime: Long
    ): UsageEvents? = try {
        usageStatsManager.queryEvents(beginTime, endTime)
    } catch (e: Exception) {
        null
    }

    /**
     * **唯一**的事件遍历（全量与增量走的是同一个函数，差别只在三个参数）。
     *
     * 一轮 `queryEvents` 把 RESUMED/PAUSED 配成会话，每段按小时切开；会话次数与最后使用时间
     * 也在**同一轮遍历**里顺手记下（不额外扫事件）。
     *
     * 不用 `queryUsageStats(INTERVAL_DAILY)` 求总量：它的桶按自然日切、
     * `totalTimeInForeground` 覆盖整桶，跨到昨天的桶会被整块算进「今天」，
     * 凌晨看着就像把昨天的量也吞了。
     *
     * **锁屏**：这里只认前台/后台（RESUMED/PAUSED）事件，**不认 SCREEN_INTERACTIVE /
     * SCREEN_NON_INTERACTIVE**。被删掉的旧页面实现会在灭屏那一刻收口，等于把锁屏时长剔掉；
     * 这份单元不做这件事 —— 灭屏时系统一般会给前台应用下发 ACTIVITY_PAUSED，那时会话自然
     * 收口；但若某个机型/场景（例如全屏播放）灭屏不下发 PAUSED，这段锁屏时间会被算进前台
     * 时长。这是有意的取舍：两处数字一致优先。**这段说明不要删掉。**
     *
     * **增量为什么是全等的**（三段话，别删）：
     * 1. 计时只累加 `[countFrom, end]`。上一轮的账本已经含 `[.., countFrom]`，重叠窗口里
     *    重复读到的事件 `stamp ≤ countFrom` ⇒ `segmentTo ≤ segmentFrom`，既不写时长也不计数；
     *    而时间戳 > countFrom 的事件，全量当初也会在同样的时刻、以同样的 stamp 处理 ——
     *    所以「本轮增量 + 上轮账本」与「本轮全量」逐字节同源。
     * 2. 未闭合会话（[DayAccumulator.openPackage]/[DayAccumulator.openStart]）连开会话的
     *    起点一起带到下一轮，收口时按 `stamp` 结算，不会按 `end` 硬截；于是「一直开着的会话」
     *    每轮只贡献 `[countFrom, 本轮收口点]` 这一段。
     * 3. 会话计数按**整段**长度（`segmentTo - max(from, dayStart)`）判 4 秒门槛；上一轮收尾
     *    已经因为超门槛记过数的（`countFrom - 会话起点 > 门槛`）本轮不再记 —— 全量在
     *    `end` 处只记一次，增量也只记一次。
     *
     * @param queryFrom 事件查询起点（全量 = 今日0点 − 12h 回看；增量 = 上次截止点 − 1s 重叠）
     * @param countFrom 计时/计数起点：只把 `[countFrom, end]` 累加进账本
     * @param acc 累计器：全量传空账本，增量传上一轮账本的深拷贝
     * @return 写好的账本；事件流读取失败返回 null（此时 [acc] 未被改动，调用方可原地重试）
     */
    private fun scanDayUsageEvents(
        usageStatsManager: UsageStatsManager,
        dayStart: Long,
        queryFrom: Long,
        countFrom: Long,
        end: Long,
        packageFilter: Set<String>?,
        acc: DayAccumulator,
        notes: MutableList<String>
    ): DayAccumulator? {
        val events = queryUsageEvents(usageStatsManager, queryFrom, end)
        if (events == null) {
            notes += "UsageEvents 读取失败，今日用量按无数据处理"
            return null
        }

        val cells = acc.cells
        // 同一轮遍历顺手记：会话次数、最后使用时间（过滤集合与时长单元格保持同一份）。
        val sessions = acc.sessions
        val lastUsed = acc.lastUsed
        // 未闭合会话：包名 -> 开始时刻。前台只有一个，但这里按包记录，
        // 这样「A 还没 PAUSED 就被 B 的 RESUMED 顶掉」也能正确收口。
        // 初始值来自上一轮扫描（增量）；全量时为空。
        // 过滤放在累计处而不是查询处：open 始终按真实前台切换收口，边界不受过滤影响。
        val open = HashMap<String, Long>(2)
        acc.openPackage?.let { open[it] = acc.openStart }
        val zoneId = ZoneId.systemDefault()

        fun accepted(pkg: String): Boolean = packageFilter == null || pkg in packageFilter

        fun closeSession(pkg: String, upto: Long) {
            val from = open.remove(pkg) ?: return
            if (!accepted(pkg)) return
            // 与全量裁剪口径一致：只在 [countFrom, end] 内入账。
            val segmentFrom = maxOf(from, countFrom)
            val segmentTo = minOf(upto, end)
            if (segmentTo > segmentFrom) {
                addHourCells(cells, pkg, segmentFrom, segmentTo, zoneId)
                // 会话计数：一次 RESUMED→收口记 1 次，门槛见 SESSION_MIN_DURATION_MS。
                // 门槛按整段会话长度算（不是重叠窗口内的长度），增量与全量同口径。
                val sessionStart = maxOf(from, dayStart)
                val alreadyCounted = countFrom - sessionStart > SESSION_MIN_DURATION_MS
                if (segmentTo - sessionStart > SESSION_MIN_DURATION_MS && !alreadyCounted) {
                    sessions[pkg] = (sessions[pkg] ?: 0) + 1
                }
            }
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val stamp = minOf(maxOf(event.timeStamp, dayStart), end)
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
                    if (accepted(pkg)) lastUsed[pkg] = stamp
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    closeSession(pkg, stamp)
                    if (accepted(pkg)) lastUsed[pkg] = stamp
                }
            }
        }
        // 收尾：遍历结束时仍在前台的会话，按 end 截断计入（同时算 1 次会话）；
        // 同时把「还开着」这件事留给下一轮 —— 下一轮从 end 接着算，不会重复也不会漏。
        acc.openPackage = open.keys.firstOrNull()
        acc.openStart = acc.openPackage?.let { pkg -> open[pkg] } ?: 0L
        for (pkg in open.keys.toList()) closeSession(pkg, end)
        return acc
    }

    /**
     * 出口：原始账本 → 对外单元。
     *
     * 这里做「总量不超过距零点时长」的防御性缩放。缩放依赖 `now`，所以账本里存的是**没有
     * 缩放过**的原始值（见 [DayAccumulator]）：每轮出口现算，增量结果就始终等于
     * 「同一时刻全量重扫」的结果，而不是在上一轮缩放结果上再缩放一次。
     */
    private fun assembleDayUsage(
        acc: DayAccumulator,
        dayStart: Long,
        end: Long,
        notes: MutableList<String>
    ): DayUsageUnits {
        val cells = acc.cells
        // 防御：今天还没过完，总量不可能超过「当前时刻距零点」。
        val elapsed = (end - dayStart).coerceAtLeast(0L)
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
            return unitsOf(scaled, notes, acc.sessions, acc.lastUsed)
        }
        return unitsOf(cells, notes, acc.sessions, acc.lastUsed)
    }

    /**
     * 对照/自检入口：**不读也不写**缓存与增量状态，直接对 `[今日0点, now]` 做一次全量扫描。
     *
     * 生产代码不调用它；离线 JVM 断言（`.kt-harness`）用它当「同一时刻全量重扫」的基准，
     * 与增量结果逐字段比对。放在这里而不是断言里，是为了让基准与线上全量走**同一份**实现
     * （否则比的是两份代码，证明不了等价）。
     */
    internal fun collectDayUsageUnitsForCheck(
        usageStatsManager: UsageStatsManager,
        now: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0,
        packageFilter: Set<String>? = null
    ): DayUsageUnits {
        val todayStart = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
        val notes = ArrayList<String>(2)
        val acc = scanDayUsageEvents(
            usageStatsManager,
            dayStart = todayStart,
            queryFrom = fullScanQueryFrom(todayStart),
            countFrom = todayStart,
            end = now,
            packageFilter = packageFilter,
            acc = DayAccumulator(),
            notes = notes
        ) ?: return unitsOf(emptyMap(), notes)
        return assembleDayUsage(acc, todayStart, now, notes)
    }

    /** 把一段 [from, to) 按自然小时切开，累加到 `包 -> 小时 -> 时长` 的单元里。 */
    private fun addHourCells(
        target: HashMap<String, HashMap<Int, Long>>,
        packageName: String,
        from: Long,
        to: Long,
        zoneId: ZoneId
    ) {
        var cursor = from
        while (cursor < to) {
            val zoned = Instant.ofEpochMilli(cursor).atZone(zoneId)
            val nextHour = zoned.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
            val segmentEnd = minOf(nextHour, to)
            val hour = zoned.hour
            val bucket = target.getOrPut(packageName) { HashMap() }
            bucket[hour] = (bucket[hour] ?: 0L) + (segmentEnd - cursor)
            cursor = segmentEnd
        }
    }

    /** 把 `包 -> 小时 -> 时长` 折算成对外单元：每包总时长与今日总量都从同一份 cells 求和。 */
    private fun unitsOf(
        cells: Map<String, HashMap<Int, Long>>,
        notes: List<String>,
        sessions: Map<String, Int> = emptyMap(),
        lastUsed: Map<String, Long> = emptyMap()
    ): DayUsageUnits {
        val hourlyByPackage = LinkedHashMap<String, Map<Int, Long>>(cells.size)
        val totalByPackage = LinkedHashMap<String, Long>(cells.size)
        var total = 0L
        for ((pkg, hours) in cells) {
            val millis = hours.values.sum()
            if (millis <= 0L) continue
            hourlyByPackage[pkg] = hours
            totalByPackage[pkg] = millis
            total += millis
        }
        // 会话数 / 最后使用时间只保留真正入账的包，三个 map 的 key 集合保持一致。
        return DayUsageUnits(
            hourlyByPackage = hourlyByPackage,
            totalByPackage = totalByPackage,
            totalMillis = total,
            notes = notes,
            sessionCounts = sessions.filterKeys { it in totalByPackage },
            lastUsedByPackage = lastUsed.filterKeys { it in totalByPackage }
        )
    }

    /**
     * 上一轮扫描结束时**仍然开着**的前台会话包名（没等到 PAUSED / 没被别的前台顶掉）；
     * 不知道返回 null。
     *
     * 只读、不触发扫描：调用方先用 [fetchDayUsageUnits] 拿最新一轮，再读这里 —— 于是
     * 「前台是谁」与「今日时长」出自同一次事件遍历，不会各扫一遍。
     *
     * 口径：这是**真实前台**，不受 `packageFilter` 影响。桌面通常不在「可统计应用」集合里，
     * 但它照样会出现在这里 —— 「回到桌面」能被认出来，靠的就是这一点。
     */
    fun lastForegroundPackage(): String? =
        synchronized(unitsLock) { incrementalState?.acc?.openPackage }

    /**
     * 只作废**结果缓存**，保留增量账本：下一次读不会退化成全量，而是从上次扫描截止点
     * 继续增量（口径没变，账本可以接着用）。
     *
     * 与 [clearCache] 的分工：
     * - 想要「现在就看到新数」（小部件解锁后每分钟一次 force 刷新、回前台）→ 用这个，
     *   代价只有一次增量扫描；
     * - 口径变了或要「彻底重来」（隐私包、排除应用、日切时间、换日）→ 用 [clearCache]，
     *   它连增量状态一起丢，下一次退回全量。
     */
    fun invalidateResultCache() {
        synchronized(refreshLock) {
            lastResult = null
            lastQueryTime = 0L
            lastResultTodayStart = 0L
            lastResultFilterHash = null
            synchronized(unitsLock) {
                lastUnitsResult = null
                lastUnitsQueryTime = 0L
                lastUnitsTodayStart = 0L
                lastUnitsFilterHash = null
                // incrementalState 故意不动。
            }
        }
    }

    /**
     * 作废所有口径缓存：页面结果、今日单元、以及**增量状态**一起清。
     *
     * 口径变更（排除应用、日切时间、隐私包）后必须两边同步失效，否则页面会拿着
     * 旧集合映射出的数，和小部件对不上。增量状态也必须一起丢 —— 它记的是「上一轮按旧集合
     * 累计到哪」，留着它会把旧集合的时长带进新集合的账本；下一次调用因此退回全量重扫。
     */
    fun clearCache() {
        synchronized(refreshLock) {
            lastResult = null
            lastQueryTime = 0L
            lastResultTodayStart = 0L
            lastResultFilterHash = null
            synchronized(unitsLock) {
                lastUnitsResult = null
                lastUnitsQueryTime = 0L
                lastUnitsTodayStart = 0L
                lastUnitsFilterHash = null
                incrementalState = null
            }
        }
    }
}
