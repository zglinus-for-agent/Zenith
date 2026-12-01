package com.etrisad.zenith.ui.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 「回到桌面」事件：同机上的工具箱「全局事件」在前台换成桌面时发出。
 *
 * 契约（接收方只认这三个字段）：
 * - action `com.zglinus.toolbox.action.APP_LEFT`
 * - `reason = "home"`：前台换成了桌面；`"background"`：换成了别的应用
 * - `left_package`：刚离开的应用；`time`：事件时刻（epoch ms）
 *
 * 为什么是它：桌面切换没有公共系统广播（桌面那条是私有约定，`setPackage` 定向发给
 * 指定包），第三方应用收不到。工具箱 1 秒一次读前台做出来的这条事件，是同一台机器上
 * 唯一能拿到「回到桌面」的可靠信号，所以小部件的刷新直接挂在它上面，不再靠轮询。
 *
 * 两种收法都在（见 manifest 与 [com.etrisad.zenith.ZenithApplication]）：
 * - manifest 声明：进程没起来也能收到 —— 前提是在工具箱「全局事件 → 订阅方」里勾上本应用
 *   （Android 8 起隐式广播不投递给 manifest 接收者，工具箱对勾选的包各发一条显式广播）；
 * - 运行时注册：进程活着就收得到，不需要勾订阅。
 *
 * 收不到时的退路：解锁（USER_PRESENT）、打开应用、系统 30 分钟定时刷新仍会更新。
 */
class HomeEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_APP_LEFT) return
        val reason = intent.getStringExtra(EXTRA_REASON) ?: return
        if (reason != REASON_HOME) return
        // manifest 与运行时注册会各收到一份同一次广播：1.5 秒内只处理一次。
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (now - lastHandledAt < DEDUPE_MS) return
            lastHandledAt = now
        }
        val appContext = context.applicationContext
        Log.i(TAG, "home event: left=${intent.getStringExtra(EXTRA_LEFT)}")
        try {
            // 回桌面那一瞬间，UsageEvents 可能还差最后一条没落库；等 1 秒再读，
            // 免得把「刚用过的这几秒」漏掉。
            ScreenTimeWidgetUpdater.refreshAsync(
                appContext,
                force = true,
                delayMs = HOME_SETTLE_MS
            )
        } catch (t: Throwable) {
            Log.w(TAG, "home event refresh failed", t)
        }
    }

    companion object {
        const val ACTION_APP_LEFT = "com.zglinus.toolbox.action.APP_LEFT"

        private const val EXTRA_LEFT = "left_package"
        private const val EXTRA_REASON = "reason"
        private const val REASON_HOME = "home"
        private const val HOME_SETTLE_MS = 1_000L
        private const val DEDUPE_MS = 1_500L
        private const val TAG = "ScreenTimeWidget"

        private val lock = Any()
        @Volatile
        private var lastHandledAt = 0L
    }
}
