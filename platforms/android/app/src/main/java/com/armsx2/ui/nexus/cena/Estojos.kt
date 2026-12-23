package com.armsx2.ui.nexus.cena

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/*
 * The Home's row of cases (owner, editor "Nexus 2: carrossel e entrada do CD", 22/12, "Mais profundo", 39 dp apart, 37°):
 * real PS2 cases with the official front and spine, floating over a lit floor. The one in the middle faces straight; the
 * ones beside it stand back, turned so their side shows, and take its shadow. The editor's modelos.js, in its own units:
 * a case is [CASO_W] wide and the row is drawn around (0, 0) = the middle of the floor line.
 */

internal const val CASO_W = 176.6f
internal const val CASO_H = CASO_W / 0.7f
/** The case's textures are drawn in these units (the editor's 132 wide face), [TEX] px each. */
private const val FW = 132f
private const val FH = FW / 0.7f
private const val LW = 13.5f
private const val TEX = 4f
private const val REFLEXO = 0.46f

/** The curve through the values of each place (0 the middle, 1 beside it, 2, 3): the editor's own spline. */
internal fun cur(p: FloatArray, x: Float): Float {
    val n = p.size - 1
    if (x >= n) return p[n] + (p[n] - p[n - 1]) * (x - n)
    val i = x.toInt().coerceAtLeast(0); val t = x - i
    fun m(j: Int) = if (j <= 0) p[1] - p[0] else if (j >= n) p[n] - p[n - 1] else (p[j + 1] - p[j - 1]) / 2f
    val t2 = t * t; val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * p[i] + (t3 - 2 * t2 + t) * m(i) + (-2 * t3 + 3 * t2) * p[i + 1] + (t3 - t2) * m(i + 1)
}

/* place, size, turn, height, lean and veil of a case by its distance from the middle */
private val CX = floatArrayOf(0f, 1.04f, 1.59f, 2.04f)
private val CS = floatArrayOf(1f, 0.80f, 0.64f, 0.53f)
private val CR = floatArrayOf(0f, 37f, 48f, 53f)
private val CY = floatArrayOf(15f, 34f, 50f, 62f)
private val CT = floatArrayOf(0f, 2f, 3.4f, 4.2f)
private val CV = floatArrayOf(0f, 0.10f, 0.34f, 0.58f)
private const val CAMERA = 2.1f
private const val GROSSO = 1.14f

/** How far a drag moves the row by one place. */
internal val CASO_PASSO = CX[1] * CASO_W

/** Where the case [d] places from the middle stands: its middle, its size against the front one and how much of it shows. */
internal class LugarCaso(val x: Float, val esc: Float, val sobe: Float, val gira: Float, val inclina: Float, val veu: Float, val alfa: Float)
internal fun lugarCaso(d: Float, alem: Float, ms: Float): LugarCaso {
    val ad = abs(d); val s = sign(d)
    val onda = sin(ms / 1500f + d * 1.7f) * 1.8f
    return LugarCaso(
        s * cur(CX, ad) * CASO_W, cur(CS, ad), max(0f, cur(CY, ad) + onda), s * min(68f, cur(CR, ad)), s * cur(CT, ad),
        cl(cur(CV, ad) + 0.45f * alem, 0f, 0.88f), cl((2.75f - ad) / 0.5f),
    )
}

/** Soft round and boxed shadows and the case's opening edge, worked out once: a picture is far lighter than a blur a frame. */
internal object Manchas {
    private fun faz(w: Int, h: Int, f: (Pena) -> Unit) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { f(Pena(Canvas(it), null)) }
    val mancha by lazy { faz(128, 128) { it.rect(0f, 0f, 128f, 128f, rg(64f, 64f, 0f, 64f, 0f to rgba(0, 1f), 0.35f to rgba(0, 0.72f), 0.7f to rgba(0, 0.2f), 1f to rgba(0, 0f))) } }
    val macia by lazy { faz(160, 160) { it.rect(0f, 0f, 160f, 160f, rg(80f, 80f, 40f, 80f, 0f to rgba(0, 1f), 0.45f to rgba(0, 0.55f), 1f to rgba(0, 0f))) } }
    val firme by lazy { faz(160, 160) { it.rect(0f, 0f, 160f, 160f, rg(80f, 80f, 64f, 80f, 0f to rgba(0, 1f), 0.4f to rgba(0, 0.6f), 1f to rgba(0, 0f))) } }
    val caixa by lazy {
        faz(160, 210) { for (i in 0 until 18) { val q = i * 1.35f; it.rr(2f + q, 2f + q, 156f - 2f * q, 206f - 2f * q, 24f - q * 0.9f, rgba(0, 0.105f)) } }
    }
    /** The side that opens, with its two shells and the thumb notch. */
    val abertura by lazy {
        faz((LW * TEX).toInt(), (FH * TEX).toInt()) {
            it.c.scale(TEX, TEX)
            it.rect(0f, 0f, LW, FH, lg(0f, 0f, LW, 0f, 0f to hex(0x1E2129), 0.46f to hex(0x111318), 0.5f to hex(0), 0.54f to hex(0x2B2F39), 1f to hex(0x0C0D11)))
            it.rr(2.4f, FH * 0.42f, LW - 4.8f, FH * 0.16f, 2f, hex(0x050609)); it.rrTraco(2.4f, FH * 0.42f, LW - 4.8f, FH * 0.16f, 2f, 0.4f, rgba(0xC8DCFF, 0.2f))
            it.rect(0f, 0f, LW, 0.7f, rgba(0xFFFFFF, 0.28f))
        }
    }
    val aberturaReflexo by lazy { reflexo(abertura) }
}

internal fun Pena.mancha(b: Bitmap, x: Float, y: Float, rx: Float, ry: Float, a: Float) { if (a > 0f) img(b, x - rx, y - ry, 2f * rx, 2f * ry, min(1f, a)) }

/** The front upside down, fading and losing sharpness away from the floor. */
private fun reflexo(im: Bitmap): Bitmap {
    val w = max(1, im.width / 2); val fh = im.height / 2f; val h = (fh * REFLEXO).toInt()
    val o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(o); val q = Pena(c, null)
    // Halved step by step and doubled back, so each step is a true mean: no blocks in the blur.
    var pouco = im; repeat(4) { pouco = Bitmap.createScaledBitmap(pouco, max(1, pouco.width / 2), max(1, pouco.height / 2), true) }
    repeat(3) { pouco = Bitmap.createScaledBitmap(pouco, pouco.width * 2, pouco.height * 2, true) }
    q.save { c.translate(0f, fh); c.scale(1f, -1f); q.img(im, 0f, 0f, w.toFloat(), fh) }
    // The blurred one comes in with the distance.
    val n = c.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
    q.save { c.translate(0f, fh); c.scale(1f, -1f); q.img(pouco, 0f, 0f, w.toFloat(), fh) }
    fun corta(s: android.graphics.Shader) = c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = s; xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    corta(lg(0f, 0f, 0f, h.toFloat(), 0f to rgba(0, 0.15f), 0.35f to rgba(0, 1f), 1f to rgba(0, 1f)))
    c.restoreToCount(n)
    corta(lg(0f, 0f, 0f, h.toFloat(), 0f to rgba(0, 0.95f), 0.3f to rgba(0, 0.52f), 0.65f to rgba(0, 0.15f), 1f to rgba(0, 0f)))
    return o
}

/** The lively mean colour of a cover, for the light it throws on the floor. */
internal fun corViva(b: Bitmap): Int {
    val s = Bitmap.createScaledBitmap(b, 12, 12, true); var r = 0f; var g = 0f; var a = 0f; var w = 0f
    for (y in 0 until 12) for (x in 0 until 12) {
        val v = s.getPixel(x, y); val vr = v shr 16 and 255; val vg = v shr 8 and 255; val vb = v and 255
        val hi = max(vr, max(vg, vb)); val lo = min(vr, min(vg, vb)); val q = (hi - lo) / 255f * (hi / 255f) + 0.02f
        r += vr * q; g += vg * q; a += vb * q; w += q
    }
    r /= w; g /= w; a /= w; val k = 235f / max(1f, max(r, max(g, a)))
    fun c(v: Float) = Math.round(cl(v * k, 30f, 255f))
    return c(r) shl 16 or (c(g) shl 8) or c(a)
}

/** The front of one case, ready to draw. */
internal class FrenteCaso(val face: Bitmap, val cor: Int) {
    val reflexo = reflexo(face)
    val luz: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also {
        Pena(Canvas(it), null).rect(0f, 0f, 64f, 64f, rg(32f, 32f, 0f, 32f, 0f to rgba(cor, 0.85f), 0.4f to rgba(cor, 0.34f), 1f to rgba(cor, 0f)))
    }
    fun prepara() = apply { face.setHasMipMap(true) }

    companion object {
        private fun tela(f: (Pena) -> Unit) = Bitmap.createBitmap((FW * TEX).toInt(), (FH * TEX).toInt(), Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b); c.scale(TEX, TEX); f(Pena(c, null))
        }

        /** The official front in the case: the sleeve folds from the spine with no frame on the left; black plastic on the
         *  other three sides, the film's edge and its faint sheen. */
        fun de(capa: Bitmap) = FrenteCaso(tela { q ->
            val w = FW; val h = FH; val y = 3.7f; val ww = w - 4.3f; val hh = h - 7f
            q.c.clipPath(Path().apply {
                moveTo(1f, 0f); lineTo(w - 5f, 0f); quadTo(w, 0f, w, 5f); lineTo(w, h - 5f); quadTo(w, h, w - 5f, h); lineTo(1f, h)
                quadTo(0f, h, 0f, h - 1f); lineTo(0f, 1f); quadTo(0f, 0f, 1f, 0f); close()
            })
            q.rect(0f, 0f, w, h, lg(0f, 0f, 0f, h, 0f to hex(0x34363B), 0.02f to hex(0x1D1E22), 0.5f to hex(0x141518), 1f to hex(0x0B0C0E)))
            q.save {
                q.c.clipPath(Path().apply { moveTo(0f, y); lineTo(ww - 1.5f, y); quadTo(ww, y, ww, y + 1.5f); lineTo(ww, y + hh - 1.5f); quadTo(ww, y + hh, ww - 1.5f, y + hh); lineTo(0f, y + hh); close() })
                q.capa(capa, 0f, y, ww, hh)
                q.rect(0f, y, ww, hh, lg(0f, y, ww * 0.9f, y + hh * 0.8f, 0f to rgba(0xFFFFFF, 0.075f), 0.35f to rgba(0xFFFFFF, 0.03f), 0.6f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0.03f)))
                q.rect(0f, y, 2.6f, hh, lg(0f, 0f, 2.6f, 0f, 0f to rgba(0xFFFFFF, 0.34f), 0.4f to rgba(0xFFFFFF, 0.10f), 1f to rgba(0, 0f)))
            }
            q.rect(0f, y - 0.7f, ww + 0.2f, 0.7f, rgba(0xBEC4CE, 0.42f)); q.rect(ww, y, 0.7f, hh, rgba(0xAAB0BC, 0.30f)); q.rect(0f, y + hh, ww + 0.2f, 0.55f, rgba(0x969CA8, 0.26f))
            q.rect(w - 3.6f, 0f, 3.6f, h, lg(w - 3.6f, 0f, w, 0f, 0f to rgba(0, 0.35f), 0.5f to rgba(0xFFFFFF, 0.05f), 1f to rgba(0xFFFFFF, 0.16f)))
            q.rect(0f, 0f, w, 0.5f, rgba(0xFFFFFF, 0.22f))
        }, corViva(capa)).prepara()

        /** "Ver todos": nine covers of the library, the words and the real count. */
        fun todos(capas: List<Bitmap?>, letras: Letras, rotulo: String, conta: String) = FrenteCaso(tela { q ->
            val w = FW; val h = FH
            q.clipRr(0f, 0f, w, h, 6f); q.rect(0f, 0f, w, h, hex(0x0A1430))
            val cw = (w - 18f) / 3f; val ch = (h - 18f) / 3f
            for (i in 0 until 9) q.save {
                val x = 6f + (i % 3) * (cw + 3f); val y = 6f + (i / 3) * (ch + 3f)
                q.clipRr(x, y, cw, ch, 2f); q.rect(x, y, cw, ch, hex(0x1E2C50)); capas.getOrNull(i)?.let { q.capa(it, x, y, cw, ch) }
            }
            q.rect(0f, h * 0.45f, w, h * 0.55f, lg(0f, h * 0.45f, 0f, h, 0f to rgba(0x050B1C, 0f), 0.45f to rgba(0x050B1C, 0.93f), 1f to hex(0x050B1C)))
            q.txt(rotulo, w / 2f, h - 26f, 15f, letras.plexSB, hex(0xEAF2FF), al = 1); q.txt(conta, w / 2f, h - 11f, 10.5f, letras.plexM, hex(0xA9BBDA), ls = 0.6f, al = 1)
            q.rrTraco(0.4f, 0.4f, w - 0.8f, h - 0.8f, 6f, 0.8f, rgba(0xC8DCFF, 0.2f))
        }, 0x6E96EB).prepara()
    }
}

/** The spine of one case, ready to draw. */
internal class LombadaCaso(val face: Bitmap) {
    val reflexo = reflexo(face)

    companion object {
        /** Where the spine stands in the cover source's pictures of the whole case (567 × 878, one frame for all of them):
         *  top left, top right, bottom right, bottom left. */
        private val QUINA = floatArrayOf(7.8f, 37f, 38.8f, 25f, 36.8f, 859f, 5f, 850f)
        private const val PW = 567f
        private const val PH = 878f

        /** The spine taken out of the picture of the whole case and laid flat; null when the picture is another shape. */
        fun doEstojo(caso: Bitmap): Bitmap? {
            if (abs(caso.width / caso.height.toFloat() - PW / PH) > 0.01f) return null
            val w = 70; val h = 900
            val o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val k = caso.width / PW; val de = FloatArray(8) { QUINA[it] * k }
            val m = Matrix().apply { setPolyToPoly(de, 0, floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat()), 0, 4) }
            Pena(Canvas(o), null).img(caso, m)
            return o
        }

        private fun faz(meio: (Pena) -> Unit): LombadaCaso {
            val b = Bitmap.createBitmap((LW * TEX).toInt(), (FH * TEX).toInt(), Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(TEX, TEX); val q = Pena(c, null)
            val w = LW; val h = FH
            c.clipPath(Path().apply { moveTo(3f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(3f, h); quadTo(0f, h, 0f, h - 3.4f); lineTo(0f, 3.4f); quadTo(0f, 0f, 3f, 0f); close() })
            q.rect(0f, 0f, w, h, lg(0f, 0f, 0f, h, 0f to hex(0x3A3C42), 0.03f to hex(0x1B1C20), 1f to hex(0x0B0C0E)))
            meio(q)
            q.rect(0f, 3f, w, 0.7f, rgba(0xBEC4CE, 0.45f))
            // Slightly rounded: darker at the ends, a thread of light on the fold with the front.
            q.rect(0f, 0f, w, h, lg(0f, 0f, w, 0f, 0f to rgba(0, 0.42f), 0.18f to rgba(0, 0.06f), 0.42f to rgba(0xFFFFFF, 0.10f), 0.7f to rgba(0xFFFFFF, 0f), 0.93f to rgba(0, 0.10f), 1f to rgba(0xFFFFFF, 0.30f)))
            return LombadaCaso(b)
        }

        /** The official spine. */
        fun de(arte: Bitmap) = faz { it.img(arte, 0.35f, 3.7f, LW - 0.35f, FH - 7f) }

        /** No spine to be had: black, with the game's name down it. */
        fun comNome(nome: String, letras: Letras) = faz { q ->
            q.rect(0.35f, 3.7f, LW - 0.35f, FH - 7f, hex(0x0D0E12))
            var z = 8f; while (z > 5f && q.largura(nome, z, letras.plexSB) > FH - 40f) z -= 0.5f
            q.save { q.c.translate(LW / 2f - z * 0.35f, 22f); q.c.rotate(90f); q.txt(nome, 0f, 0f, z, letras.plexSB, hex(0xDCE3EF)) }
        }
    }
}

internal class ArteCaso(val frente: FrenteCaso, val lombada: LombadaCaso?)

private val M = Matrix()
private val DE = FloatArray(8)
private val PARA = FloatArray(8)
/** A face in true perspective: [a] and [b] are its left and right edges as x, top, bottom. */
private fun Pena.plano(im: Bitmap, a: FloatArray, b: FloatArray, alfa: Float = 1f) {
    if (b[0] - a[0] < 0.15f || alfa <= 0f) return
    val w = im.width.toFloat(); val h = im.height.toFloat()
    DE[0] = 0f; DE[1] = 0f; DE[2] = w; DE[3] = 0f; DE[4] = w; DE[5] = h; DE[6] = 0f; DE[7] = h
    PARA[0] = a[0]; PARA[1] = a[1]; PARA[2] = b[0]; PARA[3] = b[1]; PARA[4] = b[0]; PARA[5] = b[2]; PARA[6] = a[0]; PARA[7] = a[2]
    if (!M.setPolyToPoly(DE, 0, PARA, 0, 4)) return
    val g = ga; ga *= alfa; img(im, M); ga = g
}
private fun quadro(a: FloatArray, b: FloatArray) = Path().apply { moveTo(a[0], a[1]); lineTo(b[0], b[1]); lineTo(b[0], b[2]); lineTo(a[0], a[2]); close() }

/** The lights behind the row and on its floor; [w] is the screen's width in these units. */
internal fun Pena.chaoCasos(w: Float) {
    save { c.translate(0f, -136f); c.scale(1f, 1.15f); tela(-200f, -200f, 400f, 400f, rg(0f, 0f, 30f, 190f, 0f to rgba(0x508CF0, 0.46f), 1f to rgba(0x508CF0, 0f))) }
    save {
        c.clipRect(-w / 2f, -60f, w / 2f, 110f); c.translate(0f, 12f); c.scale(1f, 0.24f)
        rect(-300f, -300f, 600f, 600f, rg(0f, 0f, 0f, 300f, 0f to rgba(0x4A74CE, 0.79f), 0.45f to rgba(0x3456A6, 0.47f), 1f to rgba(0x1E3670, 0f)))
    }
}

/**
 * One case, [d] places from the middle. [alem] = how far past the row's end it is, [ms] = the clock of the floating and of
 * the light that crosses the front case every 7 s ([brilha]).
 */
internal fun Pena.caso(arte: ArteCaso, d: Float, alem: Float, ms: Float, brilha: Boolean) {
    val g = lugarCaso(d, alem, ms); if (g.alfa <= 0f) return
    val w = CASO_W * g.esc; val h = CASO_H * g.esc; val dist = CAMERA * w; val t = rad(g.gira); val co = cos(t); val se = sin(t)
    val y0 = -g.sobe; val ey = h / 2f; val gr = LW / FW * w * GROSSO; val frente = cl(1f - abs(d))
    fun p(u: Float, z: Float): FloatArray { val x = u * co + z * se; val f = -u * se + z * co; val s = dist / (dist - f); return floatArrayOf(g.x + x * s, y0 - ey + (ey - h) * s, y0 - ey + ey * s, s) }
    val e = p(-w / 2f, 0f); val r = p(w / 2f, 0f); val cx = (e[0] + r[0]) / 2f; val hw = (r[0] - e[0]) / 2f; val veu = g.veu; val cor = arte.frente.cor
    val lado = abs(se) > 0.02f; val l0 = if (se > 0f) p(-w / 2f, -gr) else p(w / 2f, 0f); val l1 = if (se > 0f) p(-w / 2f, 0f) else p(w / 2f, -gr)
    // Turned to the right its spine shows; to the left, the side that opens.
    val lomb = if (se > 0f) arte.lombada?.face else Manchas.abertura; val lombR = if (se > 0f) arte.lombada?.reflexo else Manchas.aberturaReflexo
    save {
        ga *= g.alfa
        // The floor: the cover's light first, then the shadow over it, so the shadow is seen; then the reflection.
        fun luz(x: Float, y: Float, rx: Float, ry: Float, a: Float) = brilho(arte.frente.luz, x, y, rx, ry, a)
        luz(cx, 18f, hw * 2.3f, 46f, (if (frente > 0f) 0.72f else 0.34f) * (1f - veu * 0.7f))
        mancha(Manchas.mancha, cx + hw * 0.14f, 9f, hw * 1.65f, 22f, 0.80f * (1f - veu * 0.3f)); mancha(Manchas.mancha, cx + hw * 0.07f, 6f, hw * 1.08f, 10f, 0.85f)
        val some = 1f - cl(g.sobe / 60f) * 0.25f; val al = 0.34f * (1f - veu * 0.6f) * some; val desce = 1.25f * g.sobe + 0.5f
        fun rf(q: FloatArray) = floatArrayOf(q[0], q[2] + desce * q[3], q[2] + (desce + h * REFLEXO) * q[3])
        plano(arte.frente.reflexo, rf(e), rf(r), al)
        if (lado && lombR != null) plano(lombR, rf(l0), rf(l1), al * 0.8f)
        // The case.
        c.rotate(g.inclina, g.x, y0 - h / 2f)
        val z = 1.22f * (0.55f + 0.45f * frente)
        mancha(Manchas.caixa, cx + w * 0.10f * z, y0 - h / 2f + h * 0.075f * z, hw * 1.19f, h * 0.59f, 0.62f)
        mancha(Manchas.caixa, cx + w * 0.03f, y0 - h / 2f + h * 0.02f, hw * 1.05f, h * 0.525f, 0.5f)
        if (lado && lomb != null) { plano(lomb, l0, l1); path(quadro(l0, l1), rgba(0x040816, cl(veu * 0.8f + 0.10f))) }
        plano(arte.frente.face, e, r)
        val frenteQ = quadro(e, r)
        // Turned away from the light, the front darkens little by little.
        if (lado) { val q = abs(se); path(frenteQ, if (se > 0f) lg(e[0], 0f, r[0], 0f, 0f to rgba(0x030714, 0.06f * q), 1f to rgba(0x030714, 0.62f * q)) else lg(e[0], 0f, r[0], 0f, 0f to rgba(0x030714, 0.58f * q), 1f to rgba(0x030714, 0.04f * q))) }
        if (veu > 0.01f) path(frenteQ, rgba(0x081028, veu))
        // The floor's light climbs the foot of the case.
        val f = (if (frente > 0f) 0.30f + 0.10f * frente else 0.30f) * (1f - veu * 0.8f); val pe = max(e[2], r[2])
        sobeLuz(frenteQ, e[0], r[0], pe, h, cor, f); path(Path().apply { moveTo(e[0], e[2] - 1.1f); lineTo(r[0], r[2] - 1.1f); lineTo(r[0], r[2]); lineTo(e[0], e[2]); close() }, rgba(cor, f * 1.2f)); if (lado) sobeLuz(quadro(l0, l1), l0[0], l1[0], pe, h, cor, f)
        fun faixa(x0: Float, y1: Float, x1: Float, y2: Float, s: android.graphics.Shader) = save { c.clipPath(frenteQ); rect(x0, y1, x1 - x0, y2 - y1, s) }
        // A fixed light runs over the front as it turns.
        if (frente > 0f && frente < 1f && abs(g.gira) < 40f) {
            val q = e[0] + (r[0] - e[0]) * (1f - frente) * 1.4f; val a = 0.20f * sin(PIf * frente)
            faixa(e[0], y0 - h * 1.2f, r[0], y0 + h * 0.2f, lg(q - w * 0.28f, y0 - h, q + w * 0.12f, y0 - h * 0.8f, 0f to rgba(0xFFFFFF, 0f), 0.5f to rgba(0xFFFFFF, a), 1f to rgba(0xFFFFFF, 0f)))
        }
        val b = (ms % 7000f) / 7000f
        if (brilha && abs(d) < 0.02f && b > 0.6f && b < 0.82f) {
            val q = (b - 0.6f) / 0.22f; val v = mix(e[0] - w * 0.9f, r[0] + w * 0.9f, eio(q)); val a = 0.26f * sin(PIf * q)
            faixa(e[0], y0 - h * 1.1f, r[0], y0 + h * 0.1f, lg(v - w * 0.2f, y0 - h * 0.6f, v + w * 0.2f, y0 - h * 0.38f, 0f to rgba(0xFFFFFF, 0f), 0.42f to rgba(0xFFFFFF, a * 0.35f), 0.5f to rgba(0xFFFFFF, a), 0.58f to rgba(0xFFFFFF, a * 0.35f), 1f to rgba(0xFFFFFF, 0f)))
        }
    }
}

private fun Pena.sobeLuz(onde: Path, x0: Float, x1: Float, pe: Float, h: Float, cor: Int, f: Float) = save {
    c.clipPath(onde)
    tela(x0, pe - h * 0.34f, x1 - x0, h * 0.34f, lg(0f, pe - h * 0.34f, 0f, pe, 0f to rgba(cor, 0f), 0.6f to rgba(cor, f * 0.28f), 1f to rgba(cor, f)))
}
