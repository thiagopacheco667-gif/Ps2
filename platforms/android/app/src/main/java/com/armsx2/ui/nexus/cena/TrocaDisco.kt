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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The swap disc screen and its animation (owner, editor "Nexus 2: trocar disco, Vitrine de vidro", 23/12, "Refinada"): the
 * discs in the glass box ([vitrineDiscos] and the rest of VitrineCds.kt) beside the drive's panel, which shows the chosen
 * game's cover and name and has the one key. On "Colocar no leitor" the chosen disc itself is lifted out of the box and
 * goes to the tray in one movement while the old one leaves: it is never drawn twice nor fades. In the editor's 904 × 407 dp.
 */

internal const val TW = 904f
internal const val TH_ = 407f
/** The panel, its tray (middle and size) and its key, before the panel's own scale (see [Quadro]). */
internal const val PX = 548f
internal const val PY = 34f
internal const val PW = 270f
internal const val PH = 342f
private const val BX = 683f
private const val BY = 138f
private const val BD = 174f
internal const val KX = 571f
internal const val KY = 316f
internal const val KW = 224f
internal const val KH = 44f

/** Where the editor's box sits on a screen: [s] px per dp, from ([x], [y]). Upright, the panel goes below the discs, bigger. */
internal class Quadro(w: Float, h: Float) {
    val emPe = w < h
    val largura = if (emPe) 540f else TW
    val altura = if (emPe) 1140f else TH_
    val s = min(w / largura, h / altura)
    val x = (w - largura * s) / 2f
    val y = (h - altura * s) / 2f
    /** How far down the discs go, and the panel's own scale and place. */
    val sobe = if (emPe) 190f else 0f
    val pk = if (emPe) 1.5f else 1f
    val pdx = if (emPe) -754.5f else 0f
    val pdy = if (emPe) 549f else 0f
    /** The closing button's middle. */
    val fim = if (emPe) 500f else 860f
    fun px(v: Float) = x + v * s
    fun py(v: Float) = y + v * s
    fun painelX(v: Float) = pdx + v * pk
    fun painelY(v: Float) = pdy + v * pk
}

/** Draws in the panel's own units. */
internal fun Pena.noPainel(q: Quadro, f: () -> Unit) = save { c.translate(q.pdx, q.pdy); c.scale(q.pk, q.pk); f() }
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

/** The title, in the thin spaced capitals of the other screens, and the closing button. */
internal fun Pena.cabecalho(q: Quadro, titulo: String) {
    val l = letras ?: return
    txt(titulo.uppercase(), 30f, 45f, 19f, l.sairaL, hex(0xEAF2FF), ls = 5.4f, luz = lg(0f, 30f, 0f, 46f, 0f to hex(0xF2F6FF), 1f to hex(0x8CC0FF)))
    fechar(q.fim, 36f)
}
/** "Procurar arquivo", where the screen's own button stands, for the moment it takes to go. */
internal val PROCURA_W = 128f
internal fun Quadro.procuraX() = if (emPe) 336f else 400f
internal fun Quadro.procuraY() = 20f
private fun Pena.procura(q: Quadro, t: String) {
    val l = letras ?: return; val x = q.procuraX(); val y = q.procuraY()
    rr(x, y, PROCURA_W, 32f, 16f, rgba(0xFFFFFF, 0.045f)); rrTraco(x + 0.5f, y + 0.5f, PROCURA_W - 1f, 31f, 15.5f, 1f, rgba(0x8CC0FF, 0.22f))
    txt(t, x + PROCURA_W / 2f, y + 20.6f, 13f, l.plexR, hex(0xC8DCFF), al = 1)
}

/* ---------- the discs ---------- */

/** What stays still over a disc while its label turns: the light, the clear rim and the metal hub, worked out once. */
internal object BrilhoCd {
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
internal fun preparaCds() { BrilhoCd.prepara(); preparaVitrine() }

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

/* ---------- the panel ---------- */

/** What the panel says of a game: its name, "2006 · Esporte" with the genre's colour, and the region. */
internal class Ficha(val nome: String, val fatos: String, val cor: Int, val regiao: String)

/** The panel's shell, still. */
internal fun Pena.painelTroca(pe: Pecas) = img(pe.figura("painelTroca", PW, PH) { q ->
    q.casca(0f, 0f, PW, PH, 20f); q.rect(12f, 202f, 246f, 1f, lg(12f, 0f, 258f, 0f, 0f to rgba(0x8CC0FF, 0f), 0.5f to rgba(0x8CC0FF, 0.28f), 1f to rgba(0x8CC0FF, 0f)))
}, PX - 30f, PY - 30f, PW + 60f, PH + 60f)

/** The chosen game under the tray: its cover, its name in up to two lines, year and genre, region. */
internal fun Pena.fichaTroca(f: Ficha, capa: android.graphics.Bitmap?, a: Float) {
    val l = letras ?: return; val x = 622f; val w = 182f; val y = 263f
    if (a <= 0f) return
    fun quebra(z: Float): List<String> {
        val li = ArrayList<String>(); var t0 = ""
        for (k in f.nome.split(' ')) { val t = if (t0.isEmpty()) k else "$t0 $k"; if (t0.isNotEmpty() && largura(t, z, l.plexM, 0.9f) > w) { li.add(t0); t0 = k } else t0 = t }
        li.add(t0); return li
    }
    var z = 16f; var li = quebra(z)
    while ((li.size > 2 || li.any { largura(it, z, l.plexM, 0.9f) > w }) && z > 13f) { z -= 0.5f; li = quebra(z) }
    if (li.size > 2) li = listOf(li[0], cabe(li.drop(1).joinToString(" "), z, l.plexM, w, 0.9f))
    val y2 = y + (li.size - 1) * z * 1.16f + 20f
    save {
        ga *= a
        if (capa != null) {
            val cx = 569f; val cy = 246f; val h = 57f; val cw = h * 0.7f
            estojo(capa, cx, cy, cw, h, 2.5f, Sombra(rgba(0, 0.55f), 9f, 4f))
            rect(cx, cy, cw, h, lg(cx, cy, cx + cw, cy + h, 0f to rgba(0xFFFFFF, 0.20f), 0.4f to rgba(0xFFFFFF, 0.03f), 0.41f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0f)))
            rrTraco(cx, cy, cw, h, 2.5f, 0.8f, rgba(0xC8DCFF, 0.30f))
        }
        li.forEachIndexed { i, s -> txt(cabe(s, z, l.plexM, w, 0.9f), x, y + i * z * 1.16f, z, l.plexM, hex(0xEAF2FF), ls = 0.9f) }
        var m = x
        if (f.fatos.isNotEmpty()) { circ(x + 4f, y2 - 4.2f, 3.5f, f.cor); txt(f.fatos, x + 14f, y2, 13f, l.plexR, hex(0xA9BBDA)); m = x + 22f + largura(f.fatos, 13f, l.plexR) }
        if (f.regiao.isNotEmpty()) {
            val rw = largura(f.regiao, 12f, l.plexSB, 0.8f) + 10f
            if (m + rw <= x + w + 6f) { rrTraco(m + 0.5f, y2 - 12.5f, rw, 16f, 4f, 1f, rgba(0x8CC0FF, 0.3f)); txt(f.regiao, m + 5.5f, y2 - 0.2f, 12f, l.plexSB, hex(0xA9BBDA), ls = 0.8f) }
        }
    }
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

/** The panel's key. */
internal fun Pena.teclaTroca(rotulo: String, press: Float, a: Float = 1f) = save { ga *= a; tecla(KX, KY, KW, KH, 0.86f, rotulo, press) }

/* ---------- the swap ---------- */

private fun sm(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
private fun ss(t: Float) = t * t * (3f - 2f * t)

/** The lid: opens, and falls with weight once the disc is in, with a small bounce. */
internal fun tampaTroca(ms: Float): Float {
    val s = Troca.ASSENTA
    if (ms < s + 50f) { val o = seg(ms, 60f, 430f); return mix(50f, 87f, o * o * (3f - 2f * o)) }
    val q = seg(ms, s + 50f, Troca.TRAVA); if (q < 1f) return 87f * (1f - q.pow(2.1f) * (1.35f - 0.35f * q))
    val b = ms - Troca.TRAVA; return if (b < 150f) 2.6f * sin(b / 150f * PIf) else 0f
}

/** What the scene needs to go on from the picture the box left: how many games, the chosen place, the light's sway, the discs. */
internal class Partida(val n: Int, val sel: Int, val giro: Float, val marcas: FloatArray, val velho: Boolean, val luzDe: (Int) -> LuzCapa?, val discoDe: (Int) -> DiscoArte?)

/** The swap, [ms] after the tap, from the very picture of the box to the disc being read. */
internal fun Pena.troca(pe: Pecas, q: Quadro, ms: Float, p: Partida, velho: DiscoArte?, novo: DiscoArte?, ficha: Ficha, capa: android.graphics.Bitmap?, tecla: String) {
    val e0 = Troca.ASSENTA; val lk = Troca.TRAVA; val imp = ms - lk; val sel = p.sel.toFloat()
    val g = sm(seg(ms, 260f, 1080f)); val zo = eio(seg(ms, Troca.SAI, Troca.FIM))
    val push = if (imp > 0f) exp(-imp / 90f) * sin(imp / 38f) * 2f else 0f
    val tx = q.painelX(BX); val ty = q.painelY(BY); val dd = 93f / 99f * BD * q.pk; val dentro = ms >= e0
    save {
        // The picture comes nearer to the drive.
        val mx = q.largura / 2f; val my = q.altura / 2f + 0.5f; val z = mix(1f, if (q.emPe) 1.1f else 1.22f, g) * (1f + 0.6f * zo)
        c.translate(mx, my); c.scale(z, z); c.translate(-mix(mx, tx, g), -(mix(my, ty + (if (q.emPe) 110f else 50f), g) + push))
        val o0 = 440f; val temVelho = p.velho && ms < o0; val up = seg(ms, lk, lk + 1000f)
        noPainel(q) {
            painelTroca(pe)
            bandejaCd(
                pe, if (dentro) novo else velho, temVelho || dentro, if (dentro && ms > lk) 375f * up.pow(4) + max(0f, ms - lk - 1000f) * 1.5f else 0f,
                w = if (ms > lk) 1500f * ei(up) else 0f, z = if (dentro) -1.7f * exp(-(ms - e0) / 70f) * sin((ms - e0) / 36f) else 0f,
                solto = if (dentro) 1f - seg(ms, e0, e0 + 170f) else seg(ms, 180f, o0), rim = if (imp > 0f) max(0.3f, exp(-imp / 260f)) else 0f, tampa = tampaTroca(ms),
            )
            fichaTroca(ficha, capa, 1f)
        }
        // The chosen disc is lifted straight out of the box, and only then goes to the drive.
        val l = lugarCd(0f); val i0 = if (p.n >= CICLO) Math.floorMod(p.sel, p.n) else p.sel
        val sobe = ss(seg(ms, 0f, 360f)) * 66f; val e = sm(seg(ms, 330f, e0 - 80f)); val cai = seg(ms, e0 - 250f, e0); val h = ss(seg(ms, 40f, 460f)) * (1f - cai * cai)
        val x = mix(l.x, tx, e); val y = mix(l.y + q.sobe - sobe, ty, e) - sin(PIf * e) * 14f; val d = mix(l.d, dd, ss(seg(ms, 330f, e0 - 120f))) * (1f + 0.07f * h)
        val solta = ms >= 330f || y - q.sobe + d / 2f < 279f
        fun disco() {
            val b = ss(seg(ms, 0f, 240f)); val r = d / 2f * 1.13f
            if (b < 1f) anelCd(x, y, d, 1f - b)
            mancha(Manchas.macia, x + 7f + h * 8f, y + 4f + h * 20f, r, r, 0.62f)
            cdVitrine(novo, x, y, d, mix(anguloCd(i0), 0f, ss(seg(ms, 80f, e0 - 160f))), 0.55f * (1f - ss(seg(ms, e0 - 300f, e0))), balanco(p.giro), sel, 1f - 0.13f * h * sin(PIf * seg(ms, 330f, e0 - 80f)), d * 0.017f * (1f - 0.6f * h), 1.2f + 1.8f * h)
        }
        val fora = ms < 900f; val anda = ei(seg(ms, 330f, 900f)) * -720f
        if (fora) save { c.translate(anda, q.sobe); vitrineFundo(pe, LuzCapa.cor(p.luzDe(p.sel), null, 0f)); vitrineDiscos(p.n, sel, menos = p.sel, anel = false, discoDe = p.discoDe) }
        if (!dentro && !solta) { mancha(Manchas.mancha, l.x, l.fl + 1f + q.sobe, l.d * 0.31f, 5f, 0.9f * (1f - sobe / 66f)); disco() }
        if (fora) save { c.translate(anda, q.sobe); vitrineFrente(pe, p.n, sel, p.marcas) }
        if (p.velho && ms >= o0 && ms < 1040f) {
            val u = seg(ms, o0, 1040f); val a = ss(cl(u * 2f)); val k = u.pow(2.2f); val vx = tx + k * 460f
            mancha(Manchas.macia, vx, ty + 8f - a * 20f - k * 60f, dd * 0.6215f, dd * 0.6215f, 0.5f)
            cd(velho, vx, ty - a * 20f - k * 70f, dd * (1f + 0.2f * u), 34f * k, ty = 1f - 0.12f * a, lean = 0.16f * k, th = 2f * a)
        }
        if (!dentro && solta) disco()
        val at = 1f - ss(seg(ms, 60f, 360f)); if (at > 0f) noPainel(q) { teclaTroca(tecla, 1f - seg(ms, 40f, 160f), at) }
    }
}

/** One swap being shown, over the whole app; it only draws and sounds, the swap itself runs at the same time. */
internal object Troca {
    /** The new disc seats, the lid latches, the scene starts to clear and is over. */
    const val ASSENTA = 1220f
    const val TRAVA = ASSENTA + 430f
    const val SAI = 2700f
    const val FIM = 3160f

    /** [discos] = the row as it was, [sel] = the chosen place in it, [giro] = the sway of its light at the tap. */
    class Cena(val velho: GameInfo?, val novo: GameInfo, val discos: List<GameInfo>, val sel: Int, val giro: Float, val ficha: Ficha, val titulo: String, val procura: String) {
        fun em(i: Int): GameInfo? = if (discos.size >= CICLO) discos[Math.floorMod(i, discos.size)] else discos.getOrNull(i)
    }
    val cena = mutableStateOf<Cena?>(null)

    /** With the phone's reduced animations nothing is shown and the game's own start makes the sound. */
    fun comeca(c: Cena, reduzido: Boolean) {
        if (reduzido) return
        NexusSons.entradaNaCena()
        cena.value = c
    }

    /** What sounds at each moment, as in the editor: the sound of entering starts as the disc seats and hits as the lid latches. */
    val SONS: List<Pair<Float, () -> Unit>> = listOf(
        70f to { NexusSons.tampa(true) }, 330f to { NexusSons.discoSolta() },
        ASSENTA to { NexusSons.discoEncaixa(); NexusSons.entrar() }, TRAVA to { NexusSons.trava(1f) },
    )
}

@Composable
internal fun TrocaOverlay() {
    val cena = Troca.cena.value ?: return
    val ctx = LocalContext.current; val dens = LocalDensity.current.density
    val pe = remember { Pecas(ctx, dens * 1.1f) }; val letras = remember { Letras(ctx) }; val tecla = str("nexus.discs.insert")
    val ms = remember(cena) { mutableFloatStateOf(0f) }
    val partida = remember(cena) { Partida(cena.discos.size, cena.sel, cena.giro, marcasDaLuz(cena.discos.map { it.title }), cena.velho != null, { i -> cena.em(i)?.let { CenaArte.luzPronta(it) } }) { CenaArte.soltoPronto(cena.discos[it]) } }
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
            .graphicsLayer { alpha = 1f - ss(seg(ms.floatValue, Troca.SAI, Troca.FIM)) },
    ) {
        val t = ms.floatValue; val q = Quadro(size.width, size.height)
        drawIntoCanvas { cv ->
            val p = Pena(cv.nativeCanvas, letras)
            p.fundoTroca(q, size.width, size.height)
            p.luzVitrine(q, size.width, size.height, partida.sel.toFloat(), 1f - 0.5f * ss(seg(t, 200f, 900f)), 1f - ss(seg(t, 200f, 760f)), partida.luzDe)
            p.quadro(q) { p.troca(pe, q, t, partida, velho.value, novo.value, cena.ficha, CenaArte.capaPronta(cena.novo), tecla) }
            if (t < 260f) p.quadro(q) { p.ga *= 1f - ss(t / 260f); p.cabecalho(q, cena.titulo); p.procura(q, cena.procura) }
        }
    }
}
