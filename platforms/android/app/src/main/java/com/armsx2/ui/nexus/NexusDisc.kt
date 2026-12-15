package com.armsx2.ui.nexus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.armsx2.GameInfo
import com.armsx2.ui.common.GameCoverArt

/**
 * Nexus2's PS2 disc, shared by the Home and the in-game menu.
 *
 * The official label scan when the disc set has this game ([com.armsx2.DiscArt]) — it carries its own
 * hub and PlayStation 2 print, so only a fixed light and a thin rim go over it — otherwise the box art
 * made into a disc with a drawn hub. The art turns; the light does not (a real disc turns under the
 * room's light), which is most of what makes it read as a physical object.
 *
 * [angle] is read in the draw phase only (graphicsLayer), so a spinning disc never recomposes.
 */
@Composable
fun NexusDisc(game: GameInfo, size: Dp, angle: () -> Float, modifier: Modifier = Modifier, trayStyle: Boolean = false) {
    val ctx = LocalContext.current
    // trayStyle (Home's console tray, owner's editor v87): the official disc scan when there is one (the cover art
    // otherwise), finished like the editor — moulded ring, rainbow, fixed light, frosted clear hub, matte spindle.
    val discUrl = remember(game.serial) { com.armsx2.DiscArt.urlFor(ctx, game.serial) }
    var official by remember(discUrl) { mutableStateOf(false) }
    // The Archive sometimes answers slowly or with a 503 when several discs are asked at once: try
    // again a couple of times, a little later each time, before settling for the box-art disc.
    var attempt by remember(discUrl) { androidx.compose.runtime.mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The flat front scan for the box-art disc (a custom cover first, as everywhere else); the 3D
    // case only if that fails.
    val flatModel = remember(game.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(ctx, game) }.getOrNull() ?: game.flatCoverUrl
    }
    var flatFailed by remember(flatModel) { mutableStateOf(flatModel == null) }
    // A soft contact shadow under the disc: static, drawn once, no animation cost.
    // In the tray the cavity gives the depth: a tight contact shadow only (a wide one read as a thick black ring).
    Box(modifier.size(size).shadow(if (trayStyle) 2.dp else 6.dp, CircleShape), contentAlignment = Alignment.Center) {
        // The official scan already has its edge and hub: nothing dark behind it (that showed as a
        // second ring through the scan's soft, half-transparent edge).
        Box(Modifier.fillMaxSize().clip(CircleShape).background(if (official) Color.Transparent else Color(0xFF1A2236))) {
            if (!official) {
                if (!flatFailed) {
                    // Centre square of the front scan, cropped (never stretched) into the circle.
                    coil.compose.AsyncImage(
                        model = flatModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onError = { flatFailed = true },
                        modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle() },
                    )
                    if (trayStyle) {
                        // Frosted clear hub (editor: backdrop blur 1.2 px, saturation .6): the same art, blurred and
                        // desaturated, seen only inside the hub circle.
                        val hub = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                            val r = sz.minDimension * 0.15f
                            addOval(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset(sz.width / 2f, sz.height / 2f), r))
                        }
                        Box(Modifier.fillMaxSize().clip(hub)) {
                            coil.compose.AsyncImage(
                                model = flatModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.6f) }),
                                modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle() }
                                    .blur(size * 0.012f, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
                            )
                        }
                    }
                } else {
                    // Last resort: the 3D case, enlarged so its spine falls outside the circle.
                    GameCoverArt(
                        game,
                        Modifier.fillMaxSize().graphicsLayer { rotationZ = angle(); scaleX = 1.45f; scaleY = 1.45f },
                    )
                }
            }
            if (discUrl != null) {
                coil.compose.AsyncImage(
                    model = remember(discUrl, attempt) {
                        coil.request.ImageRequest.Builder(ctx).data(discUrl).setParameter("try", attempt, memoryCacheKey = null).build()
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { official = true },
                    onError = {
                        if (attempt < 3) scope.launch {
                            kotlinx.coroutines.delay(1500L * (attempt + 1))
                            attempt++
                        }
                    },
                    // A hair larger than the circle: the scans are 256×254, so the clip trims the
                    // soft edge evenly instead of leaving a sliver at top and bottom.
                    modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle(); val sc = if (trayStyle) 1.03f else 1.02f; scaleX = sc; scaleY = sc },
                )
                if (trayStyle && official) {
                    // The scan's printed hub, seen through a lighter frost (editor: blur .6 px).
                    val hub = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                        addOval(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset(sz.width / 2f, sz.height / 2f), sz.minDimension * 0.13f))
                    }
                    Box(Modifier.fillMaxSize().clip(hub)) {
                        coil.compose.AsyncImage(
                            model = discUrl, contentDescription = null, contentScale = ContentScale.Fit,
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.6f) }),
                            modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle(); scaleX = 1.03f; scaleY = 1.03f }
                                .blur(size * 0.006f, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
                        )
                    }
                }
            }
        }
        // Fixed light (the disc turns under it): a soft diagonal sheen, two faint streaks and the
        // barest rainbow of a pressed disc's surface.
        Canvas(Modifier.fillMaxSize().clip(CircleShape)) {
            val d = this.size.minDimension
            drawRect(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = if (official) 0.12f else 0.20f), Color.Transparent, Color.White.copy(alpha = 0.04f)),
                    start = Offset.Zero, end = Offset(d, d),
                ),
            )
            drawRect(
                Brush.sweepGradient(
                    listOf(
                        Color.Transparent, Color.White.copy(alpha = 0.09f), Color.Transparent,
                        Color(0xFF7FD8FF).copy(alpha = 0.05f), Color(0xFFB98CFF).copy(alpha = 0.05f), Color.Transparent,
                        Color.White.copy(alpha = 0.06f), Color.Transparent, Color(0xFFFFE08A).copy(alpha = 0.04f), Color.Transparent,
                    ),
                    center = center,
                ),
            )
            if (trayStyle) {
                // The pressed disc's rainbow, as in the editor (two bands, screen-blended over the art).
                val t = Color.Transparent
                drawRect(
                    Brush.sweepGradient(
                        0f to t, 0.10f to t, 0.13f to Color(0xFFFF50A0).copy(alpha = 0.28f), 0.16f to Color(0xFFFFE65A).copy(alpha = 0.28f),
                        0.19f to Color(0xFF50FFB4).copy(alpha = 0.24f), 0.22f to Color(0xFF50A0FF).copy(alpha = 0.28f), 0.28f to t, 0.60f to t,
                        0.63f to Color(0xFFFF50A0).copy(alpha = 0.20f), 0.70f to Color(0xFF50A0FF).copy(alpha = 0.20f), 0.76f to t, 1f to t,
                        center = center,
                    ),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Screen,
                )
            }
        }
        if (!official || trayStyle) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                val d = this.size.minDimension
                if (trayStyle) {
                    // Clear-plastic hub (the art shows matte through it), a thin stacking ring, the dark hole and a
                    // matte spindle — as in the editor.
                    // Over the official scan the hub is lighter, so its own printed centre still shows (editor v87).
                    val hr = d * (if (official) 0.13f else 0.15f); val f = if (official) 0.6f else 1f
                    drawCircle(Brush.radialGradient(0f to Color.Transparent, 0.30f to Color.Transparent, 0.31f to Color(0xFFD2DEF0).copy(alpha = 0.30f * f),
                        0.62f to Color(0xFFD2DEF0).copy(alpha = 0.26f * f), 0.63f to Color.White.copy(alpha = 0.28f * (if (official) 0.8f else 1f)), 0.65f to Color.White.copy(alpha = 0.28f * (if (official) 0.8f else 1f)),
                        0.66f to Color(0xFFD2DEF0).copy(alpha = 0.20f * f), 0.96f to Color(0xFFD2DEF0).copy(alpha = 0.16f * f), 0.97f to Color.Black.copy(alpha = 0.30f), 1f to Color.Black.copy(alpha = 0.30f),
                        center = c, radius = hr), hr, c)
                    val h = d * 0.052f
                    drawCircle(Brush.radialGradient(0f to Color(0xFF1A202B), 0.38f to Color(0xFF1A202B), 0.40f to Color(0xFF0B0F16), 0.62f to Color(0xFF0B0F16),
                        0.64f to Color(0xFF202734), 0.72f to Color(0xFF202734), 0.74f to Color(0xFF090C12), 1f to Color(0xFF090C12), center = c, radius = h), h, c)
                    drawCircle(Color.Black.copy(alpha = 0.6f), h, c, style = Stroke(d * 0.008f))
                    drawCircle(Color.White.copy(alpha = 0.22f), radius = d / 2f - d * 0.006f, center = c, style = Stroke(d * 0.012f))
                    // The disc's moulded ring near the edge (owner, 15/12: "o esqueleto do CD"), as in the editor: a fine
                    // circle at 86 % of the radius, lit on its upper-left side and dark on the lower-right.
                    val rr = d / 2f * 0.863f
                    drawCircle(Brush.linearGradient(0f to Color.White.copy(alpha = 0.30f), 0.5f to Color.Black.copy(alpha = 0.15f), 1f to Color.Black.copy(alpha = 0.55f),
                        start = Offset(c.x - rr, c.y - rr), end = Offset(c.x + rr, c.y + rr)), rr, c, style = Stroke(d * 0.012f))
                    return@Canvas
                }
                // The clear inner ring of a PS2 disc, between the label and the hub.
                drawCircle(Color(0xFFB9C3D3).copy(alpha = 0.30f), radius = d * 0.2225f, center = c, style = Stroke(d * 0.065f))
                drawCircle(Color.White.copy(alpha = 0.35f), radius = d * 0.255f, center = c, style = Stroke(d * 0.006f))
                // Hub: solid white plastic, a thin dark stacking ring, the clamp ring, the hole.
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFF2F5F9), Color(0xFFE1E6EE), Color(0xFFCCD3DE)), center = c, radius = d * 0.19f),
                    radius = d * 0.19f, center = c,
                )
                drawCircle(Color(0xFF1B2433).copy(alpha = 0.85f), radius = d * 0.19f, center = c, style = Stroke(d * 0.018f))
                drawCircle(Color.White, radius = d * 0.115f, center = c, style = Stroke(d * 0.016f))
                drawCircle(Color(0xFF0A1430), radius = d * 0.0625f, center = c)
                drawCircle(Color(0xFF8C97A8).copy(alpha = 0.7f), radius = d * 0.0625f, center = c, style = Stroke(d * 0.008f))
                // Outer edge, once.
                drawCircle(Color.White.copy(alpha = 0.20f), radius = d / 2f - d * 0.006f, center = c, style = Stroke(d * 0.012f))
            }
        }
    }
}

/**
 * A disc set spinning and then coming to rest: turns at a steady speed for [spinMs], then slows
 * smoothly to a stop over [slowMs] (constant deceleration, so the speed at the hand-over is the same
 * and there is no jolt). The frame loop ends once it has stopped: nothing runs while the menu stays
 * open. Purely visual; it knows nothing about the emulator.
 */
@Composable
fun rememberSpinDownAngle(key: Any?, degPerSec: Float = 150f, spinMs: Long = 3000, slowMs: Long = 2600): () -> Float {
    val angle = remember(key) { mutableFloatStateOf(0f) }
    LaunchedEffect(key) {
        val w = degPerSec / 1000f // degrees per ms
        var start = -1L
        val total = spinMs + slowMs
        while (true) {
            val now = withFrameNanos { it } / 1_000_000L
            if (start < 0) start = now
            val t = now - start
            angle.floatValue = when {
                t <= spinMs -> w * t
                t < total -> {
                    val s = (t - spinMs).toFloat()
                    w * spinMs + w * (s - s * s / (2f * slowMs))
                }
                else -> w * spinMs + w * slowMs / 2f
            }
            if (t >= total) break
        }
    }
    return { angle.floatValue }
}
