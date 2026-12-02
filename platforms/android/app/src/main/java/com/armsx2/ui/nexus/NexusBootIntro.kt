package com.armsx2.ui.nexus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import kotlinx.coroutines.flow.first

/**
 * Nexus2 boot: drawn in the app (no video), so the logo can travel into the Home header instead of
 * cutting to it. Dark screen → soft blue light → the N revealed with depth and a light sweep →
 * NEXUS2 below → the name fades, the N flies to the header logo's exact place, loses its depth and
 * becomes the flat hexagon icon → NEXUS2 appears beside it → the dark falls away over the Home.
 *
 * Once per launch ([com.armsx2.BootSplashActivity] decides, as it did for the video). Everything
 * is one Canvas read in the draw phase: no recomposition per frame, nothing left running after.
 * Tap skips. If the header is not on screen (setup, a game opened directly), the logo fades in place.
 */
object NexusBoot {
    /** Overlay showing. Set before Main composes so the Home never flashes first. */
    val active = mutableStateOf(false)
    /** Home holds its own entrance until the logo has nearly arrived. */
    val holdHome = mutableStateOf(false)
    /** Header logo/name hidden while the travelling copy is the one on screen. */
    val coverHeader = mutableStateOf(false)
    internal val logoTarget = mutableStateOf<Rect?>(null)
    internal val nameTarget = mutableStateOf<Rect?>(null)

    fun start() { holdHome.value = true; coverHeader.value = true; active.value = true }
    internal fun finish() { holdHome.value = false; coverHeader.value = false; active.value = false }

    /** Waits (in an entrance effect) until the Home may animate in. */
    suspend fun awaitHome() { snapshotFlow { holdHome.value }.first { !it } }
}

/** The header logo: reports where it sits and stays hidden while the travelling logo is drawn. */
fun Modifier.bootLogoTarget(): Modifier = this
    .onGloballyPositioned { NexusBoot.logoTarget.value = it.boundsInWindow() }
    .graphicsLayer { alpha = if (NexusBoot.coverHeader.value) 0f else 1f }

fun Modifier.bootNameTarget(): Modifier = this
    .onGloballyPositioned { NexusBoot.nameTarget.value = it.boundsInWindow() }
    .graphicsLayer { alpha = if (NexusBoot.coverHeader.value) 0f else 1f }

/** Clears a target when the header leaves the screen, so a stale place is never flown to. */
@Composable
fun BootTargetsLifecycle() {
    DisposableEffect(Unit) { onDispose { NexusBoot.logoTarget.value = null; NexusBoot.nameTarget.value = null } }
}

private const val TOTAL = 5000f
private const val RELEASE = 4200f // Home entrance and the dark fading away
private const val HANDOFF = 4700f // the real header takes over

private fun seg(t: Float, a: Float, b: Float, eased: Boolean = true): Float {
    val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
    return if (eased) FastOutSlowInEasing.transform(x) else x
}

@Composable
fun NexusBootOverlay() {
    if (!NexusBoot.active.value) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(TOTAL, tween(TOTAL.toInt(), easing = LinearEasing))
        NexusBoot.finish()
    }
    LaunchedEffect(Unit) {
        snapshotFlow { t.value }.first { it >= RELEASE }
        NexusBoot.holdHome.value = false
        snapshotFlow { t.value }.first { it >= HANDOFF }
        NexusBoot.coverHeader.value = false
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val logo = painterResource(R.drawable.nexus_logo)
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    val bigName = remember(base) {
        measurer.measure(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFDCE6F5))) { append("NEXUS") }
                withStyle(SpanStyle(color = Color(0xFF7FB3FF), fontWeight = FontWeight.Normal)) { append("2") }
            },
            base.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = 12.sp),
        )
    }
    // Same text and style as the header's, so the hand-off is invisible.
    val smallName = remember(base) {
        measurer.measure(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFE8ECF7))) { append("NEXUS") }
                withStyle(SpanStyle(color = Color(0xFF7FB3FF), fontWeight = FontWeight.Medium)) { append("2") }
            },
            base.copy(fontSize = 18.sp, fontWeight = FontWeight.Light, letterSpacing = 6.sp),
            maxLines = 1,
        )
    }
    // The header logo's N (viewport 108) and hexagon, the shapes the 3D N flattens into.
    val nPath = remember { Path().apply { moveTo(43f, 66f); lineTo(43f, 42f); lineTo(65f, 66f); lineTo(65f, 42f) } }
    val hexPath = remember {
        Path().apply { moveTo(54f, 25f); lineTo(79f, 39.5f); lineTo(79f, 68.5f); lineTo(54f, 83f); lineTo(29f, 68.5f); lineTo(29f, 39.5f); close() }
    }
    val hexLen = remember { PathMeasure().apply { setPath(hexPath, false) }.length }

    Canvas(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(Unit) { detectTapGestures { NexusBoot.finish() } },
    ) {
        val now = t.value
        val dark = 1f - seg(now, RELEASE, RELEASE + 600f)
        val target = NexusBoot.logoTarget.value?.translate(-origin.x, -origin.y)
        val nameRect = NexusBoot.nameTarget.value?.translate(-origin.x, -origin.y)

        // Intro placement: N about 30% of the short side, a little above centre.
        val u0 = size.minDimension * 0.30f / 24f
        val introC = Offset(size.width / 2f, size.height / 2f - 26.dp.toPx())
        val fly = if (target != null) seg(now, 3300f, 4400f) else 0f
        val u = if (target != null) u0 + (target.width / 108f - u0) * fly else u0
        val c = if (target != null) lerpOffset(introC, target.center, fly) else introC
        val gone = if (target == null) seg(now, 3300f, 4100f) else 0f // no header: fade in place

        drawRect(Color(0xFF02040A), alpha = dark)
        val glow = seg(now, 0f, 900f) * (1f - fly) * dark
        if (glow > 0f) drawCircle(
            Brush.radialGradient(listOf(Color(0xFF3C6EC8).copy(alpha = 0.38f), Color.Transparent), center = introC, radius = size.minDimension * 0.75f),
            radius = size.minDimension * 0.75f, center = introC, alpha = glow,
        )

        val reveal = seg(now, 400f, 1800f)
        val logoAlpha = reveal * (1f - gone)
        val flatIn = seg(now, 4000f, 4400f) // the real icon taking over the drawn one
        val outAfter = 1f - seg(now, HANDOFF, HANDOFF + 250f)
        val scale = (0.9f + 0.1f * reveal)
        val depth = reveal * (1f - fly) * 4.2f // in viewport units
        val sw = 7.5f + (6f - 7.5f) * fly

        // Viewport (108) → screen: centred on c, u px per unit.
        fun drawN(block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
            val k = u * scale
            withTransform({ translate(c.x - 54f * k, c.y - 54f * k); scale(k, k, Offset.Zero) }) { block() }
        }

        if (logoAlpha > 0f) drawN {
            val a3d = logoAlpha * (1f - flatIn) * outAfter
            if (a3d > 0f) {
                // Extrusion: the N repeated back along a slant, darkening with depth.
                val steps = 14
                for (i in steps downTo 1) {
                    val f = i / steps.toFloat()
                    translate(depth * 0.8f * f, depth * 0.95f * f) {
                        drawPath(nPath, lerp(Color(0xFF2E3F63), Color(0xFF0C1322), f), alpha = a3d,
                            style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                // Thin blue rim, then the blue-grey metal face, then a light sweep across it.
                drawPath(nPath, Color(0xFF7FB3FF), alpha = a3d * 0.55f, style = Stroke(sw + 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(
                    nPath,
                    Brush.linearGradient(listOf(Color(0xFFD6DEEC), Color(0xFF8D9BB8), Color(0xFF5B6A8A)), start = Offset(43f, 38f), end = Offset(65f, 70f)),
                    alpha = a3d, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val sweep = seg(now, 1100f, 2400f, eased = false)
                if (sweep in 0.001f..0.999f) {
                    val x = 20f + 70f * sweep
                    drawPath(
                        nPath,
                        Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), start = Offset(x - 9f, 36f), end = Offset(x + 9f, 72f)),
                        alpha = a3d, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            // The hexagon of the header icon traces itself around the N while it travels.
            val hex = if (target != null) seg(now, 3500f, 4300f) else 0f
            if (hex > 0f && flatIn < 1f) {
                val part = Path()
                PathMeasure().apply { setPath(hexPath, false); getSegment(0f, hexLen * hex, part, true) }
                drawPath(part, Color(0xFF6FA8FF), alpha = (1f - flatIn) * logoAlpha, style = Stroke(4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // The real header icon (same drawable, same rounded clip) fading in at the end of the flight.
        if (target != null && flatIn > 0f) {
            val a = flatIn * outAfter
            val s = 108f * u
            val tl = Offset(c.x - s / 2f, c.y - s / 2f)
            val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(tl, Size(s, s)), CornerRadius(10.dp.toPx() * s / target.width))) }
            clipPath(clip) { translate(tl.x, tl.y) { with(logo) { draw(Size(s, s), alpha = a) } } }
        }

        // NEXUS2 under the N, then gone before the flight.
        val nameA = seg(now, 1700f, 2400f) * (1f - seg(now, 3000f, 3400f)) * (1f - gone)
        if (nameA > 0f) {
            val y = introC.y + 13f * u0 + 22.dp.toPx() + (1f - seg(now, 1700f, 2400f)) * 10.dp.toPx()
            drawText(bigName, topLeft = Offset(introC.x - bigName.size.width / 2f, y), alpha = nameA)
            val lineY = y + bigName.size.height + 14.dp.toPx()
            val half = size.width * 0.32f * seg(now, 1800f, 2700f)
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF4F86E0), Color.Transparent), startX = introC.x - half, endX = introC.x + half),
                Offset(introC.x - half, lineY), Offset(introC.x + half, lineY), strokeWidth = 1.5.dp.toPx(), alpha = nameA,
            )
        }

        // The header's NEXUS2 beside the icon, then the real one takes over.
        if (target != null && nameRect != null) {
            val a = seg(now, 4350f, 4650f) * outAfter
            if (a > 0f) drawText(smallName, topLeft = Offset(nameRect.left - 8.dp.toPx() * (1f - a), nameRect.top), alpha = a)
        }
    }
}
