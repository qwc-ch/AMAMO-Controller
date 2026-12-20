package com.gree.remote.ui.remote

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gree.remote.ui.components.ChoiceStrip
import com.gree.remote.ui.components.WavySlider
import com.gree.remote.data.model.AcState
import com.gree.remote.ui.components.EditorialCard
import com.gree.remote.ui.components.SectionLabel
import com.gree.remote.ui.components.StatusBadge
import com.gree.remote.ui.components.StatusTone
import com.gree.remote.ui.theme.ExpressiveMotion
import com.gree.remote.ui.theme.LocalDisplayPrefs
import com.gree.remote.ui.theme.PillShape
import java.util.Locale
import kotlin.math.roundToInt

/** 模式：0 自动 / 1 制冷 / 2 除湿 / 3 送风 / 4 制热 */
private val modes = listOf(0 to "自动", 1 to "制冷", 2 to "除湿", 3 to "送风", 4 to "制热")

/** 风速（标准表）：0 自动，1 低，3 中，5 高（2/4 仅五档机型，三档机型无效）。 */
private val fanSpeeds = listOf(0 to "自动", 1 to "低风", 3 to "中风", 5 to "高风")

/** 上下风向档位（标准表）：0 默认合拢，1 全程扫风，2~6 固定角度最上→最下。 */
private val swingPositions = listOf(
    0 to "合拢", 1 to "扫风", 2 to "最上", 3 to "中上", 4 to "居中", 5 to "中下", 6 to "最下",
)

@Composable
fun RemotePanel(vm: RemoteViewModel, deviceName: String, deviceIp: String) {
    val s by vm.state.collectAsState()
    val powered = s.connected && s.state.power == 1
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val split = maxWidth >= 680.dp && powered && !s.connecting
        val summary: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (powered) colors.primaryContainer else colors.surfaceContainerHigh,
                    contentColor = if (powered) colors.onPrimaryContainer else colors.onSurface,
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(deviceName, style = MaterialTheme.typography.titleLarge)
                                Text(deviceIp, style = MaterialTheme.typography.bodySmall)
                            }
                            when {
                                s.connecting -> StatusBadge("连接中")
                                s.connected -> StatusBadge("已连接", tone = StatusTone.Success)
                                else -> StatusBadge("未连接", tone = StatusTone.Error)
                            }
                        }
                        when {
                            s.connecting -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            s.connected -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val mode = modes.firstOrNull { it.first == s.state.mode }?.second ?: "运行中"
                                    val fan = fanSpeeds.firstOrNull { it.first == s.state.windSpeed }?.second ?: "${s.state.windSpeed} 档"
                                    Text(if (powered) "$mode · 风速 $fan" else "已关机",
                                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = powered, enabled = !s.busy,
                                        onCheckedChange = { if (it) vm.powerOn() else vm.send("Pow", 0) },
                                        modifier = Modifier.semantics { contentDescription = "空调电源" },
                                    )
                                }
                                if (powered) TempControlCard(vm, s.state, s.busy)
                            }
                        }
                    }
                }
                s.error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
                if (!s.connecting && !s.connected) {
                    Button(onClick = vm::reconnect, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("重试连接")
                    }
                }
            }
        }
        if (split) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f)) { summary() }
                Box(Modifier.weight(1.1f)) { ControlGroups(vm, s) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                summary()
                if (powered && !s.connecting) ControlGroups(vm, s)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlGroups(vm: RemoteViewModel, s: RemoteUiState) {
    val st = s.state
    val gridLayout = LocalDisplayPrefs.current.layoutMode == "grid"
    val toggles = listOf(
        ToggleDef("强劲", st.turbo == 1) { vm.send("Tur", if (st.turbo == 1) 0 else 1) },
        ToggleDef("静音", st.quiet == 1) { vm.send("Quiet", if (st.quiet == 1) 0 else 1) },
        ToggleDef("左右扫风", st.swingLeftRight == 1) { vm.send("SwingLfRig", if (st.swingLeftRight == 1) 0 else 1) },
        ToggleDef("电辅热", st.heatAux == 1) { vm.send("StHt", if (st.heatAux == 1) 0 else 1) },
        ToggleDef("干燥防霉", st.blowDry == 1) { vm.send("Blo", if (st.blowDry == 1) 0 else 1) },
        ToggleDef("负离子", st.health == 1) { vm.send("Health", if (st.health == 1) 0 else 1) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ControlSection("模式", modes, st.mode, !s.busy) { vm.send("Mod", it) }
                ControlSection("风速", fanSpeeds, st.windSpeed, !s.busy) { vm.send("WdSpd", it) }
                ControlSection("上下风向", swingPositions, st.swingUpDown, !s.busy) { vm.setSwingUpDown(it) }
            }
        }
        EditorialCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("更多功能")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = if (gridLayout) 2 else Int.MAX_VALUE,
                ) {
                    toggles.forEach { t ->
                        FilterChip(
                            selected = t.checked, onClick = t.onToggle, enabled = !s.busy,
                            shape = if (t.checked) MaterialTheme.shapes.medium else PillShape,
                            modifier = (if (gridLayout) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp),
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlSection(
    title: String, options: List<Pair<Int, String>>, value: Int, enabled: Boolean, onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        ChoiceStrip(options.map { it.second }, options.indexOfFirst { it.first == value }, enabled) {
            onSelect(options[it].first)
        }
    }
}

/** 功能开关定义。 */
private data class ToggleDef(
    val label: String,
    val checked: Boolean,
    val onToggle: () -> Unit,
)

/**
 * 温度控制卡：大数字弹跳动效（MD3E hero 时刻）+ ± 步进。
 * 支持 TemRec 半度的设备按 0.5℃ 步进，否则 1℃。
 */
@Composable
private fun TempControlCard(vm: RemoteViewModel, st: AcState, busy: Boolean) {
    val step = if (st.supportsHalfDegree()) 0.5 else 1.0
    val current = st.decodedSetTemp()
    // 拖动中只更新本地温度条显示，松手后才下发命令，避免 UDP 指令风暴。
    var dragValue by remember { mutableStateOf<Float?>(null) }
    // 命令下发期间保留拖动预览，busy 结束后再用设备回读值覆盖，避免滑块回跳。
    LaunchedEffect(busy, current) {
        if (!busy && dragValue != null) dragValue = null
    }
    val shown = dragValue ?: current.toFloat()
    val tempText = String.format(Locale.US, "%.1f", shown).removeSuffix(".0")
    val confirmedText = String.format(Locale.US, "%.1f", current).removeSuffix(".0")

    // 温度变化时的弹跳强调（用户开启减少运动时直接跳过动画）；仅对设备确认值弹跳。
    val displayPrefs = LocalDisplayPrefs.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(confirmedText, displayPrefs.reduceMotion) {
        if (displayPrefs.reduceMotion) {
            scale.snapTo(1f)
        } else {
            scale.snapTo(0.9f)
            scale.animateTo(1f, ExpressiveMotion.BouncySpatial)
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("设定温度", style = MaterialTheme.typography.labelLarge)
        Text(
            "$tempText℃", style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        )
        val min = RemoteViewModel.MIN_TEMP
        val max = RemoteViewModel.MAX_TEMP
        WavySlider(
            value = shown,
            onValueChange = { dragValue = it },
            valueRange = min.toFloat()..max.toFloat(),
            steps = if (st.supportsHalfDegree()) 27 else 13,
            enabled = !busy,
            contentDescription = "设定温度",
            stateText = { String.format(Locale.US, "%.1f℃", it).removeSuffix(".0℃") + "℃" },
            onValueChangeFinished = {
                val target = dragValue
                if (target != null) {
                    val v = if (st.supportsHalfDegree()) {
                        (target * 2f).roundToInt() / 2.0
                    } else {
                        target.roundToInt().toDouble()
                    }
                    if (v != current) {
                        vm.setTemp(v)
                    } else {
                        dragValue = null
                    }
                }
            },
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${min.toInt()}℃", style = MaterialTheme.typography.labelMedium)
            st.decodedRoomTemp()?.let { Text("室温 $it℃", style = MaterialTheme.typography.labelLarge) }
            Text("${max.toInt()}℃", style = MaterialTheme.typography.labelMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(-1, 1).forEach { direction ->
                val up = direction > 0
                Button(
                    onClick = { vm.setTemp(current + step * direction) },
                    enabled = !busy && (if (up) current < max else current > min),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics {
                        contentDescription = if (up) "升温" else "降温"
                    },
                ) { Text(if (up) "+" else "−", style = MaterialTheme.typography.headlineSmall) }
            }
        }
        if (st.supportsHalfDegree()) Text("每次调节 0.5℃", style = MaterialTheme.typography.labelMedium)
    }
}
