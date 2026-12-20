package com.gree.remote.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 用户当前的三层取色偏好（Shirone 风格），提供给整棵树供纹理/滑条/动效读取。
 */
val LocalDisplayPrefs = staticCompositionLocalOf { DisplayPrefs() }

/** 当前是否暗色主题，供非 Compose 主题上下文（如色卡预览）读取。 */
@Composable
fun isDarkTheme(): Boolean = isSystemInDarkTheme()

/**
 * 主题入口：不再有品牌固定主题色，也不跟随系统壁纸。
 * 始终用用户在设置里选的“三层取色”（色相 / 配色样式 / 颜色规格）经 HCT 引擎
 * 生成整套 ColorScheme，进应用即生效、重启保持（Shirone 同源）。
 *
 * 形状/字阶/动效 token 不随配色变化。减少运动偏好通过 LocalDisplayPrefs 下发，
 * 各动画点读取它决定是否弹跳。
 */
@Composable
fun GreeRemoteTheme(
    displayPrefs: DisplayPrefs = DisplayPrefs(),
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = ThemeEngine.colorScheme(
        hue = displayPrefs.hue,
        isDark = darkTheme,
        style = displayPrefs.colorStyle,
        spec2025 = displayPrefs.spec2025,
    )

    CompositionLocalProvider(LocalDisplayPrefs provides displayPrefs) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
