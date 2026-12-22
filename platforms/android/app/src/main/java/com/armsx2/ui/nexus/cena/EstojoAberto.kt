package com.armsx2.ui.nexus.cena

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.armsx2.GameInfo
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * The game's case open in the pause menu (owner, editor 22/12, "Estojo aberto: 2, Azul translúcido"): blue see-through
 * plastic; the front opens as a book, the disc loses speed over 2.5 s with a blue light around it and seats on its hub.
 * The editor's caseOpen, in its own units (dp): a box of 104 × 84.
 */

internal const val ESTOJO_W = 104f
internal const val ESTOJO_H = 84f
private const val CW = 55f
private const val CH = 78f
private const val HX = 47f
private const val CY0 = 3f
private const val TH = 140f
private const val DD = 49.5f
private const val DCX = HX + CW / 2f + 0.6f
private const val DCY = CY0 + CH / 2f

private val M_A = rgba(0x4268B8, 0.80f)
private val M_B = rgba(0x183068, 0.86f)
private val M_C = rgba(0x091432, 0.92f)
private val M_RIM = rgba(0xAAD2FF, 0.90f)
private val M_LIP = rgba(0x8CC0FF, 0.62f)

/** How long the disc takes to stop, and the small settle after it. */
internal const val PAUSA_MS = 2500f
private const val PAUSA_FIM = PAUSA_MS + 420f
private const val VOLTAS = 720f
/** The case shutting as the game comes back. */
internal const val FECHA_MS = 260f

/** The pause menu is on its way out: the case shuts. */
internal val PausaSaindo = androidx.compose.runtime.mutableStateOf(false)

/** The disc's angle and speed [ms] after the pause. */
internal fun giroPausa(ms: Float): Pair<Float, Float> {
    val p = cl(ms / PAUSA_MS); val q = 1f - p
    val a = VOLTAS * (1f - q.pow(2.4f)); val w = VOLTAS * 2.4f * q.pow(1.4f) / PAUSA_MS * 1000f
    val st = if (ms > PAUSA_MS && ms < PAUSA_FIM) sin((ms - PAUSA_MS) / 420f * PIf * 2f) * 2.6f * (1f - (ms - PAUSA_MS) / 420f) else 0f
    return (a + st) to (if (p < 1f) w else 0f)
}

/** The case's still parts, drawn once: the tray, the front, and the front's inside with the booklet. */
internal class EstojoTexturas(capa: Bitmap, s: Float) {
    private fun tex(s: Float, f: (Pena) -> Unit): Bitmap =
        Bitmap.createBitmap((CW * s).toInt().coerceAtLeast(1), (CH * s).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
            val c = Canvas(it); c.scale(it.width / CW, it.height / CH); f(Pena(c, null))
        }

    val base = tex(s) { x ->
        x.save {
            x.clipRr(0f, 0f, CW, CH, 2.4f)
            x.rect(0f, 0f, CW, CH, lg(0f, 0f, CW * 0.7f, CH, 0f to M_A, 0.45f to M_B, 1f to M_C))
            x.rrTraco(2.1f, 2.1f, CW - 4.2f, CH - 4.2f, 1.5f, 0.5f, rgba(0, 0.6f))
            x.rrTraco(2.55f, 2.55f, CW - 5.1f, CH - 5.1f, 1.3f, 0.35f, M_LIP)
            val cx = CW / 2f + 0.6f; val cy = CH / 2f; val r = DD / 2f + 1.1f
            // Finger notches above and below the well, half the size they were (owner, 22/12: "muito grandes").
            for (dy in floatArrayOf(-r, r)) {
                x.circ(cx, cy + dy, 3.2f, lg(0f, cy + dy - 3f, 0f, cy + dy + 3f, 0f to rgba(0, 0.75f), 1f to rgba(0, 0.35f)))
                x.arco(cx, cy + dy, 3.2f, 3.2f, 0.1f * PIf, 0.9f * PIf, 0.35f, M_LIP)
            }
            x.circ(cx, cy, r, rg(cx, cy - 1.5f, r * 0.72f, r, 0f to rgba(0x0A183C, 0.96f), 0.86f to rgba(0x060E26, 0.98f), 1f to hex(0x010204)))
            x.circTraco(cx, cy, r + 0.2f, 0.7f, lg(0f, cy - r, 0f, cy + r, 0f to rgba(0, 0.9f), 0.55f to rgba(0, 0.2f), 1f to M_RIM))
            x.rect(0f, 0f, 1.7f, CH, rgba(0, 0.45f))
            for (i in 0 until 9) x.rect(0.25f, 8f + i * 7.4f, 1.05f, 0.4f, M_LIP)
        }
        x.rrTraco(0.28f, 0.28f, CW - 0.56f, CH - 0.56f, 2.2f, 0.55f, lg(0f, 0f, CW, CH, 0f to M_RIM, 0.4f to M_LIP, 1f to rgba(0xC8DCFF, 0.10f)))
    }

    val frente = tex(s) { x -> x.estojo(capa, 0f, 0f, CW, CH, 2.2f, lombada = true) }

    val dentro = tex(s) { x ->
        x.save {
            x.clipRr(0f, 0f, CW, CH, 2.4f)
            x.rect(0f, 0f, CW, CH, lg(0f, 0f, CW, CH, 0f to M_A, 0.5f to M_B, 1f to M_C))
            x.rrTraco(1.6f, 1.6f, CW - 3.2f, CH - 3.2f, 1.4f, 0.35f, M_LIP)
            val bx = 4.2f; val by = 4.6f; val bw = CW - 8.6f; val bh = CH - 9.2f
            x.rr(bx, by, bw + 0.9f, bh + 0.5f, 0f, hex(0xE9ECF2), Sombra(rgba(0, 0.7f), 2.4f, 1f))
            x.rect(bx + bw + 0.4f, by + 0.3f, 0.25f, bh, hex(0xC3C9D6))
            x.capa(capa, bx, by, bw, bh)
            x.rect(bx, by, bw, bh, lg(bx, by, bx + bw, by + bh * 0.7f, 0f to rgba(0xFFFFFF, 0.20f), 0.36f to rgba(0xFFFFFF, 0.06f), 0.37f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0f)))
            x.rect(bx, by, 4f, bh, lg(bx, 0f, bx + 4f, 0f, 0f to rgba(0, 0.35f), 1f to rgba(0, 0f)))
            // The clips that hold the booklet.
            for (y in floatArrayOf(CH * 0.24f, CH * 0.76f)) {
                x.rr(0.9f, y - 3.4f, 6.4f, 6.8f, 1.6f, lg(0f, y - 3.4f, 0f, y + 3.4f, 0f to hex(0x5E8CDC), 1f to hex(0x1D3C7C)), Sombra(rgba(0, 0.7f), 1.2f, 0f))
                x.rrTraco(0.9f, y - 3.4f, 6.4f, 6.8f, 1.6f, 0.3f, M_LIP)
            }
        }
        x.rrTraco(0.28f, 0.28f, CW - 0.56f, CH - 0.56f, 2.2f, 0.55f, lg(0f, 0f, CW, CH, 0f to M_RIM, 0.4f to M_LIP, 1f to rgba(0xC8DCFF, 0.12f)))
    }
}

/** The front held by the hinge, in perspective; [th] in degrees: 0 closed over the tray, 180 flat open. */
private fun Pena.folha(t: EstojoTexturas, th: Float) {
    val a = rad(th); val dist = 520f; val mx = 52f; val my = DCY; val front = th < 90f
    val s = dist / (dist - CW * sin(a)); val xe = mx + (HX + CW * cos(a) - mx) * s
    val h0 = CH / 2f; val h1 = CH * s / 2f
    val im = if (front) t.frente else t.dentro
    if (kotlin.math.abs(xe - HX) > 0.05f) {
        val iw = im.width.toFloat(); val ih = im.height.toFloat()
        val m = Matrix()
        // The picture's four corners: the hinge side is its left on the front and its right on the inside.
        val dst = if (front) floatArrayOf(HX, my - h0, xe, my - h1, xe, my + h1, HX, my + h0)
        else floatArrayOf(xe, my - h1, HX, my - h0, HX, my + h0, xe, my + h1)
        m.setPolyToPoly(floatArrayOf(0f, 0f, iw, 0f, iw, ih, 0f, ih), 0, dst, 0, 4)
        img(im, m)
    }
    save {
        c.clipPath(Path().apply { moveTo(HX, my - h0); lineTo(xe, my - h1); lineTo(xe, my + h1); lineTo(HX, my + h0); close() })
        val dk = if (front) 0.05f + 0.5f * sin(a) else 0.42f * sin(a)
        val x1 = if (xe == HX) HX + 0.01f else xe
        rect(-20f, -20f, 160f, 130f, lg(HX, 0f, x1, 0f, 0f to rgba(0, cl(dk + 0.28f)), 0.35f to rgba(0, dk * 0.45f), 1f to rgba(0, 0f)))
        if (!front) rect(-20f, -20f, 160f, 130f, lg(x1, 0f, HX, 0f, 0f to rgba(0xFFFFFF, 0.12f), 0.3f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0f)))
    }
    val e = 0.5f + 1.5f * sin(a)
    rect(if (front) xe else xe - e * 0.55f, my - h1 + 1.6f, e * 0.55f, h1 * 2f - 3.2f, lg(0f, my - h1, 0f, my + h1, 0f to hex(0xCFE4FF), 0.3f to hex(0x5E8CDC), 1f to hex(0x0D0F14)))
}

/** The whole case [ms] after the pause, and [volta] ms after Continuar (-1 while paused): it shuts and the disc is off again. */
internal fun Pena.estojoAberto(t: EstojoTexturas, disco: DiscoArte, ms: Float, volta: Float = -1f) {
    var (a, w) = giroPausa(ms)
    if (volta >= 0f) { val q = volta / 1000f; a += 900f * q * q; w = max(w, 1800f * q) }
    val u = cl(ms / 620f)
    val abre = if (ms < 620f) TH * (1f - (1f - u).pow(3.2f)) + 5f * sin(u * PIf) * u else TH
    val th = if (volta >= 0f) abre * (1f - ei(1f - (1f - seg(volta, 0f, FECHA_MS)).pow(2))) else abre
    val lx = if (th > 90f) cos(rad(th)) * CW else 0f
    save {
        val x0 = HX + lx; val x1 = HX + CW
        c.translate((x0 + x1) / 2f, CY0 + CH + 2.6f); c.scale((x1 - x0) * 0.56f, 3.6f)
        circ(0f, 0f, 1f, rg(0f, 0f, 0f, 1f, 0f to rgba(0, 0.62f), 1f to rgba(0, 0f)))
    }
    rr(HX + 0.9f, CY0 + 1.5f, CW + 0.5f, CH + 0.5f, 2.4f, hex(0x0B1C46))
    rrTraco(HX + 0.9f, CY0 + 1.5f, CW + 0.5f, CH + 0.5f, 2.4f, 0.35f, M_LIP)
    img(t.base, HX, CY0, CW, CH)
    // The disc rides a hair high while it turns and seats when it stops.
    val k = cl(w / 420f)
    if (k > 0.02f) circ(DCX, DCY, DD * 0.60f, rg(DCX, DCY, DD * 0.42f, DD * 0.60f, 0f to rgba(0x5AA0FF, 0.55f * k), 1f to rgba(0x3C8CFF, 0f)), add = true)
    disco(disco, DCX, DCY - k * 0.6f, DD * (1f + 0.012f * k), a, w, Disco(sh = 0.75f, sb = 1.6f + 2f * k, sy = 0.9f + 1.4f * k))
    val hy = DCY - k * 0.2f
    circ(DCX, hy, 2.75f, rg(DCX - 0.8f, hy - 1f, 0.2f, 3.3f, 0f to hex(0x9CC6FF), 1f to hex(0x2A4E96)))
    for (i in 0 until 8) { val g = i * PIf / 4f + 0.2f; linha(DCX + cos(g), hy + sin(g), DCX + cos(g) * 2.75f, hy + sin(g) * 2.75f, 0.38f, rgba(0, 0.6f)) }
    circ(DCX, hy, 0.95f, rgba(0, 0.7f))
    if (th > 90f) rect(HX, CY0 + 0.6f, 9f, CH - 1.2f, lg(HX, 0f, HX + 9f, 0f, 0f to rgba(0, 0.55f), 1f to rgba(0, 0f)))
    folha(t, th)
    if (th > 20f) rect(HX - 1f, CY0 + 1.4f, 2f, CH - 2.8f, lg(HX - 1.1f, 0f, HX + 1.1f, 0f, 0f to hex(0x07080B), 0.45f to hex(0x8FB8F5), 1f to hex(0x07080B)))
}

/**
 * The open case of the running game, [k] times the editor's size. It opens as the menu opens; its frame loop ends once
 * the disc has settled, so nothing runs while the menu stays open. [parado] holds one moment (pictures for the pull request).
 */
@Composable
internal fun EstojoAberto(game: GameInfo, modifier: Modifier = Modifier, k: Float = 1f, parado: Float? = null) {
    val ctx = LocalContext.current; val dens = LocalDensity.current.density
    val reduzido = com.armsx2.ui.home.rememberReducedMotion()
    var disco by remember(game.uri) { mutableStateOf(CenaArte.discoPronto(game)) }
    var tex by remember(game.uri) { mutableStateOf(CenaArte.capaPronta(game)?.let { EstojoTexturas(it, dens * k * 1.3f) }) }
    val ms = remember(game.uri) { mutableFloatStateOf(parado ?: 0f) }
    LaunchedEffect(game.uri) {
        // The case as soon as the cover is in, the smears of the turning disc when they are ready.
        launch { val d = CenaArte.disco(ctx, game); disco = d; kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { d.prepara() } }
        if (tex == null) tex = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { EstojoTexturas(CenaArte.capa(ctx, game), dens * k * 1.3f) }
    }
    val pronto = tex != null && disco != null
    LaunchedEffect(game.uri, pronto) {
        if (!pronto || parado != null) return@LaunchedEffect
        if (reduzido) { ms.floatValue = PAUSA_FIM; return@LaunchedEffect }
        var ini = -1L
        while (ms.floatValue < PAUSA_FIM) withFrameNanos { n -> if (ini < 0L) ini = n; ms.floatValue = max(0f, (n - ini) / 1e6f) }
    }
    val volta = remember(game.uri) { mutableFloatStateOf(-1f) }
    val saindo by PausaSaindo
    LaunchedEffect(saindo) {
        volta.floatValue = -1f
        if (!saindo || reduzido || parado != null) return@LaunchedEffect
        var ini = -1L
        while (volta.floatValue < FECHA_MS + 200f) withFrameNanos { n -> if (ini < 0L) ini = n; volta.floatValue = (n - ini) / 1e6f }
    }
    androidx.compose.foundation.Canvas(modifier) {
        val t = tex; val d = disco
        if (t != null && d != null) drawIntoCanvas { cv ->
            val n = cv.nativeCanvas; val s = n.save(); val u = density * k
            n.scale(u, u)
            Pena(n, null).estojoAberto(t, d, ms.floatValue, volta.floatValue)
            n.restoreToCount(s)
        }
    }
}
