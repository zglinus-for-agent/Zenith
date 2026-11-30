package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import android.app.WallpaperManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.data.preferences.ForegroundNotificationStatusMode
import com.etrisad.zenith.data.preferences.MindfulGatewayDefaults
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.util.hasCalendarPermission
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.navigation.Screen
import com.google.accompanist.drawablepainter.rememberDrawablePainter

@Composable
fun FeaturesSettings(
    preferences: UserPreferences,
    onTotalUsagePillEnabledChange: (Boolean) -> Unit,
    onForegroundNotificationStatusModeChange: (ForegroundNotificationStatusMode) -> Unit,
    onSessionUsageOverlayEnabledChange: (Boolean) -> Unit,
    onSessionUsageOverlaySizeChange: (Int) -> Unit,
    onSessionUsageOverlayOpacityChange: (Int) -> Unit,
    onUsageGlimpseEnabledChange: (Boolean) -> Unit,
    onNavigateToEyeCare: () -> Unit,
    onMindfulGatewayEnabledChange: (Boolean) -> Unit,
    onEarlyKickEnabledChange: (Boolean) -> Unit,
    onInterceptAudioFocusEnabledChange: (Boolean) -> Unit,
    onBatteryStatsResetEnabledChange: (Boolean) -> Unit,
    onShowCurrentEventEnabledChange: (Boolean) -> Unit,
    onDailyRecapEnabledChange: (Boolean) -> Unit,
    onWeeklyInsightEnabledChange: (Boolean) -> Unit,
    onTrendMilestoneEnabledChange: (Boolean) -> Unit,
    onRecapNotificationEnabledChange: (Boolean) -> Unit,
    onIncentiveLockEnabledChange: (Boolean) -> Unit,
    onIncentiveLockDisableRequest: () -> Unit,
    onIncentiveLockCancelDisableRequest: () -> Unit,
    onNavigateToGracePeriod: () -> Unit,
    onWebsiteAutoTrackingEnabledChange: (Boolean) -> Unit,
    onWebsiteBlockerBlockAdultChange: (Boolean) -> Unit,
    onWebsiteBlockerKeywordsChange: (List<String>) -> Unit,
    onNavigateToLockdown: () -> Unit,
    onNavigateToTamperProtection: () -> Unit,
    onNavigateToPomodoro: () -> Unit,
    onNavigateToPausePoint: () -> Unit = {},
    onMindfulGatewayDefaultsSave: (
        maxUses: Int,
        refreshMinutes: Int,
        maxEmergencyUses: Int,
        remindersEnabled: Boolean,
        strictModeEnabled: Boolean,
        pausePointEnabled: Boolean,
        endOverlayEnabled: Boolean,
        autoQuitEnabled: Boolean,
    ) -> Unit,
    onNavigateToReelsShield: () -> Unit = {},
    onNavigateToRedirectShield: () -> Unit = {},
    onNavigateToAppCategories: () -> Unit = {},
    onEditCategories: () -> Unit = {},
    goalCount: Int
) {
    val context = LocalContext.current
    val calendarPermissionGranted = remember { hasCalendarPermission(context) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showGatewayDefaultsSheet by remember { mutableStateOf(false) }
    var showKeywordsSheet by remember { mutableStateOf(false) }

    if (showKeywordsSheet) {
        WebsiteBlockerKeywordsBottomSheet(
            initialKeywords = preferences.websiteBlockerKeywords,
            onDismiss = { showKeywordsSheet = false },
            onSave = onWebsiteBlockerKeywordsChange
        )
    }

    if (showGatewayDefaultsSheet) {
        MindfulGatewayDefaultsBottomSheet(
            initialMaxUses = preferences.mindfulGatewayMaxUses,
            initialRefreshMinutes = preferences.mindfulGatewayRefreshMinutes,
            initialMaxEmergencyUses = preferences.mindfulGatewayMaxEmergencyUses,
            initialRemindersEnabled = preferences.mindfulGatewayRemindersEnabled,
            initialStrictModeEnabled = preferences.mindfulGatewayStrictModeEnabled,
            initialPausePointEnabled = preferences.mindfulGatewayPausePointEnabled,
            initialEndOverlayEnabled = preferences.mindfulGatewayEndOverlayEnabled,
            initialAutoQuitEnabled = preferences.mindfulGatewayAutoQuitEnabled,
            onDismiss = { showGatewayDefaultsSheet = false },
            onSave = onMindfulGatewayDefaultsSave
        )
    }

    if (showConfirmSheet) {
        com.etrisad.zenith.ui.components.ConfirmBottomSheet(
            onDismiss = { showConfirmSheet = false },
            onConfirm = {
                onIncentiveLockDisableRequest()
                showConfirmSheet = false
            },
            leverCount = 10,
            showTimeSelection = false
        )
    }

    Column {
        PreferenceCategory(title = "界面浮层")

        SettingsToggle(
            title = "总时长胶囊",
            description = "在正念停顿浮层里显示总屏幕时间",
            checked = preferences.totalUsagePillEnabled,
            onCheckedChange = onTotalUsagePillEnabledChange,
            icon = Icons.Outlined.Public,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "会话用量浮层",
            description = "应用被允许时用悬浮窗显示剩余时间",
            checked = preferences.sessionUsageOverlayEnabled,
            onCheckedChange = onSessionUsageOverlayEnabledChange,
            icon = Icons.Outlined.Timer,
            shape = RoundedCornerShape(8.dp)
        )

        AnimatedVisibility(
            visible = preferences.sessionUsageOverlayEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                HUDAppearanceSettings(
                    size = preferences.sessionUsageOverlaySize,
                    opacity = preferences.sessionUsageOverlayOpacity,
                    onSizeChange = onSessionUsageOverlaySizeChange,
                    onOpacityChange = onSessionUsageOverlayOpacityChange,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "使用速览",
            description = "每 5 分钟在角落浮层短暂显示总屏幕时间",
            checked = preferences.usageGlimpseEnabled,
            onCheckedChange = onUsageGlimpseEnabledChange,
            icon = Icons.Outlined.Visibility,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "显示当前日程",
            description = if (calendarPermissionGranted) "延迟开启应用时显示当前日程及其进度" else "请到系统设置授予日历权限后启用",
            checked = preferences.showCurrentEvent,
            onCheckedChange = { enabled ->
                if (calendarPermissionGranted) {
                    onShowCurrentEventEnabledChange(enabled)
                } else {
                    Toast.makeText(context, "请到系统设置授予日历权限", Toast.LENGTH_SHORT).show()
                }
            },
            icon = Icons.Outlined.CalendarMonth,
            enabled = calendarPermissionGranted,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "通知")

        ForegroundNotificationStatusSelector(
            selectedMode = preferences.foregroundNotificationStatusMode,
            onModeChange = onForegroundNotificationStatusModeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "每日专注回顾",
            description = "每晚收到当天的专注时长与屏幕使用小结",
            checked = preferences.dailyRecapEnabled,
            onCheckedChange = onDailyRecapEnabledChange,
            icon = Icons.Outlined.Today,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "每周洞察",
            description = "每周收到一周专注趋势的对比拆解",
            checked = preferences.weeklyInsightEnabled,
            onCheckedChange = onWeeklyInsightEnabledChange,
            icon = Icons.Outlined.Assessment,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "趋势里程碑",
            description = "为专注连续天数与使用里程碑等成就喝彩",
            checked = preferences.trendMilestoneEnabled,
            onCheckedChange = onTrendMilestoneEnabledChange,
            icon = Icons.Outlined.EmojiEvents,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "回顾")

        SettingsToggle(
            title = "每月回顾",
            description = "每月 3 日提醒你上月回顾卡已可刮开",
            checked = preferences.recapNotificationEnabled,
            onCheckedChange = onRecapNotificationEnabledChange,
            icon = Icons.Outlined.AutoAwesome,
            shape = RoundedCornerShape(24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "入口管控")

        Box(modifier = Modifier.onboardingAnchor("features.mindful_gateway")) {
            SettingsToggle(
                title = "正念入口",
                description = "即使没单独设屏蔽，也会用正念停顿拦下每个受限应用",
                checked = preferences.mindfulGatewayEnabled,
                onCheckedChange = onMindfulGatewayEnabledChange,
                icon = Icons.Outlined.AutoFixHigh,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = preferences.mindfulGatewayEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "正念入口默认值",
                    summary = "每个正念入口屏蔽的默认次数、应急额度与停顿行为",
                    onClick = { showGatewayDefaultsSheet = true },
                    icon = Icons.Outlined.Tune,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        val isDisablingIncentiveLock = preferences.incentiveLockDisableRequestTimestamp > 0

        SettingsToggle(
            title = "激励解锁",
            description = "完成应用目标就逐步解锁屏蔽；进度到 25% 与 50% 时各送一次额外使用。",
            checked = preferences.incentiveLockEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    if (goalCount > 0) {
                        onIncentiveLockEnabledChange(true)
                    } else {
                        Toast.makeText(context, "请先添加至少一个应用目标", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    showConfirmSheet = true
                }
            },
            icon = Icons.Outlined.Lock,
            enabled = (preferences.incentiveLockEnabled || goalCount > 0) && !isDisablingIncentiveLock,
            shape = RoundedCornerShape(8.dp)
        )

        AnimatedVisibility(
            visible = isDisablingIncentiveLock,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val deactivationTime = preferences.incentiveLockDisableRequestTimestamp + 3600000L
            var timeLeftMillis by remember(preferences.incentiveLockDisableRequestTimestamp) { 
                mutableLongStateOf(deactivationTime - System.currentTimeMillis()) 
            }
            
            LaunchedEffect(preferences.incentiveLockDisableRequestTimestamp) {
                if (preferences.incentiveLockDisableRequestTimestamp > 0) {
                    while (timeLeftMillis > 0) {
                        timeLeftMillis = deactivationTime - System.currentTimeMillis()
                        if (timeLeftMillis <= 0) {
                            onIncentiveLockEnabledChange(false)
                            onIncentiveLockCancelDisableRequest()
                        }
                        delay(1000)
                    }
                }
            }

            Column {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "正在关闭激励解锁…",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            val minutesLeft = (timeLeftMillis / 60000).coerceAtLeast(0)
                            val secondsLeft = ((timeLeftMillis % 60000) / 1000).coerceAtLeast(0)
                            val timeStr = String.format("%02d:%02d", minutesLeft, secondsLeft)
                            val targetTimeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(deactivationTime))
                            Text(
                                "该功能将在 $timeStr 后关闭（约 $targetTimeStr）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = onIncentiveLockCancelDisableRequest) {
                            Icon(Icons.Outlined.Close, contentDescription = "取消", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.grace_period")) {
            SettingsActionItem(
                title = "宽限期",
                summary = "每天设一段解除所有限制的时间窗（最多 2 小时；可选每周编辑锁定）",
                onClick = onNavigateToGracePeriod,
                icon = Icons.Outlined.FreeBreakfast,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.eye_care")) {
            SettingsActionItem(
                title = "护眼",
                summary = "每 ${preferences.eyeCareWorkMinutes} 分钟提醒你远眺，缓解眼疲劳",
                onClick = onNavigateToEyeCare,
                icon = Icons.Outlined.RemoveRedEye,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.pomodoro")) {
            SettingsActionItem(
                title = "番茄钟",
                summary = "锁定干扰，用解谜引导休息",
                onClick = onNavigateToPomodoro,
                icon = Icons.Outlined.Visibility,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.lockdown")) {
            SettingsActionItem(
                title = "锁定模式",
                summary = if (preferences.lockdownEnabled && preferences.isInLockdown()) "当前处于编辑受限状态" else "在指定时段限制编辑",
                onClick = onNavigateToLockdown,
                icon = Icons.Outlined.Lock,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "短视频")

        Box(modifier = Modifier.onboardingAnchor("features.reels_shield")) {
            SettingsActionItem(
                title = "短视频屏蔽",
                summary = if (preferences.reelsShieldEnabled) {
                    "已开启 · 每天 ${preferences.reelsShieldDailyLimit} 条短视频，由 ${preferences.reelsShieldPackages.size} 个应用共用"
                } else {
                    "统计跨应用观看的短视频数，到每日上限时按返回键退出"
                },
                onClick = onNavigateToReelsShield,
                icon = Icons.Outlined.SwapVert,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "防护")

        SettingsActionItem(
            title = "重定向屏蔽",
            summary = if (preferences.redirectShieldEnabled) {
                "已开启 · ${preferences.redirectShieldApps.size} 个受屏蔽应用 · ${preferences.redirectShieldTriggerApps.size} 个触发应用"
            } else {
                "从触发应用打开受屏蔽应用时弹回桌面"
            },
            onClick = onNavigateToRedirectShield,
            icon = Icons.Outlined.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = "防篡改",
            summary = if (preferences.tamperProtectionEnabled) "已开启。关闭需输入 PIN" else "卸载 Zenith 前多加一道 Android 确认",
            onClick = onNavigateToTamperProtection,
            icon = Icons.Outlined.AdminPanelSettings,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "停顿点")

        Box(modifier = Modifier.onboardingAnchor("features.pause_point")) {
            SettingsActionItem(
                title = "停顿点",
                summary = if (preferences.pausePointEnabled) {
                    val count = preferences.pausePointTaskTypes.size
                    if (count == 0) "已开启（未选择任务类型）"
                    else "已开启随机任务（$count 种）"
                } else "已关闭",
                onClick = onNavigateToPausePoint,
                icon = Icons.Outlined.PauseCircle,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "触发")

        SettingsToggle(
            title = "暂停媒体",
            description = "浮层出现时自动暂停媒体播放",
            checked = preferences.interceptAudioFocusEnabled,
            onCheckedChange = onInterceptAudioFocusEnabledChange,
            icon = Icons.Outlined.MusicNote,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.early_kick")) {
            SettingsToggle(
                title = "提前提醒",
                description = "时限到前 5 分钟把你退出应用，先给一次预警",
                checked = preferences.earlyKickEnabled,
                onCheckedChange = onEarlyKickEnabledChange,
                icon = Icons.Outlined.ExitToApp,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "充电后重置用量",
            description = "按上次充电起算应用用量，并在应用详情里提供重置选项",
            checked = preferences.batteryStatsResetEnabled,
            onCheckedChange = onBatteryStatsResetEnabledChange,
            icon = Icons.Outlined.BatteryChargingFull,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "网站")

        Box(modifier = Modifier.onboardingAnchor("features.website_tracking")) {
            SettingsToggle(
                title = "自动统计网站",
                description = "自动记录所有网站（不只受屏蔽的）停留时间，并在使用情况里显示",
                checked = preferences.websiteAutoTrackingEnabled,
                onCheckedChange = onWebsiteAutoTrackingEnabledChange,
                icon = Icons.Outlined.Language,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        SettingsToggle(
            title = "屏蔽成人网站",
            description = "自动屏蔽已知的成人内容网站",
            checked = preferences.websiteBlockerBlockAdult,
            onCheckedChange = onWebsiteBlockerBlockAdultChange,
            icon = Icons.Outlined.Security,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = "屏蔽关键词与规则",
            summary = "已配置 ${preferences.websiteBlockerKeywords.size} 个自定义关键词/规则",
            onClick = { showKeywordsSheet = true },
            icon = Icons.Outlined.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "使用情况统计")

        SettingsActionItem(
            title = "应用分类",
            summary = if (preferences.appCategories.isEmpty()) {
                "常用应用有内置建议，也可以自建分类"
            } else {
                "${preferences.appCategories.size} 个手动${if (preferences.appCategories.size == 1) "覆盖" else "覆盖"} · 建议规则自动生效"
            },
            onClick = onNavigateToAppCategories,
            icon = Icons.AutoMirrored.Outlined.Label,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )
    }
}

@Composable
fun ForegroundNotificationStatusSelector(
    selectedMode: ForegroundNotificationStatusMode,
    onModeChange: (ForegroundNotificationStatusMode) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "状态通知",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Text(
                        text = "选择监控开启时 Zenith 显示的内容",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val modeOptions = listOf(
                ForegroundNotificationStatusMode.DAILY_USAGE to "用量",
                ForegroundNotificationStatusMode.ACTIVE_FOCUS to "专注",
                ForegroundNotificationStatusMode.DEFAULT to "默认"
            )

            ZenithToggleButtonGroup(
                options = modeOptions.map { ZenithToggleOption(text = it.second) },
                selectedIndices = setOf(modeOptions.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)),
                onToggle = { index -> onModeChange(modeOptions[index].first) },
                size = ZenithButtonSize.Medium,
                isInsideContainer = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HUDAppearanceSettings(
    size: Int,
    opacity: Int,
    onSizeChange: (Int) -> Unit,
    onOpacityChange: (Int) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val context = LocalContext.current
    val wallpaperDrawable = remember {
        try {
            WallpaperManager.getInstance(context).drawable
        } catch (_: Exception) {
            null
        }
    }

    var localSize by remember(size) { mutableFloatStateOf(size.toFloat()) }
    var localOpacity by remember(opacity) { mutableFloatStateOf(opacity.toFloat()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "悬浮窗外观",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PhotoSizeSelectSmall, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = localSize,
                    onValueChange = { localSize = it },
                    onValueChangeFinished = { onSizeChange(localSize.toInt()) },
                    valueRange = 50f..200f,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                )
                Icon(Icons.Outlined.PhotoSizeSelectLarge, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "大小：${localSize.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Opacity, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = localOpacity,
                    onValueChange = { localOpacity = it },
                    onValueChangeFinished = { onOpacityChange(localOpacity.toInt()) },
                    valueRange = 20f..100f,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                )
                Icon(Icons.Outlined.Contrast, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "透明度：${localOpacity.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "预览",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (wallpaperDrawable != null) {
                    androidx.compose.foundation.Image(
                        painter = rememberDrawablePainter(wallpaperDrawable),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
                }

                val animatedScale by animateFloatAsState(
                    targetValue = localSize / 100f,
                    label = "HUDScale"
                )
                val animatedOpacity by animateFloatAsState(
                    targetValue = localOpacity / 100f,
                    label = "HUDOpacity"
                )

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            alpha = animatedOpacity
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { 0.75f },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        stroke = Stroke(width = 6.dp.value),
                        trackStroke = Stroke(width = 6.dp.value),
                        wavelength = 20.dp,
                        waveSpeed = 0.dp
                    )
                    Text(
                        text = "15m",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindfulGatewayDefaultsBottomSheet(
    initialMaxUses: Int,
    initialRefreshMinutes: Int,
    initialMaxEmergencyUses: Int,
    initialRemindersEnabled: Boolean,
    initialStrictModeEnabled: Boolean,
    initialPausePointEnabled: Boolean,
    initialEndOverlayEnabled: Boolean,
    initialAutoQuitEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    var maxUsesText by remember { mutableStateOf(initialMaxUses.toString()) }
    var refreshMinutes by remember { mutableIntStateOf(initialRefreshMinutes) }
    var maxEmergencyText by remember { mutableStateOf(initialMaxEmergencyUses.toString()) }
    var remindersEnabled by remember { mutableStateOf(initialRemindersEnabled) }
    var strictModeEnabled by remember { mutableStateOf(initialStrictModeEnabled) }
    var pausePointEnabled by remember { mutableStateOf(initialPausePointEnabled) }
    var endOverlayEnabled by remember { mutableStateOf(initialEndOverlayEnabled) }
    var autoQuitEnabled by remember { mutableStateOf(initialAutoQuitEnabled) }

    val refreshOptions = listOf(
        "每 30 分钟" to 30,
        "每 1 小时" to 60,
        "每 2 小时" to 120,
        "每 6 小时" to 360,
        "每 12 小时" to 720,
        "每 24 小时" to 1440
    )

    val currentMaxUses = maxUsesText.toIntOrNull() ?: initialMaxUses
    val currentMaxEmergency = maxEmergencyText.toIntOrNull() ?: initialMaxEmergencyUses

    val hasChanges = currentMaxUses != initialMaxUses ||
        refreshMinutes != initialRefreshMinutes ||
        currentMaxEmergency != initialMaxEmergencyUses ||
        remindersEnabled != initialRemindersEnabled ||
        strictModeEnabled != initialStrictModeEnabled ||
        pausePointEnabled != initialPausePointEnabled ||
        endOverlayEnabled != initialEndOverlayEnabled ||
        autoQuitEnabled != initialAutoQuitEnabled

    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "正念入口默认值",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "每次正念停顿的默认行为",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Zenith 默认就用这套设置，不改动就不会有变化",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "限额")

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "可用次数",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "每个刷新周期可跳过的次数",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        BasicTextField(
                                            value = maxUsesText,
                                            onValueChange = { if (it.all { char -> char.isDigit() }) maxUsesText = it },
                                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "刷新周期",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "用量重置间隔",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithDropdown(
                                    options = refreshOptions,
                                    selectedOption = refreshMinutes,
                                    onOptionSelected = { refreshMinutes = it },
                                    width = 160.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "应急次数",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "应急使用额度",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        BasicTextField(
                                            value = maxEmergencyText,
                                            onValueChange = { if (it.all { char -> char.isDigit() }) maxEmergencyText = it },
                                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "设置")

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "显示提醒",
                                description = "快到上限时提前通知",
                                checked = remindersEnabled,
                                onCheckedChange = { remindersEnabled = it },
                                icon = Icons.Outlined.NotificationsActive,
                                shape = topShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "严格模式",
                                description = "到上限后不再允许延期",
                                checked = strictModeEnabled,
                                onCheckedChange = { strictModeEnabled = it },
                                icon = Icons.Outlined.GppGood,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "停顿点",
                                description = "每次打开应用都要先做一个停顿点任务",
                                checked = pausePointEnabled,
                                onCheckedChange = { pausePointEnabled = it },
                                icon = Icons.Outlined.PauseCircle,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "结束浮层",
                                description = "会话结束时显示屏蔽页面",
                                checked = endOverlayEnabled,
                                onCheckedChange = { value ->
                                    endOverlayEnabled = value
                                    if (!value) autoQuitEnabled = true
                                },
                                icon = Icons.Outlined.Layers,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = "自动退出",
                                description = "会话结束时自动退出应用",
                                checked = autoQuitEnabled,
                                onCheckedChange = { value ->
                                    autoQuitEnabled = value
                                    if (!value) endOverlayEnabled = true
                                },
                                icon = Icons.AutoMirrored.Outlined.ExitToApp,
                                shape = bottomShape
                            )
                        }

                        Spacer(modifier = Modifier.height(120.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                                )
                            )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
                            startY = 0f,
                            endY = 40f
                        )
                    )
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                ZenithGroupedButton {
                    ZenithButtonWeighted(
                        onClick = {
                            maxUsesText = MindfulGatewayDefaults.MAX_USES_PER_PERIOD.toString()
                            refreshMinutes = MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES
                            maxEmergencyText = MindfulGatewayDefaults.MAX_EMERGENCY_USES.toString()
                            remindersEnabled = MindfulGatewayDefaults.REMINDERS_ENABLED
                            strictModeEnabled = MindfulGatewayDefaults.STRICT_MODE_ENABLED
                            pausePointEnabled = MindfulGatewayDefaults.PAUSE_POINT_ENABLED
                            endOverlayEnabled = MindfulGatewayDefaults.END_OVERLAY_ENABLED
                            autoQuitEnabled = MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            onSave(
                                MindfulGatewayDefaults.MAX_USES_PER_PERIOD,
                                MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES,
                                MindfulGatewayDefaults.MAX_EMERGENCY_USES,
                                MindfulGatewayDefaults.REMINDERS_ENABLED,
                                MindfulGatewayDefaults.STRICT_MODE_ENABLED,
                                MindfulGatewayDefaults.PAUSE_POINT_ENABLED,
                                MindfulGatewayDefaults.END_OVERLAY_ENABLED,
                                MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            )
                        },
                        text = "重置",
                        type = ZenithButtonType.Tonal,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        weight = 1f,
                        isFirst = true,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onSave(
                                    currentMaxUses,
                                    refreshMinutes,
                                    currentMaxEmergency,
                                    remindersEnabled,
                                    strictModeEnabled,
                                    pausePointEnabled,
                                    endOverlayEnabled,
                                    autoQuitEnabled
                                )
                                onDismiss()
                            }
                        },
                        text = "保存默认值",
                        weight = 1.5f,
                        isFirst = false,
                        isLast = true,
                        enabled = hasChanges
                    )
                }
            }
        }
    }
}
