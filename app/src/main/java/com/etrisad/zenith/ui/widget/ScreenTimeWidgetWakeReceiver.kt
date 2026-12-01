package com.etrisad.zenith.ui.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * 解锁期间每分钟刷新一次小部件，锁屏即停。
 *
 * 设计口径：
 * - 解锁（ACTION_USER_PRESENT）时立刻刷一次，并挂上 60 秒周期闹钟；
 * - 周期到了就再刷一次，并且**强制重算**（`force = true`，先丢采集器的 60 秒缓存），
 *   保证显示的是“此刻”的最新数据，而不是上一分钟的快照；
 * - 锁屏（ACTION_SCREEN_OFF）时撤掉闹钟，不做无谓耗电；
 * - 系统默认的 30 分钟定时刷新与回前台刷新保持不变，这里只是把“解锁后的一分钟内”补齐。
 */
class ScreenTimeWidgetWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            Intent.ACTION_USER_PRESENT -> {
                scheduleTicker(appContext)
                refreshNow(appContext)
            }
            Intent.ACTION_SCREEN_OFF -> stopTicker(appContext)
            ACTION_TICK -> refreshNow(appContext)
        }
    }

    private fun refreshNow(context: Context) {
        try {
            ScreenTimeWidgetUpdater.refreshAsync(context, force = true)
        } catch (t: Throwable) {
            Log.w(TAG, "unlock tick refresh failed", t)
        }
    }

    private fun scheduleTicker(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = tickPendingIntent(context)
        try {
            // setInexactRepeating 的最小周期就是 60 秒；解锁期间设备不在打盹，误差可接受。
            manager.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + INTERVAL_MS,
                INTERVAL_MS,
                pending
            )
        } catch (t: Throwable) {
            Log.w(TAG, "schedule ticker failed", t)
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

    private companion object {
        const val TAG = "ScreenTimeWidget"
        const val ACTION_TICK = "com.etrisad.zenith.action.WIDGET_TICK"
        const val INTERVAL_MS = 60_000L
        const val REQUEST_CODE = 4211
    }
}
