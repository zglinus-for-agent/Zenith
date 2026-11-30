package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.screens.profile.levelForXp
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.AppPickerBottomSheet
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.overlay.InterceptBottomSheet
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.launch

@Composable
fun DeveloperSettings(
    preferences: UserPreferences,
    focusUiState: FocusUiState,
    onSearchQueryChange: (String) -> Unit,
    onShowDatabaseIndicatorChange: (Boolean) -> Unit,
    onSmartRepairOnRefreshChange: (Boolean) -> Unit,
    onNavigateToDatabaseDebug: () -> Unit,
    onNavigateToDataRepairment: () -> Unit,
    onTestGoalOverlay: () -> Unit,
    onTestUpdateSheet: () -> Unit,
    onNavigateToFontTest: () -> Unit,
    onNavigateToSystemUsageDebug: () -> Unit,
    onTriggerOnboardingPermissions: () -> Unit,
    onTriggerOnboardingStats: () -> Unit,
    onTriggerOnboardingUpdate: () -> Unit,
    onResetOnboardingGuide: () -> Unit = {},
    onResetBedtimeStreak: () -> Unit,
    onResetStreakRecovery: () -> Unit,
    onUpdateAppStreak: (String, Int) -> Unit,
    onUpdateGlobalScreenTime: (Long) -> Unit,
    onUpdateAppScreenTime: (String, Long) -> Unit,
    onUpdateProfileLevel: (Int) -> Unit = {},
    onResetXpDebug: () -> Unit = {},
    onTestUsageGlimpse: () -> Unit,
    onTestGoalCallerDelayed: () -> Unit,
    onTestAlarmOverlay: () -> Unit,
    onTestAchievementBanner: () -> Unit = {},
    onShowDbLogViewer: () -> Unit = {},
    onShowOverlayLogViewer: () -> Unit = {},
    onSetRecapDebugForce: (Boolean) -> Unit = {},
    onResetRecapLastOpened: () -> Unit = {}
) {
    var showAppPickerForStreak by remember { mutableStateOf(false) }
    var showAppPickerForUsage by remember { mutableStateOf(false) }
    var showGlobalUsageDialog by remember { mutableStateOf(false) }
    var showProfileLevelDialog by remember { mutableStateOf(false) }

    var selectedAppInfo by remember { mutableStateOf<AppInfo?>(null) }
    var showStreakEditSheet by remember { mutableStateOf(false) }
    var showAppUsageEditSheet by remember { mutableStateOf(false) }
    var showBottomSheetTest by remember { mutableStateOf(false) }
    var bottomSheetExpandValue by remember { mutableFloatStateOf(0f) }
    var showTtsTestSheet by remember { mutableStateOf(false) }
    var triggerComposeCrash by remember { mutableStateOf(false) }
    if (triggerComposeCrash) {
        throw IllegalStateException("Zenith test crash (composition)")
    }

    if (preferences.developerModeEnabled) {
        Column {
            PreferenceCategory(title = "数据库编辑")

            SettingsActionItem(
                title = "编辑应用连续天数",
                summary = "手动覆盖任一受屏蔽应用的当前连续天数",
                onClick = { showAppPickerForStreak = true },
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "编辑全局屏幕时间",
                summary = "覆盖今天的总屏幕时间",
                onClick = { showGlobalUsageDialog = true },
                icon = Icons.Outlined.Public,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "编辑应用屏幕时间",
                summary = "覆盖某个应用今天的用量",
                onClick = { showAppPickerForUsage = true },
                icon = Icons.Outlined.Smartphone,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "编辑个人等级",
                summary = "等级 ${levelForXp(preferences.userXpTotal)}（${preferences.userXpTotal} 经验值），可跳到任意等级；经验值成就会停在调试前的值",
                onClick = { showProfileLevelDialog = true },
                icon = Icons.Outlined.EmojiEvents,
                shape = if (preferences.userXpDebugBase >= 0L) RoundedCornerShape(8.dp)
                else RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            if (preferences.userXpDebugBase >= 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "重置经验值调试覆盖",
                    summary = "恢复调试前的经验值（${preferences.userXpDebugBase} 经验值）并取消覆盖",
                    onClick = onResetXpDebug,
                    icon = Icons.Outlined.RestartAlt,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "数据库与数据")

            SettingsToggle(
                title = "数据库来源标记",
                description = "在使用情况图表里标出来自数据库的记录",
                checked = preferences.showDatabaseIndicator,
                onCheckedChange = onShowDatabaseIndicatorChange,
                icon = Icons.Outlined.Storage,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = "刷新时智能修复",
                description = "在主页下拉刷新时执行 resetCarryover()",
                checked = preferences.smartRepairOnRefresh,
                onCheckedChange = onSmartRepairOnRefreshChange,
                icon = Icons.Outlined.AutoFixHigh,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "数据库记录",
                summary = "查看并管理所有已记录的使用数据",
                onClick = onNavigateToDatabaseDebug,
                icon = Icons.Outlined.SdStorage,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "查看系统使用情况抓取",
                summary = "仅查看系统侧 1:1 复制的使用历史",
                onClick = onNavigateToSystemUsageDebug,
                icon = Icons.Outlined.Analytics,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "数据修复",
                summary = "修复缺失或错误的使用历史",
                onClick = onNavigateToDataRepairment,
                icon = Icons.Outlined.Build,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "日志")

            SettingsActionItem(
                title = "数据库日志",
                summary = "实时查看数据库与目标/屏蔽操作日志",
                onClick = onShowDbLogViewer,
                icon = Icons.Outlined.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "悬浮窗日志",
                summary = "实时查看悬浮窗显示/隐藏与检测日志",
                onClick = onShowOverlayLogViewer,
                icon = Icons.Outlined.Visibility,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "引导触发")

            SettingsActionItem(
                title = "触发权限面板",
                summary = "打开首次的权限引导面板",
                onClick = onTriggerOnboardingPermissions,
                icon = Icons.Outlined.AdminPanelSettings,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "重置并触发统计引导",
                summary = "重置标记并重新显示统计展示方式选择",
                onClick = onTriggerOnboardingStats,
                icon = Icons.Outlined.BarChart,
                shape = RoundedCornerShape(8.dp)
            )

            if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "重置并触发更新引导",
                    summary = "重置标记并显示更新偏好选择",
                    onClick = onTriggerOnboardingUpdate,
                    icon = Icons.Outlined.Update,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "重置引导路径",
                summary = "清除章节进度、徽章与引导版本",
                onClick = onResetOnboardingGuide,
                icon = Icons.Outlined.Explore,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "重置睡眠连续天数",
                summary = "把当前与最佳睡眠连续天数归零",
                onClick = onResetBedtimeStreak,
                icon = Icons.Outlined.Bedtime,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "运行连续天数恢复",
                summary = "按系统历史手动校验并恢复连续天数",
                onClick = onResetStreakRecovery,
                icon = Icons.Outlined.RestartAlt,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "回顾与故事测试")

            SettingsToggle(
                title = "强制解锁回顾",
                description = "跳过规则，强制解锁并播放月度/年度回顾",
                checked = preferences.recapDebugForce,
                onCheckedChange = onSetRecapDebugForce,
                icon = Icons.Outlined.LockOpen,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            val toastContext = LocalContext.current
            SettingsActionItem(
                title = "重置回顾最近打开",
                summary = "清除最近打开记录，让「你的回顾来了」横幅出现在主页（上周测试）",
                onClick = {
                    onResetRecapLastOpened()
                    Toast.makeText(toastContext, "已重置回顾最近打开记录", Toast.LENGTH_SHORT).show()
                },
                icon = Icons.Outlined.Restore,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = "界面与功能测试")

            SettingsActionItem(
                title = "测试目标浮层",
                summary = "立即触发全屏的目标呼叫浮层",
                onClick = onTestGoalOverlay,
                icon = Icons.Outlined.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试目标呼叫（10 分钟）",
                summary = "安排一个 10 分钟后触发的测试目标呼叫闹钟（用于测试息屏行为）",
                onClick = onTestGoalCallerDelayed,
                icon = Icons.Outlined.Alarm,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试使用速览",
                summary = "立即显示 5 分钟使用速览浮层",
                onClick = onTestUsageGlimpse,
                icon = Icons.Outlined.Visibility,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试成就横幅",
                summary = "排入一个假解锁，打开「个人」查看应用内通知",
                onClick = onTestAchievementBanner,
                icon = Icons.Outlined.EmojiEvents,
                shape = RoundedCornerShape(8.dp)
            )

            if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = "测试更新面板",
                    summary = "立即触发新版本更新底部面板",
                    onClick = onTestUpdateSheet,
                    icon = Icons.Outlined.NewReleases,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试可变字体",
                summary = "用 Google Sans Flex 演示可变轴",
                onClick = onNavigateToFontTest,
                icon = Icons.Outlined.FontDownload,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试底部面板展开",
                summary = "交互测试 InterceptBottomSheet 的展开行为",
                onClick = { showBottomSheetTest = true },
                icon = Icons.Outlined.OpenInFull,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试语音合成",
                summary = "用自定义文本测试语音合成引擎",
                onClick = { showTtsTestSheet = true },
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            var showTestAlarmDialog by remember { mutableStateOf(false) }

            SettingsActionItem(
                title = "测试闹钟浮层",
                summary = "立即触发全屏闹钟浮层",
                onClick = { showTestAlarmDialog = true },
                icon = Icons.Outlined.Alarm,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            if (showTestAlarmDialog) {
                TestAlarmBottomSheet(
                    onDismiss = { showTestAlarmDialog = false }
                )
            }

            if (showTtsTestSheet) {
                TtsTestBottomSheet(
                    onDismiss = { showTtsTestSheet = false }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            PreferenceCategory(title = "崩溃与安全")

            val crashContext = LocalContext.current
            SettingsActionItem(
                title = "测试崩溃（主线程）",
                summary = "在界面线程抛出未捕获异常并打开崩溃页面",
                onClick = { throw RuntimeException("Zenith test crash (main thread)") },
                icon = Icons.Outlined.BugReport,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试崩溃（后台线程）",
                summary = "在工作线程抛出未捕获异常并打开崩溃页面",
                onClick = {
                    Thread { throw RuntimeException("Zenith test crash (background thread)") }.start()
                },
                icon = Icons.Outlined.BugReport,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试崩溃（后台，5 秒）",
                summary = "离开应用 5 秒后崩溃，用于验证后台通知兜底",
                onClick = {
                    Thread {
                        try {
                            Thread.sleep(5000)
                        } catch (_: InterruptedException) {
                        }
                        throw RuntimeException("Zenith test crash (delayed background)")
                    }.start()
                },
                icon = Icons.Outlined.BugReport,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "测试崩溃（组合）",
                summary = "在此页面重组时抛出异常并打开崩溃页面",
                onClick = { triggerComposeCrash = true },
                icon = Icons.Outlined.Warning,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "打开上次崩溃报告",
                summary = if (com.etrisad.zenith.crash.CrashStore.hasAnyCrash(crashContext)) {
                    "查看 Zenith 最近捕获的崩溃"
                } else {
                    "还没有捕获到崩溃"
                },
                onClick = {
                    crashContext.startActivity(
                        android.content.Intent(
                            crashContext,
                            com.etrisad.zenith.crash.CrashActivity::class.java
                        )
                    )
                },
                icon = Icons.Outlined.ReportProblem,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsActionItem(
                title = "以安全模式重启",
                summary = "不加载用户数据启动，适合应用反复崩溃时使用",
                onClick = {
                    com.etrisad.zenith.crash.SafeMode.setEnabled(crashContext, true)
                    com.etrisad.zenith.crash.SafeMode.restartApp(crashContext)
                },
                icon = Icons.Outlined.HealthAndSafety,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showBottomSheetTest) {
        var showContentB by remember { mutableStateOf(false) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenHeightDp = with(density) {
            androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
        }
        val contentHeight = screenHeightDp * (0.3f + bottomSheetExpandValue * 0.6f)

        Dialog(
            onDismissRequest = { showBottomSheetTest = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            Box(Modifier.fillMaxSize()) {
                InterceptBottomSheet(
                    visible = true,
                    backgroundAlpha = 0.6f,
                    isLandscape = false,
                    showBedtimePill = false,
                    contentKey = showContentB
                ) { key ->
                    Column(
                        modifier = Modifier
                            .height(contentHeight)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (key == true) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "内容 B：屏蔽",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "这里演示内容切换。\n点按下方按钮切换。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PauseCircle,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.tertiary
                            )

                            Text(
                                text = "内容 A：停顿点",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "滑动调整高度。\n底部固定，顶部展开。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Text(
                            text = "高度：占屏幕 ${(30 + bottomSheetExpandValue * 60).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Slider(
                            value = bottomSheetExpandValue,
                            onValueChange = { bottomSheetExpandValue = it },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { showContentB = !showContentB },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = if (key == true) "显示内容 A" else "显示内容 B",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { showBottomSheetTest = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("关闭", fontWeight = FontWeight.Medium)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showAppPickerForStreak) {
        AppPickerBottomSheet(
            uiState = focusUiState.copy(selectedFocusType = FocusType.SHIELD),
            title = "选择要编辑连续天数的应用",
            onDismiss = { showAppPickerForStreak = false },
            onAppSelected = {
                selectedAppInfo = it
                showAppPickerForStreak = false
                showStreakEditSheet = true
            },
            onSearchQueryChange = onSearchQueryChange
        )
    }

    if (showAppPickerForUsage) {
        AppPickerBottomSheet(
            uiState = focusUiState.copy(selectedFocusType = FocusType.SHIELD),
            title = "选择要编辑用量的应用",
            onDismiss = { showAppPickerForUsage = false },
            onAppSelected = {
                selectedAppInfo = it
                showAppPickerForUsage = false
                showAppUsageEditSheet = true
            },
            onSearchQueryChange = onSearchQueryChange
        )
    }

    if (showStreakEditSheet && selectedAppInfo != null) {
        val shield = focusUiState.activeShields.find { it.packageName == selectedAppInfo!!.packageName }
            ?: focusUiState.activeGoals.find { it.packageName == selectedAppInfo!!.packageName }

        EditValueBottomSheet(
            title = "编辑连续天数：${selectedAppInfo!!.appName}",
            currentValueLabel = "当前连续天数",
            currentValue = "${shield?.currentStreak ?: 0} 天",
            inputValueLabel = "新连续天数（天）",
            initialValue = shield?.currentStreak?.toString() ?: "0",
            onDismiss = { showStreakEditSheet = false },
            onConfirm = { newValue ->
                onUpdateAppStreak(selectedAppInfo!!.packageName, newValue.toIntOrNull() ?: 0)
                showStreakEditSheet = false
            }
        )
    }

    if (showGlobalUsageDialog) {
        val currentGlobalUsage = preferences.lastKnownDailyUsage

        EditValueBottomSheet(
            title = "编辑全局屏幕时间",
            currentValueLabel = "今日记录",
            currentValue = formatMillis(currentGlobalUsage),
            inputValueLabel = "新用量（分钟）",
            initialValue = (currentGlobalUsage / 60000).toString(),
            onDismiss = { showGlobalUsageDialog = false },
            onConfirm = { newValue ->
                val minutes = newValue.toLongOrNull() ?: 0L
                onUpdateGlobalScreenTime(minutes * 60 * 1000)
                showGlobalUsageDialog = false
            }
        )
    }

    if (showProfileLevelDialog) {
        val currentLevel = levelForXp(preferences.userXpTotal)
        EditValueBottomSheet(
            title = "编辑个人等级",
            currentValueLabel = "当前",
            currentValue = "等级 $currentLevel（${preferences.userXpTotal} 经验值）",
            inputValueLabel = "新等级",
            initialValue = currentLevel.toString(),
            onDismiss = { showProfileLevelDialog = false },
            onConfirm = { newValue ->
                onUpdateProfileLevel((newValue.toIntOrNull() ?: currentLevel).coerceAtLeast(1))
                showProfileLevelDialog = false
            }
        )
    }

    if (showAppUsageEditSheet && selectedAppInfo != null) {
        val context = LocalContext.current
        val usageStatsManager = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val todayUsage = remember(selectedAppInfo) {
            ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour, dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute).appUsageMap[selectedAppInfo!!.packageName] ?: 0L
        }

        EditValueBottomSheet(
            title = "编辑用量：${selectedAppInfo!!.appName}",
            currentValueLabel = "系统记录",
            currentValue = formatMillis(todayUsage),
            inputValueLabel = "新用量（分钟）",
            initialValue = (todayUsage / 60000).toString(),
            onDismiss = { showAppUsageEditSheet = false },
            onConfirm = { newValue ->
                val minutes = newValue.toLongOrNull() ?: 0L
                onUpdateAppScreenTime(selectedAppInfo!!.packageName, minutes * 60 * 1000)
                showAppUsageEditSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditValueBottomSheet(
    title: String,
    currentValueLabel: String,
    currentValue: String,
    inputValueLabel: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var inputValue by remember { mutableStateOf(initialValue) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentValueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = currentValue,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = inputValue,
                onValueChange = { inputValue = it.filter { char -> char.isDigit() } },
                label = { Text(inputValueLabel) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onConfirm(inputValue)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Text("更新数据", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestAlarmBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var mathChallengeEnabled by remember { mutableStateOf(false) }
    var gradualVolumeEnabled by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "调试闹钟浮层",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "配置并触发测试闹钟浮层。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                onClick = { mathChallengeEnabled = !mathChallengeEnabled },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "算术验证",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "解一道算术题才能关闭",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = mathChallengeEnabled,
                        onCheckedChange = { mathChallengeEnabled = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                onClick = { gradualVolumeEnabled = !gradualVolumeEnabled },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "音量渐强",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "30 秒内逐渐升高音量",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = gradualVolumeEnabled,
                        onCheckedChange = { gradualVolumeEnabled = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        val intent = android.content.Intent(
                            context,
                            com.etrisad.zenith.service.AlarmOverlayActivity::class.java
                        ).apply {
                            putExtra(
                                com.etrisad.zenith.service.AlarmOverlayActivity.EXTRA_TEST_MATH_CHALLENGE,
                                mathChallengeEnabled
                            )
                            putExtra(
                                com.etrisad.zenith.service.AlarmOverlayActivity.EXTRA_TEST_GRADUAL_VOLUME,
                                gradualVolumeEnabled
                            )
                        }
                        try {
                            sheetState.hide()
                        } catch (_: Exception) {
                        }
                        context.startActivity(intent)
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "测试闹钟",
                type = ZenithButtonType.Filled,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "取消",
                type = ZenithButtonType.Outlined,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TtsTestBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var textInput by remember { mutableStateOf("欢迎使用 Zenith。这是一次语音合成测试。") }
    var tts by remember { mutableStateOf<android.speech.tts.TextToSpeech?>(null) }
    var ttsStatus by remember { mutableStateOf("Initializing...") }
    var availableLocales by remember { mutableStateOf<List<java.util.Locale>>(emptyList()) }
    var selectedLocale by remember { mutableStateOf(java.util.Locale.getDefault()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            var engine: android.speech.tts.TextToSpeech? = null
            engine = android.speech.tts.TextToSpeech(context) { status ->
                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                    engine?.let { e ->
                        availableLocales = e.availableLanguages?.toList() ?: emptyList()
                        selectedLocale = java.util.Locale.getDefault()
                        val result = e.setLanguage(selectedLocale)
                        ttsStatus = when (result) {
                            android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE -> "Ready (${selectedLocale.displayName})"
                            android.speech.tts.TextToSpeech.LANG_AVAILABLE -> "Ready (${selectedLocale.displayName})"
                            android.speech.tts.TextToSpeech.LANG_MISSING_DATA -> "Missing language data"
                            android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED -> "Language not supported"
                            else -> "Ready"
                        }
                    }
                } else {
                    ttsStatus = "TTS init failed (status: $status)"
                }
            }
            tts = engine
        } catch (e: Exception) {
            ttsStatus = "TTS error: ${e.message}"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            tts?.stop()
            tts?.shutdown()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "语音合成测试",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "测试 Android 语音合成引擎的兼容性",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                                imageVector = if (ttsStatus.startsWith("Ready")) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "语音引擎",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ttsStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!ttsStatus.startsWith("Ready")) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            text = "Zenith 使用的是设备内置的语音合成引擎。若缺少某种语言，可从应用商店安装 Google 语音服务。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onClick = {
                                context.startActivity(
                                    android.content.Intent(android.speech.tts.TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "打开语音设置",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text("要朗读的文本") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                minLines = 3,
                maxLines = 6
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            tts?.setLanguage(selectedLocale)
                            tts?.speak(textInput, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "tts_utterance")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(16.dp),
                    enabled = ttsStatus.startsWith("Ready") && textInput.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("朗读", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        tts?.stop()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(16.dp),
                    enabled = ttsStatus.startsWith("Ready")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("停止", fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (availableLocales.isNotEmpty()) {
                val localeOptions = remember(availableLocales) {
                    availableLocales
                        .distinctBy { it.language }
                        .sortedBy { it.displayName }
                        .map { it.displayName to it.toLanguageTag() }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                                imageVector = Icons.Outlined.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "播报语言",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "闹钟语音提醒所用语言",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ZenithDropdown(
                            options = localeOptions,
                            selectedOption = selectedLocale.toLanguageTag(),
                            onOptionSelected = { tag ->
                                val locale = java.util.Locale.forLanguageTag(tag)
                                selectedLocale = locale
                                tts?.setLanguage(locale)
                                ttsStatus = "Ready (${locale.displayName})"
                            },
                            width = 200.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        try {
                            sheetState.hide()
                        } catch (_: Exception) {
                        }
                        tts?.stop()
                        tts?.shutdown()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "关闭",
                type = ZenithButtonType.Outlined,
                size = ZenithButtonSize.ExtraLarge,
                fillMaxWidth = true
            )
        }
    }
}

private fun formatMillis(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}小时${minutes}分" else "${minutes}分"
}
