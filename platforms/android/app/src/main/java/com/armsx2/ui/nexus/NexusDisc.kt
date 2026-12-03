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
fun NexusDisc(game: GameInfo, size: Dp, angle: () -> Float, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val discUrl = remember(game.serial) { com.armsx2.DiscArt.urlFor(ctx, game.serial) }
    var official by remember(discUrl) { mutableStateOf(false) }
    // The Archive sometimes answers slowly or with a 503 when several discs are asked at once: try
    // again a couple of times, a little later each time, before settling for the box-art disc.
    var attempt by remember(discUrl) { androidx.compose.runtime.mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF1A2236))) {
            if (!official) {
                // Enlarged so the box art's spine and transparent edges fall outside the circle.
                GameCoverArt(
                    game,
                    Modifier.fillMaxSize().graphicsLayer { rotationZ = angle(); scaleX = 1.45f; scaleY = 1.45f },
                )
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
                    modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle() },
                )
            }
        }
        // Fixed light: a soft diagonal sheen and two faint streaks across the surface.
        Canvas(Modifier.fillMaxSize().clip(CircleShape)) {
            val d = this.size.minDimension
            drawRect(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = if (official) 0.14f else 0.26f), Color.Transparent, Color.White.copy(alpha = 0.05f)),
                    start = Offset.Zero, end = Offset(d, d),
                ),
            )
            drawRect(
                Brush.sweepGradient(
                    listOf(
                        Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Transparent,
                        Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Transparent,
                    ),
                    center = center,
                ),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val d = this.size.minDimension
            if (!official) {
                // A real disc's centre: solid white hub, a thin dark stacking ring, the clamp ring, the hole.
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFF2F5F9), Color(0xFFE1E6EE), Color(0xFFCCD3DE)), center = c, radius = d * 0.19f),
                    radius = d * 0.19f, center = c,
                )
                drawCircle(Color(0xFF1B2433).copy(alpha = 0.85f), radius = d * 0.19f, center = c, style = Stroke(d * 0.018f))
                drawCircle(Color.White, radius = d * 0.115f, center = c, style = Stroke(d * 0.016f))
                drawCircle(Color(0xFF0A1430), radius = d * 0.0625f, center = c)
                drawCircle(Color(0xFF8C97A8).copy(alpha = 0.7f), radius = d * 0.0625f, center = c, style = Stroke(d * 0.008f))
            }
            // Outer rim.
            drawCircle(Color.White.copy(alpha = 0.22f), radius = d / 2f - d * 0.006f, center = c, style = Stroke(d * 0.012f))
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
fun rememberSpinDownAngle(key: Any?, degPerSec: Float = 220f, spinMs: Long = 3000, slowMs: Long = 2600): () -> Float {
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
