package com.etrisad.zenith.ui.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        try {
            ScreenTimeWidgetUpdater.refreshAsync(context.applicationContext, force = true)
        } catch (t: Throwable) {
            Log.w(TAG, "unlock refresh failed", t)
        }
    }

    companion object {
        private const val TAG = "ScreenTimeWidget"
    }
}
