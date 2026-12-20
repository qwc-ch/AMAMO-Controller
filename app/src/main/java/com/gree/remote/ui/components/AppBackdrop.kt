package com.gree.remote.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.gree.remote.ui.theme.LocalDisplayPrefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 全屏背景层（对齐 Shirone 的 wallpaper + texture）：
 * - wallpaperMode=banner：顶部 primary/secondary/tertiary 容器色柔和渐变；
 * - texturePreset：按 Shirone textures.css 的 5 套 SVG 蒙版逐形重绘（星芒/点阵/
 *   等高线/几何晶体/落樱），整屏渐变着色，浓度由 textureOpacity 控制；
 *   星芒漂浮、等高线流动、落樱飘落仅在未开启“减少运动”时运行。
 *
 * 画在内容之下、不拦截触摸；所有颜色来自当前主题 token。
 */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier) {
    val prefs = LocalDisplayPrefs.current
    val scheme = MaterialTheme.colorScheme
    val preset = prefs.texturePreset
    val textureVisible = preset != "none" && prefs.textureOpacity > 0f
    val animated = textureVisible && !prefs.reduceMotion &&
        (preset == "starlight" || preset == "topography" || preset == "sakura")

    val phase: Float
    if (animated) {
        val duration = when (preset) {
            "starlight" -> 16_000
            "topography" -> 32_000
            else -> 28_000
        }
        val transition = rememberInfiniteTransition(label = "texture")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "texturePhase",
        )
        phase = p
    } else {
        phase = 0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (prefs.wallpaperMode == "banner") {
            drawBanner(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer)
        }
        if (!textureVisible) return@Canvas
        val alpha = prefs.textureOpacity.coerceIn(0f, 1f)
        when (preset) {
            "starlight" -> drawStarlight(
                brush = Brush.linearGradient(
                    listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                alpha = alpha,
                phase = phase,
            )
            "cyberDots" -> drawCyberDots(
                brush = Brush.linearGradient(
                    listOf(scheme.primary, scheme.secondary),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                alpha = alpha,
            )
            "topography" -> drawTopography(
                brush = Brush.linearGradient(
                    listOf(scheme.secondary, scheme.tertiary),
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                ),
                alpha = alpha,
                phase = phase,
            )
            "geometric" -> drawGeometric(
                brush = Brush.linearGradient(
                    listOf(scheme.primary, scheme.tertiary),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                alpha = alpha,
            )
            "sakura" -> drawSakura(
                brush = Brush.linearGradient(
                    listOf(scheme.secondary, scheme.primary),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                alpha = alpha,
                phase = phase,
            )
        }
    }
}

private fun DrawScope.drawBanner(primary: Color, secondary: Color, tertiary: Color) {
    val h = size.height * 0.38f
    if (h <= 0f) return
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.65f),
                secondary.copy(alpha = 0.30f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = h,
        ),
        size = Size(size.width, h),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(tertiary.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(size.width * 0.85f, h * 0.12f),
            radius = size.width * 0.85f,
        ),
        size = Size(size.width, h),
    )
}

/** SVG 四角星：星芒/十字闪光。 */
private fun starPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    moveTo(cx, cy - r)
    quadraticBezierTo(cx, cy, cx - r, cy)
    quadraticBezierTo(cx, cy, cx, cy + r)
    quadraticBezierTo(cx, cy, cx + r, cy)
    quadraticBezierTo(cx, cy, cx, cy - r)
    close()
}

private fun DrawScope.drawStarlight(brush: Brush, alpha: Float, phase: Float) {
    val u = 1.dp.toPx()
    val tile = 140f * u
    val t = phase * 2f * PI.toFloat()
    val offX = sin(t) * 14f * u
    val offY = -sin(t) * 18f * u
    var y = -tile + offY
    while (y < size.height + tile) {
        var x = -tile + offX
        while (x < size.width + tile) {
            drawPath(starPath(x + 35f * u, y + 32f * u, 12f * u), brush, alpha = alpha * 0.9f)
            drawPath(starPath(x + 105f * u, y + 93f * u, 8f * u), brush, alpha = alpha * 0.75f)
            val plusWidth = 1.5f * u
            drawLine(brush, Offset(x + 95f * u, y + 30f * u), Offset(x + 95f * u, y + 42f * u),
                strokeWidth = plusWidth, cap = StrokeCap.Round, alpha = alpha * 0.8f)
            drawLine(brush, Offset(x + 89f * u, y + 36f * u), Offset(x + 101f * u, y + 36f * u),
                strokeWidth = plusWidth, cap = StrokeCap.Round, alpha = alpha * 0.8f)
            drawLine(brush, Offset(x + 30f * u, y + 100f * u), Offset(x + 30f * u, y + 110f * u),
                strokeWidth = 1.2f * u, cap = StrokeCap.Round, alpha = alpha * 0.7f)
            drawLine(brush, Offset(x + 25f * u, y + 105f * u), Offset(x + 35f * u, y + 105f * u),
                strokeWidth = 1.2f * u, cap = StrokeCap.Round, alpha = alpha * 0.7f)
            drawCircle(brush, 3.5f * u, Offset(x + 70f * u, y + 65f * u), alpha = alpha * 0.6f)
            drawCircle(brush, 2f * u, Offset(x + 120f * u, y + 25f * u), alpha = alpha * 0.5f)
            drawCircle(brush, 2f * u, Offset(x + 15f * u, y + 70f * u), alpha = alpha * 0.5f)
            drawCircle(brush, 2.5f * u, Offset(x + 60f * u, y + 125f * u), alpha = alpha * 0.5f)
            x += tile
        }
        y += tile
    }
}

private fun DrawScope.drawCyberDots(brush: Brush, alpha: Float) {
    val u = 1.dp.toPx()
    val tile = 48f * u
    val cornerA = Path().apply {
        moveTo(44f * u, 4f * u)
        lineTo(40f * u, 4f * u)
        lineTo(40f * u, 8f * u)
    }
    val cornerB = Path().apply {
        moveTo(4f * u, 44f * u)
        lineTo(8f * u, 44f * u)
        lineTo(8f * u, 40f * u)
    }
    var y = 0f
    while (y < size.height + tile) {
        var x = 0f
        while (x < size.width + tile) {
            val dotR = 1.2f * u
            listOf(12f to 12f, 36f to 12f, 12f to 36f, 36f to 36f).forEach { (dx, dy) ->
                drawCircle(brush, dotR, Offset(x + dx * u, y + dy * u), alpha = alpha)
            }
            // 中央准星
            drawLine(brush, Offset(x + 24f * u, y + 20f * u), Offset(x + 24f * u, y + 28f * u),
                strokeWidth = 0.8f * u, alpha = alpha)
            drawLine(brush, Offset(x + 20f * u, y + 24f * u), Offset(x + 28f * u, y + 24f * u),
                strokeWidth = 0.8f * u, alpha = alpha)
            // 四角取景框
            drawPath(cornerA, brush, alpha = alpha * 0.6f, style = Stroke(0.8f * u))
            drawPath(cornerB, brush, alpha = alpha * 0.6f, style = Stroke(0.8f * u))
            x += tile
        }
        y += tile
    }
}

private fun DrawScope.drawTopography(brush: Brush, alpha: Float, phase: Float) {
    val u = 1.dp.toPx()
    val tile = 240f * u
    val stroke = 1.2f * u
    val dash = PathEffect.dashPathEffect(floatArrayOf(4f * u, 4f * u), 0f)
    val offX = phase * tile
    var y = -tile
    while (y < size.height + tile) {
        var x = -tile + offX
        while (x < size.width + tile) {
            // 虚线波（向上），基线下移 40/80/.../200
            for (base in 40..200 step 40) {
                val path = Path().apply {
                    moveTo(x, y + base * u)
                    quadraticBezierTo(x + 60f * u, y + (base - 30) * u, x + 120f * u, y + base * u)
                    quadraticBezierTo(x + 180f * u, y + (base + 30) * u, x + 240f * u, y + base * u)
                }
                drawPath(path, brush, alpha = alpha * 0.7f, style = Stroke(stroke, pathEffect = dash))
            }
            // 实线波（向下），基线下移 60/100/.../220
            for (base in 60..220 step 40) {
                val path = Path().apply {
                    moveTo(x, y + base * u)
                    quadraticBezierTo(x + 60f * u, y + (base + 30) * u, x + 120f * u, y + base * u)
                    quadraticBezierTo(x + 180f * u, y + (base - 30) * u, x + 240f * u, y + base * u)
                }
                drawPath(path, brush, alpha = alpha * 0.85f, style = Stroke(stroke))
            }
            x += tile
        }
        y += tile
    }
}

private fun DrawScope.drawGeometric(brush: Brush, alpha: Float) {
    val u = 1.dp.toPx()
    val tile = 160f * u
    val diamond = Path()
    val triangles = List(4) { Path() }
    var y = -tile
    while (y < size.height + tile) {
        var x = -tile
        while (x < size.width + tile) {
            diamond.rewind()
            diamond.moveTo(x + 80f * u, y + 10f * u)
            diamond.lineTo(x + 150f * u, y + 80f * u)
            diamond.lineTo(x + 80f * u, y + 150f * u)
            diamond.lineTo(x + 10f * u, y + 80f * u)
            diamond.close()
            drawPath(diamond, brush, alpha = alpha * 0.9f, style = Stroke(1.5f * u))
            drawCircle(brush, 26f * u, Offset(x + 80f * u, y + 80f * u), alpha = alpha * 0.4f)

            triangles[0].rewind()
            triangles[0].moveTo(x, y)
            triangles[0].lineTo(x + 80f * u, y)
            triangles[0].lineTo(x, y + 80f * u)
            triangles[0].close()
            triangles[1].rewind()
            triangles[1].moveTo(x + 160f * u, y)
            triangles[1].lineTo(x + 80f * u, y)
            triangles[1].lineTo(x + 160f * u, y + 80f * u)
            triangles[1].close()
            triangles[2].rewind()
            triangles[2].moveTo(x, y + 160f * u)
            triangles[2].lineTo(x + 80f * u, y + 160f * u)
            triangles[2].lineTo(x, y + 80f * u)
            triangles[2].close()
            triangles[3].rewind()
            triangles[3].moveTo(x + 160f * u, y + 160f * u)
            triangles[3].lineTo(x + 80f * u, y + 160f * u)
            triangles[3].lineTo(x + 160f * u, y + 80f * u)
            triangles[3].close()
            triangles.forEach { drawPath(it, brush, alpha = alpha * 0.25f) }

            drawCircle(brush, 12f * u, Offset(x, y + 80f * u), alpha = alpha * 0.6f, style = Stroke(1.2f * u))
            drawCircle(brush, 12f * u, Offset(x + 160f * u, y + 80f * u), alpha = alpha * 0.6f, style = Stroke(1.2f * u))
            x += tile
        }
        y += tile
    }
}

private fun DrawScope.drawSakura(brush: Brush, alpha: Float, phase: Float) {
    val u = 1.dp.toPx()
    val tile = 180f * u
    val offX = phase * tile
    val offY = phase * tile
    // SVG 花瓣：M 0 0 C -5 -8 -8 -16 -3 -22 C -1 -24 0 -22.5 0 -21 C 0 -22.5 1 -24 3 -22 C 8 -16 5 -8 0 0 Z
    // 花瓣三次贝塞尔段（纯数据，渲染时按 translate/rotate/scale 变换）。
    val petalCubics = listOf(
        listOf(-5f to -8f, -8f to -16f, -3f to -22f),
        listOf(-1f to -24f, 0f to -22.5f, 0f to -21f),
        listOf(0f to -22.5f, 1f to -24f, 3f to -22f),
        listOf(8f to -16f, 5f to -8f, 0f to 0f),
    )
    val petals = listOf(
        SakuraPetal(35f, 30f, 25f, 0.85f, 0.85f),
        SakuraPetal(130f, 45f, -40f, 0.7f, 0.7f),
        SakuraPetal(85f, 115f, 70f, 0.95f, 0.9f),
        SakuraPetal(155f, 140f, -15f, 0.6f, 0.65f),
        SakuraPetal(25f, 145f, -75f, 0.75f, 0.75f),
    )
    val dots = listOf(
        Triple(95f, 35f, 1.5f), Triple(140f, 95f, 1.2f), Triple(55f, 90f, 1.5f),
    )

    var y = -tile + offY
    while (y < size.height + tile) {
        var x = -tile + offX
        while (x < size.width + tile) {
            petals.forEach { p ->
                val path = petalPath(x, y, p, u, petalCubics)
                drawPath(path, brush, alpha = alpha * p.opacity)
            }
            dots.forEach { (dx, dy, r) ->
                drawCircle(brush, r * u, Offset(x + dx * u, y + dy * u), alpha = alpha * 0.4f)
            }
            x += tile
        }
        y += tile
    }
}

private data class SakuraPetal(
    val tx: Float,
    val ty: Float,
    val rotation: Float,
    val scale: Float,
    val opacity: Float,
)

/** 将 SVG 花瓣的局部坐标按 translate/rotate/scale 变换到整屏坐标。 */
private fun petalPath(
    ox: Float,
    oy: Float,
    petal: SakuraPetal,
    u: Float,
    cubics: List<List<Pair<Float, Float>>>,
): Path {
    val rad = Math.toRadians(petal.rotation.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    fun px(lx: Float, ly: Float): Float =
        ox + (petal.tx * u) + petal.scale * u * (lx * cosA - ly * sinA)
    fun py(lx: Float, ly: Float): Float =
        oy + (petal.ty * u) + petal.scale * u * (lx * sinA + ly * cosA)

    return Path().apply {
        moveTo(px(0f, 0f), py(0f, 0f))
        cubics.forEach { seg ->
            cubicTo(
                px(seg[0].first, seg[0].second), py(seg[0].first, seg[0].second),
                px(seg[1].first, seg[1].second), py(seg[1].first, seg[1].second),
                px(seg[2].first, seg[2].second), py(seg[2].first, seg[2].second),
            )
        }
        close()
    }
}
