package com.etrisad.zenith.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class NotificationInsightsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        val pm = applicationContext.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        if (!pm.isInteractive) {
            return Result.success()
        }
        val type = inputData.getString(KEY_INSIGHT_TYPE) ?: return Result.failure()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()

        val channelId = "zenith_insights"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(channelId, "通知洞察", NotificationManager.IMPORTANCE_DEFAULT)
                manager.createNotificationChannel(channel)
            }
        }

        val database = ZenithDatabase.getDatabase(applicationContext)
        val dailyUsageDao = database.dailyUsageDao()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        val cal = Calendar.getInstance()

        when (type) {
            TYPE_DAILY_RECAP -> {
                if (!prefs.dailyRecapEnabled) return Result.success()

                val todayStr = dateFormat.format(cal.time)
                val yesterdayCal = cal.clone() as Calendar; yesterdayCal.add(Calendar.DAY_OF_YEAR, -1)
                val yesterdayStr = dateFormat.format(yesterdayCal.time)

                val todayTotal = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "TOTAL")?.usageTimeMillis ?: 0L
                }
                val yesterdayTotal = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(yesterdayStr, "TOTAL")?.usageTimeMillis ?: 0L
                }

                val shieldToday = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "SHIELD_TOTAL")?.usageTimeMillis ?: 0L
                }
                val goalToday = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "GOAL_TOTAL")?.usageTimeMillis ?: 0L
                }

                if (todayTotal <= 0 && shieldToday <= 0) return Result.success()

                val todayMinutes = todayTotal / 60000
                val yesterdayMinutes = yesterdayTotal / 60000
                val shieldMinutes = shieldToday / 60000
                val goalMinutes = goalToday / 60000
                val otherMinutes = ((todayTotal - shieldToday - goalToday) / 60000).coerceAtLeast(0)

                val targetMinutes = prefs.screenTimeTargetMinutes
                val message = buildString {
                    append("屏幕时间总计：${formatDuration(todayMinutes)}")
                    if (targetMinutes > 0) {
                        val diff = todayMinutes - targetMinutes
                        if (diff > 0) append("（超出目标 ${formatDuration(diff)}）")
                        else append("（低于目标 ${formatDuration(-diff)}）")
                    }
                    if (yesterdayMinutes > 0) {
                        val change = ((todayMinutes - yesterdayMinutes).toFloat() / yesterdayMinutes * 100).toInt()
                        append(" | 较昨天 ${if (change >= 0) "+" else ""}$change%")
                    }
                }

                val detailLines = mutableListOf<String>()
                if (shieldMinutes > 0) detailLines.add("屏蔽用量：${formatDuration(shieldMinutes)}")
                if (goalMinutes > 0) detailLines.add("目标用量：${formatDuration(goalMinutes)}")
                if (otherMinutes > 0) detailLines.add("其他：${formatDuration(otherMinutes)}")

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle("每日专注回顾")
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(
                        if (detailLines.isNotEmpty()) "$message\n\n${detailLines.joinToString("\n")}" else message
                    ))
                    .setSmallIcon(R.drawable.ic_calendar)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_DAILY_RECAP, notification)
            }

            TYPE_WEEKLY_INSIGHT -> {
                if (!prefs.weeklyInsightEnabled) return Result.success()

                val todayStr = dateFormat.format(cal.time)
                val weekAgoCal = cal.clone() as Calendar; weekAgoCal.add(Calendar.DAY_OF_YEAR, -7)
                val weekAgoStr = dateFormat.format(weekAgoCal.time)

                val weeklyData = withContext(Dispatchers.IO) {
                    dailyUsageDao.getRecentUsage(weekAgoStr).first()
                }

                var weeklyTotal = 0L; var blockedTotal = 0L; var goalTotal = 0L; var dailyValues = mutableListOf<Long>()
                for (usage in weeklyData) {
                    when (usage.packageName) {
                        "TOTAL" -> { weeklyTotal += usage.usageTimeMillis; dailyValues.add(usage.usageTimeMillis / 60000) }
                        "SHIELD_TOTAL" -> blockedTotal += usage.usageTimeMillis
                        "GOAL_TOTAL" -> goalTotal += usage.usageTimeMillis
                        "OTHER_TOTAL" -> {}
                    }
                }

                if (weeklyTotal <= 0) return Result.success()

                val weeklyMinutes = weeklyTotal / 60000
                val avgDaily = if (dailyValues.isNotEmpty()) dailyValues.average().toInt() else 0
                val bestDay = dailyValues.maxOrNull() ?: 0
                val worstDay = dailyValues.minOrNull() ?: 0

                val title = "每周洞察"
                val message = "本周共 ${formatDuration(weeklyMinutes)}"
                val detailLines = mutableListOf<String>()
                detailLines.add("日均：${formatDuration(avgDaily.toLong())}")
                detailLines.add("最多：${formatDuration(bestDay)} | 最少：${formatDuration(worstDay)}")
                if (blockedTotal > 0) detailLines.add("屏蔽：${formatDuration(blockedTotal / 60000)}")
                if (goalTotal > 0) detailLines.add("目标：${formatDuration(goalTotal / 60000)}")

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\n${detailLines.joinToString("\n")}"))
                    .setSmallIcon(R.drawable.ic_analytics)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_WEEKLY_INSIGHT, notification)
            }

            TYPE_MONTHLY_RECAP -> {
                if (!prefs.recapNotificationEnabled) return Result.success()

                val startCal = cal.clone() as Calendar
                startCal.add(Calendar.MONTH, -1)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                val endCal = startCal.clone() as Calendar
                endCal.add(Calendar.MONTH, 1)
                endCal.add(Calendar.DAY_OF_MONTH, -1)

                val startStr = dateFormat.format(startCal.time)
                val endStr = dateFormat.format(endCal.time)

                val monthTotal = withContext(Dispatchers.IO) {
                    database.recapDao().periodTotal(startStr, endStr)
                }
                val monthDays = withContext(Dispatchers.IO) {
                    database.recapDao().activeDays(startStr, endStr)
                }
                if (monthTotal <= 0 || monthDays < 7) return Result.success()

                val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(startCal.time)
                val openApp = android.app.PendingIntent.getActivity(
                    applicationContext,
                    REQUEST_MONTHLY_RECAP,
                    android.content.Intent(applicationContext, com.etrisad.zenith.MainActivity::class.java)
                        .putExtra("open_recap", true)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )

                val message = "共 $monthDays 天，累计 ${formatDuration(monthTotal / 60000)}"
                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle("$monthName 回顾已就绪")
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\n刮开卡片，查看整月数据。"))
                    .setSmallIcon(R.drawable.ic_calendar)
                    .setContentIntent(openApp)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_MONTHLY_RECAP, notification)
            }

            TYPE_MILESTONE -> {
                if (!prefs.trendMilestoneEnabled) return Result.success()

                val milestoneType = inputData.getString(KEY_MILESTONE_TYPE) ?: return Result.success()
                val value = inputData.getInt(KEY_MILESTONE_VALUE, 0)

                val title: String
                val message: String

                when (milestoneType) {
                    MILESTONE_SCREEN_TIME -> {
                        val days = value
                        title = "达成里程碑！"
                        message = "已连续 $days 天低于屏幕时间目标！"
                    }
                    MILESTONE_STREAK -> {
                        val streakDays = value
                        title = "连续天数成就！"
                        message = "连续天数新高：$streakDays 天！继续保持！"
                    }
                    MILESTONE_FOCUS_HOURS -> {
                        val hours = value
                        title = "专注成就！"
                        message = "本周累计专注 $hours 小时！"
                    }
                    else -> return Result.success()
                }

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setSmallIcon(R.drawable.ic_crown)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_MILESTONE, notification)
            }
        }

        return Result.success()
    }

    private fun formatDuration(totalMinutes: Long): String {
        val m = totalMinutes
        return when {
            m <= 0 -> "0m"
            m < 60 -> "${m}m"
            m < 1440 -> {
                val h = m / 60
                val r = m % 60
                if (r > 0) "${h}h ${r}m" else "${h}h"
            }
            else -> {
                val d = m / 1440
                val h = (m % 1440) / 60
                if (h > 0) "${d}d ${h}h" else "${d}d"
            }
        }
    }

    companion object {
        const val KEY_INSIGHT_TYPE = "insight_type"
        const val TYPE_DAILY_RECAP = "daily_recap"
        const val TYPE_WEEKLY_INSIGHT = "weekly_insight"
        const val TYPE_MONTHLY_RECAP = "monthly_recap"
        const val TYPE_MILESTONE = "milestone"
        const val KEY_MILESTONE_TYPE = "milestone_type"
        const val KEY_MILESTONE_VALUE = "milestone_value"
        const val MILESTONE_SCREEN_TIME = "screen_time"
        const val MILESTONE_STREAK = "streak"
        const val MILESTONE_FOCUS_HOURS = "focus_hours"
        const val NOTIFICATION_DAILY_RECAP = 1001
        const val NOTIFICATION_WEEKLY_INSIGHT = 1002
        const val NOTIFICATION_MILESTONE = 1003
        const val NOTIFICATION_MONTHLY_RECAP = 1004
        private const val REQUEST_MONTHLY_RECAP = 2004

        fun scheduleDailyRecap(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.HOUR_OF_DAY, 19); calendar.set(Calendar.MINUTE, 0); calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 1)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "DailyRecapWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(calendar.timeInMillis - now, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_DAILY_RECAP))
                    .build()
            )
        }

        fun scheduleWeeklyInsight(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            calendar.set(Calendar.HOUR_OF_DAY, 19); calendar.set(Calendar.MINUTE, 0); calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 7)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "WeeklyInsightWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(7, TimeUnit.DAYS)
                    .setInitialDelay(calendar.timeInMillis - now, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_WEEKLY_INSIGHT))
                    .build()
            )
        }

        fun scheduleMonthlyRecap(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.DAY_OF_MONTH, 3)
            calendar.set(Calendar.HOUR_OF_DAY, 10)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.MONTH, 1)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "MonthlyRecapWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(30, TimeUnit.DAYS)
                    .setInitialDelay(calendar.timeInMillis - now, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_MONTHLY_RECAP))
                    .build()
            )
        }

        fun scheduleMilestone(context: Context, type: String, value: Int) {
            val constraints = Constraints.Builder().build()
            WorkManager.getInstance(context).enqueue(
                OneTimeWorkRequestBuilder<NotificationInsightsWorker>()
                    .setConstraints(constraints)
                    .setInputData(workDataOf(
                        KEY_INSIGHT_TYPE to TYPE_MILESTONE,
                        KEY_MILESTONE_TYPE to type,
                        KEY_MILESTONE_VALUE to value
                    ))
                    .build()
            )
        }

        fun cancelAll(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork("DailyRecapWorker")
            WorkManager.getInstance(context).cancelUniqueWork("WeeklyInsightWorker")
            WorkManager.getInstance(context).cancelUniqueWork("MonthlyRecapWorker")
        }
    }
}
