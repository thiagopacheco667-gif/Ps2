package com.armsx2.ui.nexus.cena

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.armsx2.GameInfo
import com.armsx2.NexusSons
import com.armsx2.i18n.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/*
 * The swap disc screen and its animation (owner, editor 22/12, "Tela: 1, Painel e estante", "Animação: 1, No painel"): the
 * Home's panel with the disc in the drive on the left, the library's cases on an arc on the right; on "Colocar no leitor"
 * the panel comes to the middle, its lid opens, the old disc leaves, the new one falls into the tray and the lid shuts,
 * with the sound of entering a game hitting as it latches. In the editor's 904 × 407 dp phone.
 */

internal const val TW = 904f
internal const val TH_ = 407f
private const val PX1 = 28f
private const val PY1 = 96f
private const val PK1 = 0.92f
internal const val ESTANTE_X = 665f
/** Where the shelf ends on the panel's side: a disc is gone before its edge gets here. The panel ends at 406. */
private const val ESTANTE_ESQ = 412f
/** The floor the discs stand on, and the middle one's diameter. */
private const val BASE = 262f
internal const val CD = 172f
internal const val PASSO1 = 130f
internal const val PASSO2 = 78f

/** Where the editor's box sits on a screen: [s] px per dp, from ([x], [y]). Upright, only the shelf's half is shown. */
internal class Quadro(w: Float, h: Float) {
    val emPe = w < h
    val x0 = if (emPe) 430f else 0f
    val largura = if (emPe) TW - 430f else TW
    val s = min(w / largura, h / TH_)
    val x = (w - largura * s) / 2f - x0 * s
    val y = (h - TH_ * s) / 2f
    fun px(v: Float) = x + v * s
    fun py(v: Float) = y + v * s
}

internal fun Pena.quadro(q: Quadro, f: () -> Unit) = save { c.translate(q.x, q.y); c.scale(q.s, q.s); f() }

/** The night behind it, over the whole screen ([w] × [h] px). */
internal fun Pena.fundoTroca(q: Quadro, w: Float, h: Float) = quadro(q) {
    val x = -q.x / q.s; val y = -q.y / q.s; val rw = w / q.s; val rh = h / q.s
    rect(x, y, rw, rh, lg(0f, 0f, 0f, TH_, 0f to hex(0x0A1430), 0.6f to hex(0x050B1C), 1f to hex(0x02050E)))
    rect(x, y, rw, rh, rg(600f, 60f, 20f, 460f, 0f to rgba(0x3C6EC8, 0.20f), 1f to rgba(0x3C6EC8, 0f)))
}

internal fun Pena.fechar(x: Float, y: Float) {
    circ(x, y, 21f, hex(0x050A16))
    circ(x, y, 18f, lg(0f, y - 18f, 0f, y + 18f, 0f to hex(0x29345A), 1f to hex(0x131C38)))
    linha(x - 5f, y - 5f, x + 5f, y + 5f, 1.8f, hex(0xD9E6FF), round = true)
    linha(x + 5f, y - 5f, x - 5f, y + 5f, 1.8f, hex(0xD9E6FF), round = true)
}

/** How far from the shelf's middle the disc [d] places away stands. */
internal fun lugarCd(d: Float): Float { val ad = abs(d); return sign(d) * (min(ad, 1f) * PASSO1 + max(0f, ad - 1f) * PASSO2) }

/**
 * The loose discs standing on the floor (owner, 22/12: "cds soltos e não capas"): the middle one ([sel], may be between
 * two) facing and turning by [giro], the others smaller, turned aside and dimmer. [parte]: 0 all, 1 all but the middle
 * one, 2 only the middle one — so that while the shelf rests only the turning disc is drawn again.
 */
internal fun Pena.estante(n: Int, sel: Float, al: Float, noLeitor: String, giro: Float = 0f, parte: Int = 0, discoDe: (Int) -> DiscoArte?) {
    val meio = Math.round(sel)
    val perto = (max(0, floor(sel - 3.2f).toInt())..min(n - 1, floor(sel + 4.2f).toInt())).sortedByDescending { abs(it - sel) }
    for (i in perto) {
        if (parte == 1 && i == meio || parte == 2 && i != meio) continue
        val d = i - sel; val ad = abs(d); if (ad >= 3.2f) continue
        val e = 1f - cl(ad); val z = mix(mix(0.70f, 0.56f, cl(ad - 1f)), 1f, e * e * (3f - 2f * e))
        val w = CD * z; val r = w / 2f; val sx = 1f - 0.2f * cl(ad); val cx = ESTANTE_X + lugarCd(d)
        val a = (if (ad > 2f) 1f - cl(ad - 2.2f) else 1f) * cl((cx - r * sx - ESTANTE_ESQ) / 14f) * al
        if (a <= 0f) continue
        val arte = discoDe(i); val ang = if (i == meio) giro * e else 0f
        fun cd() { if (arte != null) disco(arte, 0f, 0f, w, ang) else { circ(0f, 0f, r, hex(0x101B38)); circTraco(0f, 0f, r - 0.5f, 1f, rgba(0xC8DCFF, 0.18f)); circ(0f, 0f, r * 0.12f, hex(0x071026)) } }
        save {
            // The floor's faint reflection.
            ga *= a * 0.15f
            c.clipRect(cx - w, BASE + 2f, cx + w, BASE + 2f + w * 0.13f)
            c.translate(cx, BASE + 3f + r); c.scale(sx, -1f); cd()
        }
        save {
            ga *= a
            c.translate(cx, BASE - r)
            save { c.scale(sx, 1f); circ(0f, 0f, r * 0.985f, hex(0x0A0F1C), Sombra(rgba(0, 0.6f), 16f, 8f)) }
            // Turned aside, its edge shows on the side away from the middle.
            if (ad > 0.02f) save { c.translate(-sign(d) * 2.6f * cl(ad), 0f); c.scale(sx, 1f); circ(0f, 0f, r, hex(0x8FA6CE)) }
            save { c.scale(sx, 1f); cd(); if (ad > 0.01f) circ(0f, 0f, r, rgba(0x030816, 0.46f * cl(ad * 0.8f))) }
        }
        if (i == 0 && noLeitor.isNotEmpty()) letras?.let { l ->
            save {
                ga *= a
                val m = largura(noLeitor, 12f * z, l.plexM) + 22f * z; val y = BASE - 14f * z
                rr(cx - m / 2f, y, m, 18f * z, 9f * z, rgba(0x050B1C, 0.88f))
                circ(cx - m / 2f + 9f * z, y + 9f * z, 2.6f * z, hex(0x3EDB6A))
                txt(noLeitor, cx - m / 2f + 15f * z, y + 13f * z, 12f * z, l.plexM, hex(0xC8DCFF))
            }
        }
    }
}

/** The panel at rest on the screen; its tray apart, since only the disc turns. */
internal fun Pena.painelLista(pe: Pecas, l: Leitura) = painel(pe, PX1, PY1, PK1, null, Visor(l))
internal fun Pena.bandejaLista(pe: Pecas, d: DiscoArte?, ang: Float) = bandeja(pe, PX1 + 78f * PK1, PY1 + 77.5f * PK1, 99f * PK1, Bandeja(d, ang, 40f, lid = 50f))

/** The words of the panel's screen during the swap. */
internal class Falas(val trocando: String, val saindo: String, val entrando: String, val lendo: String)

/** The swap, [ms] after the tap: from the list to the game. The shelf's cases go in the first 300 ms. */
internal fun Pena.troca(pe: Pecas, ms: Float, velho: DiscoArte?, novo: DiscoArte?, tituloVelho: String, tituloNovo: String, falas: Falas) {
    val g = eio(seg(ms, 0f, 520f)); val kk = 1.12f
    val k = mix(PK1, kk, g); val x = mix(PX1, (TW - SW * kk) / 2f, g); val y = mix(PY1, (TH_ - SH * kk) / 2f, g)
    val zo = eio(seg(ms, Troca.SAI, Troca.FIM))
    // The lid: opens all the way easing out, and comes down on the app's spring.
    val la = if (ms < 150f) 50f else if (ms < 1330f) mix(50f, 87f, eo(seg(ms, 150f, 480f))) else min(87f, MolaTampa.angulo(ms - 1330f) * 1.74f)
    val dentro = ms >= 1240f; val sobe = seg(ms, 1700f, 2700f)
    val w = if (dentro && ms > 1700f) mix(0f, 1500f, ei(sobe)) else 0f
    val ang = if (dentro && ms > 1700f) 1500f / 4f * sobe.pow(4) + max(0f, ms - 2700f) * 1.5f else 0f
    val bz = if (ms > 1240f && ms < 1420f) sin((ms - 1240f) / 180f * PIf) * -1.6f else 0f
    val imp = ms - 1700f; val push = if (imp > 0f) exp(-imp / 90f) * sin(imp / 38f) * 3.2f else 0f
    save {
        ga *= 1f - zo
        if (zo > 0f) { val s = 1f + 0.10f * zo; c.scale(s, s, TW / 2f, TH_ / 2f) }
        painel(
            pe, x, y + push, k,
            Bandeja(if (ms < 430f) velho else if (dentro) novo else null, ang, w, lid = la, z = bz, rim = if (imp > 0f) max(0.3f, exp(-imp / 260f)) else 0f),
            Visor(Leitura(if (ms < 2080f) falas.entrando else falas.lendo, tituloNovo), Leitura(falas.trocando, tituloVelho, falas.saindo), seg(ms, 760f, 1120f),
                lit = if (ms > 2080f) 0.5f + 0.15f * sin(ms / 150f) else 0f),
            led = if (ms > 1700f) 1f else 0.35f + 0.65f * (floor(ms / 140f).toInt() % 2),
        )
        val cx = x + 78f * k; val cy = y + 77.5f * k; val dd = 93f * k
        if (velho != null && ms >= 430f && ms < 1010f) {
            val q = seg(ms, 430f, 1010f); val e = q * q * (1.6f - 0.6f * q)
            disco(velho, cx - e * (cx + 150f), cy - sin(q * PIf * 0.62f) * 62f, dd * (1f + 0.30f * eo(cl(q * 2.2f))), -46f * e, 0f,
                Disco(ty = 1f - 0.10f * sin(q * PIf), lean = -0.10f * e, th = 1.8f * k, sh = 0.45f, sb = 10f + 22f * q, sy = 6f + 26f * sin(cl(q * 1.4f) * PIf / 2f), furo = hex(0x0A1228)))
        }
        if (novo != null && ms >= 700f && ms < 1240f) {
            val q = seg(ms, 700f, 1240f); val e = eo(q)
            save {
                ga *= cl(q * 5f)
                disco(novo, mix(ESTANTE_X, cx, e), mix(178f, cy, q.pow(1.7f)) - sin(q * PIf) * 44f, dd * mix(1.42f, 1f, q.pow(1.5f)), 70f * (1f - e), 0f,
                    Disco(ty = mix(0.72f, 1f, e), lean = 0.16f * (1f - e), th = 1.8f * k * (1f - q * 0.6f), sh = 0.45f * (1f - q * 0.4f), sb = mix(30f, 3f, q), sy = mix(30f, 1.5f, q), furo = hex(0x0A1228)))
            }
        }
    }
}

/** One swap being shown, over the whole app; it only draws and sounds, the swap itself runs at the same time. */
internal object Troca {
    /** The scene starts to clear, and is over. */
    const val SAI = 2860f
    const val FIM = 3300f

    /** [capas] = the shelf as it was, [sel] = the chosen case on it. */
    class Cena(val velho: GameInfo?, val novo: GameInfo, val capas: List<GameInfo>, val sel: Int, val noLeitor: String)
    val cena = mutableStateOf<Cena?>(null)

    /** With the phone's reduced animations nothing is shown and the game's own start makes the sound. */
    fun comeca(c: Cena, reduzido: Boolean) {
        if (reduzido) return
        NexusSons.entradaNaCena()
        cena.value = c
    }

    /** What sounds at each moment, as in the editor: the sound of entering starts as the disc seats and hits as the lid latches. */
    val SONS: List<Pair<Float, () -> Unit>> = listOf(
        180f to { NexusSons.tampa(true) }, 470f to { NexusSons.discoSolta() },
        1260f to { NexusSons.discoEncaixa(); NexusSons.entrar() }, 1690f to { NexusSons.trava(1f) },
    )
}

@Composable
internal fun falasTroca() = Falas(str("nexus.discs.swapping"), str("nexus.discs.leaving"), str("nexus.discs.entering"), str("nexus.discs.readingDisc"))

@Composable
internal fun TrocaOverlay() {
    val cena = Troca.cena.value ?: return
    val ctx = LocalContext.current; val dens = LocalDensity.current.density
    val pe = remember { Pecas(ctx, dens * 1.12f) }; val letras = remember { Letras(ctx) }; val falas = falasTroca()
    val ms = remember(cena) { mutableFloatStateOf(0f) }
    val velho = remember(cena) { mutableStateOf(cena.velho?.let { CenaArte.discoPronto(it) ?: CenaArte.provisorio(it) }) }
    val novo = remember(cena) { mutableStateOf(CenaArte.discoPronto(cena.novo) ?: CenaArte.provisorio(cena.novo)) }
    LaunchedEffect(cena) {
        launch { pe.prepara() }
        cena.velho?.let { v -> launch { velho.value = CenaArte.disco(ctx, v) } }
        launch { val d = CenaArte.disco(ctx, cena.novo); novo.value = d; withContext(Dispatchers.Default) { d.prepara() } }
        try {
            var ini = -1L; var som = 0
            while (ms.floatValue < Troca.FIM) withFrameNanos { n ->
                if (ini < 0L) ini = n
                val t = (n - ini) / 1e6f
                while (som < Troca.SONS.size && t >= Troca.SONS[som].first) Troca.SONS[som++].second()
                ms.floatValue = min(Troca.FIM, t)
            }
        } finally { if (Troca.cena.value === cena) { Troca.cena.value = null; CenaArte.soltaEstante() } }
    }
    androidx.compose.foundation.Canvas(
        Modifier.fillMaxSize()
            .pointerInput(cena) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { if (ms.floatValue < Troca.SAI) it.consume() } } }
            .graphicsLayer { alpha = 1f - eio(seg(ms.floatValue, Troca.SAI, Troca.FIM)) },
    ) {
        val t = ms.floatValue; val q = Quadro(size.width, size.height)
        drawIntoCanvas { cv ->
            val p = Pena(cv.nativeCanvas, letras)
            p.fundoTroca(q, size.width, size.height)
            if (t < 300f) p.quadro(q) { p.estante(cena.capas.size, cena.sel.toFloat(), 1f - seg(t, 0f, 300f), cena.noLeitor) { CenaArte.soltoPronto(cena.capas[it]) } }
            // Upright the panel is as wide as the screen allows, in the middle.
            val f = if (q.emPe) size.width / (SW * 1.12f + 24f) else q.s
            p.save {
                if (q.emPe) { p.c.translate(size.width / 2f - TW / 2f * f, size.height / 2f - TH_ / 2f * f); p.c.scale(f, f) } else { p.c.translate(q.x, q.y); p.c.scale(q.s, q.s) }
                p.troca(pe, t, velho.value, novo.value, (cena.velho?.title ?: "").uppercase(), cena.novo.title.uppercase(), falas)
            }
        }
    }
}
