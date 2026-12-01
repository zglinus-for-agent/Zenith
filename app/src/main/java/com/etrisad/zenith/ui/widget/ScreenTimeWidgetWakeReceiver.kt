package com.etrisad.zenith.ui.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * 解锁即刷新：`USER_PRESENT` 一到就把小部件重算一遍。
 *
 * 为什么必须动态注册：`USER_PRESENT` 不在 Android 8 起的隐式广播豁免表里，清单静态注册
 * 收不到，只能在进程内 `registerReceiver`（见 [com.etrisad.zenith.ZenithApplication]）。
 * 也就意味着进程被杀时这一下不会发生 —— 那是「回到桌面」事件（[HomeEventReceiver]）
 * 和系统 30 分钟定时刷新的职责。
 *
 * 解锁是「人刚看手机」的时刻，所以这里走 force：只丢结果缓存、保留增量账本，
 * 代价是这一分钟的事件，不是整天重扫。
 */
class ScreenTimeWidgetWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == LEGACY_TICK) {
            // 老版本挂的 60 秒探针闹钟（已删）。正常情况下它已经被
            // [cancelLegacyTicker] 在启动时撤掉；这里只是兜底。
            cancelLegacyTicker(context)
            return
        }
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        try {
            ScreenTimeWidgetUpdater.refreshAsync(context.applicationContext, force = true)
        } catch (t: Throwable) {
            Log.w(TAG, "unlock refresh failed", t)
        }
    }

    companion object {
        private const val TAG = "ScreenTimeWidget"
        private const val LEGACY_TICK = "com.etrisad.zenith.action.WIDGET_TICK"
        private const val LEGACY_REQUEST_CODE = 4211

        /** 与 [ScreenTimeWidgetUpdater] 的诊断日志同一个文件。 */
        private fun writeTrace(context: Context, line: String) {
            try {
                val dir = context.getExternalFilesDir(null) ?: return
                java.io.File(dir, "widget_probe.log").appendText(
                    java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US)
                        .format(java.util.Date()) + " " + line + "\n"
                )
            } catch (_: Throwable) {
            }
        }

        /**
         * 撤掉老版本（zh.31 及以前）挂的 60 秒探针闹钟。
         * 它指向的 action 现在没人处理，但闹钟本身还会每分钟把应用叫醒一次，
         * 在 [com.etrisad.zenith.ZenithApplication] 启动时顺手清掉。
         */
        fun cancelLegacyTicker(context: Context) {
            try {
                val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val intent = Intent(context, ScreenTimeWidgetWakeReceiver::class.java)
                    .setAction(LEGACY_TICK)
                manager.cancel(PendingIntent.getBroadcast(context, LEGACY_REQUEST_CODE, intent, flags))
                Log.i(TAG, "legacy 60s ticker cancelled")
                writeTrace(context, "legacy 60s ticker cancelled")
            } catch (t: Throwable) {
                Log.w(TAG, "cancel legacy ticker failed", t)
            }
        }
    }
}
