package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.CardGroup
import kotlinx.coroutines.launch

private data class PrivacySection(
    val title: String,
    val icon: ImageVector,
    val summary: String,
    val details: List<String>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyInfoBottomSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    val sections = remember {
        listOf(
            PrivacySection(
                title = "无障碍服务",
                icon = Icons.Outlined.AccessibilityNew,
                summary = "实时检测应用启动。标准模式读取窗口标题和当前浏览器网址；受限模式只请求应用切换事件。",
                details = listOf(
                    "为什么需要：即时检测应用启动，好让 Zenith 及时弹出正念提示和屏蔽。",
                    "标准模式读取窗口标题和当前浏览器网址，用于网站监控。它绝不保存你的输入内容或屏幕内容。",
                    "受限模式只请求应用切换事件，不请求内容变化、文本变化、交互式窗口树和按键过滤。浏览器网址追踪和返回键快捷浮层会失效；正念提示和应用屏蔽照常工作。",
                    "不记录按键：两种模式下，Zenith 都不会监听或记录你的按键。",
                    "撤销权限后，应用启动的即时检测、浏览器追踪和返回键快捷键都会失效。若仍有使用情况访问权限，Zenith 会改用轮询，屏蔽可能稍有延迟。",
                    "受限模式会减少 Android 发给 Zenith 的数据。无障碍权限本身仍然保留，直到你在 Android 设置中撤销。"
                )
            ),
            PrivacySection(
                title = "通知拦截",
                icon = Icons.Outlined.NotificationsActive,
                summary = "可选。在专注时段或计划期间暂停干扰性通知，之后可恢复。",
                details = listOf(
                    "为什么需要：在生效的计划或番茄钟期间暂停干扰性通知，之后可选择恢复。",
                    "在隐私设置中关闭通知拦截后，即使 Android 的通知使用权仍然开启，Zenith 也会忽略通知。",
                    "关闭后，通知暂停和专注结束后的恢复都会停止。正念提示和应用屏蔽不受影响。",
                    "内容控制：关闭「保存通知内容」后，标题和正文一律不保存；关闭时还会清除本地已存的标题和正文。",
                    "隐私应用和排除的通知应用不会被检查内容、静音或保存。把应用加入任一列表，都会删除其已拦截的通知记录。",
                    "通知数据存放在 Zenith 的本地数据库。数据未加密存储，但 Android 应用沙箱可阻止其他应用读取，Zenith 也绝不上传。",
                    "关闭拦截不会撤销 Android 的通知使用权。想彻底移除系统权限，请到 Android 设置中撤销。"
                )
            ),
            PrivacySection(
                title = "本地存储与云备份",
                icon = Icons.Outlined.Storage,
                summary = "使用记录和通知日志留在本机。Android 云备份已被禁用；你创建的本地备份会包含完整数据库。",
                details = listOf(
                    "本地数据库：使用记录和通知日志只存在于本机的 Zenith 本地数据库。",
                    "Android 云备份：系统备份规则只允许两个本地偏好文件，因此 zenith_database 绝不会进入 Android 自动备份或换机传输。",
                    "Android 可能备份的内容：Zenith 偏好（主题、目标、隐私与隐藏应用）以及轻量状态，如连续天数、计时器和上次的每日总计。使用记录和通知日志不在其中。",
                    "本地备份：数据管理中的手动备份和自动备份会写入一个 ZIP，内含完整本地数据库（含使用记录）和设置偏好文件。请把这些文件放在私密位置，或关闭本地自动备份。",
                    "隐私应用：把应用标记为隐私后，会删除 Zenith 中已存的使用记录、拦截的通知和屏蔽配置。",
                    "隐藏排除项会把应用从屏幕时间总计、记录和连续天数中剔除，但不删除数据，也不停止监控。",
                    "数据控制：你可以随时在数据管理设置中清除记录或重置数据库日志。"
                )
            ),
            PrivacySection(
                title = "隐私与隐藏 vs 绕过限制",
                icon = Icons.Outlined.Security,
                summary = "隐私与隐藏决定 Zenith 看到什么、统计什么；绕过限制只跳过屏蔽。",
                details = listOf(
                    "隐私：完全忽略，已存数据会被清除。",
                    "隐藏：仍在监控，但不计入使用总计、记录和连续天数。",
                    "绕过限制：仍会统计，但跳过计划、屏蔽和目标。",
                    "屏蔽方式会反转这份名单：白名单放行你允许的应用，黑名单只屏蔽你选中的应用。",
                    "一句话：隐私与隐藏应用管隐私和统计；屏蔽方式与绕过限制管拦截。"
                )
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))

                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "隐私与数据保证",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "一切数据都留在你的设备上。以下是 Zenith 能访问的内容，以及数据存放的位置。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        sections.forEachIndexed { index, section ->
                            PrivacySectionCard(
                                section = section,
                                shape = when {
                                    sections.size == 1 -> RoundedCornerShape(24.dp)
                                    index == 0 -> RoundedCornerShape(
                                        topStart = 24.dp,
                                        topEnd = 24.dp,
                                        bottomStart = 8.dp,
                                        bottomEnd = 8.dp
                                    )
                                    index == sections.lastIndex -> RoundedCornerShape(
                                        topStart = 8.dp,
                                        topEnd = 8.dp,
                                        bottomStart = 24.dp,
                                        bottomEnd = 24.dp
                                    )
                                    else -> RoundedCornerShape(8.dp)
                                }
                            )
                            if (index != sections.lastIndex) {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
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
                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = "知道了",
                    size = ZenithButtonSize.ExtraLarge,
                    fillMaxWidth = true
                )
            }
        }
    }
}

@Composable
private fun PrivacySectionCard(
    section: PrivacySection,
    shape: Shape
) {
    var expanded by remember { mutableStateOf(false) }

    CardGroup(
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = section.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            ZenithButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.align(Alignment.Start),
                text = if (expanded) "收起详情" else "展开详情",
                icon = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                type = ZenithButtonType.Text,
                size = ZenithButtonSize.Small
            )

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(durationMillis = 220)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 180))
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    section.details.forEach { detail ->
                        Row(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(14.dp)
                            )
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
