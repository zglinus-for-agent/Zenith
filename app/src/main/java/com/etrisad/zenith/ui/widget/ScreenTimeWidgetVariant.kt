package com.etrisad.zenith.ui.widget

import android.appwidget.AppWidgetProvider
import com.etrisad.zenith.R

/**
 * 屏幕时间的两个独立入口。数据采集、渲染、刷新全部共用，
 * 只有布局、卡片根高度与图例容量不同：
 *
 * - [GENERAL]：4×2，分段条 + 4 列 × 1 行图例（最多 4 项）
 * - [DETAILS]：4×4，24 小时柱状图 + 4 列 × 1 行图例（最多 4 项）+ 3 列应用网格
 *
 * 两个尺寸的图例都是「一行 4 项」，超出上限的类别同样并成「其余」。
 *
 * 两个 provider 各自在 AndroidManifest 里注册，各自绑定自己的 info XML。
 */
internal enum class ScreenTimeWidgetVariant(
    val layoutRes: Int,
    val providerClass: Class<out AppWidgetProvider>,
    /** 卡片根高度（掌心管家布局 XML 里的真实 dp）。 */
    val cardHeightDp: Float,
    /** 图例最多显示的类别数，超出的按「其余」合并。 */
    val legendLimit: Int
) {
    GENERAL(
        layoutRes = R.layout.screen_time_widget_4x2,
        providerClass = ScreenTimeWidget4x2Provider::class.java,
        cardHeightDp = 148f,
        legendLimit = 4
    ),
    DETAILS(
        layoutRes = R.layout.screen_time_widget_4x4,
        providerClass = ScreenTimeWidget4x4Provider::class.java,
        cardHeightDp = 362f,
        legendLimit = 4
    );
}
