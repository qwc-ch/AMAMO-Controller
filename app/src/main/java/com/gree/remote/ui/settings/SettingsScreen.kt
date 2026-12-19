package com.gree.remote.ui.settings

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gree.remote.ui.components.EditorialCard
import com.gree.remote.ui.components.EditorialPage
import com.gree.remote.ui.components.SectionLabel
import com.gree.remote.ui.components.StatusBadge
import com.gree.remote.ui.components.StatusTone
import com.gree.remote.ui.theme.PillShape
import com.gree.remote.ui.theme.isDarkTheme

enum class SettingsPage(val title: String, val icon: ImageVector) {
    DISPLAY("主题配色", Icons.Filled.Settings),
    ACCOUNT("账号登录", Icons.Filled.AccountCircle),
    ABOUT("关于", Icons.Filled.Info),
}

@Composable
fun SettingsScreen(vm: SettingsViewModel) {
    val s by vm.state.collectAsState()
    val sections = rememberSaveableStateHolder()
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }

    // 停在设置主列表时就预加载配色预览；进入“主题配色”时无需再同步计算。
    if (page == null || page == SettingsPage.DISPLAY) {
        val dark = isDarkTheme()
        LaunchedEffect(vm, s.displayPrefs.hue, dark) {
            vm.preparePreviews(s.displayPrefs.hue, dark)
        }
    }
    BackHandler(enabled = page != null) { page = null }
    EditorialPage {
        sections.SaveableStateProvider(page?.name ?: "menu") {
            Column(
                modifier = Modifier.fillMaxSize()
                    .padding(top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding())
                    .verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (page != null) {
                        IconButton(onClick = { page = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回设置")
                        }
                    }
                    Text(page?.title ?: "设置", style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
                }
                when (page) {
                    null -> SettingsMenu(s) { page = it }
                    SettingsPage.DISPLAY -> GeneralTab(s, vm)
                    SettingsPage.ACCOUNT -> CloudAccountTab(s, vm)
                    SettingsPage.ABOUT -> AboutTab()
                }
            }
        }
    }

    if (page == SettingsPage.ACCOUNT && s.showLogin) {
        LoginDialog(
            busy = s.loginBusy,
            error = s.loginError,
            onLogin = vm::login,
            onDismiss = { vm.showLogin(false) },
        )
    }
}

@Composable
private fun SettingsMenu(state: SettingsUiState, onOpen: (SettingsPage) -> Unit) {
    EditorialCard {
        SettingsPage.entries.forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onOpen(entry) }.padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    val summary = when (entry) {
                        SettingsPage.DISPLAY -> "颜色、背景、布局与动效"
                        SettingsPage.ACCOUNT -> when {
                            state.checkingAccount -> "正在读取账号状态…"
                            state.cloudLoggedIn -> "已登录格力云"
                            else -> "登录格力云，同步设备列表"
                        }
                        SettingsPage.ABOUT -> "应用版本与致谢"
                    }
                    Text(summary, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

// ---- 通用 ----

@Composable
private fun GeneralTab(s: SettingsUiState, vm: SettingsViewModel) {
    val previews by vm.previews.collectAsState()
    SettingCard(title = "显示设置") {
        DisplaySettingsPanel(
            prefs = s.displayPrefs,
            previews = previews,
            custom = s.displayCustom,
            dirty = vm.isDisplayDirty(),
            onCustomChange = vm::setDisplayCustom,
            onHueChange = vm::setDisplayHue,
            onStyleChange = vm::setDisplayStyle,
            onSpecChange = vm::setDisplaySpec2025,
            onWallpaperChange = vm::setDisplayWallpaper,
            onLayoutChange = vm::setDisplayLayout,
            onTextureChange = vm::setDisplayTexture,
            onTextureOpacityChange = vm::setDisplayTextureOpacity,
            onReduceMotionChange = vm::setDisplayReduceMotion,
            onReset = vm::resetDisplayPrefs,
        )
    }
}

// ---- 云端账号 ----

@Composable
private fun CloudAccountTab(s: SettingsUiState, vm: SettingsViewModel) {
    SettingCard(title = "格力云账号") {
        if (s.checkingAccount) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        } else if (!s.cloudLoggedIn) {
            Text(
                "未登录。局域网直连无需账号；登录仅用于同步云端设备列表。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(
                onClick = { vm.showLogin(true) },
                shape = PillShape,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("登录格力云") }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("已登录", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "账号信息已加密保存在本机",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge("已登录", tone = StatusTone.Success)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = vm::logout) { Text("登出") }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("云端设备", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (s.cloudLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = vm::loadCloudDevices) { Text("刷新") }
                }
            }
            s.cloudError?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (s.cloudDevices.isEmpty() && s.cloudError == null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "暂无设备，点“刷新”拉取。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            s.cloudDevices.forEach { dev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(dev.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (dev.online) "在线 · ${dev.mac}" else "离线 · ${dev.mac}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge(
                        if (dev.online) "在线" else "离线",
                        tone = if (dev.online) StatusTone.Success else StatusTone.Neutral,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "云端仅同步设备列表。遥控空调时，请连接同一局域网。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- 关于 ----

@Composable
private fun AboutTab() {
    SettingCard(title = "AMAMO Controller") {
        Text("版本 0.1.0", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            "格力空调局域网遥控（UDP 直连，scan → bind → status/cmd，双代际加密自动协商），" +
                "可选格力云同步设备列表。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        SectionLabel("参考实现与致谢")
        Spacer(Modifier.height(8.dp))
        listOf(
            "tomikaa87/gree-remote — 协议报文与 AES-ECB",
            "inwaar/gree-hvac-client — AES-GCM 适配",
            "xuqiu/hass、luc10/gree-api-client — 云端接口",
        ).forEach {
            Text("· $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 设置分组卡。 */
@Composable
private fun SettingCard(title: String, content: @Composable () -> Unit) {
    EditorialCard {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

/** 云端登录弹窗。 */
@Composable
private fun LoginDialog(
    busy: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var user by remember { mutableStateOf("") }
    var pwd by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录格力云", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("账号") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                Button(
                    onClick = { onLogin(user, pwd) },
                    shape = PillShape,
                ) { Text("登录") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}
