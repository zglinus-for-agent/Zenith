package com.etrisad.zenith.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Home : Screen("home", "首页", Icons.Filled.Home, Icons.Outlined.Home)
    object Focus : Screen("focus", "专注", Icons.Filled.Shield, Icons.Outlined.Shield)
    object Settings : Screen("settings", "设置", Icons.Filled.Settings, Icons.Outlined.Settings)
    object UsageStats :
        Screen("usage_stats", "使用情况", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List)

    object Bedtime : Screen("bedtime", "睡眠", Icons.Filled.Bedtime, Icons.Outlined.Bedtime)

    object Alarm : Screen("alarm", "闹钟", Icons.Filled.Alarm, Icons.Outlined.Alarm)

    object GracePeriod : Screen("grace_period", "宽限期", Icons.Filled.FreeBreakfast, Icons.Outlined.FreeBreakfast)

    object EyeCare : Screen("eye_care", "护眼", Icons.Filled.Settings, Icons.Outlined.RemoveRedEye)

    object ReelsShield : Screen("reels_shield", "短视频屏蔽", Icons.Filled.Shield, Icons.Outlined.Shield)

    object RedirectShield : Screen("redirect_shield", "跳转屏蔽", Icons.Filled.Shield, Icons.Outlined.Shield)

    object AppCategories : Screen("app_categories", "应用分类", Icons.Filled.Settings, Icons.Outlined.Settings)

    object CategoryDetail : Screen("category_detail/{category}", "分类详情", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "category_detail/$category"
    }



    object AppDetail : Screen(
        "app_detail/{packageName}?origin={origin}&appName={appName}&streak={streak}",
        "App Detail",
        Icons.Filled.Home,
        Icons.Outlined.Home
    ) {
        fun createRoute(
            packageName: String,
            sharedOrigin: String? = null,
            appName: String? = null,
            streak: Int = 0
        ): String {
            val query = buildList {
                if (!sharedOrigin.isNullOrBlank()) {
                    add("origin=${android.net.Uri.encode(sharedOrigin)}")
                }
                if (!appName.isNullOrBlank()) {
                    add("appName=${android.net.Uri.encode(appName)}")
                }
                if (streak > 0) {
                    add("streak=$streak")
                }
            }
            return if (query.isEmpty()) {
                "app_detail/$packageName"
            } else {
                "app_detail/$packageName?${query.joinToString("&")}"
            }
        }
    }

    object DatabaseDebug : Screen("database_debug", "数据库记录", Icons.Filled.Settings, Icons.Outlined.Settings)

    object DataRepairment : Screen("data_repairment", "数据修复", Icons.Filled.Settings, Icons.Outlined.Settings)

    object FontTest : Screen("font_test", "字体测试", Icons.Filled.Settings, Icons.Outlined.Settings)

    object GSFlexCustomizer : Screen("gs_flex_customizer", "GS Flex 设计器", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SystemUsageDebug : Screen("system_usage_debug", "系统使用情况抓取", Icons.Filled.Settings, Icons.Outlined.Settings)

    object OverlayAppearance : Screen("overlay_appearance", "悬浮窗外观", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SettingsCategory : Screen("settings_category/{category}", "设置", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "settings_category/$category"
    }

    object Lockdown : Screen("lockdown", "锁定模式", Icons.Filled.Settings, Icons.Outlined.Settings)

    object TamperProtection :
        Screen("tamper_protection", "防篡改", Icons.Filled.Settings, Icons.Outlined.Settings)

    object Pomodoro :
        Screen("pomodoro", "番茄钟", Icons.Filled.Settings, Icons.Outlined.Settings)

    object PausePoint :
        Screen("pause_point", "停顿点", Icons.Filled.Settings, Icons.Outlined.Settings)

    object PausePointTypeSettings :
        Screen("pause_point_type/{type}", "停顿点", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(type: String) = "pause_point_type/$type"
    }

    object Profile :
        Screen("profile", "个人资料", Icons.Filled.Person, Icons.Outlined.PersonOutline)

    object Recap :
        Screen("recap", "回顾", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)

    object Achievements :
        Screen("achievements?highlightId={highlightId}", "成就", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents) {
        fun createRoute(highlightId: String? = null) =
            if (highlightId.isNullOrBlank()) "achievements"
            else "achievements?highlightId=$highlightId"
    }

    object Level :
        Screen("level", "等级", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
}

val navItems = listOf(
    Screen.Home,
    Screen.Focus,
    Screen.Settings
)
