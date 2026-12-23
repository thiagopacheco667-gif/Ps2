package com.armsx2.ui.nexus.cena

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.armsx2.CustomCovers
import com.armsx2.DiscArt
import com.armsx2.GameInfo
import com.armsx2.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** The Home tray's pictures (tools/nexus_home_cd_lid) for the drawn scenes, decoded when first drawn or by [prepara]. */
internal class Pecas(ctx: Context, private val escala: Float) {
    private val res = ctx.applicationContext.resources
    private fun abre(id: Int): Bitmap? = runCatching {
        BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })
    }.getOrNull()

    val under by lazy { abre(R.drawable.home_cd_under) }
    val over by lazy { abre(R.drawable.home_cd_over) }
    val hinge by lazy { abre(R.drawable.home_cd_hinge) }
    private val tampas = arrayOfNulls<Bitmap>(TAMPAS.size)
    fun tampa(i: Int): Bitmap? { val n = i.coerceIn(0, TAMPAS.size - 1); return tampas[n] ?: abre(TAMPAS[n]).also { tampas[n] = it } }

    private var casca: Bitmap? = null
    private val outras = HashMap<String, Bitmap>()
    /** A still picture of [w] × [h] units with 30 more around, kept until its [chave] changes. */
    fun figura(chave: String, w: Float, h: Float, desenha: (Pena) -> Unit): Bitmap = outras.getOrPut(chave) {
        val b = Bitmap.createBitmap(((w + 60f) * escala).toInt().coerceAtLeast(1), ((h + 60f) * escala).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.scale(b.width / (w + 60f), b.height / (h + 60f)); c.translate(30f, 30f); desenha(Pena(c, null)); b
    }

    /** The panel's shell with its shadow's room (30 units around), drawn once at the size it is shown. */
    fun casca(letras: Letras?, desenha: (Pena) -> Unit): Bitmap = casca ?: run {
        val w = SW + 60f; val h = SH + 60f
        Bitmap.createBitmap((w * escala).toInt().coerceAtLeast(1), (h * escala).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b); c.scale(b.width / w, b.height / h); c.translate(30f, 30f)
            desenha(Pena(c, letras)); casca = b
        }
    }

    /** Everything decoded ahead, off the main thread. */
    suspend fun prepara() = withContext(Dispatchers.IO) { under; over; hinge; for (i in TAMPAS.indices) tampa(i) }

    /** Only what the tray with its lid shut needs. */
    suspend fun preparaFechada() = withContext(Dispatchers.IO) { under; over; hinge; tampa(0); Unit }

    private companion object {
        val TAMPAS = intArrayOf(
            R.drawable.home_cd_f00, R.drawable.home_cd_f01, R.drawable.home_cd_f02, R.drawable.home_cd_f03, R.drawable.home_cd_f04,
            R.drawable.home_cd_f05, R.drawable.home_cd_f06, R.drawable.home_cd_f07, R.drawable.home_cd_f08, R.drawable.home_cd_f09,
            R.drawable.home_cd_f10, R.drawable.home_cd_f11, R.drawable.home_cd_f12, R.drawable.home_cd_f13, R.drawable.home_cd_f14,
            R.drawable.home_cd_f15, R.drawable.home_cd_f16, R.drawable.home_cd_f17, R.drawable.home_cd_f18, R.drawable.home_cd_f19,
            R.drawable.home_cd_f20, R.drawable.home_cd_f21, R.drawable.home_cd_f22, R.drawable.home_cd_f23, R.drawable.home_cd_f24,
            R.drawable.home_cd_f25,
        )
    }
}

/**
 * The covers and disc labels the scenes draw, from the same places as the rest of the app (the player's own cover, the
 * flat front scan, the official disc label), through the app's image cache. A disc with no label is cut out of the cover.
 */
internal object CenaArte {
    private const val CAPA_W = 360
    private const val CAPA_H = 517
    private const val DISCO = 512

    private val capas = LruCache<String, Bitmap>(14)
    private val discos = LruCache<String, DiscoArte>(4)
    /** Discs cut out of a cover, for the games whose label is not there (or not yet). */
    private val recortados = LruCache<String, DiscoArte>(3)

    /** The loose discs of "Trocar disco": the sharp picture only, no smears, at most [DISCO] px (1 MB each). */
    private val soltos = LruCache<String, DiscoArte>(9)

    /** The light each cover throws on "Trocar disco" (under 100 KB each). */
    private val luzes = LruCache<String, LuzCapa>(8)
    fun luzPronta(g: GameInfo): LuzCapa? = luzes.get(chave(g))
    suspend fun luz(ctx: Context, g: GameInfo): LuzCapa = luzPronta(g) ?: capa(ctx, g).let { c -> withContext(Dispatchers.Default) { LuzCapa.de(c) }.also { if (capaPronta(g) != null) luzes.put(chave(g), it) } }

    private fun chave(g: GameInfo) = "${g.uri}#${CustomCovers.version.value}"
    fun capaPronta(g: GameInfo): Bitmap? = capas.get(chave(g))
    fun discoPronto(g: GameInfo): DiscoArte? = discos.get(chave(g)) ?: recortados.get(chave(g))
    fun soltoPronto(g: GameInfo): DiscoArte? = soltos.get(chave(g)) ?: discoPronto(g)
    /** A disc for the shelf: the game's label, or its cover cut as a disc. It does not push out the discs the scenes keep. */
    suspend fun solto(ctx: Context, g: GameInfo): DiscoArte {
        soltoPronto(g)?.let { return it }
        return withContext(Dispatchers.IO) {
            val rotulo = busca(ctx, DiscArt.urlFor(ctx, g.serial))
            val b = if (rotulo == null) daCapa(capa(ctx, g))
            else if (rotulo.width <= DISCO) rotulo else Bitmap.createScaledBitmap(rotulo, DISCO, DISCO, true)
            DiscoArte(b).also { soltos.put(chave(g), it) }
        }
    }
    /** Puts a front and a spine in place of the ones fetched (tests). */
    internal fun poeCaso(g: GameInfo, frente: Bitmap, lombada: Bitmap) { frentes.put(chave(g), FrenteCaso.de(frente)); lombadas.put(chave(g), LombadaCaso.de(lombada)) }
    /** Puts pictures in place of the ones fetched (tests). */
    internal fun poe(g: GameInfo, capa: Bitmap?, disco: Bitmap?) {
        if (capa != null) { capas.put(chave(g), capa); luzes.put(chave(g), LuzCapa.de(capa)) }
        if (disco != null) DiscoArte(disco).also { it.prepara() }.let { discos.put(chave(g), it); soltos.put(chave(g), it) }
    }

    /** The Home's cases: front and spine ready to draw. Two files a game, both by its serial. */
    private val frentes = LruCache<String, FrenteCaso>(8)
    private val lombadas = LruCache<String, LombadaCaso>(8)
    fun casoPronto(g: GameInfo): ArteCaso? = frentes.get(chave(g))?.let { ArteCaso(it, lombadas.get(chave(g))) }

    /** The official front at its full size (the player's own cover first), in the case. */
    suspend fun frente(ctx: Context, g: GameInfo): FrenteCaso = frentes.get(chave(g)) ?: withContext(Dispatchers.IO) {
        var src = busca(ctx, runCatching { CustomCovers.fileFor(ctx, g) }.getOrNull())
        if (src == null) for (u in listOf(g.flatCoverUrl, g.coverUrl, g.discCoverUrl).distinct()) { src = busca(ctx, u); if (src != null) break }
        // The empty case is not kept: the cover may come next time.
        FrenteCaso.de(src ?: vazia(ctx, g.title)).also { if (src != null) frentes.put(chave(g), it) }
    }

    /** A plain case with the game's name, while its cover has not come. */
    suspend fun casoVazio(ctx: Context, g: GameInfo): ArteCaso = withContext(Dispatchers.Default) { ArteCaso(FrenteCaso.de(vazia(ctx, g.title)), LombadaCaso.comNome(g.title.uppercase(), Letras(ctx))) }

    /** "Ver todos", with nine covers of the library. */
    suspend fun casoTodos(ctx: Context, jogos: List<GameInfo>, rotulo: String, conta: String): ArteCaso = withContext(Dispatchers.IO) {
        val nove = jogos.take(9).map { g -> busca(ctx, runCatching { CustomCovers.fileFor(ctx, g) }.getOrNull(), 128) ?: busca(ctx, g.flatCoverUrl, 128) }
        ArteCaso(FrenteCaso.todos(if (nove.isEmpty()) nove else List(9) { nove[it % nove.size] }, Letras(ctx), rotulo, conta), LombadaCaso.comNome("", Letras(ctx)))
    }

    /** The official spine, out of the cover source's picture of the whole case; the game's name on black when there is none. */
    suspend fun lombada(ctx: Context, g: GameInfo): LombadaCaso = lombadas.get(chave(g)) ?: withContext(Dispatchers.IO) {
        val arte = busca(ctx, g.caseUrl)?.let { runCatching { LombadaCaso.doEstojo(it) }.getOrNull() }
        if (arte != null) LombadaCaso.de(arte).also { lombadas.put(chave(g), it) } else LombadaCaso.comNome(g.title.uppercase(), Letras(ctx))
    }

    private suspend fun busca(ctx: Context, dado: Any?, lado: Int = 0): Bitmap? {
        if (dado == null) return null
        return runCatching {
            val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(dado).allowHardware(false).apply { if (lado > 0) size(lado) }.build())
            (r as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }

    suspend fun capa(ctx: Context, g: GameInfo): Bitmap {
        capaPronta(g)?.let { return it }
        return withContext(Dispatchers.IO) {
            val propria = runCatching { CustomCovers.fileFor(ctx, g) }.getOrNull()
            var src = busca(ctx, propria)
            if (src == null) for (u in listOf(g.flatCoverUrl, g.coverUrl, g.discCoverUrl).distinct()) { src = busca(ctx, u); if (src != null) break }
            val b = src?.let { encaixa(it) } ?: vazia(ctx, g.title)
            // The empty case is not kept: the cover may come next time.
            if (src != null) capas.put(chave(g), b)
            b
        }
    }

    /** A disc cut out of the cover at hand, while the label comes. */
    fun provisorio(g: GameInfo): DiscoArte? = capaPronta(g)?.let { DiscoArte(daCapa(it)) }

    suspend fun disco(ctx: Context, g: GameInfo): DiscoArte {
        discos.get(chave(g))?.let { return it }
        return withContext(Dispatchers.IO) {
            val rotulo = busca(ctx, DiscArt.urlFor(ctx, g.serial))
            if (rotulo != null) DiscoArte(rotulo).also { discos.put(chave(g), it) }
            // Kept with its smears; the label is asked for again next time.
            else recortados.get(chave(g)) ?: DiscoArte(daCapa(capa(ctx, g))).also { recortados.put(chave(g), it) }
        }
    }

    /** The cover at the size the scenes need, its middle kept when its shape is another. */
    private fun encaixa(b: Bitmap): Bitmap {
        val o = Bitmap.createBitmap(CAPA_W, CAPA_H, Bitmap.Config.ARGB_8888)
        Pena(Canvas(o), null).capa(b, 0f, 0f, CAPA_W.toFloat(), CAPA_H.toFloat())
        return o
    }

    /** A plain case with the game's name, when there is no cover. */
    private fun vazia(ctx: Context, titulo: String): Bitmap {
        val o = Bitmap.createBitmap(CAPA_W, CAPA_H, Bitmap.Config.ARGB_8888); val c = Canvas(o)
        val q = Pena(c, Letras(ctx)); val w = CAPA_W.toFloat(); val h = CAPA_H.toFloat()
        q.rect(0f, 0f, w, h, lg(0f, 0f, w, h, 0f to hex(0x1C2A50), 1f to hex(0x0A1430)))
        val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 40f; color = hex(0xC8DCFF); typeface = q.letras?.plexSB }
        val l = android.text.StaticLayout.Builder.obtain(titulo, 0, titulo.length, tp, CAPA_W - 48)
            .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(5).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        c.translate(24f, (h - l.height) / 2f); l.draw(c)
        return o
    }

    /** The cover's middle square as a disc, with a white plastic hub (as NexusDisc's). */
    private fun daCapa(b: Bitmap): Bitmap {
        val d = DISCO.toFloat(); val m = d / 2f
        val o = Bitmap.createBitmap(DISCO, DISCO, Bitmap.Config.ARGB_8888); val c = Canvas(o); val q = Pena(c, null)
        q.save {
            q.clipCirc(m, m, m)
            val lado = minOf(b.width, b.height); val x = (b.width - lado) / 2; val y = (b.height - lado) / 2
            c.drawBitmap(b, Rect(x, y, x + lado, y + lado), RectF(0f, 0f, d, d), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        q.circTraco(m, m, d * 0.2225f, d * 0.065f, rgba(0xB9C3D3, 0.30f))
        q.circ(m, m, d * 0.19f, rg(m, m, 0f, d * 0.19f, 0f to hex(0xF2F5F9), 0.5f to hex(0xE1E6EE), 1f to hex(0xCCD3DE)))
        q.circTraco(m, m, d * 0.19f, d * 0.018f, rgba(0x1B2433, 0.85f))
        return o
    }

    /** The shelf is gone: its loose discs leave the memory to the game. */
    fun soltaEstante() { soltos.evictAll(); luzes.evictAll() }
    fun solta() { capas.evictAll(); discos.evictAll(); recortados.evictAll(); soltos.evictAll(); frentes.evictAll(); lombadas.evictAll(); luzes.evictAll() }
}
