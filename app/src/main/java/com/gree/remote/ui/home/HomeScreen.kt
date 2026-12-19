package com.gree.remote.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gree.remote.AppContainer
import com.gree.remote.ui.components.ChoiceStrip
import com.gree.remote.ui.components.EditorialCard
import com.gree.remote.ui.components.EditorialPage
import com.gree.remote.ui.components.SectionLabel
import com.gree.remote.ui.remote.RemotePanel
import com.gree.remote.ui.remote.RemoteViewModel
import kotlinx.coroutines.launch

@Composable
private fun DevicePage(title: String, content: @Composable ColumnScope.() -> Unit) {
    EditorialPage {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding()
                .verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
fun HomeScreen(vm: HomeViewModel, container: AppContainer, onAddDevice: () -> Unit) {
    val s by vm.state.collectAsState()
    val devices = s.saved.orEmpty()
    val device = devices.firstOrNull { it.mac == s.selectedMac } ?: devices.firstOrNull()
    DevicePage("AMAMO") {
        when {
            s.loadFailed -> TextButton(onClick = vm::loadDevices) { Text("读取设备失败，点击重试") }
            s.saved == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            device == null -> Card(
                onClick = onAddDevice,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(40.dp))
                    Text("暂无设备，请添加", style = MaterialTheme.typography.titleLarge)
                }
            }
            else -> {
                if (devices.size > 1) {
                    ChoiceStrip(devices.map { it.name }, devices.indexOf(device)) { vm.select(devices[it].mac) }
                }
                val id = "remote_${device.mac}_${device.ip}"
                key(id) {
                    val panelVm: RemoteViewModel = viewModel(key = id) {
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

@Composable
fun AddDeviceScreen(vm: HomeViewModel, onHome: () -> Unit) {
    val s by vm.state.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.scanLan() }
    DevicePage("添加设备") {
        Text("请将手机和空调连接到同一个 Wi-Fi。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (s.loadFailed) {
            TextButton(onClick = vm::loadDevices) { Text("读取设备失败，点击重试") }
            return@DevicePage
        }
        if (s.scanning || s.saved == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("正在查找局域网中的空调…")
            return@DevicePage
        }
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (s.found.isEmpty() && s.error == null) {
            Text("未找到空调，请确认设备已通电并连接 Wi-Fi。")
        }
        if (s.found.isNotEmpty()) SectionLabel("发现 ${s.found.size} 台设备")
        s.found.forEach { device ->
            val added = s.saved.orEmpty().any { it.mac == device.mac }
            EditorialCard {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(device.name, style = MaterialTheme.typography.titleMedium)
                        Text(device.ip, style = MaterialTheme.typography.bodySmall)
                    }
                    if (added) {
                        Text("已添加", color = MaterialTheme.colorScheme.primary)
                    } else {
                        Button(onClick = { scope.launch { if (vm.addDevice(device)) onHome() } },
                            enabled = !s.saving, modifier = Modifier.heightIn(min = 48.dp)) { Text("添加") }
                    }
                }
            }
        }
        FilledTonalButton(onClick = vm::scanLan, enabled = !s.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("重新扫描") }
    }
}
