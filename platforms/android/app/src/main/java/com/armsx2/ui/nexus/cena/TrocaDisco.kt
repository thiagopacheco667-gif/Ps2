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
 * The swap disc screen and its animation (owner, editor "Nexus 2: carrossel e entrada do CD", 22/12, "Da Biblioteca"): the
 * Library's console below, low and short, with the discs of the library standing on it; they roll as the finger moves
 * them. On "Colocar no leitor" the chosen disc itself leaves its place, and in one movement flies to the tray while the
 * old one goes and the picture comes nearer: it is never drawn twice nor fades. In the editor's 904 × 407 dp phone.
 */

internal const val TW = 904f
internal const val TH_ = 407f
/** The console, its tray (middle and size) and its key. */
internal const val PX = 212f
internal const val PY = 262f
internal const val PW = 480f
internal const val PH = 128f
private const val BX = 276f
private const val BY = 326f
private const val BD = 98f
internal const val KX = 528f
internal const val KY = 303f
internal const val KW = 146f
internal const val KH = 48f
/** The middle of the row of discs, and one place of a drag. */
internal const val FILA_X = 452f
internal const val PASSO = 148f
/** Diameter, distance from the middle and veil of a disc by how many places away it stands. */
private val FD = floatArrayOf(172f, 102f, 66f, 48f)
private val FX = floatArrayOf(0f, PASSO, 238f, 296f)
private val FV = floatArrayOf(0f, 0.12f, 0.28f, 0.45f)
internal val CD = FD[0]

/** Where the editor's box sits on a screen: [s] px per dp, from ([x], [y]). Upright, only the console's width is shown. */
internal class Quadro(w: Float, h: Float) {
    val emPe = w < h
    val x0 = if (emPe) 196f else 0f
    val largura = if (emPe) 512f else TW
    val s = min(w / largura, h / TH_)
    val x = (w - largura * s) / 2f - x0 * s
    val y = (h - TH_ * s) / 2f
    /** The title's left and the closing button's middle. */
    val esq = if (emPe) 212f else 30f
    val fim = if (emPe) 672f else 860f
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

/** The title, the line under it and the closing button. */
internal fun Pena.cabecalho(q: Quadro, titulo: String, sobre: String) {
    val l = letras ?: return
    txt(titulo, q.esq, 46f, 26f, l.sairaL, hex(0xEAF2FF), ls = 0.6f)
    txt(cabe(sobre, 13.5f, l.plexR, 330f), q.esq, 68f, 13.5f, l.plexR, hex(0x9FB0D2))
    fechar(q.fim, 36f)
}
/** "Procurar arquivo", where the screen's own button stands, for the moment it takes to go. */
internal val PROCURA_W = 128f
internal fun Quadro.procuraX() = if (emPe) 212f else 28f
internal fun Quadro.procuraY() = if (emPe) 412f else 350f
private fun Pena.procura(q: Quadro, t: String) {
    val l = letras ?: return; val x = q.procuraX(); val y = q.procuraY()
    rr(x, y, PROCURA_W, 32f, 16f, rgba(0xFFFFFF, 0.045f)); rrTraco(x + 0.5f, y + 0.5f, PROCURA_W - 1f, 31f, 15.5f, 1f, rgba(0x8CC0FF, 0.22f))
    txt(t, x + PROCURA_W / 2f, y + 20.6f, 13f, l.plexR, hex(0xC8DCFF), al = 1)
}

/* ---------- the discs ---------- */

/** What stays still over a disc while its label turns: the light, the clear rim and the metal hub, worked out once. */
private object BrilhoCd {
    private const val N = 520
    private const val R = N / 2f
    private fun faz(f: (Pena) -> Unit) = android.graphics.Bitmap.createBitmap(N, N, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val c = android.graphics.Canvas(b); c.translate(R, R); f(Pena(c, null))
    }
    private fun Pena.volta(s: android.graphics.Shader) = rect(-R, -R, 2f * R, 2f * R, s)

    val luz by lazy {
        faz { q ->
            q.clipCirc(0f, 0f, R)
            // Two white streaks and a little of the rainbow, facing each other as on a real disc.
            fun risco(a: Float, w: Float, v: Float) = q.volta(cg(a - PIf, 0f, 0f, 0f to 0, 0.5f - w to 0, 0.5f - w * 0.45f to rgba(0xE1ECFF, v * 0.35f), 0.5f to rgba(0xF0F6FF, v), 0.5f + w * 0.45f to rgba(0xE1ECFF, v * 0.35f), 0.5f + w to 0, 1f to 0))
            risco(-2.2f, 0.075f, 0.42f); risco(-2.2f + PIf, 0.06f, 0.26f)
            fun iris(a: Float, v: Float) = q.volta(cg(a - PIf, 0f, 0f, 0f to 0, 0.43f to 0, 0.455f to rgba(0xFF468C, v), 0.478f to rgba(0xFFD75A, v * 0.9f), 0.5f to rgba(0x5AFFAA, v * 0.85f), 0.525f to rgba(0x50AAFF, v), 0.55f to rgba(0x965AFF, v * 0.8f), 0.58f to 0, 1f to 0))
            iris(-1.45f, 0.17f); iris(-1.45f + PIf, 0.12f)
            q.c.drawRect(-R, -R, R, R, android.graphics.Paint().apply {
                shader = rg(0f, 0f, 0f, R, 0f to rgba(0, 0.4f), 0.3f to rgba(0, 0.62f), 0.8f to rgba(0, 1f), 1f to rgba(0, 1f))
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            })
        }
    }
    val aro by lazy {
        faz { q ->
            q.circ(0f, 0f, R, lg(-R * 0.6f, -R, R * 0.6f, R, 0f to rgba(0x020612, 0f), 0.55f to rgba(0x020612, 0f), 1f to rgba(0x020612, 0.42f)))
            q.circTraco(0f, 0f, R * 0.981f, R * 0.034f, lg(-R, -R, R, R, 0f to rgba(0xC4D6F4, 0.62f), 0.5f to rgba(0x465678, 0.55f), 1f to rgba(0x788CB4, 0.55f)))
            q.circTraco(0f, 0f, R * 0.963f, R * 0.007f, rgba(0, 0.5f))
            q.circTraco(0f, 0f, R * 0.993f, R * 0.011f, lg(-R * 0.7f, -R, R * 0.7f, R, 0f to rgba(0xFFFFFF, 0.95f), 0.35f to rgba(0xFFFFFF, 0.28f), 0.7f to rgba(0xB4CDFA, 0.16f), 1f to rgba(0xBED6FF, 0.6f)))
        }
    }
    val cubo by lazy {
        faz { q ->
            q.circ(0f, 0f, R * 0.285f, rgba(0x080C18, 0.55f))
            q.circ(0f, 0f, R * 0.275f, cg(-0.6f, 0f, 0f, 0f to hex(0x8794AE), 0.12f to hex(0xE9F0FB), 0.25f to hex(0x75829C), 0.42f to hex(0xB9C6DC), 0.55f to hex(0x6E7A94), 0.65f to hex(0xDCE6F6), 0.8f to hex(0x7B88A2), 1f to hex(0x8794AE)))
            q.circTraco(0f, 0f, R * 0.262f, R * 0.006f, rgba(0x141C30, 0.5f)); q.circTraco(0f, 0f, R * 0.232f, R * 0.005f, rgba(0xFFFFFF, 0.35f))
            q.circ(0f, 0f, R * 0.195f, rgba(0x1E2840, 0.78f))
            q.circ(0f, 0f, R * 0.188f, lg(-R * 0.2f, -R * 0.2f, R * 0.2f, R * 0.2f, 0f to rgba(0xAABEE0, 0.55f), 0.5f to rgba(0x465474, 0.5f), 1f to rgba(0x96ACD2, 0.5f)))
            q.circ(0f, 0f, R * 0.128f, hex(0x050A18))
            q.circTraco(0f, 0f, R * 0.128f, R * 0.012f, lg(0f, -R * 0.13f, 0f, R * 0.13f, 0f to rgba(0, 0.75f), 1f to rgba(0xE1ECFF, 0.75f)))
        }
    }
    fun prepara() { luz; aro; cubo; Manchas.mancha; Manchas.macia; Manchas.firme }
}
internal fun preparaCds() = BrilhoCd.prepara()

/** A loose disc. [ty] flattens it, [tx]/[th] show its edge aside/below, [w] = its speed (the smear), [cubo] = the hub's opacity. */
internal fun Pena.cd(arte: DiscoArte?, x: Float, y: Float, d: Float, ang: Float, ty: Float = 1f, lean: Float = 0f, tx: Float = 0f, th: Float = 0f, veu: Float = 0f, w: Float = 0f, cubo: Float = 1f) = save {
    val r = d / 2f
    c.translate(x, y); if (lean != 0f) c.rotate(lean * 180f / PIf)
    if (th > 0f || tx > 0f) for (q in 3 downTo 1) oval(tx * q / 3f, th * q / 3f, r, r * ty, hex(if (q == 3) 0x5D6F94 else if (q == 2) 0xB9C9E8 else 0x3A4866))
    c.scale(1f, ty)
    if (arte == null) circ(0f, 0f, r, hex(0x101B38))
    else save { clipCirc(0f, 0f, r); c.rotate(ang); rotulo(arte, d, w) }
    brilho(BrilhoCd.luz, 0f, 0f, r, r, 1f)
    img(BrilhoCd.aro, -r, -r, d, d); if (cubo > 0f) img(BrilhoCd.cubo, -r, -r, d, d, cubo)
    if (veu > 0.01f) circ(0f, 0f, r + 0.3f, rgba(0x030816, veu))
}

/** The label, smeared by its speed [w] in degrees a second. */
private fun Pena.rotulo(arte: DiscoArte, d: Float, w: Float) {
    val r = d / 2f; val b = arte.borrados; val ex = cl(abs(w) / 60f * 1.15f, 0f, 70f)
    fun em(im: android.graphics.Bitmap, a: Float) = img(im, -r * 1.02f, -r * 1.02f, d * 1.02f, d * 1.02f, a)
    if (b.isEmpty() || ex < 0.5f) { em(arte.nitido, 1f); return }
    var i = 0; while (i < b.size && DiscoArte.ARCOS[i] <= ex) i++
    val lo = if (i == 0) 0f else DiscoArte.ARCOS[i - 1]
    em(if (i == 0) arte.nitido else b[i - 1], 1f)
    if (i < b.size) em(b[i], (ex - lo) / (DiscoArte.ARCOS[i] - lo))
}

/** Where the disc [d] places from the middle stands on the console. */
internal class LugarCd(val x: Float, val d: Float, val veu: Float, val alfa: Float, val perto: Float) { val y get() = PY - d / 2f }
internal fun lugarCd(d: Float): LugarCd { val ad = abs(d); return LugarCd(FILA_X + sign(d) * cur(FX, ad), cur(FD, ad), cur(FV, ad), cl((2.55f - ad) / 0.45f), cl(1f - ad)) }
/** A disc's angle from having rolled to its place, and the turning of the one in the middle. */
private fun rola(l: LugarCd, giro: Float) = (l.x - FILA_X) * 57.3f / 66f + giro * l.perto * l.perto * (3f - 2f * l.perto)

private fun Pena.sombraDeitada(x: Float, r: Float, y: Float, dy: Float) {
    mancha(Manchas.mancha, x, PY + 3f, r * 0.98f, 9f, 0.8f); mancha(Manchas.mancha, x, PY + 0.5f, r * 0.42f, 3.2f, 0.95f)
    mancha(Manchas.macia, x, y + dy, r * 1.12f, r * 1.12f, 0.32f)
}

/**
 * The discs standing on the console. [parte]: 0 all, 1 all but the middle one, 2 only the middle one — while the row rests
 * only the turning disc is drawn again. [sai] 0..1 = they roll away; [menos] is not drawn.
 */
internal fun Pena.fila(n: Int, sel: Float, noLeitor: String, giro: Float = 0f, parte: Int = 0, sai: Float = 0f, menos: Int = -1, discoDe: (Int) -> DiscoArte?) {
    val meio = Math.round(sel)
    val perto = (max(0, floor(sel - 2.6f).toInt())..min(n - 1, floor(sel + 3.6f).toInt())).sortedByDescending { abs(it - sel) }
    for (i in perto) {
        if (i == menos || parte == 1 && i == meio || parte == 2 && i != meio) continue
        val l = lugarCd(i - sel); var a = l.alfa; var x = l.x; val r = l.d / 2f; val ang0 = rola(l, giro); var ang = ang0
        if (sai > 0f) { val st = cl(sai * 1.3f); x += (if (l.x < FILA_X) -1f else 1f) * (ei(st) * 320f + st * 24f); a *= 1f - cl((sai - 0.5f) / 0.5f); ang = ang0 + (x - l.x) * 57.3f / 66f }
        if (a <= 0f) continue
        save { ga *= a; sombraDeitada(x, r, l.y, 4f); cd(discoDe(i), x, l.y, l.d, ang, tx = l.d * 0.012f, veu = l.veu) }
        if (i == 0 && noLeitor.isNotEmpty()) letras?.let { f ->
            save {
                val z = max(0.72f, l.d / 150f); ga *= a * (1f - sai)
                val m = largura(noLeitor, 12f * z, f.plexM) + 22f * z; val y = PY - 3f - 14f * z
                rr(x - m / 2f, y, m, 18f * z, 9f * z, rgba(0x050B1C, 0.88f))
                circ(x - m / 2f + 9f * z, y + 9f * z, 2.6f * z, hex(0x3EDB6A))
                txt(noLeitor, x - m / 2f + 15f * z, y + 13f * z, 12f * z, f.plexM, hex(0xC8DCFF))
            }
        }
    }
}

/* ---------- the console ---------- */

/** What the console says of a game: its name, "2006 · Esporte" with the genre's colour, and the region. */
internal class Ficha(val nome: String, val fatos: String, val cor: Int, val regiao: String)

/** The console's shell, still. */
internal fun Pena.console(pe: Pecas) = img(pe.figura("console", PW, PH) { q ->
    q.casca(0f, 0f, PW, PH, 18f); q.rect(16f, 0.5f, PW - 32f, 1f, rgba(0x8CC0FF, 0.16f))
}, PX - 30f, PY - 30f, PW + 60f, PH + 60f)

/** The words beside the tray: [aNome] and [aEstado] = their opacity. */
internal fun Pena.ficha(f: Ficha, estado: String, aNome: Float, aEstado: Float) {
    val l = letras ?: return; val x = 338f; val w = 180f
    fun quebra(z: Float): List<String> {
        val li = ArrayList<String>(); var a = ""
        for (k in f.nome.split(' ')) { val t = if (a.isEmpty()) k else "$a $k"; if (a.isNotEmpty() && largura(t, z, l.plexM, 0.9f) > w) { li.add(a); a = k } else a = t }
        li.add(a); return li
    }
    var z = 17f; var li = quebra(z)
    while ((li.size > 2 || li.any { largura(it, z, l.plexM, 0.9f) > w }) && z > 13f) { z -= 0.5f; li = quebra(z) }
    if (li.size > 2) li = listOf(li[0], cabe(li.drop(1).joinToString(" "), z, l.plexM, w, 0.9f))
    val y = BY - if (li.size > 1) 20f else 9f; var y2 = y + (li.size - 1) * z * 1.16f + 20f
    save {
        ga *= aNome
        li.forEachIndexed { i, s -> txt(cabe(s, z, l.plexM, w, 0.9f), x, y + i * z * 1.16f, z, l.plexM, hex(0xEAF2FF), ls = 0.9f) }
        var m = x
        if (f.fatos.isNotEmpty()) { circ(x + 4f, y2 - 4.2f, 3.5f, f.cor); txt(f.fatos, x + 14f, y2, 13f, l.plexR, hex(0xA9BBDA)); m = x + 22f + largura(f.fatos, 13f, l.plexR) }
        if (f.regiao.isNotEmpty()) {
            val rw = largura(f.regiao, 12f, l.plexSB, 0.8f) + 10f
            if (m + rw <= x + w + 6f) { rrTraco(m + 0.5f, y2 - 12.5f, rw, 16f, 4f, 1f, rgba(0x8CC0FF, 0.3f)); txt(f.regiao, m + 5.5f, y2 - 0.2f, 12f, l.plexSB, hex(0xA9BBDA), ls = 0.8f) }
        }
        if (f.fatos.isEmpty() && f.regiao.isEmpty()) y2 -= 20f
    }
    save { ga *= aEstado; txt(estado, x, y2 + 20f, 13f, l.plexR, hex(0x7FA6E8)) }
}

/** [s] cut with "…" to fit [w]. */
internal fun Pena.cabe(s: String, size: Float, face: android.graphics.Typeface, w: Float, ls: Float = 0f): String {
    if (largura(s, size, face, ls) <= w) return s
    var n = s.length; while (n > 1 && largura(s.substring(0, n) + "…", size, face, ls) > w) n--
    return s.substring(0, n).trimEnd() + "…"
}

/** The tray with a disc in it: [solto] 1 = the disc is not held yet, so its own hub shows instead of the tray's. */
internal fun Pena.bandejaCd(pe: Pecas, arte: DiscoArte?, tem: Boolean, ang: Float, w: Float = 0f, z: Float = 0f, solto: Float = 0f, rim: Float = 0f, tampa: Float = 50f) = save {
    val u = BD / 99f; c.translate(BX, BY)
    camada(pe.under, u)
    if (tem) {
        mancha(Manchas.firme, 0f, z * u + 1.6f * u, 50f * u, 50f * u, 0.55f)
        cd(arte, 0f, z * u, 93f * u, ang, w = w, cubo = solto)
        save { ga *= 1f - solto; c.translate(0f, z * u); camada(pe.over, u) }
    }
    if (rim > 0f) circTraco(0f, 0f, 49.5f * u * 0.985f, 2.2f * u, rgba(0x8CC0FF, 0.85f * rim), Sombra(hex(0x3C8CFF), 14f * u, 0f), add = true)
    camada(pe.hinge, u); tampa(pe, u, tampa)
}

/** The console's key; dimmed while the swap runs. */
internal fun Pena.teclaTroca(rotulo: String, press: Float, a: Float = 1f) = save { ga *= a; tecla(KX, KY, KW, KH, 0.82f, rotulo, press) }

/* ---------- the swap ---------- */

/** The words of the console during the swap. */
internal class Falas(val escolhido: String, val trocando: String, val entrando: String, val lendo: String, val tecla: String)

private fun sm(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
private fun ss(t: Float) = t * t * (3f - 2f * t)

/** A turning disc coming to stand upright: it leaves at its own speed [v0] and stops with no jolt. */
internal fun giroAte(a0: Float, v0: Float, q: Float, ms: Float): Float {
    val t = cl(q); val a = ((a0 % 360f) + 360f) % 360f; val alvo = if (a > 270f) 720f else 360f; val m = v0 * ms / 1000f; val t2 = t * t; val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * a + (t3 - 2 * t2 + t) * m + (-2 * t3 + 3 * t2) * alvo
}

/** The lid: opens, and falls with weight once the disc is in, with a small bounce. */
internal fun tampaTroca(ms: Float): Float {
    val s = Troca.ASSENTA
    if (ms < s + 50f) { val o = seg(ms, 60f, 430f); return mix(50f, 87f, o * o * (3f - 2f * o)) }
    val q = seg(ms, s + 50f, Troca.TRAVA); if (q < 1f) return 87f * (1f - q.pow(2.1f) * (1.35f - 0.35f * q))
    val b = ms - Troca.TRAVA; return if (b < 150f) 2.6f * sin(b / 150f * PIf) else 0f
}

private fun Pena.sombraVoo(x: Float, y: Float, d: Float, h: Float) {
    val r = d / 2f * (1.10f + h * 0.16f); mancha(if (h > 0.45f) Manchas.macia else Manchas.firme, x + h * 10f, y + 5f + h * 34f, r, r, 0.62f - 0.24f * h)
}

/** What the scene needs to go on from the picture the row left: the discs, the chosen one's place in it and its angle. */
internal class Partida(val n: Int, val sel: Int, val giro: Float, val noLeitor: String, val velho: Boolean, val discoDe: (Int) -> DiscoArte?)

/** The swap, [ms] after the tap, from the very picture of the row to the disc being read. [perto] = how near it comes. */
internal fun Pena.troca(pe: Pecas, ms: Float, p: Partida, velho: DiscoArte?, novo: DiscoArte?, ficha: Ficha, falas: Falas, perto: Float = 1.25f) {
    val e0 = Troca.ASSENTA; val lk = Troca.TRAVA; val imp = ms - lk
    val g = sm(seg(ms, 0f, 860f)); val zo = eio(seg(ms, Troca.SAI, Troca.FIM)); val z = mix(1f, perto, g) * (1f + 0.09f * zo)
    val push = if (imp > 0f) exp(-imp / 90f) * sin(imp / 38f) * 2.4f else 0f
    save {
        // The whole console stays in sight, a little to the middle of the screen.
        c.translate(mix(BX, if (perto > 1f) 232f else BX, g), mix(BY, if (perto > 1f) 226f else BY - 60f, g) + push); c.scale(z, z); c.translate(-BX, -BY)
        console(pe)
        val fala = floatArrayOf(0f, 160f, lk - 380f, lk + 520f); val dito = arrayOf(falas.escolhido, falas.trocando, falas.entrando, falas.lendo)
        var i = 0; while (i < 3 && ms >= fala[i + 1]) i++
        ficha(ficha, dito[i], 1f, min(if (i > 0) ss(seg(ms, fala[i], fala[i] + 130f)) else 1f, if (i < 3) 1f - ss(seg(ms, fala[i + 1] - 130f, fala[i + 1])) else 1f))
        teclaTroca(falas.tecla, 1f - seg(ms, 40f, 160f), 1f - 0.6f * ss(seg(ms, 60f, 420f)))
        val o0 = 270f; val temVelho = p.velho && ms < o0; val dentro = ms >= e0; val up = seg(ms, lk, lk + 1000f)
        bandejaCd(
            pe, if (dentro) novo else velho, temVelho || dentro, if (dentro) (if (ms > lk) 375f * up.pow(4) + max(0f, ms - lk - 1000f) * 1.5f else 0f) else p.giro,
            w = if (ms > lk) 1500f * ei(up) else 0f, z = if (dentro) -1.7f * exp(-(ms - e0) / 70f) * sin((ms - e0) / 36f) else 0f,
            solto = if (dentro) 1f - seg(ms, e0, e0 + 170f) else seg(ms, 120f, o0), rim = if (imp > 0f) max(0.3f, exp(-imp / 260f)) else 0f, tampa = tampaTroca(ms),
        )
        if (ms < 700f) fila(p.n, p.sel.toFloat(), p.noLeitor, sai = max(0.0001f, seg(ms, 0f, 620f)), menos = p.sel, discoDe = p.discoDe)
        val dd = 93f / 99f * BD
        if (p.velho && ms >= o0 && ms < 900f) {
            val q = seg(ms, o0, 900f); val h = ss(cl(q * 2f)); val e = q.pow(2.3f); val x = BX - e * 560f - 6f * h; val y = BY - h * 22f - e * 51f; val d = dd * (1f + 0.22f * ss(q) + 0.05f * h)
            sombraVoo(x, y, d, h); cd(velho, x, y, d, giroAte(p.giro, 40f, 0f, 900f) - 34f * e, ty = 1f - 0.12f * h * (1f - e * 0.4f), lean = -0.16f * e, th = 2f * h)
        }
        if (ms < e0) {
            val l = lugarCd(0f); val e = sm(seg(ms, 0f, e0 - 80f)); val cai = seg(ms, e0 - 250f, e0); val h = ss(seg(ms, 0f, 360f)) * (1f - cai * cai)
            val d = mix(l.d, dd, ss(seg(ms, 60f, e0 - 160f))) * (1f + 0.13f * h); val arco = sin(PIf * e); val x = mix(l.x, BX, e); val y = mix(l.y, BY, e) - arco * 18f - h * 12f
            val voa = ss(seg(ms, 0f, 170f))
            if (voa < 1f) save { ga *= 1f - voa; sombraDeitada(x, l.d / 2f, y, 4f) }
            save { ga *= voa; sombraVoo(x, y, d, h) }
            cd(novo, x, y, d, giroAte(p.giro, 40f, seg(ms, 0f, e0 - 120f), e0 - 120f), ty = 1f - 0.16f * arco * h, tx = d * 0.012f * (1f - seg(ms, 0f, 260f)), th = (1f + 1.6f * arco) * h * d / 104f)
        }
    }
}

/** One swap being shown, over the whole app; it only draws and sounds, the swap itself runs at the same time. */
internal object Troca {
    /** The new disc seats, the lid latches, the scene starts to clear and is over. */
    const val ASSENTA = 1130f
    const val TRAVA = ASSENTA + 430f
    const val SAI = 2740f
    const val FIM = 3180f

    /** [discos] = the row as it was, [sel] = the chosen one, [giro] = its angle at the tap. */
    class Cena(val velho: GameInfo?, val novo: GameInfo, val discos: List<GameInfo>, val sel: Int, val noLeitor: String, val giro: Float, val ficha: Ficha, val titulo: String, val sobre: String, val procura: String)
    val cena = mutableStateOf<Cena?>(null)

    /** With the phone's reduced animations nothing is shown and the game's own start makes the sound. */
    fun comeca(c: Cena, reduzido: Boolean) {
        if (reduzido) return
        NexusSons.entradaNaCena()
        cena.value = c
    }

    /** What sounds at each moment, as in the editor: the sound of entering starts as the disc seats and hits as the lid latches. */
    val SONS: List<Pair<Float, () -> Unit>> = listOf(
        70f to { NexusSons.tampa(true) }, 290f to { NexusSons.discoSolta() },
        ASSENTA to { NexusSons.discoEncaixa(); NexusSons.entrar() }, TRAVA to { NexusSons.trava(1f) },
    )
}

@Composable
internal fun falasTroca() = Falas(str("nexus.discs.chosen"), str("nexus.discs.swapping"), str("nexus.discs.entering"), str("nexus.discs.readingDisc"), str("nexus.discs.insert"))

@Composable
internal fun TrocaOverlay() {
    val cena = Troca.cena.value ?: return
    val ctx = LocalContext.current; val dens = LocalDensity.current.density
    val pe = remember { Pecas(ctx, dens * 1.25f) }; val letras = remember { Letras(ctx) }; val falas = falasTroca()
    val ms = remember(cena) { mutableFloatStateOf(0f) }
    val partida = remember(cena) { Partida(cena.discos.size, cena.sel, cena.giro, cena.noLeitor, cena.velho != null) { CenaArte.soltoPronto(cena.discos[it]) } }
    val velho = remember(cena) { mutableStateOf(cena.velho?.let { CenaArte.soltoPronto(it) ?: CenaArte.provisorio(it) }) }
    val novo = remember(cena) { mutableStateOf(CenaArte.soltoPronto(cena.novo) ?: CenaArte.provisorio(cena.novo)) }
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
            if (t < 200f) p.quadro(q) { p.save { val a = t / 200f; p.ga *= 1f - a * a * (3f - 2f * a); p.cabecalho(q, cena.titulo, cena.sobre); p.procura(q, cena.procura) } }
            p.quadro(q) { p.troca(pe, t, partida, velho.value, novo.value, cena.ficha, falas, if (q.emPe) 1f else 1.25f) }
        }
    }
}
