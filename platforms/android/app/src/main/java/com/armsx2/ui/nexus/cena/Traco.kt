package com.armsx2.ui.nexus.cena

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.armsx2.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The scenes the owner approved in the editor "Nexus 2: som, barra e disco" (22/12), drawn by the editor's own code
 * ported line by line (its scene.js and cenas.js): each scene is a pure function of time, in the editor's units (dp).
 * This file holds the shared pieces: the easings, the pen, the disc, the tray with its lid, the panel, the case.
 */

internal const val PIf = PI.toFloat()

internal fun cl(v: Float, a: Float = 0f, b: Float = 1f): Float = if (v < a) a else if (v > b) b else v
internal fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
internal fun seg(t: Float, a: Float, b: Float): Float = cl((t - a) / (b - a))
internal fun eo(t: Float): Float = 1f - (1f - t).pow(3)
internal fun ei(t: Float): Float = t * t * t
internal fun eio(t: Float): Float = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
internal fun rad(d: Float): Float = d * PIf / 180f

/** A colour as the editor writes it: 0xRRGGBB and an opacity. */
internal fun rgba(rgb: Int, a: Float): Int = ((cl(a) * 255f + 0.5f).toInt() shl 24) or (rgb and 0xFFFFFF)
internal fun hex(rgb: Int): Int = 0xFF000000.toInt() or rgb

/** The lid's spring (HomeCdLid's constants), closing from 50°: the angle [ms] after it starts. */
internal object MolaTampa {
    private val fechar: FloatArray = FloatArray(200).also { o ->
        var t = 50f; var v = 0f
        for (i in o.indices) {
            o[i] = t
            v += (140f * (0f - t) - 21f * v) / 120f
            t += v / 120f
            if (t < 0f) { t = 0f; v = if (abs(v) > 8f) -v * 0.22f else 0f }
        }
    }
    fun angulo(ms: Float): Float = if (ms <= 0f) 50f else fechar[min(199, Math.round(ms / 1000f * 120f))]
}

/** The faces printed on the console and used by the interface. */
internal class Letras(private val ctx: Context) {
    private fun f(id: Int): Typeface = runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: Typeface.DEFAULT
    val sairaL = f(R.font.saira_light)
    val sairaM = f(R.font.saira_medium)
    val sairaB = f(R.font.saira_bold)
    val plexR = f(R.font.plex_cond_regular)
    val plexM = f(R.font.plex_cond_medium)
    val plexSB = f(R.font.plex_cond_semibold)
}

/** Wraps the platform canvas with the editor's vocabulary. [ga] is the canvas's globalAlpha: it multiplies every stroke. */
internal class Pena(val c: Canvas, val letras: Letras?) {
    var ga = 1f
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val rect = RectF()

    inline fun <T> save(f: () -> T): T {
        val g = ga; val n = c.save()
        try { return f() } finally { c.restoreToCount(n); ga = g }
    }

    private fun reset(): Paint {
        p.reset()
        p.flags = Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG
        return p
    }

    private fun tint(p: Paint, color: Int) { p.color = rgba(color, (color ushr 24) / 255f * ga) }
    private fun tint(p: Paint, s: Shader) { p.shader = s; p.alpha = (cl(ga) * 255f + 0.5f).toInt() }

    /** A canvas shadow of blur [b] (its sigma is b / 2) as the platform's shadow layer. */
    private fun sombra(p: Paint, color: Int, b: Float, dy: Float) {
        if (b <= 0f || (color ushr 24) == 0) return
        p.setShadowLayer(max(0.01f, (b / 2f - 0.5f) / 0.57735f), 0f, dy, rgba(color, (color ushr 24) / 255f * ga))
    }

    private fun prep(color: Int, sh: Sombra?, add: Boolean): Paint = reset().also {
        tint(it, color); if (sh != null) sombra(it, sh.cor, sh.b, sh.dy)
        if (add) it.xfermode = SOMA
    }
    private fun prep(s: Shader, add: Boolean): Paint = reset().also { tint(it, s); if (add) it.xfermode = SOMA }

    /** The shadow of a shape filled with a gradient, drawn apart: the platform's shadow layer would take the gradient's colours. */
    private inline fun sombreia(sh: Sombra?, forma: (Paint) -> Unit) {
        if (sh == null || sh.b <= 1f || (sh.cor ushr 24) == 0) return
        val q = reset(); tint(q, sh.cor); q.maskFilter = BlurMaskFilter(max(0.01f, (sh.b / 2f - 0.5f) / 0.57735f), BlurMaskFilter.Blur.NORMAL)
        val n = c.save(); c.translate(0f, sh.dy); forma(q); c.restoreToCount(n)
    }
    private fun Paint.traco(w: Float, round: Boolean = false): Paint = apply {
        style = Paint.Style.STROKE; strokeWidth = w
        if (round) { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    }

    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, add: Boolean = false) { c.drawRect(x, y, x + w, y + h, prep(color, null, add)) }
    fun rect(x: Float, y: Float, w: Float, h: Float, s: Shader, add: Boolean = false) { c.drawRect(x, y, x + w, y + h, prep(s, add)) }

    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, p: Paint) {
        val q = max(0f, min(r, min(w / 2f, h / 2f)))
        rect.set(x, y, x + w, y + h); c.drawRoundRect(rect, q, q, p)
    }
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, sh: Sombra? = null) { rr(x, y, w, h, r, prep(color, sh, false)) }
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, s: Shader, sh: Sombra? = null) { sombreia(sh) { rr(x, y, w, h, r, it) }; rr(x, y, w, h, r, prep(s, false)) }
    fun rrTraco(x: Float, y: Float, w: Float, h: Float, r: Float, lw: Float, color: Int, add: Boolean = false) { rr(x, y, w, h, r, prep(color, null, add).traco(lw)) }
    fun rrTraco(x: Float, y: Float, w: Float, h: Float, r: Float, lw: Float, s: Shader) { rr(x, y, w, h, r, prep(s, false).traco(lw)) }

    fun circ(x: Float, y: Float, r: Float, color: Int, sh: Sombra? = null) { c.drawCircle(x, y, r, prep(color, sh, false)) }
    fun circ(x: Float, y: Float, r: Float, s: Shader, sh: Sombra? = null, add: Boolean = false) { sombreia(sh) { c.drawCircle(x, y, r, it) }; c.drawCircle(x, y, r, prep(s, add)) }
    fun circTraco(x: Float, y: Float, r: Float, lw: Float, color: Int, sh: Sombra? = null, add: Boolean = false) { c.drawCircle(x, y, r, prep(color, sh, add).traco(lw)) }
    fun circTraco(x: Float, y: Float, r: Float, lw: Float, s: Shader) { c.drawCircle(x, y, r, prep(s, false).traco(lw)) }
    /** An arc from [a0] to [a1] (radians, clockwise as in the canvas). */
    fun arco(x: Float, y: Float, rx: Float, ry: Float, a0: Float, a1: Float, lw: Float, color: Int) {
        rect.set(x - rx, y - ry, x + rx, y + ry)
        c.drawArc(rect, a0 * 180f / PIf, (a1 - a0) * 180f / PIf, false, prep(color, null, false).traco(lw))
    }
    fun arco(x: Float, y: Float, rx: Float, ry: Float, a0: Float, a1: Float, lw: Float, s: Shader) {
        rect.set(x - rx, y - ry, x + rx, y + ry)
        c.drawArc(rect, a0 * 180f / PIf, (a1 - a0) * 180f / PIf, false, prep(s, false).traco(lw))
    }
    fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int) { rect.set(x - rx, y - ry, x + rx, y + ry); c.drawOval(rect, prep(color, null, false)) }
    fun linha(x0: Float, y0: Float, x1: Float, y1: Float, lw: Float, color: Int, round: Boolean = false) { c.drawLine(x0, y0, x1, y1, prep(color, null, false).traco(lw, round)) }

    fun path(q: Path, color: Int, sh: Sombra? = null) { c.drawPath(q, prep(color, sh, false)) }
    fun path(q: Path, s: Shader, sh: Sombra? = null) { sombreia(sh) { c.drawPath(q, it) }; c.drawPath(q, prep(s, false)) }
    fun pathTraco(q: Path, lw: Float, color: Int) { c.drawPath(q, prep(color, null, false).traco(lw)) }
    fun pathTraco(q: Path, lw: Float, s: Shader) { c.drawPath(q, prep(s, false).traco(lw)) }

    /** Clips to a rounded box. */
    fun clipRr(x: Float, y: Float, w: Float, h: Float, r: Float) { c.clipPath(Path().apply { addRoundRect(RectF(x, y, x + w, y + h), r, r, Path.Direction.CW) }) }
    fun clipCirc(x: Float, y: Float, r: Float) { c.clipPath(Path().apply { addCircle(x, y, r, Path.Direction.CW) }) }

    fun img(b: Bitmap, x: Float, y: Float, w: Float, h: Float, a: Float = 1f) {
        if (b.isRecycled) return
        rect.set(x, y, x + w, y + h)
        c.drawBitmap(b, null, rect, reset().also { it.alpha = (cl(ga * a) * 255f + 0.5f).toInt() })
    }
    fun img(b: Bitmap, m: Matrix) { if (!b.isRecycled) c.drawBitmap(b, m, reset().also { it.alpha = (cl(ga) * 255f + 0.5f).toInt() }) }

    fun largura(s: String, size: Float, face: Typeface, ls: Float = 0f): Float = reset().run { typeface = face; textSize = size; letterSpacing = ls / size; measureText(s) }

    /** [al] 0 left, 1 centre, 2 right; [y] is the baseline; [luz] paints it instead of [color]. */
    fun txt(s: String, x: Float, y: Float, size: Float, face: Typeface, color: Int, ls: Float = 0f, al: Int = 0, glow: Int = 0, gb: Float = 3f, luz: Shader? = null) {
        val q = prep(color, if (glow != 0) Sombra(glow, gb, 0f) else null, false); if (luz != null) tint(q, luz)
        q.typeface = face; q.textSize = size; q.letterSpacing = ls / size
        q.textAlign = when (al) { 1 -> Paint.Align.CENTER; 2 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
        c.drawText(s, x, y, q)
    }

    /** The light that stays put while the disc turns: painted with the canvas's "screen". */
    fun tela(x: Float, y: Float, w: Float, h: Float, s: Shader) { c.drawRect(x, y, x + w, y + h, prep(s, false).also { it.xfermode = TELA }) }

    /** A picture of light over what is there, with the canvas's "screen". */
    fun brilho(b: Bitmap, x: Float, y: Float, rx: Float, ry: Float, a: Float) {
        if (a <= 0f || b.isRecycled) return
        rect.set(x - rx, y - ry, x + rx, y + ry)
        c.drawBitmap(b, null, rect, reset().also { it.alpha = (cl(ga * a) * 255f + 0.5f).toInt(); it.xfermode = TELA })
    }

    companion object {
        val SOMA = PorterDuffXfermode(PorterDuff.Mode.ADD)
        val TELA = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
}

internal class Sombra(val cor: Int, val b: Float, val dy: Float)

/**
 * The stops of a gradient. The canvas mixes colour and opacity apart and the platform mixes them together, which differs
 * where both change between two stops: there, steps mixed the canvas's way are put in between.
 */
private class Paradas(st: Array<out Pair<Float, Int>>) {
    val pos: FloatArray
    val cor: IntArray
    init {
        val p = ArrayList<Float>(); val c = ArrayList<Int>()
        for (i in st.indices) {
            if (i > 0) {
                val (p0, c0) = st[i - 1]; val (p1, c1) = st[i]
                if (c0 ushr 24 != c1 ushr 24 && (c0 and 0xFFFFFF) != (c1 and 0xFFFFFF) && p1 > p0) for (q in 1..3) {
                    val t = q / 4f
                    fun ch(sh: Int) = Math.round(mix((c0 ushr sh and 255).toFloat(), (c1 ushr sh and 255).toFloat(), t)) shl sh
                    p.add(mix(p0, p1, t)); c.add(ch(24) or ch(16) or ch(8) or ch(0))
                }
            }
            p.add(st[i].first); c.add(st[i].second)
        }
        pos = p.toFloatArray(); cor = c.toIntArray()
    }
}

internal fun lg(x0: Float, y0: Float, x1: Float, y1: Float, vararg st: Pair<Float, Int>): Shader =
    Paradas(st).let { LinearGradient(x0, y0, x1, y1, it.cor, it.pos, Shader.TileMode.CLAMP) }

/** The canvas's radial gradient from radius [r0] to [r1] on one centre. */
internal fun rg(x: Float, y: Float, r0: Float, r1: Float, vararg st: Pair<Float, Int>): Shader =
    Paradas(st).let { s -> RadialGradient(x, y, max(0.01f, r1), s.cor, FloatArray(s.pos.size) { (r0 + s.pos[it] * (r1 - r0)) / r1 }, Shader.TileMode.CLAMP) }

/** The canvas's conic gradient starting at [a] radians. */
internal fun cg(a: Float, x: Float, y: Float, vararg st: Pair<Float, Int>): Shader =
    Paradas(st).let { SweepGradient(x, y, it.cor, it.pos) }.apply { setLocalMatrix(Matrix().apply { setRotate(a * 180f / PIf, x, y) }) }

/* ---------- disc ---------- */

/**
 * A disc label and the same label already smeared by its own turning, at a few speeds. The editor smeared it by drawing
 * up to 22 turned copies a frame, which left dots on the picture and dropped frames as it filled the screen (owner's
 * video, 22/12); here each smear is worked out once, off the main thread, over every step of the arc.
 */
internal class DiscoArte(val nitido: Bitmap) {
    @Volatile var borrados: List<Bitmap> = emptyList()
        private set
    /** Its foot's reflection on the glass box's base, and the angle it was made for. */
    var naBase: Pair<Float, Bitmap>? = null

    fun prepara() {
        if (borrados.isNotEmpty()) return
        borrados = runCatching { borra(nitido, ARCOS) }.getOrDefault(emptyList())
    }

    companion object {
        /** The arcs smeared, in degrees. */
        val ARCOS = floatArrayOf(5f, 12f, 24f, 40f)
        private const val N = 384
        private const val T = 1440

        /** Polar, a running mean along the angle, and back. Works on premultiplied colour, so clear edges stay clean. */
        internal fun borra(src: Bitmap, arcos: FloatArray): List<Bitmap> {
            val s = Bitmap.createScaledBitmap(if (src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, false), N, N, true)
            val px = IntArray(N * N); s.getPixels(px, 0, N, 0, 0, N, N)
            val ch = Array(4) { FloatArray(N * N) }
            for (i in px.indices) {
                val v = px[i]; val a = (v ushr 24) / 255f
                ch[0][i] = a * 255f; ch[1][i] = (v shr 16 and 255) * a; ch[2][i] = (v shr 8 and 255) * a; ch[3][i] = (v and 255) * a
            }
            val half = N / 2f; val rn = N / 2
            val cosT = FloatArray(T) { cos(2.0 * PI * it / T).toFloat() }; val sinT = FloatArray(T) { sin(2.0 * PI * it / T).toFloat() }
            val pol = Array(4) { FloatArray(rn * T) }
            for (r in 0 until rn) for (t in 0 until T) {
                val x = cl(half + (r + 0.5f) * cosT[t] - 0.5f, 0f, N - 1.001f); val y = cl(half + (r + 0.5f) * sinT[t] - 0.5f, 0f, N - 1.001f)
                val x0 = x.toInt(); val y0 = y.toInt(); val fx = x - x0; val fy = y - y0; val i = y0 * N + x0
                for (k in 0..3) { val m = ch[k]; pol[k][r * T + t] = (m[i] * (1 - fx) + m[i + 1] * fx) * (1 - fy) + (m[i + N] * (1 - fx) + m[i + N + 1] * fx) * fy }
            }
            // Where each pixel of the picture falls in the polar map.
            val pr = FloatArray(N * N); val pt = FloatArray(N * N)
            for (y in 0 until N) for (x in 0 until N) {
                val dx = x + 0.5f - half; val dy = y + 0.5f - half
                pr[y * N + x] = cl(kotlin.math.hypot(dx, dy) - 0.5f, 0f, rn - 1.001f)
                val a = (kotlin.math.atan2(dy, dx) / (2f * PIf) * T).let { if (it < 0f) it + T else it }
                pt[y * N + x] = if (a >= T) 0f else a
            }
            return arcos.map { arco ->
                val w = max(1, Math.round(arco / 360f * T)) or 1; val h = w / 2
                val out = Array(4) { FloatArray(rn * T) }
                for (k in 0..3) for (r in 0 until rn) {
                    val o = r * T; val m = pol[k]; var sum = 0f
                    for (j in -h..h) sum += m[o + (j + T) % T]
                    for (t in 0 until T) { out[k][o + t] = sum / w; sum += m[o + (t + h + 1) % T] - m[o + (t - h + T) % T] }
                }
                val q = IntArray(N * N); val v = FloatArray(4)
                for (i in q.indices) {
                    val r0 = pr[i].toInt(); val fr = pr[i] - r0; val t0 = pt[i].toInt(); val ft = pt[i] - t0; val t1 = (t0 + 1) % T
                    for (k in 0..3) { val m = out[k]; v[k] = (m[r0 * T + t0] * (1 - ft) + m[r0 * T + t1] * ft) * (1 - fr) + (m[(r0 + 1) * T + t0] * (1 - ft) + m[(r0 + 1) * T + t1] * ft) * fr }
                    val a = v[0]
                    q[i] = if (a < 0.5f) 0 else {
                        val u = 255f / a
                        (min(255f, a + 0.5f).toInt() shl 24) or (min(255f, v[1] * u + 0.5f).toInt() shl 16) or (min(255f, v[2] * u + 0.5f).toInt() shl 8) or min(255f, v[3] * u + 0.5f).toInt()
                    }
                }
                Bitmap.createBitmap(q, N, N, Bitmap.Config.ARGB_8888)
            }
        }
    }
}

/** How a disc is drawn beyond its place: flattening, lean, thickness, shadow. */
internal class Disco(
    val ty: Float = 1f, val lean: Float = 0f, val th: Float = 0f,
    val sh: Float = 0f, val sb: Float = 6f, val sy: Float = 3f,
    val cubo: Boolean = true, val furo: Int = hex(0x060A14),
)

private val SemEfeito = Disco()

/** [ang] in degrees, [w] its speed in degrees a second (it turns into the smear). */
internal fun Pena.disco(arte: DiscoArte, x: Float, y: Float, d: Float, ang: Float, w: Float = 0f, o: Disco = SemEfeito) = save {
    val r = d / 2f; val ty = o.ty
    c.translate(x, y); if (o.lean != 0f) c.rotate(o.lean * 180f / PIf)
    if (o.th > 0f) {
        oval(0f, o.th, r, r * ty, hex(0x1B2234))
        arco(0f, o.th * 0.6f, r * 0.998f, r * ty * 0.998f, 0.15f * PIf, 0.85f * PIf, d * 0.006f, rgba(0xC8DCFF, 0.45f))
    }
    c.scale(1f, ty)
    if (o.sh > 0f) circ(0f, 0f, r * 0.985f, hex(0x0A0F1C), Sombra(rgba(0, o.sh), o.sb, o.sy))
    save {
        clipCirc(0f, 0f, r)
        val b = arte.borrados; val ex = cl(abs(w) / 60f * 1.15f, 0f, 70f)
        save {
            c.rotate(ang)
            fun arteEm(im: Bitmap, a: Float) = img(im, -r * 1.02f, -r * 1.02f, d * 1.02f, d * 1.02f, a)
            if (b.isEmpty() || ex < 0.5f) arteEm(arte.nitido, 1f)
            else {
                // Between two smears the wider one fades in over the other.
                var i = 0; while (i < b.size && DiscoArte.ARCOS[i] <= ex) i++
                val lo = if (i == 0) 0f else DiscoArte.ARCOS[i - 1]
                arteEm(if (i == 0) arte.nitido else b[i - 1], 1f)
                if (i < b.size) arteEm(b[i], (ex - lo) / (DiscoArte.ARCOS[i] - lo))
            }
        }
        val k = cl(abs(w) / 700f)
        tela(-r, -r, d, d, cg(-0.6f, 0f, 0f, 0f to 0, 0.08f to 0, 0.115f to rgba(0xFF50A0, 0.26f + 0.10f * k), 0.145f to rgba(0xFFE65A, 0.24f + 0.10f * k),
            0.175f to rgba(0x50FFB4, 0.22f + 0.08f * k), 0.21f to rgba(0x50A0FF, 0.28f + 0.12f * k), 0.27f to 0, 0.58f to 0, 0.615f to rgba(0xFF50A0, 0.16f + 0.08f * k),
            0.65f to rgba(0x50FFB4, 0.12f + 0.08f * k), 0.69f to rgba(0x50A0FF, 0.20f + 0.08f * k), 0.75f to 0, 1f to 0))
        tela(-r, -r, d, d, lg(-r, -r, r, r, 0f to rgba(0xFFFFFF, 0.16f), 0.45f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0.05f)))
    }
    circTraco(0f, 0f, r * 0.9f, d * 0.009f, lg(-r, -r, r, r, 0f to rgba(0xFFFFFF, 0.34f), 0.5f to rgba(0, 0.12f), 1f to rgba(0, 0.5f)))
    circTraco(0f, 0f, r - d * 0.006f, d * 0.012f, lg(-r, -r, r, r, 0f to rgba(0xFFFFFF, 0.62f), 0.5f to rgba(0xFFFFFF, 0.16f), 1f to rgba(0xC8DCFF, 0.36f)))
    if (o.cubo) {
        val h = r * 0.27f
        circ(0f, 0f, h, rg(0f, 0f, 0f, h, 0f to rgba(0xD2DEF0, 0.10f), 0.6f to rgba(0xD2DEF0, 0.30f), 0.94f to rgba(0xD2DEF0, 0.20f), 0.97f to rgba(0, 0.35f), 1f to rgba(0, 0.35f)))
        circ(0f, 0f, r * 0.118f, o.furo)
        circTraco(0f, 0f, r * 0.118f, d * 0.008f, lg(0f, -r * 0.12f, 0f, r * 0.12f, 0f to rgba(0, 0.7f), 1f to rgba(0xDCE8FF, 0.55f)))
    }
}

/* ---------- the tray (the Home's own pictures) ---------- */

/** [lid] in degrees (up to 50 a picture each, beyond that the last one foreshortened), null = none; [furo] = the radius,
 *  in tray units, of the hole opening in the middle. */
internal class Bandeja(val arte: DiscoArte?, val ang: Float = 0f, val w: Float = 0f, val lid: Float? = null, val z: Float = 0f, val rim: Float = 0f, val furo: Float = 0f)

internal fun Pena.camada(b: Bitmap?, u: Float) { if (b != null) img(b, (-4f - 49.5f) * u, (-10f - 49.5f) * u, 108f * u, 118f * u) }

internal fun Pena.tampa(pe: Pecas, u: Float, ang: Float) {
    if (ang <= 50f) { camada(pe.tampa(Math.round(cl(ang, 0f, 50f) / 2f)), u); return }
    val hy = (-2f - 49.5f) * u; val s = max(0.05f, cos(rad(ang)) / cos(rad(50f)))
    save { c.translate(0f, hy); c.scale(1f, s); c.translate(0f, -hy); camada(pe.tampa(25), u) }
}

internal fun Pena.bandeja(pe: Pecas, x: Float, y: Float, size: Float, st: Bandeja) = save {
    val u = size / 99f; c.translate(x, y)
    camada(pe.under, u)
    if (st.arte != null) {
        disco(st.arte, 0f, st.z * u, 93f * u, st.ang, st.w, Disco(sh = 0.5f, sb = 2f * u, sy = 1.4f * u, cubo = false))
        save { c.translate(0f, st.z * u); camada(pe.over, u) }
    }
    if (st.rim > 0f) circTraco(0f, 0f, 49.5f * u * 0.985f, 2.2f * u, rgba(0x8CC0FF, 0.85f * st.rim), Sombra(hex(0x3C8CFF), 14f * u, 0f), add = true)
    if (st.furo > 0f) circ(0f, 0f, st.furo * u, hex(0))
    camada(pe.hinge, u)
    if (st.lid != null) tampa(pe, u, st.lid)
}

/* ---------- the panel ---------- */

internal const val SW = 411f
internal const val SH = 240f
private val INK = hex(0xC8DCFF)
private val SOFT = hex(0x7F93BC)
private val GLOW = rgba(0x4682E6, 0.8f)

internal class Leitura(val label: String, val title: String, val foot: String? = null)
/** The screen: from [a] to [b] as [m] goes 0..1; [lit] brightens it. */
internal class Visor(val b: Leitura, val a: Leitura? = null, val m: Float = 1f, val lit: Float = 0f)

internal fun Pena.casca(x: Float, y: Float, w: Float, h: Float, r: Float) {
    rr(x, y, w, h, r, hex(0x0A1430), Sombra(rgba(0, 0.6f), 18f, 9f))
    save {
        clipRr(x, y, w, h, r)
        rect(x, y, w, h, lg(0f, y, 0f, y + h, 0f to hex(0x121E3E), 0.5f to hex(0x0A1430), 1f to hex(0x050B1C)))
        rect(x, y, w, h, rg(x + w * 0.3f, y, 0f, w * 0.9f, 0f to rgba(0x8A9BBD, 0.10f), 1f to rgba(0x8A9BBD, 0f)))
        var i = x; while (i < x + w) { rect(i, y, 0.5f, h, rgba(0xFFFFFF, 0.012f)); i += 3f }
        rect(x, y + h - 4f, w, 4f, lg(0f, y + h - 4f, 0f, y + h, 0f to rgba(0, 0f), 1f to rgba(0, 0.35f)))
    }
    rrTraco(x + 0.5f, y + 0.5f, w - 1f, h - 1f, r, 1f, lg(0f, y, 0f, y + h, 0f to rgba(0x8CC0FF, 0.36f), 1f to rgba(0x8CC0FF, 0.16f)))
}

private fun Pena.fendas(x: Float, y: Float, apagadas: Boolean) {
    for (i in 0..1) save {
        c.translate(x + i * 66f, y)
        rr(5.8f, 1.8f, 46.4f, 5f, 1.4f, lg(0f, 1.8f, 0f, 6.8f, 0f to hex(0), 1f to hex(0x050B1C)))
        rect(6.2f, 6.7f, 45.6f, 0.7f, rgba(0x8CC0FF, 0.24f))
        if (i == 0) {
            save {
                c.clipRect(0f, 3.6f, 58f, 63.6f)
                path(Path().apply { moveTo(10f, -10f); lineTo(48f, -10f); lineTo(48f, 29f); lineTo(13f, 29f); lineTo(10f, 26f); close() }, hex(0x1A1D22), Sombra(rgba(0, 0.5f), 3f, 2f))
                rect(13f, 6.5f, 32f, 4f, rgba(0xFFFFFF, 0.05f))
                letras?.let { txt("MEMORY CARD", 29f, 9.7f, 2.6f, it.plexM, rgba(0xD6DEEC, 0.5f), al = 1) }
                for (q in 0 until 6) rect(16f, 13f + q * 2.2f, 26f, 0.6f, rgba(0, 0.4f))
                rect(10f, 3.4f, 38f, 3.4f, lg(0f, 3.4f, 0f, 7f, 0f to rgba(0, 0.7f), 1f to rgba(0, 0f)))
            }
            rr(5.8f, 1.8f, 46.4f, 1.8f, 0.8f, hex(0))
        }
        circ(12f, 61f, 2.75f, hex(0x050B1C))
        if (i == 1 || apagadas) circ(12f, 61f, 2f, hex(0x16203C))
        letras?.let {
            txt("MC${i + 1}", 20f, 66.6f, 14f, it.sairaB, rgba(0x8CC0FF, 0.42f), ls = 0.9f)
            txt("MC${i + 1}", 20f, 65.9f, 14f, it.sairaB, hex(0x01030A), ls = 0.9f)
        }
    }
}

private fun Pena.quebra(s: String, size: Float, w: Float): List<String> {
    val l = ArrayList<String>(); var a = ""
    for (k in s.split(' ')) { val t = if (a.isEmpty()) k else "$a $k"; if (a.isNotEmpty() && largura(t, size, letras!!.sairaM, 0.4f) > w) { l.add(a); a = k } else a = t }
    l.add(a); return l
}

private fun Pena.leitura(l: Leitura, px: Float, y: Float, pw: Float, h: Float, al: Float, dy: Float) {
    val f = letras ?: return
    if (al <= 0f) return
    save {
        ga *= al; c.translate(0f, dy)
        var size = listOf(28f, 26f, 24f).firstOrNull { largura(l.title, it, f.sairaM, 0.4f) <= pw } ?: 0f
        val um = size > 0f
        var linhas = listOf(l.title)
        if (!um) {
            size = listOf(21f, 20f, 19f, 18f, 17f, 16f, 15f).firstOrNull { quebra(l.title, it, pw).size <= 2 } ?: 15f
            linhas = quebra(l.title, size, pw).let { q -> if (q.size <= 2) q else listOf(q[0], q[1] + "…") }
        }
        val lh = size * (if (um) 1.15f else 1.2f); val tot = 19f + lh * linhas.size + (if (l.foot != null) 20f else 0f)
        val y0 = y + 42f + (h - 42f - tot) / 2f
        txt(l.label, px, y0 + 13f, 13f, f.sairaM, SOFT, ls = 0.4f)
        linhas.forEachIndexed { i, s -> txt(s, px, y0 + 19f + lh * (i + 0.82f), size, f.sairaM, INK, ls = 0.4f, glow = GLOW) }
        if (l.foot != null) txt(l.foot, px, y0 + 19f + lh * linhas.size + 16f, 13f, f.sairaM, SOFT, ls = 0.3f)
    }
}

private fun Pena.visor(x: Float, y: Float, w: Float, h: Float, v: Visor) = save {
    rr(x, y, w, h, 12f, hex(0x050B1C)); rr(x + 1f, y + 1f, w - 2f, h - 2f, 11f, hex(0x1E2C50)); rr(x + 3f, y + 3f, w - 6f, h - 6f, 9f, hex(0x03070F))
    val gx = x + 6f; val gy = y + 6f; val gw = w - 12f; val gh = h - 12f
    clipRr(gx, gy, gw, gh, 7f)
    rect(gx, gy, gw, gh, hex(0x02060F))
    rect(gx, gy, gw, gh, rg(gx + gw / 2f, gy + gh * 1.2f, 0f, gw * 0.8f, 0f to hex(0x121E3E), 1f to rgba(0x02060F, 0f)))
    if (v.lit > 0f) rect(gx, gy, gw, gh, rgba(0x3C8CFF, 0.16f * v.lit))
    val px = gx + 12f; val pw = gw - 24f
    letras?.let { f ->
        val t = java.util.Date(); val lo = java.util.Locale.getDefault()
        txt(java.text.SimpleDateFormat("HH:mm", lo).format(t), px, gy + 30f, 28f, f.sairaL, INK, ls = 0.4f, glow = GLOW)
        txt(java.text.SimpleDateFormat("EEE · dd MMM", lo).format(t).uppercase().replace(".", ""), gx + gw - 12f, gy + 28f, 15f, f.sairaM, hex(0x9DB0D6), ls = 0.8f, al = 2)
    }
    rect(px, gy + 41f, pw, 1f, hex(0x243760))
    if (v.a != null && v.m < 1f) leitura(v.a, px, gy, pw, gh, 1f - cl(v.m * 2f), 0f)
    leitura(v.b, px, gy, pw, gh, cl(v.m * 2f - 1f), (1f - eo(cl(v.m * 2f - 1f))) * 6f)
    var i = gy; while (i < gy + gh) { rect(gx, i, gw, 0.5f, rgba(0, 0.22f)); i += 2f }
    rect(gx, gy, gw, gh, lg(gx, gy, gx + gw * 0.5f, gy + gh, 0f to rgba(0xFFFFFF, 0.05f), 1f to rgba(0xFFFFFF, 0f)))
    rect(gx, gy, gw, 8f, lg(0f, gy, 0f, gy + 8f, 0f to rgba(0, 0.6f), 1f to rgba(0, 0f)))
}

/** The graphite key with "the light that goes out" ([press] 0..1). */
internal fun Pena.tecla(x: Float, y: Float, w: Float, h: Float, k: Float, label: String, press: Float) = save {
    val r = 12f * k; val q = 1f - press
    rr(x - 4f - press, y - 4f - press, w + 8f + 2f * press, h + 8f + 2f * press, r + 4f, rgba(0xAAC8FF, 0.12f + 0.04f * press))
    rr(x - 3f - press, y - 3f - press, w + 6f + 2f * press, h + 6f + 2f * press, r + 3f, if (press > 0.5f) hex(0x03060D) else hex(0x050A16))
    rr(x, y + 3f * q, w, h, r, rgba(0x0A1022, q))
    save {
        clipRr(x, y, w, h, r)
        rect(x, y, w, h, lg(0f, y, 0f, y + h, 0f to hex(0x29345A), 0.5f to hex(0x1C274A), 1f to hex(0x131C38)))
        rect(x, y, w, 1f, rgba(0x8CC0FF, 0.18f * q)); rect(x, y + h - 2f, w, 2f, rgba(0, 0.35f))
        if (press > 0f) { rect(x, y, w, h, rgba(0, 0.14f * press)); rect(x, y, w, 6f, lg(0f, y, 0f, y + 6f, 0f to rgba(0, 0.4f * press), 1f to rgba(0, 0f))) }
    }
    val f = letras ?: return@save
    var fs = 18f * k; while (largura(label, fs, f.plexSB, fs * 0.06f) > w - 46f * k && fs > 10f) fs -= 0.5f
    val tw = largura(label, fs, f.plexSB, fs * 0.06f); val ic = 23f * k; val x0 = x + (w - tw - ic) / 2f; val cy = y + h / 2f + 2f * press
    path(Path().apply { moveTo(x0 + 1.5f * k, cy - 4.6f * k); lineTo(x0 + 9f * k, cy); lineTo(x0 + 1.5f * k, cy + 4.6f * k); close() }, hex(0xD9E6FF))
    txt(label, x0 + ic, cy + fs * 0.34f, fs, f.plexSB, hex(0xD9E6FF), ls = fs * 0.06f)
}

/** The whole panel, its corner at ([x], [y]) and [k] times the console's size. The shell never changes, so it is a picture. */
internal fun Pena.painel(pe: Pecas, x: Float, y: Float, k: Float, t: Bandeja?, v: Visor?, led: Float = 1f) = save {
    c.translate(x, y); c.scale(k, k)
    img(pe.casca(letras) { q ->
        q.casca(0f, 0f, SW, SH, 20f)
        q.rect(146.5f, 22f, 3f, 196f, lg(146.5f, 0f, 149.5f, 0f, 0f to rgba(0x8CC0FF, 0.05f), 0.5f to rgba(0, 0.5f), 1f to rgba(0x8CC0FF, 0.05f)))
        q.fendas(16f, 141f, apagadas = false)
    }, -30f, -30f, SW + 60f, SH + 60f)
    circ(28f, 202f, 2f, hex(0x3EDB6A), Sombra(rgba(0x3EDB6A, 0.8f * led), 4f, 0f))
    if (v != null) visor(156f, 16f, 239f, 208f, v)
    if (t != null) bandeja(pe, 78f, 77.5f, 99f, t)
}

/* ---------- the case ---------- */

/** A front cover as a closed case. */
internal fun Pena.estojo(b: Bitmap, x: Float, y: Float, w: Float, h: Float, r: Float, sombra: Sombra? = null, lombada: Boolean = false, dim: Float = 0f) = save {
    if (sombra != null) rr(x, y, w, h, r, hex(0x0B0D12), sombra)
    save {
        clipRr(x, y, w, h, r)
        rect(x, y, w, h, hex(0x0B0D12))
        val sp = if (lombada) w * 0.045f else 0f
        capa(b, x + sp, y, w - sp, h)
        if (sp > 0f) rect(x, y, sp * 1.5f, h, lg(x, 0f, x + sp * 1.5f, 0f, 0f to rgba(0x5A6478, 0.9f), 0.25f to hex(0x15181F), 0.7f to hex(0x0A0C11), 1f to rgba(0, 0f)))
        rect(x, y, w, h, lg(x, y, x + w, y + h * 0.8f, 0f to rgba(0xFFFFFF, 0.16f), 0.32f to rgba(0xFFFFFF, 0.05f), 0.33f to rgba(0xFFFFFF, 0f), 1f to rgba(0xFFFFFF, 0f)))
        if (dim > 0f) rect(x, y, w, h, rgba(0x050B1C, dim))
    }
    rrTraco(x, y, w, h, r, max(0.5f, w * 0.008f), lg(0f, y, 0f, y + h, 0f to rgba(0xEAF2FF, 0.55f), 0.2f to rgba(0xC8DCFF, 0.18f), 1f to rgba(0xC8DCFF, 0.08f)))
}

private val recorte = android.graphics.Rect()
/** The picture filling the box, its middle kept, never stretched (a PS2 cover already has the case's shape). */
internal fun Pena.capa(b: Bitmap, x: Float, y: Float, w: Float, h: Float) {
    if (b.isRecycled) return
    val k = max(w / b.width, h / b.height); val sw = w / k; val sh = h / k
    // Up to 6 % off the shape is taken as the same cover: shown whole, as the editor does.
    if (sw > b.width * 0.94f && sh > b.height * 0.94f) { img(b, x, y, w, h); return }
    recorte.set(floor((b.width - sw) / 2f).toInt(), floor((b.height - sh) / 2f).toInt(), Math.round((b.width + sw) / 2f), Math.round((b.height + sh) / 2f))
    p.reset(); p.flags = Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
    p.alpha = (cl(ga) * 255f + 0.5f).toInt()
    c.drawBitmap(b, recorte, RectF(x, y, x + w, y + h), p)
}
