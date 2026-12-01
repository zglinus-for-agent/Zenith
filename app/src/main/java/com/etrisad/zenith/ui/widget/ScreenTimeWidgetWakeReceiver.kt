package com.etrisad.zenith.ui.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log

/**
 * 解锁期间每分钟刷新一次小部件，锁屏即停。
 *
 * 为什么必须动态注册：`USER_PRESENT` / `SCREEN_OFF` 不在 Android 8 的隐式广播豁免表里，
 * 清单静态注册收不到，只能在进程内 `registerReceiver`（见 ZenithApplication）。
 *
 * 设计口径：
 * - 解锁（USER_PRESENT）或进程启动时屏幕已亮 → 挂上 60 秒周期闹钟；
 * - 到点刷新一次，并且**强制重算**（force = true：只丢结果缓存、保留增量账本，
 *   所以每次只扫「上一次截止点之后」的事件，而不是整天重扫）；
 * - 锁屏（SCREEN_OFF）→ 撤掉闹钟，不做无谓耗电；
 * - 系统 30 分钟定时刷新、回前台刷新、改分类刷新都保持不变，这里只补齐「解锁后的一分钟」。
 */
class ScreenTimeWidgetWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            Intent.ACTION_USER_PRESENT -> {
                startTicker(appContext)
                refreshNow(appContext)
            }
            Intent.ACTION_SCREEN_OFF -> stopTicker(appContext)
            ACTION_TICK -> refreshNow(appContext)
        }
    }

    companion object {
        private const val TAG = "ScreenTimeWidget"
        private const val ACTION_TICK = "com.etrisad.zenith.action.WIDGET_TICK"
        private const val INTERVAL_MS = 60_000L
        private const val REQUEST_CODE = 4211

        /**
         * 屏幕亮着就挂上 60 秒周期闹钟；幂等。
         * 需要它的原因：USER_PRESENT 只在解锁那一刻来一次，若那时进程没起来（刚装包、被杀），
         * 这一轮「每分钟刷新」就永远不会被挂上。
         */
        fun ensureTicker(context: Context) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!power.isInteractive) return
            startTicker(context)
        }

        private fun refreshNow(context: Context) {
            try {
                ScreenTimeWidgetUpdater.refreshAsync(context, force = true)
            } catch (t: Throwable) {
                Log.w(TAG, "unlock tick refresh failed", t)
            }
        }

        private fun startTicker(context: Context) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                // setInexactRepeating 的最小周期就是 60 秒；解锁期间设备不在打盹，误差可接受。
                manager.setInexactRepeating(
                    AlarmManager.RTC,
                    System.currentTimeMillis() + INTERVAL_MS,
                    INTERVAL_MS,
                    tickPendingIntent(context)
                )
            } catch (t: Throwable) {
                Log.w(TAG, "start ticker failed", t)
            }
        }

        private fun stopTicker(context: Context) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                manager.cancel(tickPendingIntent(context))
            } catch (t: Throwable) {
                Log.w(TAG, "stop ticker failed", t)
            }
        }

        private fun tickPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, ScreenTimeWidgetWakeReceiver::class.java).apply {
                action = ACTION_TICK
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
        }
    }
}
