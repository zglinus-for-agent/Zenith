package com.etrisad.zenith.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * 「屏幕时间」4×4 入口（掌心管家的 Details）。
 *
 * 只是个薄壳：数据/渲染/刷新都在 [ScreenTimeWidgetUpdater]，与 4×2 共用同一份快照。
 */
class ScreenTimeWidget4x4Provider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ScreenTimeWidgetUpdater.refreshAsync(
            context,
            ScreenTimeWidgetVariant.DETAILS,
            appWidgetIds
        )
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        ScreenTimeWidgetUpdater.refreshAsync(
            context,
            ScreenTimeWidgetVariant.DETAILS,
            intArrayOf(appWidgetId)
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ScreenTimeWidgetUpdater.refreshAsync(context)
        }
    }
}
