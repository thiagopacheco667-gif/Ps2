package com.armsx2.ui.nexus.cena

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The discs of "Trocar disco" (owner, editor "Nexus 2: trocar disco, Vitrine de vidro", 23/12, "Refinada"): a glass box in
 * perspective, open at the top, with a groove for each disc on its polished floor. The chosen one stands in front, the next
 * ones behind it towards the back; the one that leaves tips forward over its foot. Everything — discs, grooves, floor,
 * walls — goes along one line towards ([VX], [VY]). In the editor's 904 × 407 dp phone.
 */

/** Foot of the chosen disc, the way to the back of the box, and its front wall. */
internal const val RX = 214f
private const val RF = 328f
private const val VX = 206f
private const val VY = -60f
internal const val VIDRO_X = 46f
internal const val VIDRO_W = 292f
private const val VIDRO_Y = 280f
private const val VIDRO_H = 58f
private const val BASE_H = 7f
internal const val CD = 232f
/** One place of a drag, and the light under the box: its line and where the first and the last game stand on it. */
internal const val PASSO = 170f
internal const val LUZ_Y = VIDRO_Y + VIDRO_H + BASE_H + 3f
internal const val LUZ_X0 = VIDRO_X + 22f
internal const val LUZ_X1 = VIDRO_X + VIDRO_W - 22f
/** With this many games or more the row goes round; with fewer it has two ends, so no disc shows twice. */
internal const val CICLO = 6

private const val FUNDO = 1.13f
private val LUGAR = floatArrayOf(0f, 0.27f, 0.49f, 0.68f, 0.845f, 1f)
private val VEU = floatArrayOf(0f, 0.10f, 0.20f, 0.30f, 0.42f, 0.55f)
private fun esc(t: Float) = 1f - 0.34f * t

/** Where the disc [k] places behind the chosen one stands (below 0 = leaving, tipped forward by [ty]). [fl] = its foot. */
internal class LugarCd(val x: Float, val d: Float, val ty: Float, val fl: Float, val veu: Float, val alfa: Float, val t: Float) { val y get() = fl - d / 2f * ty }
internal fun lugarCd(k: Float): LugarCd {
    if (k < 0f) { val t = -k; return LugarCd(RX - 7f * t, CD * (1f + 0.12f * t), max(0.05f, cos(t * PIf * 0.47f)), RF + 2f * t, 0f, cl((1f - t) / 0.62f), 0f) }
    val t = if (k == 0f) 0f else cur(LUGAR, k)
    return LugarCd(RX + VX * t, CD * esc(t), 1f, RF + VY * t, cur(VEU, k), cl((CICLO - 1 - k) / 0.8f), t)
}
/** The discs in sight at [sel] of [n], the farthest first: which game and how many places behind the chosen one. */
internal fun discosEmVista(n: Int, sel: Float): List<Pair<Int, Float>> {
    val r = floor(sel - 1f).toInt() + 1..floor(sel + CICLO - 1).toInt()
    return (if (n >= CICLO) r.map { Math.floorMod(it, n) to it - sel } else r.filter { it in 0 until n }.map { it to it - sel }).filter { it.second > -1f }.asReversed()
}
/** The angle a game's disc rests at, as discs put in by hand. */
internal fun anguloCd(i: Int) = ((i + 1) * 47 % 40) - 20f

/** The light of a cover on the screen: the cover itself, blurred to a mist that clears towards the panel, and its lively colour. */
internal class LuzCapa(val nevoa: Bitmap, val cor: Int) {
    companion object {
        fun de(capa: Bitmap): LuzCapa {
            var m = capa; while (m.width > 90) m = Bitmap.createScaledBitmap(m, max(1, m.width / 2), max(1, m.height / 2), true)
            fun novo(w: Int, h: Int, f: (Canvas) -> Unit) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { f(Canvas(it)) }
            val faixa = novo(28, 18) { it.drawBitmap(m, Rect(0, (m.height * 0.18f).toInt(), m.width, (m.height * 0.68f).toInt()), RectF(0f, 0f, 28f, 18f), Paint(Paint.FILTER_BITMAP_FLAG)) }
            val b = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(faixa, 14, 9, true), 56, 36, true)
            return LuzCapa(novo(226, 102) { c ->
                val q = Pena(c, null); q.rect(0f, 0f, 226f, 102f, hex(0x050B1C)); q.img(b, -15f, -10f, 256f, 122f, 0.5f)
                q.rect(0f, 0f, 226f, 102f, lg(0f, 0f, 0f, 102f, 0f to rgba(0x050B1C, 0.35f), 0.45f to rgba(0x050B1C, 0.42f), 0.82f to rgba(0x050B1C, 0.94f), 1f to hex(0x050B1C)))
                c.drawRect(0f, 0f, 226f, 102f, Paint().apply {
                    shader = lg(0f, 0f, 226f, 0f, 0f to rgba(0, 0.9f), 0.35f to rgba(0, 0.8f), 0.75f to rgba(0, 0.25f), 1f to rgba(0, 0.1f))
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                })
            }, corViva(capa))
        }
        /** The light between two covers, mostly the interface's own blue. */
        fun cor(a: LuzCapa?, b: LuzCapa?, t: Float): Int {
            fun ch(s: Int): Int {
                val az = AZUL shr s and 255; val x = a?.cor?.let { it shr s and 255 } ?: az; val y = b?.cor?.let { it shr s and 255 } ?: x
                return Math.round(mix(x.toFloat(), y.toFloat(), t) * 0.34f + az * 0.66f) shl s
            }
            return ch(16) or ch(8) or ch(0)
        }
        private const val AZUL = 0x467CEC
    }
}

/** The mist of the covers over the night and the light behind the chosen disc. [forte] 0..1 dims the mist, [luz] the light. */
internal fun Pena.luzVitrine(q: Quadro, w: Float, h: Float, sel: Float, forte: Float, luz: Float, luzDe: (Int) -> LuzCapa?) = quadro(q) {
    val b = floor(sel).toInt(); val t = (sel - b).let { it * it * (3f - 2f * it) }; val l0 = luzDe(b); val l1 = if (t > 0f) luzDe(b + 1) else null
    val x = -q.x / q.s; val y = -q.y / q.s
    if (l0 != null) img(l0.nevoa, x, y, w / q.s, h / q.s, 0.42f * forte * (if (l1 != null) 1f - t else 1f))
    if (l1 != null) img(l1.nevoa, x, y, w / q.s, h / q.s, 0.42f * forte * t)
    if (luz > 0f) save { ga *= luz; val cor = LuzCapa.cor(l0, l1, t); val cy = 206f + q.sobe; tela(RX - 235f, cy - 235f, 470f, 470f, rg(RX, cy, 60f, 235f, 0f to rgba(cor, 0.50f), 0.5f to rgba(cor, 0.15f), 1f to rgba(cor, 0f))) }
}

/* ---------- the glass box ---------- */

private class P(val x: Float, val y: Float)
private val FTE = P(VIDRO_X, VIDRO_Y)
private val FTD = P(VIDRO_X + VIDRO_W, VIDRO_Y)
private val FBE = P(VIDRO_X, VIDRO_Y + VIDRO_H)
private val FBD = P(VIDRO_X + VIDRO_W, VIDRO_Y + VIDRO_H)
private const val MEIO = VIDRO_X + VIDRO_W / 2f
/** A point of the front wall taken to the back one. */
private fun atras(p: P) = P(MEIO + 22f + VX * FUNDO + (p.x - MEIO) * esc(FUNDO), RF + VY * FUNDO + (p.y - RF) * esc(FUNDO))
private val TTE = atras(FTE)
private val TTD = atras(FTD)
private val TBE = atras(FBE)
private val TBD = atras(FBD)
private fun face(vararg l: P) = Path().apply { l.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
private val CHAO by lazy { face(FBE, FBD, TBD, TBE) }
private fun Pena.fio(a: P, b: P, w: Float, s: android.graphics.Shader) = pathTraco(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y) }, w, s)
private fun Pena.fio(a: P, b: P, w: Float, cor: Int) = linha(a.x, a.y, b.x, b.y, w, cor)

private object Luzes {
    private fun faz(f: (Pena) -> Unit) = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).also { f(Pena(Canvas(it), null)) }
    val sombraCaixa by lazy { faz { it.rect(0f, 0f, 160f, 160f, rg(80f, 80f, 30f, 80f, 0f to rgba(0, 0.9f), 0.7f to rgba(0, 0.5f), 1f to rgba(0, 0f))) } }
    val halo by lazy { faz { it.rect(0f, 0f, 160f, 160f, rg(80f, 80f, 46f, 80f, 0f to rgba(0x3C82FA, 0.8f), 0.45f to rgba(0x3C82FA, 0.25f), 1f to rgba(0x3C82FA, 0f))) } }
}
internal fun preparaVitrine() { Luzes.sombraCaixa; Luzes.halo }

/** Behind the discs: the shadow on the floor, the polished base with its grooves, the back wall and the left one. */
internal fun Pena.vitrineFundo(pe: Pecas, cor: Int) {
    img(pe.figura("vitrineFundo", 640f, 180f) { q ->
        q.c.translate(0f, -215f)
        q.save { q.c.translate(300f, FBE.y + 4f); q.c.skew(-1.6f, 0f); q.mancha(Luzes.sombraCaixa, 0f, -10f, 250f, 56f, 0.85f) }
        q.path(CHAO, lg(0f, TBE.y, 0f, FBE.y, 0f to hex(0x070F26), 0.6f to hex(0x0B1733), 1f to hex(0x122248)))
        q.path(CHAO, lg(VIDRO_X, 0f, TBD.x, 0f, 0f to rgba(0x8CC0FF, 0.02f), 0.42f to rgba(0xA0C8FF, 0.12f), 1f to rgba(0x8CC0FF, 0.02f)))
        q.path(face(TTE, TTD, TBD, TBE), lg(0f, TTE.y, 0f, TBE.y, 0f to rgba(0x78A5F0, 0.10f), 1f to rgba(0x28468C, 0.22f)))
        q.fio(TTE, TTD, 1.1f, rgba(0xBED7FF, 0.50f)); q.fio(TBE, TBD, 0.8f, rgba(0x8CC0FF, 0.22f)); q.fio(TTE, TBE, 1f, rgba(0xBED7FF, 0.34f))
        q.path(face(FTE, TTE, TBE, FBE), rgba(0x3C64BE, 0.07f))
        q.fio(FTE, TTE, 1.1f, lg(FTE.x, 0f, TTE.x, 0f, 0f to rgba(0xD2E4FF, 0.60f), 1f to rgba(0x8CC0FF, 0.22f)))
        q.save {
            q.c.clipPath(CHAO)
            for (k in 0 until CICLO) {
                val d = lugarCd(k.toFloat()); val e = esc(d.t); val w = VIDRO_W * 0.43f * e; val x = MEIO + 21.7f + VX * d.t
                q.rect(x - w, d.fl - 1.7f * e, 2f * w, 2.6f * e, lg(x - w, 0f, x + w, 0f, 0f to rgba(0, 0f), 0.15f to rgba(0x01030A, 0.85f), 0.85f to rgba(0x01030A, 0.85f), 1f to rgba(0, 0f)))
                q.rect(x - w, d.fl + e, 2f * w, 0.9f, lg(x - w, 0f, x + w, 0f, 0f to rgba(0x8CC0FF, 0f), 0.5f to rgba(0xAACDFF, 0.55f), 1f to rgba(0x8CC0FF, 0f)))
            }
        }
    }, -30f, 185f, 700f, 240f)
    save { c.clipPath(CHAO); c.translate(RX, RF); c.scale(1f, 0.16f); tela(-170f, -170f, 340f, 340f, rg(0f, 0f, 0f, 170f, 0f to rgba(cor, 0.60f), 0.5f to rgba(cor, 0.20f), 1f to rgba(cor, 0f))) }
}

/**
 * Over the discs: the right wall, the clear front one with its lit edges, the thick base, and the light under it. [marcas] =
 * the small strokes along the light (0..1); the spark says where [sel] is in the [n] games. While a finger looks for a game
 * on it ([busca] 0..1) the game's first [letra] shows over the box.
 */
internal fun Pena.vitrineFrente(pe: Pecas, n: Int, sel: Float, marcas: FloatArray, busca: Float = 0f, letra: String = "") {
    val x = VIDRO_X; val y = VIDRO_Y; val w = VIDRO_W; val h = VIDRO_H; val b = BASE_H; val yb = y + h + b
    img(pe.figura("vitrineFrente" + marcas.contentHashCode(), 520f, 170f) { z ->
        z.c.translate(-30f, -210f)
        z.path(face(FTD, TTD, TBD, FBD), lg(FTD.x, 0f, TTD.x, 0f, 0f to rgba(0x96BEFF, 0.17f), 0.5f to rgba(0x5A82DC, 0.06f), 1f to rgba(0x8CB4FF, 0.12f)))
        z.fio(FTD, TTD, 1.3f, lg(FTD.x, 0f, TTD.x, 0f, 0f to rgba(0xE1EDFF, 0.85f), 1f to rgba(0x8CC0FF, 0.38f))); z.fio(TTD, TBD, 1f, rgba(0xBED7FF, 0.45f))
        z.fio(FBD, TBD, 1.1f, lg(FBD.x, 0f, TBD.x, 0f, 0f to rgba(0x8CC0FF, 0.65f), 1f to rgba(0x8CC0FF, 0.15f)))
        z.path(face(FBD, TBD, P(TBD.x, TBD.y + b * 0.66f), P(FBD.x, FBD.y + b)), lg(FBD.x, 0f, TBD.x, 0f, 0f to hex(0x1E3A78), 1f to hex(0x0C1836)))
        z.rect(x, y, w, h, lg(0f, y, 0f, y + h, 0f to rgba(0x96B9FA, 0.13f), 0.5f to rgba(0x3C5FB4, 0.10f), 1f to rgba(0x08122E, 0.42f)))
        z.rect(x, y - 0.8f, w, 1.8f, lg(x, 0f, x + w, 0f, 0f to rgba(0xFFFFFF, 0.35f), 0.3f to rgba(0xFAFCFF, 0.98f), 0.7f to rgba(0xBED7FF, 0.55f), 1f to rgba(0xFFFFFF, 0.80f)))
        z.rect(x, y + 1f, w, 1f, rgba(0x060E26, 0.45f))
        for (d in intArrayOf(1, -1)) {
            val a = if (d > 0) x else x + w
            z.rect(if (d > 0) a else a - 1.4f, y, 1.4f, h, lg(0f, y, 0f, y + h, 0f to rgba(0xEBF4FF, 0.85f), 1f to rgba(0x8CC0FF, 0.35f)))
            z.rect(min(a, a + d * 7f), y, 7f, h, lg(a, 0f, a + d * 7f, 0f, 0f to rgba(0xAACDFF, 0.24f), 1f to rgba(0xAACDFF, 0f)))
        }
        z.rect(x, y + h, w, b, lg(0f, y + h, 0f, yb, 0f to hex(0x8FB6F4), 0.16f to hex(0x36589E), 0.55f to hex(0x16294F), 1f to hex(0x0B1734)))
        z.rect(x, y + h - 0.4f, w, 0.9f, rgba(0xE1EDFF, 0.75f))
        // The front's own faint reflection on the floor, then the light and its strokes.
        z.rect(x + 2f, yb + 5f, w - 4f, 26f, lg(0f, yb, 0f, yb + 30f, 0f to rgba(0x466EC8, 0.16f), 1f to rgba(0x466EC8, 0f)))
        z.rr(x, LUZ_Y, w, 1.8f, 0f, lg(x - 8f, 0f, x + w + 8f, 0f, 0f to 0, 1f to 0), Sombra(rgba(0x3C8CFF, 0.68f), 7f, 0f))
        z.rect(x - 8f, LUZ_Y, w + 16f, 1.8f, lg(x - 8f, 0f, x + w + 8f, 0f, 0f to rgba(0x1E5AFF, 0f), 0.08f to rgba(0x3C8CFF, 0.85f), 0.92f to rgba(0x3C8CFF, 0.85f), 1f to rgba(0x1E5AFF, 0f)))
        for (m in marcas) z.rect(mix(LUZ_X0, LUZ_X1, m) - 0.6f, LUZ_Y + 5f, 1.2f, 4f, rgba(0xBED7FF, 0.75f))
    }, 0f, 180f, 580f, 230f)
    // The wide shine on the glass runs as the row goes.
    val sx = x - 90f + (sel * 0.5f + 0.18f).let { it - floor(it) } * (w + 180f)
    save {
        c.clipRect(x, y, x + w, y + h)
        fun brilho(o: Float, l: Float, a: Float) = path(Path().apply { moveTo(sx + o + 26f, y); lineTo(sx + o + l + 26f, y); lineTo(sx + o + l - 8f, y + h); lineTo(sx + o - 8f, y + h); close() }, lg(sx + o, 0f, sx + o + l, 0f, 0f to rgba(0xEBF4FF, 0f), 0.5f to rgba(0xEBF4FF, a), 1f to rgba(0xEBF4FF, 0f)))
        brilho(0f, 46f, 0.16f); brilho(62f, 14f, 0.12f)
    }
    // The spark; going from the last game to the first it goes out at one end and lights at the other.
    fun em(v: Float) = mix(LUZ_X0, LUZ_X1, if (n > 1) cl(v / (n - 1)) else 0f)
    fun faisca(px: Float, a: Float) = save {
        if (a <= 0.01f) return@save
        ga *= a
        save { c.translate(px, LUZ_Y + 0.9f); c.scale(1f + 0.5f * busca, 0.10f * (1f + 0.8f * busca)); circ(0f, 0f, 36f, rg(0f, 0f, 0f, 36f, 0f to hex(0xFFFFFF), 0.35f to hex(0xC8DCFF), 0.65f to rgba(0x3C8CFF, 0.6f), 1f to rgba(0x3C8CFF, 0f))) }
        rect(px - 0.9f, LUZ_Y + 4f, 1.8f, 6.5f, hex(0xEAF2FF))
    }
    val f = floor(sel); val t = sel - f; val i = if (n >= CICLO) Math.floorMod(f.toInt(), n) else f.toInt(); val m = t * t * (3f - 2f * t)
    val volta = n >= CICLO && i == n - 1 && t > 0f
    if (volta) { faisca(em(i.toFloat()), 1f - m); faisca(em(0f), m) } else faisca(em(i + t), 1f)
    val l = letras ?: return
    if (busca > 0.01f && letra.isNotEmpty()) save {
        ga *= busca; c.translate(if (volta) em(if (m > 0.5f) 0f else i.toFloat()) else em(i + t), y + h / 2f); val e = mix(0.8f, 1f, busca); c.scale(e, e)
        rr(-24f, -24f, 48f, 48f, 14f, lg(0f, -24f, 0f, 24f, 0f to hex(0x35559C), 1f to hex(0x122042)), Sombra(rgba(0, 0.55f), 12f, 4f))
        rrTraco(-24f, -24f, 48f, 48f, 14f, 1.4f, rgba(0x8CC0FF, 0.85f))
        txt(letra, 0f, 11f, 32f, l.sairaL, hex(0xEAF2FF), al = 1)
    }
}

/** The strokes along the light: one a game, or where each letter begins when there are too many. */
internal fun marcasDaLuz(nomes: List<String>): FloatArray {
    val n = nomes.size; if (n < 2) return floatArrayOf(0f)
    val todas = if (n <= 20) nomes.indices.toList() else nomes.indices.filter { it == 0 || letraDe(nomes[it]) != letraDe(nomes[it - 1]) }
    val o = ArrayList<Float>(); for (i in todas) { val v = i / (n - 1f); if (o.isEmpty() || v - o.last() > 0.02f) o.add(v) }
    return o.toFloatArray()
}
internal fun letraDe(nome: String): String = nome.trim().firstOrNull()?.let { if (it.isDigit()) "#" else it.uppercase() }.orEmpty()

/* ---------- the discs ---------- */

/** The ring of the chosen one, as the Library's. */
internal fun Pena.anelCd(x: Float, y: Float, d: Float, a: Float, ty: Float = 1f) {
    if (a <= 0.01f) return
    save { ga *= a; brilho(Luzes.halo, x, y, d * 0.71f, d * 0.71f * ty, 0.42f); arco(x, y, d / 2f + 2f, d / 2f * ty + 2f, 0f, 2f * PIf, 1.5f, rgba(0x8CC0FF, 0.8f)) }
}

/** A disc of the box: thick lit rim on the light's side and a rainbow that sways by [balanco] (degrees) and with the row. */
internal fun Pena.cdVitrine(arte: DiscoArte?, x: Float, y: Float, d: Float, ang: Float, viva: Float, balanco: Float, sel: Float, ty: Float = 1f, tx: Float = 0f, th: Float = 0f, veu: Float = 0f) {
    cd(arte, x, y, d, ang, ty = ty, tx = tx, th = th, veu = veu)
    val r = d / 2f
    save {
        c.translate(x, y); c.scale(1f, ty)
        if (viva > 0f) save { c.rotate(balanco + sel * 70f); brilho(BrilhoCd.luz, 0f, 0f, r, r, viva) }
        arco(0f, 0f, r - 0.6f, r - 0.6f, -1.35f, 0.75f, 1.7f, lg(r * 0.2f, -r * 0.9f, r * 0.95f, r * 0.5f, 0f to rgba(0x8CC0FF, 0f), 0.4f to rgba(0xCDE0FF, 0.85f), 0.8f to rgba(0x6EA5FF, 0.5f), 1f to rgba(0x3C8CFF, 0f)))
    }
}

/** How far the light on the chosen disc has swayed at the turn [giro] (degrees). */
internal fun balanco(giro: Float) = 24f * sin(rad(giro))

/** The foot of a disc upside down on the polished base, fading; worked out once for the angle it rests at. */
private fun reflexoCd(arte: DiscoArte, ang: Float): Bitmap = arte.naBase?.takeIf { it.first == ang }?.second ?: Bitmap.createBitmap(150, 45, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b); val q = Pena(c, null)
    q.save { c.translate(75f, 75f); c.scale(1f, -1f); q.cd(arte, 0f, 0f, 150f, ang) }
    c.drawRect(0f, 0f, 150f, 45f, Paint().apply { shader = lg(0f, 0f, 0f, 40.5f, 0f to rgba(0, 0.95f), 0.35f to rgba(0, 0.45f), 1f to rgba(0, 0f)); xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    arte.naBase = ang to b
}

/**
 * The discs in the box. [parte]: 0 all, 1 those behind, 2 only the chosen one (and the one leaving) — at rest only it is
 * drawn again, as its light sways. [menos] (a place of the row) is not drawn, and with [anel] false none has the ring.
 */
internal fun Pena.vitrineDiscos(n: Int, sel: Float, giro: Float = 0f, parte: Int = 0, menos: Int? = null, anel: Boolean = true, discoDe: (Int) -> DiscoArte?) {
    for ((i, k) in discosEmVista(n, sel)) {
        if (parte == 1 && k < 0.5f || parte == 2 && k >= 0.5f || menos != null && Math.round(sel + k) == menos) continue
        val l = lugarCd(k); if (l.alfa <= 0f) continue
        val arte = discoDe(i); val r = l.d / 2f; val y = l.y; val ang = anguloCd(i); val meio = cl(1f - 2f * abs(k))
        save {
            ga *= l.alfa
            if (arte != null) save { c.clipPath(CHAO); img(reflexoCd(arte, ang), l.x - r, l.fl + 1f, l.d, l.d * 0.2f, 0.34f * (1f - l.veu) * (if (k < 0f) 1f + k else 1f)) }
            mancha(Manchas.mancha, l.x, l.fl + 1f, r * 0.62f, 5f * esc(l.t), 0.9f)
            mancha(Manchas.macia, l.x + 7f, y + 4f, r * 1.13f, r * l.ty * 1.13f, 0.62f)
            if (anel) anelCd(l.x, y, l.d, cl(1f - abs(k) * 2.2f).let { it * it }, l.ty)
            cdVitrine(arte, l.x, y, l.d, ang, 0.55f * (1f - l.veu), balanco(giro) * meio * meio * (3f - 2f * meio), sel, l.ty, l.d * 0.017f, if (k < 0f) -3f * k else 1.2f, l.veu)
        }
    }
}
