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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.dp
import com.gree.remote.ui.theme.LocalDisplayPrefs
import kotlin.math.roundToInt

/**
 * Shirone 音乐播放器的 wavy 进度条（M3E WavyProgressIndicator 的 Compose 版）。
 * 轨道 4dp、波高 10dp、波长 40dp，确定进度时用 clip 限定 active 波浪，
 * 末端显示 stop 圆点，当前位置显示 thumb 圆点；拖动/点按即可修改数值。
 *
 * 用于温度条：拖动过程只更新界面，松手后才触发 [onValueChangeFinished]，
 * 避免连续拖动温度时向空调高频下发 UDP 命令。
 */
@Composable
fun WavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    contentDescription: String = "",
    stateText: (Float) -> String = { it.toString() },
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val active = scheme.primary
    val track = scheme.surfaceContainerHighest
    val ring = scheme.surfaceContainerLowest
    val reduceMotion = LocalDisplayPrefs.current.reduceMotion

    val transition = rememberInfiniteTransition(label = "wavy-progress")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val wavePhase = if (reduceMotion) 0f else phase

    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val latestOnFinished = rememberUpdatedState(onValueChangeFinished)
    val latestRange = rememberUpdatedState(valueRange)
    val latestSteps = rememberUpdatedState(steps)
    val insetPx = with(LocalDensity.current) { 8.dp.toPx() }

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
                            latestOnFinished.value?.invoke()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                this.contentDescription = contentDescription
                stateDescription = stateText(value)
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
                        latestOnFinished.value?.invoke()
                        true
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 4.dp.toPx()
            val waveHeight = 10.dp.toPx()
            val wavelength = 40.dp.toPx()
            val centerY = size.height / 2f
            val start = insetPx + strokeWidth / 2f
            val end = size.width - insetPx - strokeWidth / 2f
            if (end <= start) return@Canvas

            val head = start + fraction * (end - start)
            val gap = 4.dp.toPx()
            val trackStart = (head + gap).coerceAtMost(end)
            val trackEnd = end - strokeWidth / 2f

            // 剩余轨道
            if (trackStart < trackEnd) {
                drawLine(
                    color = track,
                    start = Offset(trackStart, centerY),
                    end = Offset(trackEnd, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
            // 右端 stop 圆点（Shirone 官方 4dp，进度接近末端时隐藏）
            if (fraction < 0.98f) {
                drawCircle(
                    color = active,
                    radius = 2.dp.toPx(),
                    center = Offset(end - 2.dp.toPx(), centerY),
                )
            }
            // active 波浪：clip 到 head，波形以 40dp 每秒向左流动
            if (fraction > 0f) {
                // Shirone 音乐播放器：波形整体向左流动，每秒移动一个波长（40dp），
                // 路径过程控制点交替上下，形成持续摆动的水流感。
                val controlY = (waveHeight - strokeWidth) * 1f
                val phase = wavePhase * wavelength
                val firstX = -wavelength * 2f - phase
                val wave = Path().apply {
                    moveTo(firstX, centerY)
                    var anchorX = firstX + wavelength / 2f
                    var controlX = firstX + wavelength / 4f
                    var dir = 1f
                    while (anchorX <= size.width + wavelength) {
                        quadraticBezierTo(controlX, centerY + controlY * dir, anchorX, centerY)
                        anchorX += wavelength / 2f
                        controlX += wavelength / 2f
                        dir = -dir
                    }
                }
                clipRect(
                    left = 0f,
                    top = centerY - waveHeight,
                    right = head,
                    bottom = centerY + waveHeight,
                ) {
                    drawPath(
                        path = wave,
                        color = active,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                // thumb
                drawCircle(color = ring, radius = 5.dp.toPx(), center = Offset(head, centerY))
                drawCircle(color = active, radius = 3.5.dp.toPx(), center = Offset(head, centerY))
            }
        }
    }
}
