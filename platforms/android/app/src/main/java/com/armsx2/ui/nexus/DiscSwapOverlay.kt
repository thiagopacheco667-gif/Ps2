package com.armsx2.ui.nexus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/**
 * Nexus2: a short scene when the disc is swapped from the in-game menu — the chosen disc drops into a
 * console's slot, the slot lights, and the disc is shown spinning while the game reads it. About 2.7 s,
 * over the running game; it takes no touches and knows nothing about the swap itself (which runs at
 * the same time). The console is drawn here, a plain dark box with ridges: no logo, no real product.
 */
object DiscSwapAnim {
    val game = mutableStateOf<GameInfo?>(null)
    private var seq = 0
    val run = mutableStateOf(0)
    fun play(g: GameInfo) { game.value = g; run.value = ++seq }
}

@Composable
fun DiscSwapOverlay() {
    val g = DiscSwapAnim.game.value ?: return
    val run by DiscSwapAnim.run
    val veil = remember(run) { Animatable(0f) }
    val drop = remember(run) { Animatable(0f) }   // 0 above the console → 1 inside the slot
    val glow = remember(run) { Animatable(0f) }
    val spin = remember(run) { Animatable(0f) }    // degrees of the small reading disc
    LaunchedEffect(run) {
        coroutineScope {
            veil.animateTo(1f, tween(260))
            drop.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
            val s = async { spin.animateTo(720f, tween(1500, easing = LinearEasing)) }
            glow.animateTo(1f, tween(260))
            delay(900)
            veil.animateTo(0f, tween(420))
            s.cancel()
        }
        DiscSwapAnim.game.value = null
    }
    val accent = Color(0xFF8CC0FF)
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = veil.value }.background(Color(0xFF050B1C).copy(alpha = 0.82f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 300.dp, height = 220.dp), contentAlignment = Alignment.TopCenter) {
                // The disc: falls into the slot, flattening as it goes in (seen from the front).
                val d = drop.value
                NexusDisc(
                    g, 112.dp, { d * 540f },
                    Modifier
                        .offset(y = (d * 81).dp) // ends centred on the slot (console top at 130 dp + slot at 8%)
                        .graphicsLayer {
                            scaleY = 1f - 0.88f * d
                            scaleX = 1f - 0.12f * d
                            alpha = if (d < 0.96f) 1f else (1f - (d - 0.96f) / 0.04f).coerceIn(0f, 1f)
                        },
                )
                // The console, in front of the disc's path below the slot.
                Canvas(Modifier.size(width = 280.dp, height = 84.dp).offset(y = 130.dp)) {
                    val w = size.width; val h = size.height
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF262A33), Color(0xFF14161C), Color(0xFF0C0D11))),
                        size = Size(w, h), cornerRadius = CornerRadius(10.dp.toPx()),
                    )
                    // Ridges across the top, like the fat console's grille.
                    for (i in 1..4) {
                        val y = h * 0.12f * i
                        drawLine(Color.White.copy(alpha = 0.05f), Offset(w * 0.06f, y), Offset(w * 0.94f, y), 1.dp.toPx())
                    }
                    // The slot: a dark line that lights in the accent as the disc goes in.
                    val slotY = h * 0.08f
                    drawRoundRect(Color.Black, Offset(w * 0.18f, slotY - 2.dp.toPx()), Size(w * 0.64f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                    drawRoundRect(accent.copy(alpha = 0.85f * glow.value), Offset(w * 0.18f, slotY - 1.dp.toPx()), Size(w * 0.64f, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
                    // Power light: green as it reads.
                    drawCircle(Color(0xFF5BD69B).copy(alpha = 0.25f + 0.75f * glow.value), 3.5.dp.toPx(), Offset(w * 0.9f, h * 0.72f))
                    drawCircle(Color(0xFF5BD69B).copy(alpha = 0.18f * glow.value), 9.dp.toPx(), Offset(w * 0.9f, h * 0.72f))
                }
            }
            // Reading: the disc turning, small, with the game's name.
            Box(Modifier.graphicsLayer { alpha = glow.value }, contentAlignment = Alignment.Center) {
                NexusDisc(g, 34.dp, { spin.value })
            }
            Spacer(Modifier.height(10.dp))
            Text(
                str("nexus.discs.reading"),
                modifier = Modifier.graphicsLayer { alpha = glow.value },
                fontSize = 10.sp, letterSpacing = 3.sp, fontWeight = FontWeight.SemiBold, color = accent,
            )
            Text(
                g.title,
                modifier = Modifier.graphicsLayer { alpha = glow.value },
                fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF),
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
    }
}
