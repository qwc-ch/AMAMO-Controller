package com.gree.remote.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gree.remote.AppContainer
import com.gree.remote.data.repo.LanDiscoveredDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val saved: List<LanDiscoveredDevice>? = null,
    val selectedMac: String? = null,
    val scanning: Boolean = false,
    val found: List<LanDiscoveredDevice> = emptyList(),
    val error: String? = null,
    val loadFailed: Boolean = false,
    val saving: Boolean = false,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    init { loadDevices() }

    fun loadDevices() {
        _state.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            try {
                container.prefs.addedDevices.collect { devices ->
                    _state.update { it.copy(saved = devices) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loadFailed = true) }
            }
        }
    }

    fun select(mac: String) { _state.update { it.copy(selectedMac = mac) } }

    fun scanLan() {
        if (state.value.scanning || state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(scanning = true, error = null, found = emptyList()) }
            try {
                val found = container.repository.scanLan().distinctBy { it.mac }
                if (found.isNotEmpty()) container.prefs.updateDevices(found)
                _state.update { it.copy(found = found) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "扫描失败，请检查 Wi-Fi 连接后重试。") }
            } finally {
                _state.update { it.copy(scanning = false) }
            }
        }
    }

    suspend fun addDevice(device: LanDiscoveredDevice): Boolean {
        if (state.value.saving || state.value.scanning) return false
        _state.update { it.copy(saving = true, error = null) }
        return try {
            container.prefs.updateDevices(listOf(device), addNew = true)
            select(device.mac)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = "未能保存设备，请重试。") }
            false
        } finally {
            _state.update { it.copy(saving = false) }
        }
    }
}
