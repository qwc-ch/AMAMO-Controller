package com.gree.remote.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gree.remote.ui.theme.LocalDisplayPrefs
import com.gree.remote.ui.theme.isDarkTheme
import com.materialkolor.hct.Hct
import kotlin.math.roundToInt

/**
 * 所有调节横条共用的水流相位：每秒移动一个波长（40dp），向左流动。
 * 开启“减少运动”时固定为 0，波浪静止。
 */
@Composable
internal fun rememberFlowPhase(): State<Float> {
    val reduceMotion = LocalDisplayPrefs.current.reduceMotion
    val transition = rememberInfiniteTransition(label = "slider-flow")
    // 以 State 形式返回，绘制阶段读取 .value：动画只触发重绘，不触发重组。
    // reduceMotion 时 initial==target，值恒为 0，波浪静止。
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flowPhase",
    )
}

/**
 * 在 [startX]..[endX] 区间画一条持续向左流动的波浪线（Shirone wavy 形态）：
 * 控制点上下交替形成水流摆动，整条路径按相位左移，clip 只显示区间内部分。
 */
internal fun DrawScope.drawFlowingWave(
    brush: Brush,
    startX: Float,
    endX: Float,
    centerY: Float,
    phase: Float,
    strokeWidth: Float,
    waveHeight: Float,
    wavelength: Float,
) {
    if (endX <= startX) return
    val controlY = (waveHeight - strokeWidth).coerceAtLeast(0f)
    val shift = phase * wavelength
    val firstX = startX - wavelength * 2f - shift
    val wave = Path().apply {
        moveTo(firstX, centerY)
        var anchorX = firstX + wavelength / 2f
        var controlX = firstX + wavelength / 4f
        var dir = 1f
        while (anchorX <= endX + wavelength) {
            quadraticBezierTo(controlX, centerY + controlY * dir, anchorX, centerY)
            anchorX += wavelength / 2f
            controlX += wavelength / 2f
            dir = -dir
        }
    }
    clipRect(
        left = startX,
        top = centerY - waveHeight,
        right = endX,
        bottom = centerY + waveHeight,
    ) {
        drawPath(path = wave, brush = brush, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

/**
 * 主题色相条：彩虹轨道 + 白色矩形滑块。
 * 彩虹轨道本身也用 Shirone 的水流波浪绘制，和其他调节条保持同一效果。
 */
@Composable
fun RainbowSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..360f,
    steps: Int = 71,
    contentDescription: String = "色相",
) {
    val dark = isDarkTheme()
    // Shirone: rainbow-light oklch(0.80 0.10 h) / rainbow-dark oklch(0.70 0.10 h)，每 30° 一个停靠点。
    // 用与主题引擎同源的 HCT 取色，保证彩虹条与整套配色同一色彩空间。
    val colors = remember(dark) {
        val tone = if (dark) 70.0 else 80.0
        (0..360 step 30).map { hue -> Color(Hct.from(hue.toDouble(), 22.0, tone).toInt()) }
    }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val flowPhase = rememberFlowPhase()
    val thumbWidth = 8.dp
    val thumbHeight = 16.dp
    val thumbCorner = 2.dp

    SliderSurface(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        modifier = modifier,
        thumbInset = thumbWidth / 2f,
        stateText = "${value.roundToInt()}°",
        contentDescription = contentDescription,
        drawTrack = { start, end, _ ->
            drawFlowingWave(
                brush = Brush.horizontalGradient(colors, startX = start, endX = end),
                startX = start,
                endX = end,
                centerY = size.height / 2f,
                phase = flowPhase.value,
                strokeWidth = 6.dp.toPx(),
                waveHeight = 10.dp.toPx(),
                wavelength = 40.dp.toPx(),
            )
        },
        drawThumb = { center ->
            val w = thumbWidth.toPx()
            val h = thumbHeight.toPx()
            val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
            val corner = CornerRadius(thumbCorner.toPx(), thumbCorner.toPx())
            val thumbSize = Size(w, h)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.72f),
                topLeft = topLeft,
                size = thumbSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = onSurface.copy(alpha = 0.35f),
                topLeft = topLeft,
                size = thumbSize,
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx()),
            )
        },
    )
}

/** 纹理浓度条：细轨道 + 水流波浪填充 + 圆点滑块（对齐音乐播放器音量条）。 */
@Composable
fun TonalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    contentDescription: String = "",
    stateText: (Float) -> String = { it.toString() },
) {
    val scheme = MaterialTheme.colorScheme
    val flowPhase = rememberFlowPhase()
    val trackHeight = 4.dp
    val thumbRadius = 4.dp
    val ringRadius = 5.dp

    SliderSurface(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        modifier = modifier,
        thumbInset = ringRadius,
        stateText = stateText(value),
        contentDescription = contentDescription,
        drawTrack = { start, end, valueX ->
            val cy = size.height / 2f
            val x = valueX.coerceIn(start, end)
            // 剩余轨道
            if (x < end) {
                drawLine(
                    color = scheme.surfaceContainerHighest,
                    start = Offset(x, cy),
                    end = Offset(end, cy),
                    strokeWidth = trackHeight.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // 已选部分：水流波浪
            drawFlowingWave(
                brush = SolidColor(scheme.primary),
                startX = start,
                endX = x,
                centerY = cy,
                phase = flowPhase.value,
                strokeWidth = trackHeight.toPx(),
                waveHeight = 10.dp.toPx(),
                wavelength = 40.dp.toPx(),
            )
        },
        drawThumb = { center ->
            drawCircle(scheme.surfaceContainerLowest, ringRadius.toPx(), center)
            drawCircle(scheme.primary, thumbRadius.toPx(), center)
        },
    )
}

/**
 * 共用滑条底座：48dp 触摸区、横向拖动/点按、按 steps 吸附、无障碍语义。
 */
@Composable
private fun SliderSurface(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    modifier: Modifier,
    thumbInset: Dp,
    stateText: String,
    contentDescription: String,
    drawTrack: DrawScope.(start: Float, end: Float, valueX: Float) -> Unit,
    drawThumb: DrawScope.(center: Offset) -> Unit,
) {
    val insetPx = with(LocalDensity.current) { thumbInset.toPx() }
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val latestRange = rememberUpdatedState(valueRange)
    val latestSteps = rememberUpdatedState(steps)
    // 拖动时用本地即时值绘制拇指，不等 DataStore 异步回读，保证跟手；
    // 松手后清空，回归外部 value（持久化结果）。
    val dragState = remember { mutableStateOf<Float?>(null) }
    // 外部值（DataStore 回读）追上拖动值后再释放预览，避免松手瞬间跳回旧位置。
    LaunchedEffect(value) {
        val dragged = dragState.value
        if (dragged != null && kotlin.math.abs(value - dragged) < 0.01f) {
            dragState.value = null
        }
    }
    val displayValue = dragState.value ?: value
    val min = valueRange.start
    val max = valueRange.endInclusive
    val fraction = if (max > min) ((displayValue - min) / (max - min)).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(
                if (enabled) {
                    Modifier.pointerInput(enabled, insetPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)

                            fun apply(x: Float) {
                                val usable = (size.width - insetPx * 2f).coerceAtLeast(1f)
                                val raw = ((x - insetPx) / usable).coerceIn(0f, 1f)
                                val r = latestRange.value
                                val st = latestSteps.value
                                val snapped = if (st > 0) {
                                    val intervals = st + 1
                                    (raw * intervals).roundToInt() / intervals.toFloat()
                                } else {
                                    raw
                                }
                                val newValue = r.start + (r.endInclusive - r.start) * snapped
                                // 先更新本地即时值（同帧重绘，拇指立刻跟手指），再异步持久化。
                                dragState.value = newValue
                                latestOnValueChange.value(newValue)
                            }

                            apply(down.position.x)
                            drag(down.id) { change ->
                                change.consume()
                                apply(change.position.x)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                this.contentDescription = contentDescription
                stateDescription = stateText
                if (enabled) {
                    setProgress { target ->
                        val coerced = target.coerceIn(valueRange)
                        val snapped = if (steps > 0) {
                            val stepSize = (valueRange.endInclusive - valueRange.start) / (steps + 1)
                            valueRange.start +
                                ((coerced - valueRange.start) / stepSize).roundToInt() * stepSize
                        } else {
                            coerced
                        }
                        latestOnValueChange.value(snapped)
                        true
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val usable = (size.width - insetPx * 2f).coerceAtLeast(1f)
            val x = insetPx + fraction * usable
            this.drawTrack(insetPx, size.width - insetPx, x)
            this.drawThumb(Offset(x, size.height / 2f))
        }
    }
}
