package com.gree.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gree.remote.AppContainer
import com.gree.remote.ui.components.AdaptiveAppScaffold
import com.gree.remote.ui.components.AppDestinations
import com.gree.remote.ui.home.AddDeviceScreen
import com.gree.remote.ui.home.HomeScreen
import com.gree.remote.ui.home.HomeViewModel
import com.gree.remote.ui.settings.SettingsScreen
import com.gree.remote.ui.settings.SettingsViewModel

/**
 * 应用根：自适应导航（窄屏底部栏 / 宽屏侧边 rail），无登录页——启动直达首页。
 * 首页与添加设备页共享设备列表。
 */
@Composable
fun GreeRemoteRoot(container: AppContainer, windowSizeClass: WindowSizeClass) {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // 设置子页状态留在 SettingsScreen 内；只有底部导航切换才改变这个会话 key。
    var settingsSession by rememberSaveable { mutableIntStateOf(0) }
    val homeVm: HomeViewModel = viewModel { HomeViewModel(container) }
    val pages = rememberSaveableStateHolder()
    BackHandler(enabled = tab != 0) { tab = 0 }

    AdaptiveAppScaffold(
        windowSizeClass = windowSizeClass,
        selectedTab = tab,
        onTabSelected = {
            if (it == 2) settingsSession++
            tab = it
        },
        destinations = AppDestinations,
    ) {
        pages.SaveableStateProvider(tab) {
            when (tab) {
                0 -> HomeScreen(homeVm, container, onAddDevice = { tab = 1 })
                1 -> AddDeviceScreen(homeVm, onHome = { tab = 0 })
                else -> {
                    val settingsVm: SettingsViewModel = viewModel { SettingsViewModel(container) }
                    key(settingsSession) {
                        SettingsScreen(settingsVm)
                    }
                }
            }
        }
    }
}
