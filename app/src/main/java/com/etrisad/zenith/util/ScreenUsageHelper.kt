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
     * 页面与小部件共用的那个「今日总量」只有一份实现（[collectDayUsageUnits]）：这里不再
     * 自己扫事件、不做增量、不做二次取整，只把同一份今日单元换成 [UsageResult] 的形状，
     * 所以同一时刻两边的总量 / 每包 / 每小时必然相等（相等的是本函数的返回值；调用点
     * 自己的后处理，比如与历史库取 max，不在此列）。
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
            val units = fetchDayUsageUnits(
                usageStatsManager,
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
    ): DayUsageUnits {
        val now = System.currentTimeMillis()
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
            val units = collectDayUsageUnits(usageStatsManager, todayStart, now, packageFilter)
            lastUnitsResult = units
            lastUnitsQueryTime = now
            lastUnitsTodayStart = todayStart
            lastUnitsFilterHash = filterHash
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

        val events = try {
            usageStatsManager.queryEvents(startTime - 300000L, currentTime)
        } catch (e: Exception) {
            null
        }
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
     * 今日单元的唯一采集实现：`queryEvents` 配对 RESUMED/PAUSED，每段裁到 [start, end]
     * 再按小时切开；会话次数与最后使用时间也在**同一轮遍历**里顺手记下（不额外扫事件）。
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
     */
    private fun collectDayUsageUnits(
        usageStatsManager: UsageStatsManager,
        start: Long,
        end: Long,
        packageFilter: Set<String>?
    ): DayUsageUnits {
        val notes = ArrayList<String>(2)
        val events = try {
            usageStatsManager.queryEvents((start - EVENT_LOOKBACK_MS).coerceAtLeast(0L), end)
        } catch (e: Exception) {
            null
        }
        if (events == null) {
            notes += "UsageEvents 读取失败，今日用量按无数据处理"
            return unitsOf(emptyMap(), notes)
        }

        val cells = HashMap<String, HashMap<Int, Long>>()
        // 未闭合会话：包名 -> 开始时刻。前台只有一个，但这里按包记录，
        // 这样「A 还没 PAUSED 就被 B 的 RESUMED 顶掉」也能正确收口。
        // 过滤放在累计处而不是查询处：open 始终按真实前台切换收口，边界不受过滤影响。
        val open = HashMap<String, Long>()
        // 同一轮遍历顺手记：会话次数、最后使用时间（过滤集合与时长单元格保持同一份）。
        val sessions = HashMap<String, Int>()
        val lastUsed = HashMap<String, Long>()
        val zoneId = ZoneId.systemDefault()

        fun accepted(pkg: String): Boolean = packageFilter == null || pkg in packageFilter

        fun closeSession(pkg: String, upto: Long) {
            val from = open.remove(pkg) ?: return
            if (!accepted(pkg)) return
            val segmentFrom = maxOf(from, start)
            val segmentTo = minOf(upto, end)
            if (segmentTo > segmentFrom) {
                addHourCells(cells, pkg, segmentFrom, segmentTo, zoneId)
                // 会话计数：一次 RESUMED→收口记 1 次，门槛见 SESSION_MIN_DURATION_MS。
                if (segmentTo - segmentFrom > SESSION_MIN_DURATION_MS) {
                    sessions[pkg] = (sessions[pkg] ?: 0) + 1
                }
            }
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
                    if (accepted(pkg)) lastUsed[pkg] = stamp
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    closeSession(pkg, stamp)
                    if (accepted(pkg)) lastUsed[pkg] = stamp
                }
            }
        }
        // 收尾：遍历结束时仍在前台的会话，按 now 截断计入（同时算 1 次会话）。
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
            return unitsOf(scaled, notes, sessions, lastUsed)
        }
        return unitsOf(cells, notes, sessions, lastUsed)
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
     * 作废所有口径缓存：页面结果与今日单元一起清。
     *
     * 口径变更（排除应用、日切时间、隐私包）后必须两边同步失效，否则页面会拿着
     * 旧集合映射出的数，和小部件对不上。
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
            }
        }
    }
}
