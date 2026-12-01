package com.wei.goanywhere.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wei.goanywhere.BuildConfig
import com.wei.goanywhere.R
import com.wei.goanywhere.core.model.JoystickStyle
import com.wei.goanywhere.core.util.SystemPermissionHelper
import kotlin.math.roundToInt

private data class NumberDialogSpec(
    val title: String,
    val initialValue: String,
    val isInteger: Boolean = false,
    val onConfirm: (Double) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showJoystickDialog by remember { mutableStateOf(false) }
    var numberDialog by remember { mutableStateOf<NumberDialogSpec?>(null) }
    var ignoringBatteryOpt by remember {
        mutableStateOf(SystemPermissionHelper.isIgnoringBatteryOptimizations(context))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        ignoringBatteryOpt = SystemPermissionHelper.isIgnoringBatteryOptimizations(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader(stringResource(R.string.setting_group_move))

            ListItem(
                headlineContent = { Text("显示悬浮摇杆") },
                supportingContent = { Text("开启模拟时自动显示悬浮摇杆，关闭后仍可在通知栏手动呼出") },
                trailingContent = {
                    Switch(
                        checked = settings.showJoystick,
                        onCheckedChange = viewModel::setShowJoystick
                    )
                }
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_joystick_type)) },
                supportingContent = {
                    Text(if (settings.joystickStyle == JoystickStyle.ROCKER) "圆形摇杆" else "方向按键")
                },
                modifier = Modifier.clickable { showJoystickDialog = true }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "悬浮摇杆透明度 (${(settings.joystickAlpha * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = settings.joystickAlpha,
                    onValueChange = viewModel::setJoystickAlpha,
                    valueRange = 0.3f..1.0f
                )
            }
            NumberSettingItem(
                title = stringResource(R.string.setting_walk),
                value = settings.walkSpeed.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "步行速度 (米/秒)",
                        initialValue = settings.walkSpeed.toString(),
                        onConfirm = { if (it > 0) viewModel.setWalkSpeed(it) }
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_run),
                value = settings.runSpeed.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "跑步速度 (米/秒)",
                        initialValue = settings.runSpeed.toString(),
                        onConfirm = { if (it > 0) viewModel.setRunSpeed(it) }
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_bike),
                value = settings.bikeSpeed.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "驾驶速度 (米/秒)",
                        initialValue = settings.bikeSpeed.toString(),
                        onConfirm = { if (it > 0) viewModel.setBikeSpeed(it) }
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_altitude),
                value = settings.altitude.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "海拔高度 (米)",
                        initialValue = settings.altitude.toString(),
                        onConfirm = viewModel::setAltitude
                    )
                }
            )

            HorizontalDivider()
            SectionHeader(stringResource(R.string.setting_group_location_offset))

            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_random_offset)) },
                supportingContent = { Text("在选点、历史记录与启动/传送模拟时生效（椭圆高斯分布）") },
                trailingContent = {
                    Switch(
                        checked = settings.randomOffsetEnabled,
                        onCheckedChange = viewModel::setRandomOffsetEnabled
                    )
                }
            )
            ListItem(
                headlineContent = { Text("运行时动态微漂移") },
                supportingContent = { Text("模拟真实 GPS 静止漂移、海拔/精度/卫星数波动与动态推送节拍") },
                trailingContent = {
                    Switch(
                        checked = settings.liveDriftEnabled,
                        onCheckedChange = viewModel::setLiveDriftEnabled
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_lat_max_offset),
                value = settings.maxLonOffsetMeters.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "经度最大偏移距离 (米)",
                        initialValue = settings.maxLonOffsetMeters.toString(),
                        onConfirm = { if (it >= 0) viewModel.setMaxLonOffsetMeters(it) }
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_lon_max_offset),
                value = settings.maxLatOffsetMeters.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "纬度最大偏移距离 (米)",
                        initialValue = settings.maxLatOffsetMeters.toString(),
                        onConfirm = { if (it >= 0) viewModel.setMaxLatOffsetMeters(it) }
                    )
                }
            )

            HorizontalDivider()
            SectionHeader(stringResource(R.string.setting_group_log))

            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_log_off)) },
                trailingContent = {
                    Switch(
                        checked = settings.logDisabled,
                        onCheckedChange = viewModel::setLogDisabled
                    )
                }
            )
            NumberSettingItem(
                title = stringResource(R.string.setting_history_expiration),
                value = settings.historyExpirationDays.toString(),
                onClick = {
                    numberDialog = NumberDialogSpec(
                        title = "历史记录有效期 (天)",
                        initialValue = settings.historyExpirationDays.toString(),
                        isInteger = true,
                        onConfirm = { if (it >= 1) viewModel.setHistoryExpirationDays(it.toInt()) }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("后台保活（忽略电池优化）") },
                supportingContent = {
                    Text(
                        if (ignoringBatteryOpt) {
                            "已忽略电池优化，锁屏后定位模拟更稳定"
                        } else {
                            "未忽略，点击前往设置，避免锁屏后被系统杀掉后台"
                        }
                    )
                },
                modifier = Modifier.clickable {
                    runCatching {
                        context.startActivity(SystemPermissionHelper.ignoreBatteryOptimizationIntent(context))
                    }.onFailure {
                        runCatching {
                            context.startActivity(SystemPermissionHelper.batteryOptimizationSettingsIntent())
                        }
                    }
                }
            )

            HorizontalDivider()
            SectionHeader(stringResource(R.string.setting_group_about))

            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_version)) },
                supportingContent = { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_author)) },
                supportingContent = { Text(stringResource(R.string.app_author)) }
            )
        }
    }

    if (showJoystickDialog) {
        AlertDialog(
            onDismissRequest = { showJoystickDialog = false },
            title = { Text(stringResource(R.string.setting_joystick_type)) },
            text = {
                Column {
                    JoystickStyleOption(
                        label = "圆形摇杆",
                        selected = settings.joystickStyle == JoystickStyle.ROCKER,
                        onClick = {
                            viewModel.setJoystickStyle(JoystickStyle.ROCKER)
                            showJoystickDialog = false
                        }
                    )
                    JoystickStyleOption(
                        label = "方向按键",
                        selected = settings.joystickStyle == JoystickStyle.BUTTON,
                        onClick = {
                            viewModel.setJoystickStyle(JoystickStyle.BUTTON)
                            showJoystickDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showJoystickDialog = false }) { Text("关闭") }
            }
        )
    }

    numberDialog?.let { spec ->
        var input by remember(spec.title) { mutableStateOf(spec.initialValue) }
        var isError by remember(spec.title) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { numberDialog = null },
            title = { Text(spec.title) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        isError = false
                    },
                    singleLine = true,
                    isError = isError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (spec.isInteger) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    supportingText = if (isError) {
                        { Text(stringResource(R.string.app_error_input)) }
                    } else null
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = input.trim().toDoubleOrNull()
                        if (parsed == null) {
                            isError = true
                        } else {
                            spec.onConfirm(parsed)
                            numberDialog = null
                        }
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { numberDialog = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun NumberSettingItem(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun JoystickStyleOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
