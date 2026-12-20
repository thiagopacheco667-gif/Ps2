package com.armsx2.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Shared pieces of the two console panels (owner, 17/12, editor "Biblioteca: app × editor", every change on Depois with
 * the panel material on Antes): the graphite Jogar/Continuar key, the round graphite keys and the top-lit disc tray.
 * Both screens draw them from here so they stay identical.
 */

internal val GraphiteTop = Color(0xFF2A3756)
internal val GraphiteMid = Color(0xFF1A2440)
internal val GraphiteBottom = Color(0xFF141C34)
internal val GraphiteInk = Color(0xFFCFE0FF)
/** The one grey for secondary texts (owner, 17/12, co4). */
internal val SecondaryGrey = Color(0xFF8A9BBD)
/** Year counts and play time, the same readable blue on both screens (co3). */
internal val CountBlue = Color(0xFF8CC0FF).copy(alpha = 0.8f)

internal val GraphiteBrush: Brush get() = Brush.verticalGradient(0f to GraphiteTop, 0.55f to GraphiteMid, 1f to GraphiteBottom)

/** A soft blurred shadow with the platform paint (a real blur, like the editor's box-shadow). */
internal fun DrawScope.softShadow(
    left: Float, top: Float, right: Float, bottom: Float, radius: Float, blur: Float, color: Color,
) {
    if (color.alpha <= 0f) return
    drawIntoCanvas { c ->
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.TRANSPARENT
            setShadowLayer(blur.coerceAtLeast(0.5f), 0f, 0f, color.toArgb())
        }
        c.nativeCanvas.drawRoundRect(left, top, right, bottom, radius, radius, p)
    }
}

/** A ring of [w] around the size, as a CSS spread box-shadow. */
private fun DrawScope.ring(w: Float, r: Float, color: Color) {
    drawRoundRect(color, Offset(-w, -w), Size(size.width + 2f * w, size.height + 2f * w), CornerRadius(r + w))
}

/**
 * The Jogar / Continuar key (pj4, bk, pk2): a graphite cap 52 dp tall, radius 12, seated in a thin dark ring with a
 * faint blue edge, a solid lip under it and a soft shadow. Pressed, it sinks 2 dp, the lip goes and the panel's edge
 * shows around it. 18 sp semibold, .06em, with a 13 dp play triangle.
 */
@Composable
internal fun GraphiteKey(
    label: String,
    showPlay: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    k: Float = 1f,
    focus: Modifier = Modifier,
    lightPress: Boolean = false,
    fontFamily: androidx.compose.ui.text.font.FontFamily = com.armsx2.ui.theme.NexusInter,
) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    // Jogar e Continuar (approved sound, 18/12): pressed, and 110 ms after it lets go, as the editor's pointerdown/up.
    var wasDown by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(down) {
        if (down) { wasDown = true; com.armsx2.NexusSons.botaoDown() }
        else if (wasDown) { wasDown = false; com.armsx2.NexusSons.botaoUp() }
    }
    if (lightPress) { LightPressKey(label, showPlay, onClick, modifier, k, focus, fontFamily, src, down); return }
    val press by animateFloatAsState(if (down) 1f else 0f, tween(80), label = "graphite-key")
    val r = 12.dp * k
    Row(
        modifier.height(52.dp * k)
            .graphicsLayer { translationY = 2.dp.toPx() * press }
            .drawBehind {
                val d = 1.dp.toPx(); val rr = r.toPx()
                // Rest: 3 dp dark ring + 1 dp faint blue; lip 3 dp; soft shadow. Pressed: the panel's edge
                // (#0A1328 · #03060D · #0E1830 · blue) shows around the sunk key.
                softShadow(0f, 4f * d, size.width, size.height + 4f * d, rr, 10f * d, Color(0xFF02060F).copy(alpha = 0.45f * (1f - press)))
                drawRoundRect(Color(0xFF0A1022).copy(alpha = 1f - press), Offset(0f, 3f * d * (1f - press)), size, CornerRadius(rr))
                ring(4f * d + 3f * d * press, rr, Color(0xFFAAC8FF).copy(alpha = 0.12f))
                if (press > 0f) {
                    ring(6f * d, rr, Color(0xFF0E1830).copy(alpha = press))
                    ring(4f * d, rr, Color(0xFF03060D).copy(alpha = press))
                }
                ring(3f * d, rr, if (press > 0.5f) Color(0xFF0A1328) else Color(0xFF050A16))
            }
            .then(focus)
            .clip(RoundedCornerShape(r))
            .background(GraphiteBrush)
            .drawWithContent {
                drawContent()
                val d = 1.dp.toPx()
                drawRect(Color(0xFF8CC0FF).copy(alpha = 0.18f), Offset.Zero, Size(size.width, d))
                drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height - 2f * d), Size(size.width, 2f * d))
            }
            .clickable(interactionSource = src, indication = null) {
                onClick()
            }
            .padding(horizontal = 18.dp * k),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showPlay) {
            PlayTriangle(13.dp * k, GraphiteInk)
            Spacer(Modifier.width(10.dp * k))
        }
        Text(label, fontSize = (18 * k).sp, letterSpacing = (18 * 0.06f * k).sp, fontWeight = FontWeight.SemiBold, color = GraphiteInk,
            maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusInter)
    }
}

/**
 * The approved press of Jogar / Continuar (owner, 17/12, item 7, option 2 "luz que apaga"): the key does not move; it
 * darkens (brightness .86), its top light turns into an inner shadow, the panel's ring around it grows from 3/4 to 4/5 dp,
 * and the label and the play icon go down 2 dp with it. In 0.12 s, back in 0.28 s. Same rest look as [GraphiteKey].
 * The editor's CSS: rest `0 0 0 3px #050A16, 0 0 0 4px rgba(170,200,255,.12), 0 3px 0 #0A1022, 0 4px 10px rgba(2,6,15,.45),
 * inset 0 1px 0 rgba(140,192,255,.18), inset 0 -2px 0 rgba(0,0,0,.35)`; pressed `0 0 0 4px #03060D, 0 0 0 5px
 * rgba(170,200,255,.16), 0 1px 2px rgba(2,6,15,.5), inset 0 2px 5px rgba(0,0,0,.38), inset 0 -1px 0 rgba(255,255,255,.06)`.
 */
@Composable
private fun LightPressKey(
    label: String, showPlay: Boolean, onClick: () -> Unit, modifier: Modifier, k: Float, focus: Modifier,
    fontFamily: androidx.compose.ui.text.font.FontFamily, src: MutableInteractionSource, down: Boolean,
) {
    val press by animateFloatAsState(
        if (down) 1f else 0f,
        if (down) tween(120, easing = androidx.compose.animation.core.LinearOutSlowInEasing)
        else tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "graphite-key-light",
    )
    val r = 12.dp * k
    Row(
        modifier.height(52.dp * k)
            .drawBehind {
                val d = 1.dp.toPx(); val rr = r.toPx(); val q = 1f - press
                softShadow(0f, (4f * q + 1f * press) * d, size.width, size.height + (4f * q + 1f * press) * d, rr, (10f * q + 2f * press) * d,
                    Color(0xFF02060F).copy(alpha = 0.45f + 0.05f * press))
                drawRoundRect(Color(0xFF0A1022).copy(alpha = q), Offset(0f, 3f * d * q), size, CornerRadius(rr))
                ring((4f + press) * d, rr, Color(0xFFAAC8FF).copy(alpha = 0.12f + 0.04f * press))
                ring((3f + press) * d, rr, lerpColor(Color(0xFF050A16), Color(0xFF03060D), press))
            }
            .then(focus)
            .clip(RoundedCornerShape(r))
            .background(GraphiteBrush)
            .drawWithContent {
                drawContent()
                val d = 1.dp.toPx(); val q = 1f - press
                drawRect(Color(0xFF8CC0FF).copy(alpha = 0.18f * q), Offset.Zero, Size(size.width, d))
                drawRect(Color.Black.copy(alpha = 0.35f * q), Offset(0f, size.height - 2f * d), Size(size.width, 2f * d))
                if (press > 0f) {
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f * press), Color.Transparent), endY = 5f * d), Offset.Zero, Size(size.width, 7f * d))
                    drawRect(Color.White.copy(alpha = 0.06f * press), Offset(0f, size.height - d), Size(size.width, d))
                    // brightness(.86)
                    drawRect(Color.Black.copy(alpha = 0.14f * press))
                }
            }
            .clickable(interactionSource = src, indication = null) {
                onClick()
            }
            .padding(horizontal = 18.dp * k),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.graphicsLayer { translationY = 2.dp.toPx() * press }, verticalAlignment = Alignment.CenterVertically) {
            // The graphite keys stay out of the 12 tones (owner, 19/12, item 9).
            if (showPlay) {
                PlayTriangle(13.dp * k, GraphiteInk)
                Spacer(Modifier.width(10.dp * k))
            }
            Text(label, fontSize = (18 * k).sp, letterSpacing = (18 * 0.06f * k).sp, fontWeight = FontWeight.SemiBold, color = GraphiteInk,
                maxLines = 1, softWrap = false, fontFamily = fontFamily)
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

@Composable
internal fun PlayTriangle(size: Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        drawPath(Path().apply { moveTo(7f * u, 4f * u); lineTo(20f * u, 12f * u); lineTo(7f * u, 20f * u); close() }, color)
    }
}

/**
 * A round (or pill) graphite key: the Library's search/sort keys (40 dp) and the Recentes/Favoritos/Todos buttons
 * (32 dp), and the Home's search key (44 dp, co5). A 2 dp dark ring and a 1 dp blue edge; [selected] lights the edge
 * and adds a soft inner and outer glow. The touch area is [touch] wide/tall around it.
 */
@Composable
internal fun RoundGraphiteKey(
    size: Dp,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = size,
    ringAlpha: Float = 0.16f,
    selected: Boolean = false,
    touch: Dp = 48.dp,
    touchWidth: Dp = touch,
    /** Nexus2 (20/12): an approved editor sound in place of the generic click (the years, the sort key). */
    sound: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val sel by animateFloatAsState(if (selected) 1f else 0f, tween(250), label = "round-key")
    val shape = RoundedCornerShape(size / 2)
    Box(
        modifier.height(maxOf(touch, size)).width(if (width == size) maxOf(touchWidth, size) else width + 12.dp)
            .clickable(onClickLabel = label) { if (sound != null) sound() else com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(size).width(width)
                .drawBehind {
                    val d = 1.dp.toPx(); val rr = size.toPx() / 2f
                    if (sel > 0f) softShadow(0f, 0f, this.size.width, this.size.height, rr, 12f * d, Color(0xFF3C8CFF).copy(alpha = 0.30f * sel))
                    ring(3f * d, rr, Color(0xFFAAC8FF).copy(alpha = ringAlpha + (0.32f - ringAlpha) * sel))
                    ring(2f * d, rr, Color(0xFF04080F))
                }
                .clip(shape)
                .background(GraphiteBrush)
                .drawWithContent {
                    drawContent()
                    drawRect(Color.White.copy(alpha = 0.10f), Offset.Zero, Size(this.size.width, 1.dp.toPx()))
                    if (sel > 0f) drawRoundRect(Brush.radialGradient(0.55f to Color.Transparent, 1f to Color(0xFF8CC0FF).copy(alpha = 0.30f * sel),
                        center = center, radius = this.size.maxDimension / 2f), cornerRadius = CornerRadius(this.size.height / 2f))
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * The disc tray lit from above (ps2), the same on both screens: the well's shadow falls from the top lip, a faint lit
 * lower lip, and a fixed highlight over the disc (it does not turn with it). Call [drawTopLitWell] behind the disc and
 * [drawTopLitHighlight] over it, [inset] in px from the tray's edge.
 */
internal fun DrawScope.drawTopLitWell() {
    val r = size.minDimension / 2f
    drawCircle(Brush.radialGradient(0f to Color(0xFF0B1428), 0.80f to Color(0xFF070E1E), 0.93f to Color(0xFF03060D), 1f to Color(0xFF010205), radius = r), r)
    // inset 0 4px 6px rgba(0,0,0,.85): the top lip's shadow inside the well.
    drawCircle(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.85f), 1f to Color.Transparent, startY = 0f, endY = 10.dp.toPx()), r)
    // inset 0 -2px 3px rgba(140,180,240,.10): a faint lit lower lip inside; 0 1px 0 rgba(170,200,255,.10) outside.
    drawArc(Color(0xFF8CB4F0).copy(alpha = 0.10f), 30f, 120f, false, topLeft = Offset(1.5f.dp.toPx(), 1.5f.dp.toPx()),
        size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()), style = Stroke(2.dp.toPx()))
    drawArc(Color(0xFFAAC8FF).copy(alpha = 0.10f), 35f, 110f, false, topLeft = Offset(0f, 1.dp.toPx()), size = size, style = Stroke(1.dp.toPx()))
}

internal fun DrawScope.drawTopLitHighlight(inset: Float) {
    val r = size.minDimension / 2f - inset
    if (r <= 0f) return
    val c = center
    val top = Offset(c.x, c.y - r + 2f * r * 0.16f)
    // radial-gradient(60% 45% at 50% 16%, rgba(255,255,255,.15), transparent 70%)
    drawContext.canvas.save()
    val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    drawContext.canvas.clipPath(clip)
    withScaleY(0.45f / 0.60f, top) {
        val rr = 2f * r * 0.60f * 0.70f
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.15f), Color.Transparent), center = top, radius = rr), rr, top)
    }
    // linear-gradient(118deg, transparent 40%, rgba(255,255,255,.09) 47%, transparent 54%)
    val a = Math.toRadians(118.0 - 90.0)
    val dx = (kotlin.math.cos(a) * r).toFloat(); val dy = (kotlin.math.sin(a) * r).toFloat()
    drawRect(Brush.linearGradient(0.40f to Color.Transparent, 0.47f to Color.White.copy(alpha = 0.09f), 0.54f to Color.Transparent,
        start = Offset(c.x - dx, c.y - dy), end = Offset(c.x + dx, c.y + dy)))
    drawContext.canvas.restore()
    // inset 0 1px 0 rgba(255,255,255,.18), inset 0 -1px 0 rgba(0,0,0,.5): a lit top rim and a dark bottom rim.
    val tl = Offset(c.x - r, c.y - r); val sz = Size(2f * r, 2f * r); val w = 1.dp.toPx()
    drawArc(Color.White.copy(alpha = 0.18f), 200f, 140f, false, topLeft = tl + Offset(0f, w / 2f), size = sz, style = Stroke(w))
    drawArc(Color.Black.copy(alpha = 0.5f), 20f, 140f, false, topLeft = tl - Offset(0f, w / 2f), size = sz, style = Stroke(w))
}

private inline fun DrawScope.withScaleY(sy: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.translate(pivot.x, pivot.y)
    drawContext.canvas.scale(1f, sy)
    drawContext.canvas.translate(-pivot.x, -pivot.y)
    block()
    drawContext.canvas.restore()
}

/** The start and end of a CSS `linear-gradient(<deg>deg, …)` over this draw area. */
internal fun DrawScope.cssGradientLine(deg: Float): Pair<Offset, Offset> {
    val a = Math.toRadians(deg.toDouble())
    val sx = kotlin.math.sin(a).toFloat(); val cy = -kotlin.math.cos(a).toFloat()
    val half = (kotlin.math.abs(size.width * sx) + kotlin.math.abs(size.height * cy)) / 2f
    val c = center
    return Offset(c.x - sx * half, c.y - cy * half) to Offset(c.x + sx * half, c.y + cy * half)
}

/**
 * The film over a cover's art, the same on both screens (cq1, cq2): a short top light, one sharp diagonal line at
 * 118° (the panel's light) instead of a haze, and a faint shade at the bottom.
 */
internal fun DrawScope.drawCoverFilm() {
    drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.07f), 0.07f to Color.White.copy(alpha = 0.015f), 0.14f to Color.Transparent))
    val (s, e) = cssGradientLine(118f)
    val glass = Color(0xFFF0F7FF)
    drawRect(Brush.linearGradient(0.31f to Color.Transparent, 0.35f to glass.copy(alpha = 0.035f), 0.375f to glass.copy(alpha = 0.10f),
        0.40f to glass.copy(alpha = 0.035f), 0.44f to Color.Transparent, start = s, end = e))
    drawRect(Brush.verticalGradient(0.84f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.15f)))
}

/** Time played for both panels (pj5): "19 min", "1 h 5 min", "2 h". */
internal fun panelTime(seconds: Long): String {
    val h = seconds / 3600L; val m = (seconds % 3600L) / 60L
    return when {
        h > 0L && m > 0L -> "$h h $m min"
        h > 0L -> "$h h"
        else -> "${m.coerceAtLeast(1L)} min"
    }
}

/** The play-time line, written the same on both screens (hm, pj5, co3): a small clock and "19 min de jogo" (or
 *  "Não jogado") in the readable blue, 11 sp, never uppercase. Always 14 dp tall. */
@Composable
internal fun PlayTimeLine(seconds: Long, modifier: Modifier = Modifier, k: Float = 1f) {
    Row(modifier.heightIn(min = 14.dp * k), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp * k)) {
            val u = size.width / 24f
            val st = Stroke(2.4f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            // The faint blue reads as the grey at this size (owner, 19/12, item 6); the interface face (item 2).
            drawCircle(SecondaryGrey, 9f * u, center, style = st)
            drawPath(Path().apply { moveTo(12f * u, 7f * u); lineTo(12f * u, 12f * u); lineTo(15f * u, 14f * u) }, SecondaryGrey, style = st)
        }
        Spacer(Modifier.width(4.dp * k))
        Text(
            if (seconds > 0) com.armsx2.i18n.str("nexus.library.playedFor").replace("{time}", panelTime(seconds)) else com.armsx2.i18n.str("nexus.home.notPlayed"),
            fontSize = (11 * k).sp, color = SecondaryGrey, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed,
        )
    }
}

/**
 * The console screens (Início, Biblioteca) are drawn to the editor's measures, so their text stays at the editor's
 * size whatever the phone's font size (owner's video, 17/12: with a larger system font the Continuar key was squeezed
 * and the panel lines spread apart). The app's own text-size slider (Sistema) still applies.
 */
@Composable
internal fun DesignText(content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalDensity.current
    val system = androidx.compose.ui.platform.LocalConfiguration.current.fontScale.takeIf { it > 0f } ?: 1f
    val fs = (base.fontScale / system).coerceAtLeast(0.5f)
    // Lines at the type's own height (owner's photo, 17/12): the theme's default text style carries a 24 sp line
    // height, so every small text without its own took 24 sp — the panel's lines spread and squeezed the key.
    val style = androidx.compose.material3.LocalTextStyle.current.copy(lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified)
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, fs),
        androidx.compose.material3.LocalTextStyle provides style,
    ) { content() }
}
