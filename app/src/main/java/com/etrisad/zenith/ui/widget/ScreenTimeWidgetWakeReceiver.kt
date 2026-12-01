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
 * 解锁期间的「前台探针」：每 60 秒问一次「现在前台是谁」，**只在回到桌面时重绘**。
 *
 * 为什么必须动态注册：`USER_PRESENT` / `SCREEN_OFF` 不在 Android 8 起的隐式广播豁免表里，
 * 清单静态注册收不到，只能在进程内 `registerReceiver`（见 ZenithApplication）。
 *
 * 设计口径（对齐系统原生的屏幕时间组件，不靠定时重绘）：
 * - 解锁（USER_PRESENT）→ 立刻强制刷新一次（人在看手机了，这一眼必须新），并挂上探针；
 * - 探针到点 → [ScreenTimeWidgetUpdater.probeAsync]：重扫一轮，**回到桌面或数据变了才画**，
 *   否则只扫描不重绘（人在别的应用里，小部件看不见）；
 * - 锁屏（SCREEN_OFF）→ 撤掉探针，不做无谓耗电；
 * - 系统 30 分钟定时刷新、回前台刷新、改分类刷新都保持不变。
 *
 * 为什么探针不能一起拆掉：第三方应用收不到「回到桌面」这个事件（桌面切换的广播是私有约定），
 * 只能自己隔一段时间问一次前台。没有探针，「回到桌面」就永远不会被触发。
 */
class ScreenTimeWidgetWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            Intent.ACTION_USER_PRESENT -> {
                startProbe(appContext)
                refreshNow(appContext)
            }
            Intent.ACTION_SCREEN_OFF -> stopProbe(appContext)
            ACTION_TICK -> probe(appContext)
        }
    }

    companion object {
        private const val TAG = "ScreenTimeWidget"
        private const val ACTION_TICK = "com.etrisad.zenith.action.WIDGET_TICK"
        private const val INTERVAL_MS = 60_000L
        private const val REQUEST_CODE = 4211

        /**
         * 屏幕亮着就把探针挂上；幂等。
         * 需要它的原因：USER_PRESENT 只在解锁那一刻来一次，若那时进程没起来（刚装包、被杀），
         * 探针就永远不会被挂上。
         */
        fun ensureProbe(context: Context) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!power.isInteractive) return
            startProbe(context)
        }

        /** 解锁那一下：强制重算并重绘（不走探针的「有没有变化」判断）。 */
        private fun refreshNow(context: Context) {
            try {
                ScreenTimeWidgetUpdater.refreshAsync(context, force = true)
            } catch (t: Throwable) {
                Log.w(TAG, "unlock refresh failed", t)
            }
        }

        private fun probe(context: Context) {
            try {
                ScreenTimeWidgetUpdater.probeAsync(context)
            } catch (t: Throwable) {
                Log.w(TAG, "probe tick failed", t)
            }
        }

        private fun startProbe(context: Context) {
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
                Log.w(TAG, "start probe failed", t)
            }
        }

        private fun stopProbe(context: Context) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                manager.cancel(tickPendingIntent(context))
            } catch (t: Throwable) {
                Log.w(TAG, "stop probe failed", t)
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
