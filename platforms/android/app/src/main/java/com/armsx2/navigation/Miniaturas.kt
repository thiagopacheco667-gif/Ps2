package com.armsx2.navigation

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import com.armsx2.ui.nexus.cena.PIf
import com.armsx2.ui.nexus.cena.Pena
import com.armsx2.ui.nexus.cena.Sombra
import com.armsx2.ui.nexus.cena.cg
import com.armsx2.ui.nexus.cena.cl
import com.armsx2.ui.nexus.cena.eo
import com.armsx2.ui.nexus.cena.hex
import com.armsx2.ui.nexus.cena.lg
import com.armsx2.ui.nexus.cena.rgba
import kotlin.math.sin

/**
 * The bar's icons (owner, editor 22/12, "Ícones da barra: 3, Miniaturas"): the console with its disc and clock, three
 * cases on a shelf, the cup and the controller, small objects with volume and light from above, on the editor's 24 grid.
 * As the bubble lands each makes its short gesture: the disc turns, the cases hop, the cup and the controller sway.
 */
internal object Miniaturas {
    private fun caixa(vararg b: FloatArray): Path = Path().apply { for ((x, y, w, h, r) in b) addRoundRect(RectF(x, y, x + w, y + h), r, r, Path.Direction.CW) }
    private fun f(vararg v: Float) = v
    private fun svg(d: String): Path = PathParser().parsePathString(d).toPath().asAndroidPath()

    private val console = caixa(f(1.2f, 4.6f, 21.6f, 14.8f, 3.4f))
    private val tela = caixa(f(14f, 7.8f, 6.8f, 8.4f, 1.2f))
    private val linhas = caixa(f(15.2f, 9.4f, 4.2f, 1.2f, 0.5f), f(15.2f, 12f, 3f, 1.2f, 0.5f))
    private val taca = svg("M7.2 3.6h9.6v5.6a4.8 4.8 0 0 1-9.6 0z")
    private val alcas = svg("M7.2 5H4.1c-.2 3.4 1 5.6 4 6.2l-.5-1.9C6.3 8.8 5.8 7.9 5.8 6.6h1.4zM16.8 5h3.1c.2 3.4-1 5.6-4 6.2l.5-1.9c1.3-.5 1.8-1.4 1.8-2.7h-1.4z")
    private val pe = svg("M10.9 13.7h2.2v3h2.3c.7 0 1.2.5 1.2 1.2v2.5H7.4v-2.5c0-.7.5-1.2 1.2-1.2h2.3z")
    private val brilhoTaca = caixa(f(9f, 5.6f, 1.1f, 4.4f, 0.5f))
    private val controle = svg("M7.4 6.6h9.2c2.9 0 4.6 2.3 5.2 6 .6 3.8-.3 6.4-2.6 6.4-1.6 0-2.5-1.2-3.5-2.7H8.3C7.3 17.8 6.4 19 4.8 19c-2.3 0-3.2-2.6-2.6-6.4.6-3.7 2.3-6 5.2-6z")
    private val cruz = caixa(f(6.7f, 8.7f, 1.9f, 5.6f, 0.6f), f(4.85f, 10.55f, 5.6f, 1.9f, 0.6f))

    /** A case on the shelf: its place, its light and dark, and its turn to hop. */
    private class Caso(val x: Float, val y: Float, val w: Float, val h: Float, val a: Int, val b: Int, val n: Int) { val forma = caixa(f(x, y, w, h, 1f)) }
    private val casos = listOf(
        Caso(2.4f, 6.2f, 5.3f, 13.6f, 0x7FB0F5, 0x2D5AA8, 0), Caso(16.3f, 6.2f, 5.3f, 13.6f, 0x8E9BE8, 0x3C4796, 2), Caso(8.5f, 3.4f, 7f, 16.4f, 0xEAF2FF, 0x8FA8D8, 1),
    )

    /** Draws icon [i] in a box of [lado] px; [na] = inside the bubble; [g] = its gesture, 0..1. */
    fun desenha(c: Canvas, i: Int, lado: Float, na: Boolean, g: Float) {
        val q = Pena(c, null)
        q.save {
            c.scale(lado / 24f, lado / 24f)
            val anda = g > 0f && g < 1f
            val gira = if (anda) eo(g) * 270f else 0f
            val bal = if (anda) sin(PIf * 2f * g) * (1f - g) else 0f
            if (i == 2) c.rotate(0.16f * bal * 180f / PIf, 12f, 20f)
            if (i == 3) c.rotate(0.12f * bal * 180f / PIf, 12f, 12f)
            val fio = if (na) rgba(0xFFFFFF, 0.55f) else rgba(0xC8DCFF, 0.75f)
            val b0 = if (na) 0x24427E else 0x5A70A8; val b1 = if (na) 0x0A1B42 else 0x263763
            fun solido(p: Path, a: Int, b: Int, y0: Float, y1: Float) {
                q.path(p, lg(0f, y0, 0f, y1, 0f to hex(a), 1f to hex(b)), Sombra(rgba(0, 0.55f), 2f, 1f))
                q.save { c.clipPath(p); q.pathTraco(p, 1.3f, lg(0f, y0, 0f, y1, 0f to fio, 0.35f to rgba(0xC8DCFF, 0.10f), 1f to rgba(0, 0.45f))) }
            }
            when (i) {
                0 -> {
                    solido(console, b0, b1, 4.6f, 19.4f)
                    q.circ(8f, 12f, 5f, hex(0x040A1A))
                    q.save {
                        c.translate(8f, 12f); c.rotate(gira)
                        // The disc is a ring: its hole shows the well.
                        q.circTraco(0f, 0f, 2.7f, 3.2f, cg(-0.6f, 0f, 0f, 0f to hex(0xE9F0FF), 0.1f to hex(0xFFB3D4), 0.16f to hex(0xFFF0B0), 0.22f to hex(0xA9FFD9), 0.3f to hex(0xA8CBFF),
                            0.42f to hex(0xE9F0FF), 0.62f to hex(0xC4D2EE), 0.7f to hex(0xA8CBFF), 0.8f to hex(0xE9F0FF), 1f to hex(0xE9F0FF)))
                    }
                    q.path(tela, hex(0x02060F)); q.path(linhas, hex(0x8CC0FF))
                }
                1 -> { for (k in casos) q.save {
                    if (anda) c.translate(0f, -2.2f * sin(PIf * cl((g - 0.08f * k.n) / 0.55f)))
                    val meio = k.n == 1
                    solido(k.forma, if (!na) k.a else if (meio) 0xF4F8FF else 0x2B57A6, if (!na) k.b else if (meio) 0xB9CEF5 else 0x0E2658, k.y, k.y + k.h)
                    q.rect(k.x + 1.1f, k.y + 1.6f, k.w - 2.2f, 1.7f, if (meio) hex(0x12224A) else rgba(0x050B1C, 0.6f))
                    q.rect(k.x + k.w / 2f - 0.5f, k.y + 5f, 1f, k.h - 7.4f, if (meio) rgba(0x12224A, 0.35f) else rgba(0xEAF2FF, 0.28f))
                } }
                2 -> {
                    val g0 = if (na) 0xFFFFFF else 0xF2F6FF; val g1 = if (na) 0xA9C3F2 else 0x7F98CB
                    solido(alcas, g0, g1, 5f, 11.5f)
                    solido(pe, if (na) 0x2B57A6 else 0x5A70A8, if (na) 0x0A1B42 else 0x263763, 13.7f, 20.4f)
                    q.path(taca, lg(7f, 0f, 17f, 0f, 0f to hex(g1), 0.28f to hex(g0), 0.5f to hex(if (na) 0xD5E2FB else 0xC3D2F0), 0.78f to hex(g1), 1f to hex(if (na) 0x7F9CD6 else 0x5E76AC)),
                        Sombra(rgba(0, 0.5f), 2f, 0f))
                    q.rect(7.2f, 3.6f, 9.6f, 0.9f, rgba(0xFFFFFF, 0.75f))
                    q.path(brilhoTaca, rgba(0xFFFFFF, 0.55f))
                }
                else -> {
                    solido(controle, b0, b1, 6.6f, 19f)
                    q.path(cruz, hex(0x050B1C))
                    q.circ(17.2f, 9.4f, 0.95f, hex(0x7FE3C0)); q.circ(19f, 11.2f, 0.95f, hex(0xFF9AA8)); q.circ(17.2f, 13f, 0.95f, hex(0x8CC0FF)); q.circ(15.4f, 11.2f, 0.95f, hex(0xD9A8F5))
                    for (x in floatArrayOf(9.7f, 14.3f)) {
                        q.circ(x, 15.2f, 1.7f, hex(0x050B1C))
                        q.circ(x, 15.2f, 1.15f, lg(0f, 14f, 0f, 16.4f, 0f to hex(0xA9BEEA), 1f to hex(0x3B5186)))
                    }
                }
            }
            Unit
        }
    }
}

/** The bar's icon [i] filling [modifier]'s box; [gesto] is read as it draws. */
@Composable
internal fun Miniatura(i: Int, na: Boolean, modifier: Modifier, gesto: () -> Float = { 0f }) {
    androidx.compose.foundation.Canvas(modifier) {
        drawIntoCanvas { Miniaturas.desenha(it.nativeCanvas, i, size.minDimension, na, gesto()) }
    }
}
