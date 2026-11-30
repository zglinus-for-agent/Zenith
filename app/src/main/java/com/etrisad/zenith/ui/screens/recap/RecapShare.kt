package com.etrisad.zenith.ui.screens.recap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.etrisad.zenith.data.model.recap.RecapStats
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal fun recapShareText(stats: RecapStats): String = buildString {
    appendLine("我的 ${stats.range.label} 回顾，来自 Zenith")
    appendLine()
    appendLine("屏幕时间：${formatHoursMinutes(stats.totalMs)}")
    appendLine("已追踪：${daysLabel(stats.daysActive)}，${appsLabel(stats.appCount)}")
    appendLine("平常每天：${formatHoursMinutes(stats.averageActiveDayMs)}")
    stats.heroApp?.let { app ->
        appendLine("最常用应用：${app.appName}，${formatHoursMinutes(app.totalMs)}")
    }
    stats.heroCategory?.let { share ->
        appendLine("最常用分类：${share.category.label}，${(share.fraction * 100).roundToInt()}%")
    }
    if (stats.longestStreak > 0) {
        appendLine("最长连续天数：${stats.longestStreak} 天")
    }
    stats.busiestDay?.let { day ->
        val label = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        appendLine("最忙的一天：$label，${formatHoursMinutes(stats.busiestDayMs)}")
    }
    if (stats.peakHour >= 0) {
        appendLine("高峰时段：${hourLabel(stats.peakHour)}")
    }
    if (stats.goalTimeMs > 0L) {
        appendLine("目标应用用时：${formatHoursMinutes(stats.goalTimeMs)}")
    }
    if (stats.shieldTimeMs > 0L) {
        appendLine("屏蔽应用用时：${formatHoursMinutes(stats.shieldTimeMs)}")
    }
    stats.firstTrackedDate?.let { first ->
        appendLine("自 ${first.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))} 起追踪")
    }
    appendLine()
    append("全部在本机统计，数据不外传")
}

internal fun shareRecap(context: Context, stats: RecapStats) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${stats.range.label} 回顾")
        putExtra(Intent.EXTRA_TEXT, recapShareText(stats))
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(send, "分享回顾")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

internal fun copyRecap(context: Context, stats: RecapStats) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("${stats.range.label} 回顾", recapShareText(stats)))
    Toast.makeText(context, "回顾已复制", Toast.LENGTH_SHORT).show()
}
