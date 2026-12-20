package com.gree.remote.ui.components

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.gree.remote.ui.theme.isDarkTheme
import com.materialkolor.hct.Hct
import kotlin.math.roundToInt

/**
 * Shirone 音乐播放器里的两种滑条：
 * - [RainbowSlider]：色相条，彩虹轨道 + 白色矩形滑块（对应 Shirone Slider.svelte）；
 * - [TonalSlider]：浓度/音量条，4dp 细轨道 + 主题色圆点滑块（对应音乐播放器音量条）。
 *
 * 均保持 48dp 触摸高度，语义上暴露 progressBarRangeInfo 与 setProgress。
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
    val thumbWidth = 8.dp
    val thumbHeight = 16.dp
    val trackHeight = 24.dp
    val trackCorner = 8.dp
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
        drawTrack = { _, _, _ ->
            drawRoundRect(
                brush = Brush.horizontalGradient(colors, startX = 0f, endX = size.width),
                topLeft = Offset(0f, (size.height - trackHeight.toPx()) / 2f),
                size = Size(size.width, trackHeight.toPx()),
                cornerRadius = CornerRadius(trackCorner.toPx(), trackCorner.toPx()),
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
            val y = size.height / 2f
            val x = valueX.coerceIn(start, end)
            drawLine(
                color = scheme.surfaceContainerHighest,
                start = Offset(x, y),
                end = Offset(end, y),
                strokeWidth = trackHeight.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = scheme.primary,
                start = Offset(start, y),
                end = Offset(x, y),
                strokeWidth = trackHeight.toPx(),
                cap = StrokeCap.Round,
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
    val min = valueRange.start
    val max = valueRange.endInclusive
    val fraction = if (max > min) ((value - min) / (max - min)).coerceIn(0f, 1f) else 0f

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
                                latestOnValueChange.value(r.start + (r.endInclusive - r.start) * snapped)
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
