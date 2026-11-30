package com.etrisad.zenith.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.components.focus.TimePickerDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.etrisad.zenith.data.preferences.PerformanceConfig
import com.etrisad.zenith.data.preferences.PerformanceLevel
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.detectPreset
import com.etrisad.zenith.data.preferences.isPreset
import com.etrisad.zenith.data.preferences.toConfig
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.screens.settings.SettingsToggle
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.BankingWarningBottomSheet
import com.etrisad.zenith.util.isAccessibilityServiceEnabled
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceSettings(
    preferences: UserPreferences,
    selectedLevel: PerformanceLevel,
    onSelectLevel: (PerformanceLevel) -> Unit,
    preferencesRepository: UserPreferencesRepository? = null,
    coroutineScope: kotlinx.coroutines.CoroutineScope? = null,
    onDisableTrackingAtUnusedHoursChange: (Boolean) -> Unit = {},
    onDisableTrackingStartHourChange: (Int) -> Unit = {},
    onDisableTrackingEndHourChange: (Int) -> Unit = {},
) {
    val allLevels = PerformanceLevel.values()
    var pendingBatteryLevel by remember { mutableStateOf<PerformanceLevel?>(null) }

    PreferenceCategory(title = "性能模式")

    allLevels.forEachIndexed { index, level ->
        val isSelected = preferences.performanceLevel == level
        val isChecked = selectedLevel == level
        val isCustom = level == PerformanceLevel.CUSTOM
        val isBatteryPreset = level == PerformanceLevel.BATTERY_SAVER || level == PerformanceLevel.MAX_BATTERY

        val shape = when {
            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            isCustom && index == allLevels.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            else -> RoundedCornerShape(8.dp)
        }

        val bgColor by animateColorAsState(
            targetValue = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else if (isCustom) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow,
            label = "preset_bg_${level.name}"
        )

        Surface(
            onClick = {
                if (isBatteryPreset) {
                    pendingBatteryLevel = level
                } else {
                    onSelectLevel(level)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = bgColor,
        ) {
            Row(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val circleBg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                    label = "circleBg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                    label = "borderColor"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "iconTint"
                )
                val iconState = when {
                    isSelected -> 0
                    isChecked -> 1
                    isCustom -> 2
                    else -> 3
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .border(1.5.dp, borderColor, CircleShape)
                        .clip(CircleShape)
                        .background(circleBg),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(targetState = iconState, animationSpec = spring(0.8f, 400f), label = "profileIcon") { state ->
                        when (state) {
                            0 -> Icon(Icons.Filled.Check, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                            1 -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                            2 -> Icon(Icons.Outlined.Tune, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = level.labelRes,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    if (isCustom && isSelected) {
                        Text(text = activeConfigSummary(preferences.buildPerformanceConfig()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(text = level.descriptionRes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (index < allLevels.lastIndex) {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    pendingBatteryLevel?.let { level ->
        BatteryWarningBottomSheet(
            level = level,
            onDismiss = { pendingBatteryLevel = null },
            onConfirm = {
                pendingBatteryLevel = null
                onSelectLevel(level)
            }
        )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(text = "自定义模式可手动调整每一项参数",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp))

    Spacer(modifier = Modifier.height(16.dp))
    PreferenceCategory(title = "闲置时段")
    SettingsToggle(
        title = "闲置时段暂停记录",
        description = "在你几乎不用手机的时段暂停监测。配合熄屏，夜间更省电。",
        checked = preferences.disableTrackingAtUnusedHours,
        onCheckedChange = onDisableTrackingAtUnusedHoursChange,
        icon = Icons.Outlined.Nightlight,
        shape = if (preferences.disableTrackingAtUnusedHours) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                else RoundedCornerShape(24.dp)
    )
    AnimatedVisibility(
        visible = preferences.disableTrackingAtUnusedHours,
        enter = expandVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)),
        exit = shrinkVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f))
    ) {
        Column {
            Spacer(modifier = Modifier.height(4.dp))
            var showStartPicker by remember { mutableStateOf(false) }
            var showEndPicker by remember { mutableStateOf(false) }
            val startTimeState = rememberTimePickerState(
                initialHour = preferences.disableTrackingStartHour,
                initialMinute = 0,
                is24Hour = true
            )
            val endTimeState = rememberTimePickerState(
                initialHour = preferences.disableTrackingEndHour,
                initialMinute = 0,
                is24Hour = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("开始时间", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "%02d:00".format(preferences.disableTrackingStartHour),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Surface(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("结束时间", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "%02d:00".format(preferences.disableTrackingEndHour),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            if (showStartPicker) {
                TimePickerDialog(
                    onDismiss = { showStartPicker = false },
                    onConfirm = {
                        onDisableTrackingStartHourChange(startTimeState.hour)
                        showStartPicker = false
                    }
                ) {
                    MaterialTheme(
                        typography = MaterialTheme.typography.copy(
                            displayLarge = MaterialTheme.typography.headlineLarge
                        )
                    ) {
                        TimePicker(state = startTimeState)
                    }
                }
            }
            if (showEndPicker) {
                TimePickerDialog(
                    onDismiss = { showEndPicker = false },
                    onConfirm = {
                        onDisableTrackingEndHourChange(endTimeState.hour)
                        showEndPicker = false
                    }
                ) {
                    MaterialTheme(
                        typography = MaterialTheme.typography.copy(
                            displayLarge = MaterialTheme.typography.headlineLarge
                        )
                    ) {
                        TimePicker(state = endTimeState)
                    }
                }
            }
        }
    }
}

@Composable
fun PerformanceTuningPanel(
    preferences: UserPreferences,
    selectedLevel: PerformanceLevel,
    onSelectedLevelChange: (PerformanceLevel) -> Unit,
    onApplyCustomSettings: (PerformanceConfig) -> Unit,
    onSetPerformanceLevel: ((PerformanceLevel) -> Unit)? = null,
    onRegisterApplyAction: ((() -> Unit) -> Unit)? = null,
    onResetPerfMonDelays: (() -> Unit)? = null,
    onAccessibilityRequiredChange: (Boolean) -> Unit = {},
    preferencesRepository: UserPreferencesRepository? = null,
) {
    val scope = rememberCoroutineScope()
    var tuningExpanded by remember { mutableStateOf(selectedLevel == PerformanceLevel.CUSTOM) }
    var delayExpanded by remember { mutableStateOf(selectedLevel == PerformanceLevel.CUSTOM) }

    var a11yActive by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().a11yActiveDelay
            else preferences.performanceConfig.a11yActiveDelay
        )
    }
    var a11yInactive by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().a11yInactiveDelay
            else preferences.performanceConfig.a11yInactiveDelay
        )
    }
    var screenOff by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().screenOffDelay
            else preferences.performanceConfig.screenOffDelay
        )
    }
    var powerSave by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().powerSaveDelay
            else preferences.performanceConfig.powerSaveDelay
        )
    }
    var usageCache by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().usageStatsCacheMs
            else preferences.performanceConfig.usageStatsCacheMs
        )
    }
    var dbWrite by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().shieldDbWriteMs
            else preferences.performanceConfig.shieldDbWriteMs
        )
    }
    var dbWriteNear by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().shieldDbWriteNearMs
            else preferences.performanceConfig.shieldDbWriteNearMs
        )
    }
    var launcherCache by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().launcherCacheMs
            else preferences.performanceConfig.launcherCacheMs
        )
    }

    var delayPowerSave by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monPowerSave
            else preferences.performanceConfig.monPowerSave
        )
    }
    var delayOverlayShowing by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monOverlayShowing
            else preferences.performanceConfig.monOverlayShowing
        )
    }
    var delayGoalNear by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monGoalNear
            else preferences.performanceConfig.monGoalNear
        )
    }
    var delayGoalMid by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monGoalMid
            else preferences.performanceConfig.monGoalMid
        )
    }
    var delayGoalFar by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monGoalFar
            else preferences.performanceConfig.monGoalFar
        )
    }
    var delayShieldNear by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monShieldNear
            else preferences.performanceConfig.monShieldNear
        )
    }
    var delayShieldMid by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monShieldMid
            else preferences.performanceConfig.monShieldMid
        )
    }
    var delayShieldFar by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monShieldFar
            else preferences.performanceConfig.monShieldFar
        )
    }
    var delayShieldVeryFar by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monShieldVeryFar
            else preferences.performanceConfig.monShieldVeryFar
        )
    }
    var delayDefault by remember {
        mutableStateOf(
            if (selectedLevel.isPreset()) selectedLevel.toConfig().monDefault
            else preferences.performanceConfig.monDefault
        )
    }

    LaunchedEffect(selectedLevel) {
        if (selectedLevel == PerformanceLevel.CUSTOM) {
            tuningExpanded = true
            delayExpanded = true
        }
        if (selectedLevel.isPreset()) {
            val cfg = selectedLevel.toConfig()
            a11yActive = cfg.a11yActiveDelay
            a11yInactive = cfg.a11yInactiveDelay
            screenOff = cfg.screenOffDelay
            powerSave = cfg.powerSaveDelay
            usageCache = cfg.usageStatsCacheMs
            dbWrite = cfg.shieldDbWriteMs
            dbWriteNear = cfg.shieldDbWriteNearMs
            launcherCache = cfg.launcherCacheMs
            delayPowerSave = cfg.monPowerSave
            delayOverlayShowing = cfg.monOverlayShowing
            delayGoalNear = cfg.monGoalNear
            delayGoalMid = cfg.monGoalMid
            delayGoalFar = cfg.monGoalFar
            delayShieldNear = cfg.monShieldNear
            delayShieldMid = cfg.monShieldMid
            delayShieldFar = cfg.monShieldFar
            delayShieldVeryFar = cfg.monShieldVeryFar
            delayDefault = cfg.monDefault
        }
    }

    val activeCfg = preferences.buildPerformanceConfig()

    val autoSwitch = {
        if (selectedLevel.isPreset()) {
            onSelectedLevelChange(PerformanceLevel.CUSTOM)
        }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var showBankingWarning by remember { mutableStateOf(false) }

    val installedBankingApps = remember {
        val allInstalled = context.packageManager.getInstalledApplications(0)
            .map { it.packageName }
            .toSet()
        SharedMonitoringState.FINANCIAL_APPS.filter { it in allInstalled }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccessibility = isAccessibilityServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        onRegisterApplyAction?.invoke {
            scope.launch {
                val config = PerformanceConfig(
                    a11yActiveDelay = a11yActive,
                    a11yInactiveDelay = a11yInactive,
                    screenOffDelay = screenOff,
                    powerSaveDelay = powerSave,
                    usageStatsCacheMs = usageCache,
                    shieldDbWriteMs = dbWrite,
                    shieldDbWriteNearMs = dbWriteNear,
                    launcherCacheMs = launcherCache,
                    monPowerSave = delayPowerSave,
                    monOverlayShowing = delayOverlayShowing,
                    monGoalNear = delayGoalNear,
                    monGoalMid = delayGoalMid,
                    monGoalFar = delayGoalFar,
                    monShieldNear = delayShieldNear,
                    monShieldMid = delayShieldMid,
                    monShieldFar = delayShieldFar,
                    monShieldVeryFar = delayShieldVeryFar,
                    monDefault = delayDefault,
                )
                val detectedLevel = config.detectPreset()
                onApplyCustomSettings(config)
                onSelectedLevelChange(detectedLevel)
                onSetPerformanceLevel?.invoke(detectedLevel)
            }
        }
    }

    PreferenceCategory(title = "即时检测")
    TuningPermissionItemRow(
        title = "无障碍服务",
        description = if (hasAccessibility) "服务已启用，可即时检测应用启动" 
                      else "即时检测应用启动，性能最佳",
        isGranted = hasAccessibility,
        onClick = {
            showBankingWarning = true
        },
        onInfoClick = { showBankingWarning = true },
        icon = Icons.Outlined.AccessibilityNew,
        position = TuningGroupPosition.Top
    )
    Spacer(modifier = Modifier.height(4.dp))
    SettingsToggle(
        title = "设为必要条件",
        description = "权限检查时要求已授予无障碍服务",
        checked = preferences.accessibilityRequired,
        onCheckedChange = onAccessibilityRequiredChange,
        icon = Icons.Outlined.Lock,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    )
    Spacer(modifier = Modifier.height(4.dp))
    SettingsToggle(
        title = "无障碍服务运行通知",
        description = "无障碍服务运行时显示常驻提示通知",
        checked = preferences.accessibilityActiveNotificationEnabled,
        onCheckedChange = { checked ->
            scope.launch {
                preferencesRepository?.setAccessibilityActiveNotificationEnabled(checked)
            }
        },
        icon = Icons.Outlined.WarningAmber,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    )
    Spacer(modifier = Modifier.height(16.dp))

    if (showBankingWarning) {
        BankingWarningBottomSheet(
            onDismiss = { showBankingWarning = false },
            onProceed = {
                showBankingWarning = false
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            },
            onDontShowAgain = {
                scope.launch {
                    preferencesRepository?.setBankingWarningDismissed(true)
                }
            }
        )
    }

    PreferenceCategory(title = "自定义调校")

    val tuningChevronRotation by animateFloatAsState(
        targetValue = if (tuningExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f), label = "tuningChevronRotation"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { tuningExpanded = !tuningExpanded }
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
                    Icons.Outlined.Tune, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "参数详情",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (tuningExpanded) "拖动滑块后点按「应用」保存"
                    else "点按展开自定义调校",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = if (tuningExpanded) "收起" else "展开",
                modifier = Modifier.rotate(tuningChevronRotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    AnimatedVisibility(
        visible = tuningExpanded,
        enter = expandVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)),
        exit = shrinkVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f))
    ) {
        Column {
            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("检测间隔", Icons.Outlined.Timer)
                    Spacer(modifier = Modifier.height(8.dp))
                    SliderItem("悬浮窗显示中", "悬浮窗可见时的检测频率",
                        a11yActive / 1000f, 30f..600f, "s", Icons.Outlined.Visibility,
                        onChange = { a11yActive = (it * 1000).toLong(); autoSwitch() })
                    SliderItem("悬浮窗已隐藏", "悬浮窗隐藏时的检测频率",
                        a11yInactive / 1000f, 1f..10f, "s", Icons.Outlined.VisibilityOff, 9,
                        onChange = { a11yInactive = (it * 1000).toLong(); autoSwitch() })
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("省电", Icons.Outlined.BatteryChargingFull)
                    Spacer(modifier = Modifier.height(8.dp))
                    SliderItem("熄屏", "熄屏时的检测频率",
                        screenOff / 60000f, 1f..30f, "min", Icons.Outlined.ScreenLockPortrait, 29,
                        onChange = { screenOff = (it * 60000).toLong(); autoSwitch() })
                    SliderItem("省电模式", "省电模式下的检测频率",
                        powerSave / 60000f, 1f..30f, "min", Icons.Outlined.BatteryStd, 29,
                        onChange = { powerSave = (it * 60000).toLong(); autoSwitch() })
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("数据刷新", Icons.Outlined.Storage)
                    Spacer(modifier = Modifier.height(8.dp))
                    SliderItem("使用情况", "从系统刷新应用使用情况",
                        usageCache / 60000f, 0.17f..60f, "min", Icons.Outlined.Refresh,
                        onChange = { usageCache = (it * 60000).toLong(); autoSwitch() })
                    SliderItem("应用列表", "刷新已安装应用列表",
                        launcherCache / 60000f, 5f..240f, "min", Icons.Outlined.Apps,
                        onChange = { launcherCache = (it * 60000).toLong(); autoSwitch() })
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("存储", Icons.Outlined.Save)
                    Spacer(modifier = Modifier.height(8.dp))
                    SliderItem("保存数据", "把使用数据写入存储",
                        dbWrite / 60000f, 1f..30f, "min", Icons.Outlined.Storage, 29,
                        onChange = { dbWrite = (it * 60000).toLong(); autoSwitch() })
                    SliderItem("保存数据（临近限额）", "接近每日限额时更频繁地保存",
                        dbWriteNear / 60000f, 0.5f..10f, "min", Icons.Outlined.TimerOff,
                        onChange = { dbWriteNear = (it * 60000).toLong(); autoSwitch() })
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(4.dp))

    val delayBottomCorner by animateDpAsState(
        targetValue = if (delayExpanded) 8.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f), label = "delayBottomCorner"
    )
    val delayChevronRotation by animateFloatAsState(
        targetValue = if (delayExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f), label = "delayChevronRotation"
    )
    Card(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = delayBottomCorner, bottomEnd = delayBottomCorner)).clickable { delayExpanded = !delayExpanded },
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = delayBottomCorner, bottomEnd = delayBottomCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("扫描时机", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text("逐个场景微调监测频率",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2)
            }
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = if (delayExpanded) "收起" else "展开",
                modifier = Modifier.rotate(delayChevronRotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    AnimatedVisibility(
        visible = delayExpanded,
        enter = expandVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)),
        exit = shrinkVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f))
    ) {
        Column {
            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("省电与悬浮窗", Icons.Outlined.BatteryChargingFull)
                    Spacer(modifier = Modifier.height(8.dp))
                    DelaySliderItem(label = "省电模式", description = "电量偏低时降低检测频率", icon = Icons.Outlined.BatteryChargingFull, value = delayPowerSave, onValueChange = { v -> delayPowerSave = v; autoSwitch() }, onReset = { delayPowerSave = 5000L; autoSwitch() }, range = 500f..15000f)
                    DelaySliderItem(label = "悬浮窗显示中", description = "悬浮窗显示时的检测频率", icon = Icons.Outlined.Visibility, value = delayOverlayShowing, onValueChange = { v -> delayOverlayShowing = v; autoSwitch() }, onReset = { delayOverlayShowing = 8000L; autoSwitch() }, range = 500f..15000f)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("目标屏蔽", Icons.Outlined.Flag)
                    Spacer(modifier = Modifier.height(8.dp))
                    DelaySliderItem(label = "临近（<1 分）", description = "时间快到了，检测更频繁", icon = Icons.Outlined.Flag, value = delayGoalNear, onValueChange = { v -> delayGoalNear = v; autoSwitch() }, onReset = { delayGoalNear = 600L; autoSwitch() }, range = 100f..10000f)
                    DelaySliderItem(label = "中段（<5 分）", description = "还剩几分钟，适度检测", icon = Icons.Outlined.Flag, value = delayGoalMid, onValueChange = { v -> delayGoalMid = v; autoSwitch() }, onReset = { delayGoalMid = 1200L; autoSwitch() }, range = 100f..10000f)
                    DelaySliderItem(label = "充裕（>5 分）", description = "时间还多，检测可以放缓", icon = Icons.Outlined.Flag, value = delayGoalFar, onValueChange = { v -> delayGoalFar = v; autoSwitch() }, onReset = { delayGoalFar = 1800L; autoSwitch() }, range = 100f..10000f)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("普通屏蔽", Icons.Outlined.Security)
                    Spacer(modifier = Modifier.height(8.dp))
                    DelaySliderItem(label = "临近（<1 分）", description = "快用完了，检测要盯紧", icon = Icons.Outlined.Security, value = delayShieldNear, onValueChange = { v -> delayShieldNear = v; autoSwitch() }, onReset = { delayShieldNear = 600L; autoSwitch() }, range = 100f..10000f)
                    DelaySliderItem(label = "中段（>1 分）", description = "还在使用，按常规频率检测", icon = Icons.Outlined.Security, value = delayShieldMid, onValueChange = { v -> delayShieldMid = v; autoSwitch() }, onReset = { delayShieldMid = 1500L; autoSwitch() }, range = 100f..10000f)
                    DelaySliderItem(label = "充裕（>10 分）", description = "时长还长，不必急着检测", icon = Icons.Outlined.Security, value = delayShieldFar, onValueChange = { v -> delayShieldFar = v; autoSwitch() }, onReset = { delayShieldFar = 3000L; autoSwitch() }, range = 100f..15000f)
                    DelaySliderItem(label = "很远（>1 小时）", description = "还剩好几小时，几乎不用检测", icon = Icons.Outlined.Security, value = delayShieldVeryFar, onValueChange = { v -> delayShieldVeryFar = v; autoSwitch() }, onReset = { delayShieldVeryFar = 5000L; autoSwitch() }, range = 100f..15000f)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    GroupHeader("默认", Icons.Outlined.TouchApp)
                    Spacer(modifier = Modifier.height(8.dp))
                    DelaySliderItem(label = "默认间隔", description = "其他条件都不适用时使用", icon = Icons.Outlined.TouchApp, value = delayDefault, onValueChange = { v -> delayDefault = v; autoSwitch() }, onReset = { delayDefault = 1200L; autoSwitch() }, range = 100f..10000f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                delayPowerSave = 5000L; delayOverlayShowing = 8000L
                                delayGoalNear = 600L; delayGoalMid = 1200L; delayGoalFar = 1800L
                                delayShieldNear = 600L; delayShieldMid = 1500L; delayShieldFar = 3000L; delayShieldVeryFar = 5000L
                                delayDefault = 1200L
                                onResetPerfMonDelays?.invoke()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("全部重置", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DelaySliderItem(
    label: String,
    description: String,
    icon: ImageVector,
    value: Long,
    onValueChange: (Long) -> Unit,
    onReset: () -> Unit,
    range: ClosedFloatingPointRange<Float> = 100f..5000f
) {
    val scope = rememberCoroutineScope()
    var localValue by remember { mutableFloatStateOf(value.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    val animatable = remember { Animatable(value.toFloat()) }

    LaunchedEffect(value) {
        if (!isDragging) {
            try {
                animatable.animateTo(value.toFloat(), spring(0.8f, 400f))
            } catch (_: Exception) { }
        }
    }

    val displayValue = if (isDragging) localValue else animatable.value

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = label, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.size(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "重置",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Text(text = description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = fmtDur(displayValue.toLong()), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(32.dp))
            Slider(
                value = displayValue.coerceIn(range),
                onValueChange = {
                    isDragging = true
                    localValue = (Math.round(it / 10.0) * 10).toFloat()
                },
                onValueChangeFinished = {
                    scope.launch {
                        animatable.snapTo(localValue)
                        isDragging = false
                        onValueChange(localValue.toLong())
                    }
                },
                valueRange = range,
                modifier = Modifier.weight(1f).height(24.dp)
            )
        }
    }
}

@Composable
private fun GroupHeader(text: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatteryWarningBottomSheet(
    level: PerformanceLevel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val iconScale = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 300f)
            )
        }
        launch {
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 200f)
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer(
                        scaleX = iconScale.value,
                        scaleY = iconScale.value,
                        alpha = iconScale.value
                    ),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = level.labelRes,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer(alpha = contentAlpha.value)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "该预设会降低后台检测频率以省电。" +
                        "建议开启无障碍服务，" +
                        "无需轮询即可即时检测应用启动。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer(alpha = contentAlpha.value)
            )

            Spacer(modifier = Modifier.height(24.dp))

            ZenithGroupedButton(size = ZenithButtonSize.Large) {
                ZenithButtonWeighted(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    text = "取消",
                    type = ZenithButtonType.Outlined,
                    isLast = false,
                    size = ZenithButtonSize.ExtraLarge
                )
                ZenithButtonWeighted(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onConfirm()
                        }
                    },
                    text = "仍然使用",
                    type = ZenithButtonType.Filled,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    isFirst = false,
                    size = ZenithButtonSize.ExtraLarge
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun fmtDur(ms: Long): String = when {
    ms >= 3600000 -> {
        val h = ms / 3600000
        val m = (ms % 3600000) / 60000
        if (m > 0) "${h} 小时 ${m} 分" else "${h} 小时"
    }
    ms >= 60000 -> {
        val m = ms / 60000
        val s = (ms % 60000) / 1000
        if (s > 0) "${m} 分 ${s} 秒" else "${m} 分"
    }
    ms >= 1000 -> "${ms / 1000} 秒"
    else -> "${ms} 毫秒"
}

@Composable
private fun SliderItem(
    label: String,
    desc: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    icon: ImageVector,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    val animatable = remember { Animatable(value) }

    LaunchedEffect(value) {
        if (!isDragging) {
            try {
                animatable.animateTo(value, spring(0.8f, 400f))
            } catch (_: Exception) { }
        }
    }

    val displayValue = if (isDragging) dragValue else animatable.value

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = desc, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = fmtVal(displayValue, unit), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(32.dp))
            Slider(
                value = displayValue.coerceIn(range),
                onValueChange = {
                    isDragging = true
                    dragValue = it
                },
                onValueChangeFinished = {
                    scope.launch {
                        animatable.snapTo(dragValue)
                        isDragging = false
                        onChange(dragValue)
                    }
                },
                valueRange = range,
                steps = steps,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun fmtVal(value: Float, unit: String): String = when {
    unit == "min" && value >= 60 -> "${(value / 60).toInt()} 小时"
    unit == "min" && value >= 1 -> "${value.toInt()} 分"
    unit == "min" && value < 1 -> "${(value * 60).toInt()} 秒"
    unit == "s" && value >= 60 -> {
        val m = (value / 60).toInt()
        val s = (value % 60).toInt()
        if (s > 0) "${m} 分 ${s} 秒" else "${m} 分"
    }
    else -> "${value.toInt()} 秒"
}

private fun activeConfigSummary(cfg: PerformanceConfig): String {
    val parts = mutableListOf<String>()
    parts.add("显示中：${fmtDur(cfg.a11yActiveDelay)}")
    parts.add("已隐藏：${fmtDur(cfg.a11yInactiveDelay)}")
    parts.add("保存：${fmtDur(cfg.shieldDbWriteMs)}")
    return parts.joinToString(" · ")
}

private enum class TuningGroupPosition {
    Top, Middle, Bottom, Single
}

@Composable
private fun TuningPermissionItemRow(
    title: String,
    description: String,
    isGranted: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    position: TuningGroupPosition = TuningGroupPosition.Middle,
    onInfoClick: (() -> Unit)? = null
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isGranted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "bgColor"
    )

    val shape = when (position) {
        TuningGroupPosition.Top -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        TuningGroupPosition.Middle -> RoundedCornerShape(8.dp)
        TuningGroupPosition.Bottom -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        TuningGroupPosition.Single -> RoundedCornerShape(24.dp)
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = backgroundColor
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
                    .background(
                        if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isGranted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isGranted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            if (isGranted) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    "已授权",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onInfoClick != null) {
                        IconButton(
                            onClick = onInfoClick,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = "说明",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "授权",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
