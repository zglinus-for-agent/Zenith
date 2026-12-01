package com.etrisad.zenith

import android.app.Activity
import android.app.Application
import android.content.res.Configuration
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

import com.etrisad.zenith.crash.CrashHandler
import com.etrisad.zenith.crash.SafeMode
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.widget.ScreenTimeWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZenithApplication : Application(), ImageLoaderFactory {

    private var lastUiMode: Int = 0
    private var startedActivityCount = 0
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        private var workersEnqueued = false
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val recapRepository: com.etrisad.zenith.data.repository.RecapRepository by lazy {
        com.etrisad.zenith.data.repository.RecapRepository(
            this,
            ZenithDatabase.getDatabase(this).recapDao(),
            userPreferencesRepository
        )
    }

    val shieldRepository: ShieldRepository by lazy {
        try {
            DbLogBuffer.d("ZenithDB", "Initializing database...")
            val database = ZenithDatabase.getDatabase(this)
            ZenithDatabase.verifyDatabase(database)
            ShieldRepository(
                database.shieldDao(),
                database.scheduleDao(),
                database.dailyUsageDao(),
                database.hourlyUsageDao(),
                database.websiteUsageDao(),
                database,
                userPreferencesRepository
            )
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "DB_INIT_FAILED: ${e.message} - attempting destructive rebuild")
            ZenithDatabase.closeDatabase()
            DbLogBuffer.d("ZenithDB", "Rebuilding database after failure...")
            val database = ZenithDatabase.getDatabase(this)
            ZenithDatabase.verifyDatabase(database)
            DbLogBuffer.w("ZenithDB", "DB_REBUILT: Previous data may be lost after destructive rebuild")
            ShieldRepository(
                database.shieldDao(),
                database.scheduleDao(),
                database.dailyUsageDao(),
                database.hourlyUsageDao(),
                database.websiteUsageDao(),
                database,
                userPreferencesRepository
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        // 「今日」包集合只此一份构造（launcher 包 − 本包 − 隐私包），页面与小部件共用；
        // 页面侧 fetchDetailedUsageToday 的签名里没有 Context，这里把 applicationContext 交给它。
        com.etrisad.zenith.util.ScreenUsageHelper.install(this)

        lastUiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                com.etrisad.zenith.service.AppStateHolder.isAppVisible = true
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                com.etrisad.zenith.service.AppStateHolder.isAppVisible = startedActivityCount > 0
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
        if (SafeMode.isEnabled(this)) {
            DbLogBuffer.w(
                "ZenithApp",
                "SAFE_MODE: booting without user data; workers and monitoring stay off"
            )
            return
        }
        applicationScope.launch(Dispatchers.IO) {
            try {
                shieldRepository
            } catch (_: Exception) {
            }
        }
        // 分类一变就让小部件重画一次：图例的名字/颜色/排序都来自分类表，
        // 不主动刷新就要等 30 分钟定时或下次回前台，用户会以为「改了没用」。
        var lastAppCategories: Map<String, String>? = null
        applicationScope.launch {
            try {
                userPreferencesRepository.userPreferencesFlow.collect { prefs ->
                    com.etrisad.zenith.service.SharedMonitoringState.privatePackages = prefs.privatePackages
                    com.etrisad.zenith.service.SharedMonitoringState.excludedFromTrackingPackages = prefs.excludedFromTrackingPackages
                    com.etrisad.zenith.service.SharedMonitoringState.accessibilityLimitedMode = prefs.accessibilityLimitedMode
                    com.etrisad.zenith.service.SharedMonitoringState.notificationInterceptionEnabled = prefs.notificationInterceptionEnabled
                    com.etrisad.zenith.service.SharedMonitoringState.notificationExcludedPackages = prefs.notificationExcludedPackages
                    com.etrisad.zenith.service.SharedMonitoringState.storeInterceptedNotificationContent = prefs.storeInterceptedNotificationContent
                    com.etrisad.zenith.service.SharedMonitoringState.updateRestrictedPackages()

                    val categories = prefs.appCategories
                    val previous = lastAppCategories
                    if (previous != null && previous != categories) {
                        try {
                            ScreenTimeWidgetUpdater.refreshAsync(this@ZenithApplication, force = true)
                        } catch (t: Throwable) {
                            android.util.Log.w("ScreenTimeWidget", "category change refresh failed", t)
                        }
                    }
                    lastAppCategories = categories
                }
            } catch (_: Exception) {
            }
        }

        if (!workersEnqueued) {
            workersEnqueued = true
            applicationScope.launch {
                try {
                    val prefs = userPreferencesRepository.userPreferencesFlow.first()
                    com.etrisad.zenith.service.UsageSyncWorker.enqueue(this@ZenithApplication)
                    com.etrisad.zenith.worker.StreakRefreshWorker.enqueue(this@ZenithApplication)
                    if (prefs.dailyRecapEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleDailyRecap(this@ZenithApplication)
                    }
                    if (prefs.weeklyInsightEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleWeeklyInsight(this@ZenithApplication)
                    }
                    if (prefs.recapNotificationEnabled) {
                        com.etrisad.zenith.worker.NotificationInsightsWorker.scheduleMonthlyRecap(this@ZenithApplication)
                    }
                    if (prefs.alarmMasterEnabled) {
                        com.etrisad.zenith.worker.AlarmWatchdogWorker.enqueue(this@ZenithApplication)
                    }
                } catch (_: Exception) {
                    try { com.etrisad.zenith.service.UsageSyncWorker.enqueue(this@ZenithApplication) } catch (_: Exception) {}
                }
            }
        }

        applicationScope.launch {
            try {
                userPreferencesRepository.migrateAlarmIdsIfNeeded()
            } catch (_: Exception) {}
        }

        applicationScope.launch {
            try {
                val prefs = userPreferencesRepository.userPreferencesFlow.first()
                com.etrisad.zenith.service.DndStateManager.reconcileWithPrefs(
                    this@ZenithApplication,
                    prefs.bedtimeEnabled,
                    prefs.bedtimeDndEnabled,
                    prefs.bedtimeStartTime,
                    prefs.bedtimeEndTime,
                    prefs.bedtimeDays
                )
            } catch (_: Exception) {}
        }

        // 解锁/锁屏这两个广播从 Android 8 起不接受清单静态注册（不在隐式广播豁免表里），
        // 必须在进程内动态注册，否则「回桌面刷新」的那条探针根本不会启动。
        try {
            val wakeReceiver = com.etrisad.zenith.ui.widget.ScreenTimeWidgetWakeReceiver()
            val wakeFilter = android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_USER_PRESENT)
                addAction(android.content.Intent.ACTION_SCREEN_OFF)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(wakeReceiver, wakeFilter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(wakeReceiver, wakeFilter)
            }
            // 装完包 / 进程被系统重启后，USER_PRESENT 不会补发；只要屏幕亮着就把探针挂上。
            com.etrisad.zenith.ui.widget.ScreenTimeWidgetWakeReceiver.ensureProbe(this)
        } catch (t: Throwable) {
            android.util.Log.w("ScreenTimeWidget", "register wake receiver failed", t)
        }

        applicationScope.launch {
            try {
                kotlinx.coroutines.delay(1000)
                ScreenTimeWidgetUpdater.refreshNow(this@ZenithApplication)
            } catch (t: Throwable) {
                android.util.Log.w("ScreenTimeWidget", "startup refresh failed", t)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(com.etrisad.zenith.util.coil.AppIconMapper())
                add(com.etrisad.zenith.util.coil.AppIconFetcher.Factory(this@ZenithApplication))
                add(com.etrisad.zenith.util.coil.FaviconMapper())
                add(com.etrisad.zenith.util.coil.FaviconFetcher.Factory(this@ZenithApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.1)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newUiMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newUiMode != lastUiMode) {
            lastUiMode = newUiMode
            applicationScope.launch {
                try {
                    kotlinx.coroutines.delay(300)
                    ScreenTimeWidgetUpdater.refreshNow(this@ZenithApplication)
                } catch (t: Throwable) {
                    android.util.Log.w("ScreenTimeWidget", "config change refresh failed", t)
                }
            }
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        applicationScope.cancel()
    }
}
