package com.etrisad.zenith.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * 「屏幕时间」4×2 入口（掌心管家的 General）。
 *
 * 只是个薄壳：数据/渲染/刷新都在 [ScreenTimeWidgetUpdater]，与 4×4 共用同一份快照。
 */
class ScreenTimeWidget4x2Provider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ScreenTimeWidgetUpdater.refreshAsync(
            context,
            ScreenTimeWidgetVariant.GENERAL,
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
            ScreenTimeWidgetVariant.GENERAL,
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
