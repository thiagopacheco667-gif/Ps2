package com.armsx2.ui.nexus.cena

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import com.armsx2.EmuState
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Entering a game from the Início (owner, editor 22/12, "Impacto ao jogar: 1, Mergulho no disco"; "tá absurdo", his video of
 * the same day): the lid latches 430 ms after the tap with a jolt and a ring of light over the panel, the disc shoots off,
 * and the screen dives into its hole, which turns into the game's black. The Home itself is what grows (a layer over the
 * whole screen, [mergulhoTela]); the tray, the light and the hole are drawn over it at the same place and size.
 */
internal object Mergulho {
    /** The tap to the latch, and to the black. */
    const val IMP = 430f
    const val FIM = 1410f
    /** The game's black opening into the game. */
    const val SAI = 320f

    /** One dive: the tray's centre and one tray unit, the panel, all in root px; the disc and its angle; what opens the game. */
    class Voo(val centro: Offset, val u: Float, val painel: Rect, val arte: DiscoArte, val angulo: Float, val abre: () -> Unit) {
        val toque = System.nanoTime()
    }

    val voo = mutableStateOf<Voo?>(null)
    /** Milliseconds since the tap; [FIM] and beyond, the black. */
    val ms = mutableFloatStateOf(0f)
    /** Milliseconds since the game's screen was there behind the black, -1 before. */
    val saida = mutableFloatStateOf(-1f)

    fun comeca(v: Voo) { ms.floatValue = 0f; saida.floatValue = -1f; voo.value = v }

    /** Time since the latch while the Home is still in sight, else -1. */
    private fun imp(): Float = if (voo.value == null || ms.floatValue >= FIM) -1f else ms.floatValue - IMP

    /** One of the editor's dp in px (its tray is .919 of the console's). */
    fun f(v: Voo) = v.u / 0.919f

    fun z(i: Float) = seg(i, 330f, 980f)
    fun escala(i: Float) = 1f + 38f * z(i).pow(3.1f)
    fun tranco(i: Float) = if (i > 0f) exp(-i / 95f) * sin(i / 38f) * 5.5f else 0f
    /** The disc's angle and speed [i] ms after the latch, from [a0] at 40°/s, picking up 3.2°/s a millisecond up to 2000. */
    fun giro(a0: Float, i: Float): Pair<Float, Float> {
        val t = min(i, 612.5f)
        return (a0 + 0.04f * t + 0.0016f * t * t + 2f * max(0f, i - 612.5f)) to min(2000f, 40f + 3.2f * i)
    }

    /** The jolt of the panel beyond the screen's own, in px. */
    fun trancoPainel(): Float { val v = voo.value ?: return 0f; val i = imp(); return if (i > 0f) tranco(i) * 0.65f * f(v) else 0f }
    /** The bar goes as the light runs. */
    fun barra(): Float { val i = imp(); return if (voo.value == null) 1f else if (ms.floatValue >= FIM) (if (saida.floatValue >= 0f) 1f else 0f) else 1f - seg(i, 0f, 300f) }

    /** The whole screen's zoom at this moment: scale and where the tray's centre goes, or null at rest. */
    fun tela(w: Float, h: Float): Triple<Float, Offset, Voo>? {
        val v = voo.value ?: return null; val i = imp()
        if (i <= 0f) return null
        val q = eio(cl(z(i) * 1.25f))
        return Triple(escala(i), Offset(mix(v.centro.x, w / 2f, q), mix(v.centro.y, h / 2f, q) + tranco(i) * 0.35f * f(v)), v)
    }
}

/** The Home and its bar as one picture that the dive grows around the disc. */
internal fun Modifier.mergulhoTela(): Modifier = composed {
    val canto = remember { arrayOf(Offset.Zero) }
    this.onGloballyPositioned { canto[0] = it.positionInRoot() }
        .graphicsLayer {
            val (s, c, v) = Mergulho.tela(size.width, size.height) ?: return@graphicsLayer
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = s; scaleY = s
            translationX = (c.x - canto[0].x) - s * (v.centro.x - canto[0].x)
            translationY = (c.y - canto[0].y) - s * (v.centro.y - canto[0].y)
            // Once the disc covers the screen there is nothing of the Home left to draw.
            alpha = if (46f * v.u * s > kotlin.math.hypot(size.width, size.height)) 0f else 1f
        }
}

/** What the dive draws over the screen, [i] ms after the latch, in a box of [w] × [h] px. */
internal fun Pena.mergulho(pe: Pecas, v: Mergulho.Voo, i: Float, w: Float, h: Float) {
    val f = Mergulho.f(v); val z = Mergulho.z(i)
    val vw = w / f; val vh = h / f; val tx = v.centro.x / f; val ty = v.centro.y / f; val k = 0.919f
    save {
        c.scale(f, f)
        if (z > 0f) {
            val s = Mergulho.escala(i); val q = eio(cl(z * 1.25f))
            c.translate(mix(tx, vw / 2f, q), mix(ty, vh / 2f, q)); c.scale(s, s); c.translate(-tx, -ty)
        }
        c.translate(0f, Mergulho.tranco(i))
        val px = v.painel.left / f; val py = v.painel.top / f; val pw = v.painel.width / f; val ph = v.painel.height / f
        val al = cl(1f - i / 420f)
        if (al > 0f) {
            save {
                clipRr(px, py, pw, ph, 18.4f)
                val r = 40f + eo(cl(i / 420f)) * 330f
                circTraco(tx, ty, r, 26f, rgba(0x5A96FF, 0.26f * al), add = true)
                circTraco(tx, ty, r + 9f, 3f, rgba(0xBEDCFF, 0.55f * al), add = true)
                rect(px, py, pw, ph, rg(tx, ty, 30f, 150f, 0f to rgba(0x5A96FF, 0.42f * al), 1f to rgba(0x5A96FF, 0f)), add = true)
            }
            rrTraco(px + 0.6f, py + 0.6f, pw - 1.2f, ph - 1.2f, 18f, 1.6f, rgba(0xAAD2FF, 0.8f * al), add = true)
        }
        val rim = max(0.35f, exp(-i / 260f)) * (1f - seg(i, 520f, 760f) * 0.4f)
        val (a, vel) = Mergulho.giro(v.angulo, i)
        bandeja(pe, tx, ty, 99f * k, Bandeja(v.arte, a, vel, lid = if (z > 0f) null else MolaTampa.angulo(i + Mergulho.IMP), rim = rim, furo = if (z > 0f) mix(3f, 7f, cl(z * 3f)) else 0f))
        // The glass clears as the screen goes in.
        if (z > 0f && z < 0.4f) save { ga *= 1f - z / 0.4f; c.translate(tx, ty); tampa(pe, k, 0f) }
    }
    val preto = seg(i, 840f, 980f)
    if (preto > 0f) rect(0f, 0f, w, h, rgba(0, preto))
}

/** The dive over everything, at the Compose root: it runs the clock, opens the game under the black, then lifts it. */
@Composable
internal fun MergulhoOverlay() {
    val v = Mergulho.voo.value ?: return
    val ctx = LocalContext.current
    val pe = remember { Pecas(ctx, 1f) }
    LaunchedEffect(v) {
        try {
            launch { pe.preparaFechada() }
            // Counted from the tap, as the sound is.
            while (Mergulho.ms.floatValue < Mergulho.FIM) withFrameNanos { n ->
                Mergulho.ms.floatValue = ((n - v.toque) / 1e6f).coerceIn(0f, Mergulho.FIM)
            }
            v.abre()
            // The game's screen comes up behind the black; if it does not (a notice, no BIOS), the Home comes back.
            withTimeoutOrNull(1500) { androidx.compose.runtime.snapshotFlow { MainActivityRuntime.eState.value == EmuState.RUNNING }.first { it } }
            delay(60)
            var ini = -1L
            Mergulho.saida.floatValue = 0f
            while (Mergulho.saida.floatValue < Mergulho.SAI) withFrameNanos { n -> if (ini < 0L) ini = n; Mergulho.saida.floatValue = (n - ini) / 1e6f }
        } finally {
            if (Mergulho.voo.value === v) Mergulho.voo.value = null
            com.armsx2.NexusAmbient.theme(false)
        }
    }
    androidx.compose.foundation.Canvas(
        // Nothing under the dive takes a touch.
        Modifier.fillMaxSize().pointerInput(v) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        val t = Mergulho.ms.floatValue
        drawIntoCanvas { cv ->
            val q = Pena(cv.nativeCanvas, null)
            if (t >= Mergulho.FIM) q.rect(0f, 0f, size.width, size.height, rgba(0, 1f - cl(Mergulho.saida.floatValue / Mergulho.SAI)))
            else if (t > Mergulho.IMP) q.mergulho(pe, v, t - Mergulho.IMP, size.width, size.height)
        }
    }
}
