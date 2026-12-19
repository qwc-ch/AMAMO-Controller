package com.gree.remote.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gree.remote.AppContainer
import com.gree.remote.ui.components.EditorialPage
import com.gree.remote.ui.components.StateCard
import com.gree.remote.ui.components.ChoiceStrip
import com.gree.remote.ui.remote.RemotePanel
import com.gree.remote.ui.remote.RemoteViewModel

@Composable
fun HomeScreen(vm: HomeViewModel, container: AppContainer) {
    val s by vm.state.collectAsState()
    var selectedMac by rememberSaveable { mutableStateOf<String?>(null) }
    val device = s.devices.firstOrNull { it.mac == selectedMac } ?: s.devices.firstOrNull()
    LaunchedEffect(Unit) { vm.scanLan() }
    LaunchedEffect(device?.mac) { device?.let { selectedMac = it.mac } }

    EditorialPage {
        // 标题、设备选择和遥控器一起滚动，横屏或大字号下仍能触达所有控件。
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding()
                .verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "AMAMO", style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text("格力空调 · 局域网直连", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (device != null) {
                    FilledTonalIconButton(onClick = vm::scanLan, enabled = !s.scanning,
                        modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "重新扫描局域网")
                    }
                }
            }
            if (s.scanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                if (device == null) Text("正在查找同一网络下的空调…")
            }
            if (device == null) {
                if (!s.scanning) {
                    StateCard(
                        icon = Icons.Filled.Refresh,
                        title = "未找到空调",
                        description = s.error ?: "请将手机和空调连接到同一个 Wi-Fi，再重新扫描。",
                    ) {
                        Button(onClick = vm::scanLan, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("重新扫描")
                        }
                    }
                }
            } else {
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (s.devices.size > 1) {
                    ChoiceStrip(
                        labels = s.devices.map { it.name }, selected = s.devices.indexOf(device),
                        onSelect = { selectedMac = s.devices[it].mac },
                    )
                }
                key(device.mac) {
                    val panelVm: RemoteViewModel = viewModel(key = "remote_${device.mac}") {
                        RemoteViewModel(container, device.mac, device.ip, device.firmware)
                    }
                    DisposableEffect(panelVm) {
                        panelVm.setActive(true)
                        onDispose { panelVm.setActive(false) }
                    }
                    RemotePanel(panelVm, device.name, device.ip)
                }
            }
        }
    }
}
