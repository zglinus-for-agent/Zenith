package com.etrisad.zenith.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.PreferenceCategory

@Composable
fun PrivacySettings(
    preferences: UserPreferences,
    onAppExclusionsChange: (Set<String>, Set<String>) -> Unit,
    onAccessibilityLimitedModeChange: (Boolean) -> Unit,
    onNotificationInterceptionEnabledChange: (Boolean) -> Unit,
    onNotificationExcludedPackagesChange: (Set<String>) -> Unit,
    onStoreInterceptedNotificationContentChange: (Boolean) -> Unit,
    onManageRecordedWebsites: () -> Unit = {}
) {
    var showAppExclusionsSheet by remember { mutableStateOf(false) }
    var showNotifExcludedSheet by remember { mutableStateOf(false) }
    var showPrivacyInfoSheet by remember { mutableStateOf(false) }
    val exclusionSummary = appExclusionSummary(
        preferences.privatePackages,
        preferences.excludedFromTrackingPackages
    )

    Column {
        PreferenceCategory(title = "隐私与数据")

        SettingsActionItem(
            title = "隐私与隐藏应用",
            summary = exclusionSummary,
            onClick = { showAppExclusionsSheet = true },
            icon = Icons.Outlined.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = "已记录网站",
            summary = "查看并删除 Zenith 追踪到的网站",
            onClick = onManageRecordedWebsites,
            icon = Icons.Outlined.Language,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = "隐私与数据保证",
            summary = "Zenith 如何处理权限、存储和备份",
            onClick = { showPrivacyInfoSheet = true },
            icon = Icons.Outlined.Info,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "无障碍模式")

        SettingsToggle(
            title = "受限无障碍模式",
            description = "无障碍仅用于检测应用切换和启动（供正念提示和屏蔽使用）。不读取屏幕内容、节点树、文本变化和网页网址。",
            checked = preferences.accessibilityLimitedMode,
            onCheckedChange = onAccessibilityLimitedModeChange,
            icon = Icons.Outlined.AccessibilityNew,
            shape = RoundedCornerShape(24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "通知隐私")

        SettingsToggle(
            title = "通知拦截",
            description = "允许 Zenith 在生效的计划或专注时段暂停干扰性通知。",
            checked = preferences.notificationInterceptionEnabled,
            onCheckedChange = onNotificationInterceptionEnabledChange,
            icon = Icons.Outlined.NotificationsActive,
            shape = if (preferences.notificationInterceptionEnabled)
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else RoundedCornerShape(24.dp)
        )

        if (preferences.notificationInterceptionEnabled) {
            Spacer(modifier = Modifier.height(4.dp))

            SettingsActionItem(
                title = "排除的通知应用",
                summary = if (preferences.notificationExcludedPackages.isEmpty()) "未排除任何应用"
                          else "${preferences.notificationExcludedPackages.size} 个应用不会被拦截",
                onClick = { showNotifExcludedSheet = true },
                icon = Icons.Outlined.NotificationsOff,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            SettingsToggle(
                title = "保存通知内容",
                description = "保存消息标题和正文，便于专注结束后恢复。关闭后只记录应用包名。",
                checked = preferences.storeInterceptedNotificationContent,
                onCheckedChange = onStoreInterceptedNotificationContentChange,
                icon = Icons.AutoMirrored.Outlined.Notes,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = "本地存储与云备份")

        CardGroup(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        ) {
            BackupInfoRow(
                title = "Android 云备份",
                description = "若开启 Android 备份，它只能恢复偏好和轻量状态（如连续天数、计时器）。使用记录和通知日志一律不含。"
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        CardGroup(
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        ) {
            BackupInfoRow(
                title = "本地备份",
                description = "数据管理中的自动备份和手动备份会复制完整数据库，含使用记录。请妥善保管这些文件。"
            )
        }
    }

    if (showAppExclusionsSheet) {
        AppExclusionsBottomSheet(
            initialPrivateApps = preferences.privatePackages,
            initialUsageOnlyApps = preferences.excludedFromTrackingPackages,
            onDismiss = { showAppExclusionsSheet = false },
            onSave = { privateApps, usageOnlyApps ->
                onAppExclusionsChange(privateApps, usageOnlyApps)
                showAppExclusionsSheet = false
            }
        )
    }

    if (showNotifExcludedSheet) {
        NotificationExcludedAppsBottomSheet(
            initialExcluded = preferences.notificationExcludedPackages,
            onDismiss = { showNotifExcludedSheet = false },
            onSave = { pkgs ->
                onNotificationExcludedPackagesChange(pkgs)
                showNotifExcludedSheet = false
            }
        )
    }

    if (showPrivacyInfoSheet) {
        PrivacyInfoBottomSheet(
            onDismiss = { showPrivacyInfoSheet = false }
        )
    }
}

@Composable
private fun BackupInfoRow(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
