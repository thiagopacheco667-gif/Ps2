package com.armsx2.ui.nexus.cena

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.i18n.I18n
import com.armsx2.navigation.Miniaturas
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.armsx2.ui.emulation.EmulationMenuScreen
import com.armsx2.ui.emulation.EmulationMenuTab
import com.armsx2.ui.emulation.EmulationMenuViewModel
import com.armsx2.ui.emulation.SwapDiscShelf
import com.armsx2.ui.emulation.passoDaLuz
import com.armsx2.ui.emulation.prende
import com.armsx2.ui.emulation.soltaEm
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The scenes of 22/12 (owner's choices in the editor "Nexus 2: som, barra e disco") drawn on the JVM moment by moment, with
 * made-up covers and discs (src/test/resources/cenas), so the pull request can lay them over the editor's own frames drawn
 * with the same art. The pictures go to build/outputs/cenas/; the numbers the scenes hang on are checked here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w904dp-h407dp-land-xxhdpi", application = Application::class)
class CenasEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val jogos = listOf("Rogue Galaxy", "Bully", "Kuon", "Okami", "God of War", "Ico", "Jak II").mapIndexed { i, t -> GameInfo(Uri.parse("content://nexus2.test/cena$i.iso"), t, null) }

    private fun arte(n: String): Bitmap = javaClass.getResourceAsStream("/cenas/$n.png")!!.use { BitmapFactory.decodeStream(it)!! }
    private fun disco(n: Int) = DiscoArte(arte("disco$n")).also { it.prepara() }

    @After fun volta() { MainActivityRuntime.currentGame.value = null; InGameOverlay.fpsAtOpen.floatValue = 0f; CenaArte.solta() }

    private fun prepara() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
    }

    /** Draws [f] at 3 px per dp in a box of [w] × [h] dp over the night. */
    private fun foto(nome: String, w: Float, h: Float, f: (Pena) -> Unit) {
        val b = Bitmap.createBitmap((w * 3).toInt(), (h * 3).toInt(), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(hex(0x0E1A39)); c.scale(3f, 3f); f(Pena(c, Letras(app)))
        val o = File("build/outputs/cenas/$nome.png"); o.parentFile?.mkdirs(); o.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun estojo() {
        val t = EstojoTexturas(arte("capa1"), 4f); val d = disco(1)
        for (ms in listOf(150, 300, 1000, 3000)) foto("estojo_%04d".format(ms), 132f, 92f) { p -> p.c.translate(14f, 4f); p.estojoAberto(t, d, ms.toFloat()) }
        foto("estojo_fecha", 132f, 92f) { p -> p.c.translate(14f, 4f); p.estojoAberto(t, d, 4000f, 130f) }
    }

    @Test fun troca() {
        prepara()
        val pe = Pecas(app, 3.3f); val d1 = disco(1); val d2 = disco(2); val capa = arte("capa1"); val luz = LuzCapa.de(capa); val q = Quadro(TW, TH_)
        val p0 = Partida(8, 1, 12f, marcasDaLuz(List(8) { "Jogo $it" }), true, { luz }) { if (it % 2 == 0) d1 else d2 }
        for (ms in listOf(0, 280, 560, 860, 1160, 1500, 2400)) foto("troca_%04d".format(ms), TW, TH_) { p ->
            p.fundoTroca(q, TW, TH_); p.luzVitrine(q, TW, TH_, 1f, 1f, if (ms < 700) 1f else 0f) { luz }
            p.troca(pe, q, ms.toFloat(), p0, d1, d2, Ficha("BULLY", "2006 · Ação", hex(0xFF4D5E), "EUA"), capa, "Colocar no leitor")
        }
    }

    /** The Home's row of cases: at rest, between two, and its last one ("Ver todos"). */
    @Test fun casos() {
        val lombada = Bitmap.createBitmap(70, 900, Bitmap.Config.ARGB_8888).also { it.eraseColor(hex(0x2A4A9A)) }
        val a = listOf("capa1", "capa2").map { ArteCaso(FrenteCaso.de(arte(it)), LombadaCaso.de(lombada)) }
        for (pos in listOf(0f, 0.45f, 2f)) foto("casos_%03d".format((pos * 100).toInt()), 407f, 440f) { p ->
            p.c.translate(203.5f, 316f); p.chaoCasos(407f)
            for (i in listOf(-2, 3, -1, 2, 1, 0).sortedByDescending { kotlin.math.abs(it - pos) }) p.caso(a[Math.floorMod(i, 2)], i - pos, 0f, 900f, true)
        }
    }

    /** The front case faces straight and is the biggest; those beside it stand back, higher and turned (owner's 39 dp and 37°). */
    @Test fun aCapaDoMeioFicaDeFrente() {
        assertEquals(0f, lugarCaso(0f, 0f, 1234f).gira, 1e-4f)
        val l = lugarCaso(1f, 0f, 0f); assertEquals(37f, l.gira, 1e-3f); assertEquals(0.80f, l.esc, 1e-3f)
        assertEquals(39f, l.x - CASO_W / 2f - CASO_W / 2f * l.esc * kotlin.math.cos(rad(37f)), 1f)
    }

    /** The lid opens from where it rests and is shut when the sound hits. */
    @Test fun aTampaFechaNaHoraDoSom() { assertEquals(50f, tampaTroca(0f), 1e-3f); assertEquals(0f, tampaTroca(Troca.TRAVA), 0.5f) }

    /** Owner, 23/12: "o deslizar tá muito sensível". A short swipe is one game, however fast; a touch that barely moves is none. */
    @Test fun umDeslizeCurtoPassaUmCdSo() {
        assertEquals(4, soltaEm(4f, 0.1f, 0.3f)); assertEquals(5, soltaEm(4f, 0.25f, 0f)); assertEquals(3, soltaEm(4f, -0.25f, 0f))
        assertEquals(5, soltaEm(4f, 0.3f, 14f)); assertEquals(3, soltaEm(4f, -0.05f, -9f)); assertEquals(6, soltaEm(4f, 2.1f, 9f))
        assertEquals(4f, prende(4f), 0f); assertTrue(prende(4.2f) < 4.15f); assertEquals(4.5f, prende(4.5f), 1e-4f)
    }

    /** The row goes round only when no disc would show twice, and every game of a small library is in sight. */
    @Test fun nenhumCdApareceDuasVezes() {
        for (n in 1..12) for (sel in listOf(0f, 0.4f, 0.99f, n - 1f)) { val v = discosEmVista(n, sel).map { it.first }; assertEquals("$n $sel", v.distinct(), v); assertTrue(v.all { it in 0 until n }) }
        for (n in 1..5) assertEquals(n, discosEmVista(n, 0f).count { lugarCd(it.second).alfa > 0.99f })
        assertEquals(listOf(5, 4, 3, 2, 1, 0), discosEmVista(6, 0f).map { it.first }); assertEquals(5, discosEmVista(6, -1f).last().first)
    }

    /** The whole library in one pass of the finger along the light, with a stroke for each letter when it is big. */
    @Test fun aLuzVaiDeUmaPontaAOutra() {
        for (n in listOf(2, 6, 40, 200)) assertTrue("$n", passoDaLuz(n) * (n - 1) <= 420f)
        assertEquals(6, marcasDaLuz(List(6) { "Jogo $it" }).size); assertEquals(4, marcasDaLuz(List(100) { "ABCD"[it / 25].toString() }).size)
        assertEquals("#", letraDe("24 - The Game")); assertEquals("G", letraDe("god of war"))
    }

    @Test fun mergulho() {
        val v = Mergulho.Voo(Offset(86.382f, 648.9225f), 0.919f, Rect(14.7f, 577.7f, 14.7f + 411f * 0.919f, 577.7f + 240f * 0.919f), disco(1), 17.2f) {}
        val pe = Pecas(app, 3f)
        for (i in listOf(20, 160, 500, 700, 850, 920)) foto("mergulho_%04d".format(i), 407f, 904f) { p -> p.mergulho(pe, v, i.toFloat(), 407f, 904f) }
    }

    @Test fun icones() = foto("icones", 240f, 130f) { p ->
        for (i in 0..3) for ((j, na) in listOf(false, true).withIndex()) p.save {
            p.c.translate(10f + i * 58f, 8f + j * 60f)
            if (na) p.circ(24f, 24f, 24f, lg(0f, 0f, 0f, 48f, 0f to hex(0x8CC0FF), 1f to hex(0x5C8FE0)))
            Miniaturas.desenha(p.c, i, 48f, na, if (na) 0.3f else 0f)
        }
    }

    @Test fun listaNaTela() = lista(1f, "lista")
    /** The last disc chosen: the first ones come behind it. */
    @Test fun listaNoFim() = lista(5f, "lista_fim")
    @Test fun listaAndando() = lista(3.5f, "lista_meio")

    private fun lista(lugar: Float, nome: String) {
        prepara()
        jogos.forEachIndexed { i, g -> CenaArte.poe(g, arte(if (i % 2 == 0) "capa1" else "capa2"), arte(if (i % 2 == 0) "disco1" else "disco2")) }
        // The cache keeps four discs: the one in the tray goes in last.
        CenaArte.poe(jogos[0], arte("capa1"), arte("disco1"))
        compose.mainClock.autoAdvance = false
        compose.setContent { com.armsx2.ui.theme.Armsx2Theme { Box(Modifier.size(904.dp, 407.dp).background(Color.Black)) { SwapDiscShelf(jogos.drop(1), jogos[0], {}, {}, parado = lugar) } } }
        compose.mainClock.advanceTimeBy(300)
        compose.onRoot().captureRoboImage("build/outputs/cenas/$nome.png")
    }

    @Test fun menuNaTela() {
        prepara()
        CenaArte.poe(jogos[0], arte("capa1"), arte("disco1"))
        MainActivityRuntime.currentGame.value = jogos[0]; InGameOverlay.fpsAtOpen.floatValue = 52f
        val vm = EmulationMenuViewModel(app); runCatching { vm.load(EmulationMenuTab.Performance) }; runCatching { vm.selectTab(EmulationMenuTab.Performance) }
        compose.mainClock.autoAdvance = false
        compose.setContent { com.armsx2.ui.theme.Armsx2Theme { Box(Modifier.size(904.dp, 407.dp).background(Color(0xFF0B1630))) { EmulationMenuScreen(vm) } } }
        compose.mainClock.advanceTimeBy(4_000)
        compose.onRoot().captureRoboImage("build/outputs/cenas/menu.png")
    }

    @Test fun oDiscoParaNoLugarEOMergulhoAcaba() {
        assertEquals(720f, giroPausa(10_000f).first, 0.01f); assertEquals(0f, giroPausa(PAUSA_MS).second, 0.01f)
        assertEquals(1f, Mergulho.escala(330f), 1e-4f); assertEquals(39f, Mergulho.escala(980f), 1e-3f)
        assertEquals(2000f, Mergulho.giro(0f, 700f).second, 0.01f)
        // The latch of the lid in the swap, and the sound that hits on it 430 ms after it starts.
        assertEquals(listOf(70f, 330f, 1220f, 1650f), Troca.SONS.map { it.first })
        assertTrue(MolaTampa.angulo(Mergulho.IMP) < 0.8f)
    }

    /** The smear keeps the picture's colour and leaves no dots along the turn: a ring of it is nearly even at a wide arc. */
    @Test fun oBorraoNaoDeixaPontos() {
        val d = disco(1); assertEquals(DiscoArte.ARCOS.size, d.borrados.size)
        val b = d.borrados.last(); val n = b.width; var maior = 0; var antes = -1
        for (g in 0 until 720) {
            val a = g * Math.PI / 360; val x = (n / 2 + n * 0.42 * Math.cos(a)).toInt(); val y = (n / 2 + n * 0.42 * Math.sin(a)).toInt()
            val v = android.graphics.Color.green(b.getPixel(x, y)); if (antes >= 0) maior = maxOf(maior, Math.abs(v - antes)); antes = v
        }
        assertTrue("salto $maior", maior < 14)
    }
}
