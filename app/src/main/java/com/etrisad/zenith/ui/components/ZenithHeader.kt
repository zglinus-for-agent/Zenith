package com.etrisad.zenith.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class SmoothedHeaderValues(
    val alpha: State<Float>,
    val offset: State<Float>
)

@Composable
private fun rememberSmoothedHeaderValues(state: TopAppBarState): SmoothedHeaderValues {
    val alpha = animateFloatAsState(
        targetValue = (1f - state.collapsedFraction).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "SmoothedHeaderAlpha"
    )
    val offset = animateFloatAsState(
        targetValue = state.heightOffset,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "SmoothedHeaderOffset"
    )
    return SmoothedHeaderValues(alpha, offset)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithHeader(
    currentRoute: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    isNavRailVisible: Boolean = false,
    userName: String = "用户",
    categoryName: String? = null,
    categoryDetailName: String? = null,
    pausePointTypeName: String? = null,
    onBack: () -> Unit,
    navigationIcon: @Composable (() -> Unit)? = null,
    showInfoButton: Boolean = false,
    onInfoClick: () -> Unit = {},
    infoNextToAction: Boolean = false,
    overMedia: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isHome = currentRoute == Screen.Home.route
    val isDeepScreen =
        currentRoute == Screen.UsageStats.route || 
        currentRoute == Screen.Bedtime.route ||
        currentRoute == Screen.GracePeriod.route ||
        currentRoute == Screen.EyeCare.route ||
        currentRoute == Screen.ReelsShield.route ||
        currentRoute == Screen.RedirectShield.route ||
        currentRoute == Screen.AppCategories.route ||
        currentRoute == Screen.Lockdown.route ||
        currentRoute == Screen.TamperProtection.route ||
        currentRoute == Screen.DatabaseDebug.route ||
        currentRoute == Screen.DataRepairment.route ||
        currentRoute == Screen.FontTest.route ||
        currentRoute == Screen.GSFlexCustomizer.route ||
        currentRoute == Screen.SystemUsageDebug.route ||
        currentRoute == Screen.OverlayAppearance.route ||
        currentRoute == Screen.Alarm.route ||
        currentRoute == Screen.Pomodoro.route ||
        currentRoute == Screen.PausePoint.route ||
        currentRoute?.startsWith("pause_point_type") == true ||
        currentRoute?.startsWith("settings_category") == true ||
        currentRoute?.startsWith("app_detail") == true ||
        currentRoute?.startsWith("category_detail") == true ||
        currentRoute == Screen.Profile.route ||
        currentRoute == Screen.Achievements.route ||
        currentRoute == Screen.Level.route ||
        currentRoute == Screen.Recap.route

    val sideSlotWidth = 68.dp

    val smoothed = rememberSmoothedHeaderValues(scrollBehavior.state)
    val smoothedAlpha = smoothed.alpha
    val smoothedOffset = smoothed.offset

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = smoothedAlpha.value }
            .background(
                if (overMedia) {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            Color.Transparent
                        )
                    )
                }
            )
    ) {
        CenterAlignedTopAppBar(
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            navigationIcon = {},
            title = {},
            actions = {},
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            )
        )

        val titleBias by animateFloatAsState(
            targetValue = if (isDeepScreen) -1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "TitleAlignment"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.08f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(1f),
            contentAlignment = BiasAlignment(horizontalBias = titleBias, verticalBias = 0f)
        ) {
            val titleXOffset by animateDpAsState(
                targetValue = if (isDeepScreen) 80.dp else 0.dp,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "TitleOffset"
            )

            val title = when {
                isHome -> "home_header"
                currentRoute == Screen.Focus.route -> "专注"
                currentRoute == Screen.Settings.route -> "设置"
                currentRoute == Screen.UsageStats.route -> "使用情况访问"
                currentRoute == Screen.Bedtime.route -> "睡眠模式"
                currentRoute == Screen.GracePeriod.route -> "宽限期"
                currentRoute == Screen.EyeCare.route -> "护眼"
                currentRoute == Screen.ReelsShield.route -> "短视频屏蔽"
                currentRoute == Screen.RedirectShield.route -> "跳转屏蔽"
                currentRoute == Screen.AppCategories.route -> "应用分类"
                currentRoute == Screen.Lockdown.route -> "锁定模式"
                currentRoute == Screen.TamperProtection.route -> "防篡改"
                currentRoute == Screen.DatabaseDebug.route -> "数据库"
                currentRoute == Screen.DataRepairment.route -> "数据修复"
                currentRoute == Screen.FontTest.route -> "M3 表现力编辑器"
                currentRoute == Screen.GSFlexCustomizer.route -> "GS Flex 设计器"
                currentRoute == Screen.SystemUsageDebug.route -> "系统使用情况抓取"
                currentRoute == Screen.OverlayAppearance.route -> "悬浮窗外观"
                currentRoute == Screen.Alarm.route -> "闹钟"
                currentRoute == Screen.Pomodoro.route -> "番茄钟"
                currentRoute == Screen.PausePoint.route -> "停顿点"
        currentRoute == Screen.Profile.route -> "个人资料"
        currentRoute == Screen.Achievements.route -> "成就"
        currentRoute == Screen.Level.route -> "等级"
                currentRoute == Screen.Recap.route -> "回顾"
                currentRoute?.startsWith("pause_point_type") == true ->
                    pausePointTypeName?.ifEmpty { null } ?: "停顿点"
                currentRoute?.startsWith("settings_category") == true -> {
                    val raw = categoryName ?: ""
                    when (raw.lowercase()) {
                        "developer" -> "开发者"
                        "features" -> "功能"
                        "appearance" -> "外观"
                        "performance" -> "性能"
                        "data management" -> "数据管理"
                        else -> raw.replaceFirstChar { if (it.isLowerCase()) it.uppercase() else it.toString() }
                    }.ifEmpty { "设置" }
                }
                currentRoute?.startsWith("app_detail") == true -> "应用详情"
                currentRoute?.startsWith("category_detail") == true -> "分类详情"
                else -> "Zenith"
            }

            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.92f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.92f))
                },
                label = "HeaderTitleAnimation",
                modifier = Modifier.offset(x = titleXOffset)
            ) { state ->
                if (state == "home_header") {
                    val greeting = remember {
                        listOf(
                            "欢迎回来",
                            "保持专注",
                            "继续加油",
                            "坚持下去",
                            "你能做到"
                        ).random()
                    }
                    var stage by remember { mutableStateOf(0) }
                    LaunchedEffect(Unit) {
                        delay(1700)
                        stage = 1
                        delay(1700)
                        stage = 2
                    }

                    AnimatedContent(
                        targetState = stage,
                        transitionSpec = {
                            (fadeIn() + slideInVertically { it / 2 })
                                .togetherWith(fadeOut() + slideOutVertically { -it / 2 })
                        },
                        label = "HomeAppNameAnimation"
                    ) { currentStage ->
                        Text(
                            text = when (currentStage) {
                                0 -> greeting
                                1 -> userName
                                else -> "Zenith"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = if (currentStage == 2) FontWeight.ExtraBold else FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (isDeepScreen) TextAlign.Start else TextAlign.Center,
                            maxLines = 1
                        )
                        if (currentRoute == Screen.ReelsShield.route) {
                            val coroutineScope = rememberCoroutineScope()
                            val tooltipState = rememberTooltipState(isPersistent = true)
                            ZenithTooltipBox(
                                tooltipText = "测试版",
                                state = tooltipState,
                                arrowPosition = TooltipArrowPosition.TopCenter
                            ) {
                                Surface(
                                    onClick = {
                                        coroutineScope.launch {
                                            if (tooltipState.isVisible) tooltipState.dismiss() else tooltipState.show()
                                        }
                                    },
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "β",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(2f),
            contentAlignment = Alignment.CenterStart
        ) {
            navigationIcon?.invoke()

            AnimatedVisibility(
                visible = isDeepScreen,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                        scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) +
                        slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                       scaleOut(targetScale = 0.92f) +
                       slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(3f),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnimatedVisibility(
                    visible = showInfoButton,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(
                                initialScale = 0.7f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) +
                            slideInHorizontally(
                                initialOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleOut(
                                targetScale = 0.7f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            slideOutHorizontally(
                                targetOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                ) {
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "功能信息",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                }
                actions()
            }
        }
    }
}
