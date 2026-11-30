package com.etrisad.zenith.util

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.SparseArray
import com.etrisad.zenith.service.SharedMonitoringState
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object ScreenUsageHelper {
    data class UsageResult(
        val appUsageMap: Map<String, Long>,
        val hourlyUsageMap: Map<Int, Map<String, Long>>,
        val sessionCounts: Map<String, Int>,
        val lastUsedMap: Map<String, Long> = emptyMap(),
        val totalGlobalUsage: Long = 0L
    )

    /**
     * 「今日用量单元」：一份 `pkg -> hour -> 时长` 的表，外加由它派生的每包总时长与今日总量。
     * 小部件的总量 / 分类 / 应用榜 / 柱状图全部从这一份单元派生，所以四者之和必然相等。
     */
    data class DayUsageUnits(
        /** 包名 -> 小时(0..23) -> 时长(ms)。 */
        val hourlyByPackage: Map<String, Map<Int, Long>>,
        /** 每包总时长 = 该包各小时之和（不是独立口径）。 */
        val totalByPackage: Map<String, Long>,
        /** 今日总量 = 每包总时长之和 = 各小时之和。 */
        val totalMillis: Long,
        /** 数据异常说明（事件流读失败、总量超上限被裁剪等），不参与计算，只留痕。 */
        val notes: List<String> = emptyList()
    )

    @Volatile
    private var lastResult: UsageResult? = null
    @Volatile
    private var lastQueryTime = 0L
    @Volatile
    var cacheDuration = 60000L
        private set

    fun updateCacheDuration(durationMs: Long) {
        cacheDuration = durationMs
    }
    private val refreshLock = Any()

    private const val MIDNIGHT_LOOKBACK_MS = 600000L
    private const val SESSION_MIN_DURATION = 4000L
    private const val MIN_SEGMENT_DURATION = 100L
    private const val SESSION_TIMEOUT_MS = 60000L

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

    private val accumulatedUsageMap = mutableMapOf<String, Long>()
    private val accumulatedHourlyMap = SparseArray<HashMap<String, Long>>()
    private val accumulatedSessionCounts = mutableMapOf<String, Int>()
    private var lastParsedTimestamp = 0L
    private var currentActivePkg: String? = null
    private var currentActiveStartTime = 0L
    private var currentIsScreenOn = true
    private var lastTotalGlobalUsage = 0L
    private var lastParsedDate: String? = null

    // 今日单元（小部件口径）自己的缓存槽：与上面的增量解析互不覆盖，
    // 只在「清缓存」这件事上同步（见 clearIncrementalState），TTL 见 DAY_UNITS_MAX_CACHE_MS。
    @Volatile
    private var lastUnitsResult: DayUsageUnits? = null
    @Volatile
    private var lastUnitsQueryTime = 0L
    @Volatile
    private var lastUnitsTodayStart = 0L
    @Volatile
    private var lastUnitsFilterHash: Int? = null
    private val unitsLock = Any()

    fun fetchDetailedUsageToday(
        usageStatsManager: UsageStatsManager,
        includeHourly: Boolean = false,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): UsageResult {
        val currentTime = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val todayStart = DateTimeUtils.getDayStartTime(currentTime, dayStartHour, dayStartMinute)
        val todayDateStr = DateTimeUtils.getDayStartDateString(currentTime, dayStartHour, dayStartMinute)

        val cached = lastResult
        if (cached != null && currentTime - lastQueryTime < cacheDuration &&
            (!includeHourly || cached.hourlyUsageMap.isNotEmpty()) &&
            lastParsedDate == todayDateStr) {
            return cached
        }

        synchronized(refreshLock) {
            val reCached = lastResult
            if (reCached != null && currentTime - lastQueryTime < cacheDuration &&
                (!includeHourly || reCached.hourlyUsageMap.isNotEmpty()) &&
                lastParsedDate == todayDateStr) {
                return reCached
            }

            if (lastParsedDate != todayDateStr || lastParsedTimestamp < todayStart - MIDNIGHT_LOOKBACK_MS) {
                clearIncrementalState()
                lastParsedDate = todayDateStr
            }

            val startQuery = if (lastParsedTimestamp == 0L) todayStart - MIDNIGHT_LOOKBACK_MS else lastParsedTimestamp
            val endQuery = currentTime

            if (endQuery > startQuery) {
                val events = try {
                    usageStatsManager.queryEvents(startQuery, endQuery)
                } catch (e: Exception) {
                    null
                }

                val event = UsageEvents.Event()
                while (events?.hasNextEvent() == true) {
                    events.getNextEvent(event)
                    val pkg = event.packageName
                    val time = event.timeStamp.coerceAtMost(endQuery)
                    if (time < lastParsedTimestamp) continue
                    processEvent(event, pkg, time, todayStart, endQuery, zoneId, true)
                    lastParsedTimestamp = time
                }
                lastParsedTimestamp = maxOf(lastParsedTimestamp, endQuery)
            }

            val aggregatedStats = try {
                usageStatsManager.queryAndAggregateUsageStats(todayStart, endQuery)
            } catch (e: Exception) {
                null
            }
            val lastUsedMap = mutableMapOf<String, Long>()
            val visibleStats = aggregatedStats?.filterKeys { !SharedMonitoringState.isPrivatePackage(it) }
            visibleStats?.forEach { (pkg, stats) ->
                lastUsedMap[pkg] = stats.lastTimeUsed
            }

            val rawResult = buildResult(currentTime, todayStart, zoneId, includeHourly, lastUsedMap, visibleStats)
            val rounded = rawResult.copy(
                appUsageMap = rawResult.appUsageMap.mapValues { (it.value / 1000L) * 1000L },
                hourlyUsageMap = rawResult.hourlyUsageMap.mapValues { hEntry ->
                    hEntry.value.mapValues { (it.value / 1000L) * 1000L }
                },
                totalGlobalUsage = (rawResult.totalGlobalUsage / 1000L) * 1000L
            )
            lastResult = rounded
            lastQueryTime = currentTime
            return rounded
        }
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

    private fun processEvent(
        event: UsageEvents.Event,
        pkg: String?,
        time: Long,
        todayStart: Long,
        endQuery: Long,
        zoneId: ZoneId,
        includeHourly: Boolean
    ) {
        if (currentActivePkg?.let { SharedMonitoringState.isPrivatePackage(it) } == true) {
            currentActivePkg = null
            currentActiveStartTime = 0L
        }
        val isAppTransition = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
            event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
            event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
            event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
        if (isAppTransition && pkg != null && SharedMonitoringState.isPrivatePackage(pkg)) {
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                currentActivePkg?.let { active ->
                    commitSegment(active, currentActiveStartTime, time, todayStart, endQuery, zoneId, includeHourly)
                }
                currentActivePkg = null
                currentActiveStartTime = 0L
            }
            return
        }
        when (event.eventType) {
            UsageEvents.Event.SCREEN_INTERACTIVE -> currentIsScreenOn = true
            UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                currentIsScreenOn = false
                currentActivePkg?.let { p ->
                    commitSegment(p, currentActiveStartTime, time, todayStart, endQuery, zoneId, includeHourly)
                }
                currentActivePkg = null
                currentActiveStartTime = 0L
            }
            UsageEvents.Event.ACTIVITY_RESUMED,
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                if (currentIsScreenOn && pkg != null) {
                    val className = event.className
                    if (className != null && (className.contains("Notification") ||
                                className.contains("notification") ||
                                className.contains("Toast") ||
                                className.contains("toast"))) {
                        return
                    }

                    if (currentActivePkg != null) {
                        commitSegment(currentActivePkg!!, currentActiveStartTime, time, todayStart, endQuery, zoneId, includeHourly)
                    }
                    currentActivePkg = pkg
                    currentActiveStartTime = time
                }
            }
            UsageEvents.Event.ACTIVITY_PAUSED,
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                if (pkg != null && currentActivePkg == pkg) {
                    commitSegment(pkg, currentActiveStartTime, time, todayStart, endQuery, zoneId, includeHourly)
                    currentActivePkg = null
                    currentActiveStartTime = 0L
                }
            }
        }
    }

    private fun commitSegment(
        pkg: String,
        startTime: Long,
        endTime: Long,
        todayStart: Long,
        endQuery: Long,
        zoneId: ZoneId,
        includeHourly: Boolean
    ) {
        val segmentStart = maxOf(startTime, todayStart)
        val segmentEnd = minOf(endTime, endQuery)
        if (segmentStart < segmentEnd) {
            val duration = segmentEnd - segmentStart
            if (duration > MIN_SEGMENT_DURATION) {
                accumulatedUsageMap[pkg] = (accumulatedUsageMap[pkg] ?: 0L) + duration
                lastTotalGlobalUsage += duration
                if (duration > SESSION_MIN_DURATION) {
                    accumulatedSessionCounts[pkg] = (accumulatedSessionCounts[pkg] ?: 0) + 1
                }
                if (includeHourly) {
                    var currentMillis = segmentStart
                    var currentZdt = Instant.ofEpochMilli(currentMillis).atZone(zoneId)
                    var nextHourZdt = currentZdt.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                    var nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                    while (currentMillis < segmentEnd) {
                        val hour = currentZdt.hour
                        val segEnd = if (nextHourMillis < segmentEnd) nextHourMillis else segmentEnd
                        val duration = segEnd - currentMillis
                        if (duration > 0) {
                            var pkgMap = accumulatedHourlyMap.get(hour)
                            if (pkgMap == null) {
                                pkgMap = HashMap()
                                accumulatedHourlyMap.put(hour, pkgMap)
                            }
                            pkgMap[pkg] = (pkgMap[pkg] ?: 0L) + duration
                        }
                        currentMillis = segEnd
                        if (currentMillis < segmentEnd) {
                            currentZdt = nextHourZdt
                            nextHourZdt = currentZdt.plusHours(1)
                            nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
                        }
                    }
                }
            }
        }
    }

    private fun buildResult(
        currentTime: Long,
        todayStart: Long,
        zoneId: ZoneId,
        includeHourly: Boolean,
        lastUsedMap: Map<String, Long>,
        aggregatedStats: Map<String, android.app.usage.UsageStats>?
    ): UsageResult {
        val finalUsageMap = accumulatedUsageMap.toMutableMap()
        val finalSessionCounts = accumulatedSessionCounts.toMutableMap()
        var finalTotalGlobalUsage = lastTotalGlobalUsage

        if (currentIsScreenOn && currentActivePkg != null) {
            val p = currentActivePkg!!
            val segmentStart = maxOf(currentActiveStartTime, todayStart)
            var segmentEnd = currentTime

            val stats = aggregatedStats?.get(p)
            if (stats != null) {
                val lastActivity = if (stats.lastTimeUsed > stats.lastTimeVisible) stats.lastTimeUsed else stats.lastTimeVisible
                if (lastActivity in (segmentStart + 1) until segmentEnd && (currentTime - lastActivity) > SESSION_TIMEOUT_MS) {
                    segmentEnd = lastActivity
                }
            }

            if (segmentStart < segmentEnd) {
                val duration = segmentEnd - segmentStart
                if (duration > MIN_SEGMENT_DURATION) {
                    finalUsageMap[p] = (finalUsageMap[p] ?: 0L) + duration
                    finalTotalGlobalUsage += duration
                    if (duration > SESSION_MIN_DURATION) {
                        finalSessionCounts[p] = (finalSessionCounts[p] ?: 0) + 1
                    }
                }
            }
        }

        val resultHourlyMap = if (includeHourly) {
            val hMap = mutableMapOf<Int, MutableMap<String, Long>>()
            for (i in 0 until accumulatedHourlyMap.size()) {
                val h = accumulatedHourlyMap.keyAt(i)
                hMap[h] = accumulatedHourlyMap.valueAt(i).toMutableMap()
            }
            if (currentIsScreenOn && currentActivePkg != null) {
                val p = currentActivePkg!!
                val segmentStart = maxOf(currentActiveStartTime, todayStart)
                var segmentEnd = currentTime
                val stats = aggregatedStats?.get(p)
                if (stats != null) {
                    val lastActivity = if (stats.lastTimeUsed > stats.lastTimeVisible) stats.lastTimeUsed else stats.lastTimeVisible
                    if (lastActivity in (segmentStart + 1) until segmentEnd && (currentTime - lastActivity) > SESSION_TIMEOUT_MS) {
                        segmentEnd = lastActivity
                    }
                }
                if (segmentStart < segmentEnd) {
                    addHourlyUsage(hMap, p, segmentStart, segmentEnd, zoneId)
                }
            }
            hMap
        } else emptyMap<Int, Map<String, Long>>()

        return UsageResult(finalUsageMap, resultHourlyMap, finalSessionCounts, lastUsedMap, finalTotalGlobalUsage)
    }

    private fun clearIncrementalState() {
        accumulatedUsageMap.clear()
        accumulatedHourlyMap.clear()
        accumulatedSessionCounts.clear()
        lastParsedTimestamp = 0L
        currentActivePkg = null
        currentActiveStartTime = 0L
        currentIsScreenOn = true
        lastTotalGlobalUsage = 0L
        lastResult = null
        // 今日单元那份缓存也一起作废：口径变了（排除应用、日切时间）两边必须同步失效。
        synchronized(unitsLock) {
            lastUnitsResult = null
            lastUnitsQueryTime = 0L
            lastUnitsTodayStart = 0L
            lastUnitsFilterHash = null
        }
    }

    private fun addHourlyUsage(
        hourlyMap: MutableMap<Int, MutableMap<String, Long>>,
        packageName: String,
        start: Long,
        end: Long,
        zoneId: ZoneId
    ) {
        var currentMillis = start
        var currentZdt = Instant.ofEpochMilli(currentMillis).atZone(zoneId)

        var nextHourZdt = currentZdt.plusHours(1).withMinute(0).withSecond(0).withNano(0)
        var nextHourMillis = nextHourZdt.toInstant().toEpochMilli()

        while (currentMillis < end) {
            val hour = currentZdt.hour
            val segmentEnd = if (nextHourMillis < end) nextHourMillis else end
            val duration = segmentEnd - currentMillis

            if (duration > 0) {
                val pkgMap = hourlyMap.getOrPut(hour) { hashMapOf() }
                pkgMap[packageName] = (pkgMap[packageName] ?: 0L) + duration
            }

            currentMillis = segmentEnd
            if (currentMillis < end) {
                currentZdt = nextHourZdt
                nextHourZdt = currentZdt.plusHours(1)
                nextHourMillis = nextHourZdt.toInstant().toEpochMilli()
            }
        }
    }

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
     * 再按小时切开。返回的单元是总量 / 分类 / 应用榜 / 柱状图的公共来源。
     *
     * 不用 `queryUsageStats(INTERVAL_DAILY)` 求总量：它的桶按自然日切、
     * `totalTimeInForeground` 覆盖整桶，跨到昨天的桶会被整块算进「今天」，
     * 凌晨看着就像把昨天的量也吞了。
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
        val zoneId = ZoneId.systemDefault()

        fun closeSession(pkg: String, upto: Long) {
            val from = open.remove(pkg) ?: return
            if (packageFilter != null && pkg !in packageFilter) return
            val segmentFrom = maxOf(from, start)
            val segmentTo = minOf(upto, end)
            if (segmentTo > segmentFrom) {
                addHourCells(cells, pkg, segmentFrom, segmentTo, zoneId)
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
            return unitsOf(scaled, notes)
        }
        return unitsOf(cells, notes)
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
        notes: List<String>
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
        return DayUsageUnits(hourlyByPackage, totalByPackage, total, notes)
    }

    fun clearCache() {
        synchronized(refreshLock) {
            clearIncrementalState()
        }
    }
}
