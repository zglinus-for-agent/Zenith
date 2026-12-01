package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.R

@Composable
fun AboutSettings(
    developerModeEnabled: Boolean,
    onDeveloperModeChange: (Boolean) -> Unit,
    checkUpdateOnStart: Boolean,
    onCheckUpdateOnStartChange: (Boolean) -> Unit,
    isCheckingForUpdate: Boolean,
    onCheckForUpdate: () -> Unit,
    onViewChangelog: () -> Unit,
    onViewMajorChangelog: () -> Unit,
    onExportDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val versionName = BuildConfig.VERSION_NAME

    Column {
        PreferenceCategory(title = "关于")

        AppInfoCard(
            versionName = versionName,
            developerModeEnabled = developerModeEnabled,
            onDeveloperModeChange = onDeveloperModeChange,
            onViewMajorChangelog = onViewMajorChangelog,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        if (BuildConfig.SHOW_UPDATES) {
            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = if (isCheckingForUpdate) "正在检查更新…" else "检查更新",
                icon = Icons.Outlined.Update,
                shape = RoundedCornerShape(8.dp),
                onClick = onCheckForUpdate
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = "启动时检查更新",
                description = "应用启动时自动检查更新",
                checked = checkUpdateOnStart,
                onCheckedChange = onCheckUpdateOnStartChange,
                icon = Icons.Outlined.SystemUpdate,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = "查看更新日志",
                icon = Icons.Outlined.History,
                shape = RoundedCornerShape(8.dp),
                onClick = onViewChangelog
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        DeveloperCard(
            name = "1372Slash",
            onGithubClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/1372Slash"))
                context.startActivity(intent)
            },
            onWebsiteClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://1372slash.vercel.app"))
                context.startActivity(intent)
            },
            onWhatsAppClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://whatsapp.com/channel/0029VbAKkhlAojYyegxvV83V"))
                context.startActivity(intent)
            },
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = "报告问题",
            icon = Icons.Outlined.BugReport,
            shape = RoundedCornerShape(8.dp),
            onClick = onExportDiagnostics
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = "查看代码仓库",
            icon = Icons.Outlined.Code,
            shape = RoundedCornerShape(8.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/1372Slash/Zenith"))
                context.startActivity(intent)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        ForkRepoCard(
            title = "简体中文分支仓库",
            subtitle = FORK_TRANSLATOR,
            uri = FORK_REPO_URL,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = "GNU 通用公共许可证 v3.0",
            icon = Icons.Outlined.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/1372Slash/Zenith/blob/master/LICENSE"))
                context.startActivity(intent)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppInfoCard(
    versionName: String,
    developerModeEnabled: Boolean,
    onDeveloperModeChange: (Boolean) -> Unit,
    onViewMajorChangelog: () -> Unit,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var clickCount by remember { mutableIntStateOf(0) }
    
    val logoShape = remember {
        GenericShape { size, _ ->
            val materialPath = MaterialShapes.Sunny.toPath()
            val composePath = materialPath.asComposePath()
            val matrix = Matrix()
            matrix.scale(size.width, size.height)
            composePath.transform(matrix)
            addPath(composePath)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable {
                clickCount++
                if (!developerModeEnabled) {
                    if (clickCount >= 3) {
                        onDeveloperModeChange(true)
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        Toast.makeText(context, "已开启开发者模式！", Toast.LENGTH_SHORT).show()
                        clickCount = 0
                    } else {
                        val remaining = 3 - clickCount
                        Toast.makeText(context, "再点按 $remaining 次开启开发者模式", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = logoShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Zenith",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = if (BuildConfig.SHOW_UPDATES) {
                            Modifier.clickable { onViewMajorChangelog() }
                        } else {
                            Modifier
                        }
                    ) {
                        Text(
                            text = "Gleam",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "v$versionName",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeveloperCard(
    name: String,
    onGithubClick: () -> Unit,
    onWebsiteClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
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
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = "由 $name 开发",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickLinkButton(
                    icon = Icons.Outlined.Code,
                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    onClick = onGithubClick
                )
                QuickLinkButton(
                    icon = Icons.Outlined.Language,
                    shape = RoundedCornerShape(6.dp),
                    onClick = onWebsiteClick
                )
                QuickLinkButton(
                    icon = Icons.Outlined.Chat,
                    shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp, topStart = 6.dp, bottomStart = 6.dp),
                    onClick = onWhatsAppClick
                )
            }
        }
    }
}

@Composable
private fun QuickLinkButton(
    icon: ImageVector,
    shape: Shape,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "quickLinkScale"
    )

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 本分支（简体中文构建）的源码仓库地址。 */
private const val FORK_REPO_URL = "https://github.com/zglinus-for-agent/Zenith"

/** 卡片副标题：这一版简体中文的译者署名。 */
private const val FORK_TRANSLATOR = "简体中文本地化：ZGLinus"

/**
 * 本分支仓库入口：图标是自绘的「分叉」图形（一条主干分出两条支线、三个节点），
 * 不走图标库，避免和上游的 Code 图标混用。
 */
@Composable
private fun ForkRepoCard(
    title: String,
    subtitle: String,
    uri: String,
    shape: Shape
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "forkCardScale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(uri)
                        )
                    )
                }
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ForkGlyph(
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * git-branch 形状：左侧竖直主干，上下各一个节点；主干中点沿竖直方向分出，
 * 平滑弯向右侧节点（右侧节点略低于上方节点），曲线与直线在分叉点切向连续。
 */
@Composable
private fun ForkGlyph(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = w * 0.115f
        val stroke = w * 0.105f
        val cap = androidx.compose.ui.graphics.StrokeCap.Round

        // 24 格坐标系：主干 x=7，上节点 y=6、下节点 y=18；分支节点 (17, 7.2)
        val stemX = w * (7f / 24f)
        val topNodeY = h * (6f / 24f)
        val bottomNodeY = h * (18f / 24f)
        val forkY = h * (12f / 24f)
        val branchNodeX = w * (17f / 24f)
        val branchNodeY = h * (7.2f / 24f)

        // 主干：一条直线
        drawLine(
            color = tint,
            start = Offset(stemX, topNodeY),
            end = Offset(stemX, bottomNodeY),
            strokeWidth = stroke,
            cap = cap
        )

        // 分支：离开分叉点时切线竖直（与主干同向），末端竖直进入右节点
        val branch = Path().apply {
            moveTo(stemX, forkY)
            cubicTo(
                stemX, h * (9.2f / 24f),
                branchNodeX, h * (9.4f / 24f),
                branchNodeX, h * (10.2f / 24f)
            )
        }
        drawPath(branch, color = tint, style = Stroke(width = stroke, cap = cap))

        // 三个节点
        drawCircle(color = tint, radius = r, center = Offset(stemX, topNodeY))
        drawCircle(color = tint, radius = r, center = Offset(stemX, bottomNodeY))
        drawCircle(color = tint, radius = r, center = Offset(branchNodeX, branchNodeY))
    }
}
