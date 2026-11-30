package com.etrisad.zenith.ui.screens.settings

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.etrisad.zenith.admin.TamperPin
import com.etrisad.zenith.admin.ZenithDeviceAdminReceiver
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import kotlinx.coroutines.launch

private enum class TamperPinMode { SETUP, VERIFY }

private enum class TamperAction { ENABLE, DISABLE, CHANGE_PIN }
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TamperProtectionSettings(
    preferences: UserPreferences,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dpm = remember { context.getSystemService(DevicePolicyManager::class.java) }
    val adminComponent = remember { ZenithDeviceAdminReceiver.componentName(context) }
    var adminActive by remember { mutableStateOf(false) }
    var hasPin by remember { mutableStateOf(false) }
    var pinSheetMode by remember { mutableStateOf<TamperPinMode?>(null) }
    var pendingAction by remember { mutableStateOf<TamperAction?>(null) }

    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        adminActive = dpm.isAdminActive(adminComponent)
        if (adminActive) {
            coroutineScope.launch { preferencesRepository.setTamperProtectionEnabled(true) }
        }
    }

    fun requestAdminActivation() {
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Zenith 需要设备管理器权限，这样没有你的 PIN 就无法卸载或强行停止它。"
            )
        }
        adminLauncher.launch(intent)
    }

    fun refreshAdminState() {
        adminActive = dpm.isAdminActive(adminComponent)
    }
    fun openSystemAppSettings() {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(context, "无法打开 Android 设置", Toast.LENGTH_SHORT).show()
            }
    }

    LaunchedEffect(Unit) {
        adminActive = dpm.isAdminActive(adminComponent)
        hasPin = preferencesRepository.hasTamperPin()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshAdminState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val protectionActive = preferences.tamperProtectionEnabled && adminActive
    val adminRevoked = preferences.tamperProtectionEnabled && !adminActive

    fun onEnableClick() {
        if (!hasPin) {
            pendingAction = TamperAction.ENABLE
            pinSheetMode = TamperPinMode.SETUP
        } else {
            requestAdminActivation()
        }
    }

    fun onTurnOffClick() {
        if (preferences.tamperLockToLockdown && preferences.isInLockdown()) {
            Toast.makeText(
                context,
                "只能在锁定模式时段之外关闭保护",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            pendingAction = TamperAction.DISABLE
            pinSheetMode = TamperPinMode.VERIFY
        }
    }

    fun onChangePinClick() {
        if (protectionActive) {
            pendingAction = TamperAction.CHANGE_PIN
            pinSheetMode = TamperPinMode.VERIFY
        } else {
            pendingAction = null
            pinSheetMode = TamperPinMode.SETUP
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TamperStatusCard(
                active = protectionActive,
                revoked = adminRevoked
            )

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "工作原理",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "和锁定模式不同，这项保护在 Android 层面生效：卸载 Zenith 前，" +
                            "Android 会要求你先停用它的设备管理器权限，权限一旦被移除，" +
                            "Zenith 会在这里提醒你。关闭保护需要" +
                            "输入 PIN。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Zenith 无法阻止恢复出厂设置，也无法阻止在 Android " +
                            "设置里做的改动，只能在事后提醒你。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "出了问题怎么办",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "忘了 PIN 或界面卡住？在 Android 设置里打开 Zenith，" +
                            "关掉那里的设备管理器权限。Zenith 会察觉，" +
                            "然后你就能关闭保护并重设 PIN。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = preferences.tamperProtectionEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    SettingsToggle(
                        title = "仅限锁定模式之外",
                        description = "可选。开启后，只能在锁定模式时段之外关闭保护",
                        checked = preferences.tamperLockToLockdown,
                        onCheckedChange = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setTamperLockToLockdown(enabled)
                            }
                        },
                        icon = Icons.Outlined.Lock
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            when {
                adminRevoked -> Column(modifier = Modifier.fillMaxWidth()) {
                    ZenithButton(
                        onClick = { requestAdminActivation() },
                        text = "重新启用设备管理器",
                        icon = Icons.Outlined.AdminPanelSettings,
                        type = ZenithButtonType.Filled,
                        size = ZenithButtonSize.Large,
                        fillMaxWidth = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    ZenithButton(
                        onClick = {
                            coroutineScope.launch {
                                preferencesRepository.setTamperProtectionEnabled(false)
                            }
                            Toast.makeText(context, "保护已关闭", Toast.LENGTH_SHORT).show()
                        },
                        text = "关闭保护",
                        type = ZenithButtonType.Text,
                        size = ZenithButtonSize.Large,
                        contentColor = MaterialTheme.colorScheme.error,
                        fillMaxWidth = true
                    )
                }

                !protectionActive -> ZenithButton(
                    onClick = { onEnableClick() },
                    text = "开启防篡改",
                    icon = Icons.Outlined.AdminPanelSettings,
                    type = ZenithButtonType.Filled,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true
                )

                else -> ZenithButton(
                    onClick = { onTurnOffClick() },
                    text = "关闭保护",
                    icon = Icons.Outlined.Lock,
                    type = ZenithButtonType.Filled,
                    size = ZenithButtonSize.Large,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    fillMaxWidth = true
                )
            }

            if (hasPin) {
                Spacer(modifier = Modifier.height(12.dp))
                ZenithButton(
                    onClick = { onChangePinClick() },
                    text = "修改 PIN",
                    type = ZenithButtonType.Text,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            ZenithButton(
                onClick = { openSystemAppSettings() },
                text = "在 Android 设置中打开 Zenith",
                type = ZenithButtonType.Text,
                size = ZenithButtonSize.Large,
                fillMaxWidth = true
            )
        }
    }

    pinSheetMode?.let { mode ->
        TamperPinSheet(
            mode = mode,
            onDismiss = {
                pinSheetMode = null
                pendingAction = null
            },
            onSubmit = { pin ->
                when (mode) {
                    TamperPinMode.SETUP -> {
                        preferencesRepository.setTamperPin(pin)
                        hasPin = true
                        val action = pendingAction
                        pinSheetMode = null
                        pendingAction = null
                        if (action == TamperAction.ENABLE) requestAdminActivation()
                        null
                    }

                    TamperPinMode.VERIFY -> {
                        if (!preferencesRepository.verifyTamperPin(pin)) {
                            "PIN 错误"
                        } else when (pendingAction) {
                            TamperAction.DISABLE -> {
                                if (adminActive) dpm.removeActiveAdmin(adminComponent)
                                refreshAdminState()
                                preferencesRepository.setTamperProtectionEnabled(false)
                                pinSheetMode = null
                                pendingAction = null
                                null
                            }

                            TamperAction.CHANGE_PIN -> {
                                pendingAction = null
                                pinSheetMode = TamperPinMode.SETUP
                                null
                            }

                            else -> {
                                pinSheetMode = null
                                pendingAction = null
                                null
                            }
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun TamperStatusCard(active: Boolean, revoked: Boolean) {
    val targetColor = when {
        active -> MaterialTheme.colorScheme.primary
        revoked -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusColor by animateColorAsState(targetValue = targetColor, label = "statusColor")
    val chipColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        revoked -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val title = when {
        active -> "保护已开启"
        revoked -> "设备管理器权限已被移除"
        else -> "保护已关闭"
    }
    val description = when {
        active -> "卸载 Zenith 前，Android 会要求你先停用它。"

        revoked -> "Zenith 在应用外被停用。重新启用即可恢复保护。"

        else -> "和其他应用一样，Zenith 随时可以卸载。"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(chipColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (active || revoked) Icons.Outlined.AdminPanelSettings else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TamperPinSheet(
    mode: TamperPinMode,
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> String?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(mode) {
        pin = ""
        confirm = ""
        error = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (mode == TamperPinMode.SETUP) "设置保护 PIN" else "输入 PIN",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (mode == TamperPinMode.SETUP) {
                    "关闭保护时需要这个 PIN。"
                } else {
                    "输入 PIN 以继续。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter { it.isDigit() }.take(8)
                    error = null
                },
                label = { Text("PIN") },
                placeholder = { Text("4-8 位数字") },
                singleLine = true,
                isError = error != null,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (mode == TamperPinMode.SETUP) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { value ->
                        confirm = value.filter { it.isDigit() }.take(8)
                        error = null
                    },
                    label = { Text("确认 PIN") },
                    singleLine = true,
                    isError = error != null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            error?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        busy = true
                        val localError = when {
                            !TamperPin.isValid(pin) -> "PIN 须为 4-8 位数字"
                            mode == TamperPinMode.SETUP && pin != confirm -> "两次 PIN 不一致"
                            else -> null
                        }
                        val submitError = localError ?: onSubmit(pin)
                        if (submitError != null) error = submitError
                        busy = false
                    }
                },
                text = if (mode == TamperPinMode.SETUP) "保存 PIN" else "确认",
                type = ZenithButtonType.Filled,
                size = ZenithButtonSize.Large,
                fillMaxWidth = true,
                enabled = !busy,
                isLoading = busy
            )
        }
    }
}
