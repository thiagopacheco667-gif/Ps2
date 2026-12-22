package com.armsx2

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The approved sounds (editor, 18/12) are all in the app, under the names the code asks for, and pan as the editor's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NexusSonsTest {
    private val raw = File("src/main/res/raw")

    @Test
    fun everySoundTheCodeAsksForIsInTheApp() {
        for (name in MenuSfx.vidroRes.keys) assertTrue("nx_$name.ogg", File(raw, "nx_$name.ogg").length() > 0)
        assertTrue(File(raw, "nx_ambiente_inicio.ogg").length() > 0)
        assertTrue(File(raw, "nx_ambiente_bib.ogg").length() > 0)
    }

    @Test
    fun theBubbleHasASoundForEveryPairOfTabs() {
        for (a in 0..3) for (b in 0..3) if (a != b) assertTrue("nav_$a$b", MenuSfx.vidroRes.containsKey("nav_$a$b"))
    }

    @Test
    fun everyGlintOfBothChordsHasItsBell() {
        for (notes in NexusAmbient.CHORDS.values) for (f in notes) for (m in listOf(4, 8))
            assertTrue("brilho_${Math.round(f * m)}", MenuSfx.vidroRes.containsKey("brilho_${Math.round(f * m)}"))
    }

    @Test
    fun theApprovedOnesAndNotTheOnesTurnedDown() {
        val approved = listOf("nav_01", "entrar", "disco_solta", "disco_encaixa", "capas", "botao_down", "botao_up", "tampa_abre", "tampa_vai", "trava",
            "mc_sai", "mc_entra", "estojo", "anos", "ordem", "aviso", "salvar", "carregar", "captura", "chave_on", "chave_off", "nao")
        for (n in approved) assertTrue(n, MenuSfx.vidroRes.containsKey(n))
        // Jogo escolhido (foco), CD girando and Menu dentro do jogo were turned down, and the old screen change left (22/12).
        for (n in listOf("foco", "cd", "menu", "troca_bib")) assertTrue(n, !MenuSfx.vidroRes.containsKey(n))
    }

    /** The lid's spring closing from 50° at the phone's frame rates: it latches once, close to the 430 ms the sound hits at. */
    @Test
    fun theLidLatchesOnceAsTheSoundHits() {
        for (hz in listOf(60, 90, 120)) {
            var t = 50f; var v = 0f; val dt = 1f / hz; val at = ArrayList<Float>()
            for (i in 1..hz) {
                val p = t
                v += (140f * (0f - t) - 21f * v) * dt; t += v * dt
                if (t < 0f) { t = 0f; v = if (Math.abs(v) > 8f) -v * 0.22f else 0f }
                if (NexusSons.travou(p, t)) at.add((i - 1) * 1000f * dt)
            }
            assertEquals("$hz Hz: $at", 1, at.size)
            assertTrue("$hz Hz: $at", at[0] in 380f..480f)
        }
    }

    @Test
    fun pansAreTheEditors() {
        assertEquals(1f to 1f, MenuSfx.panGains(0f))
        val (l, r) = MenuSfx.panGains(-0.4f)
        assertEquals(Math.cos(0.3 * Math.PI / 2).toFloat(), l, 1e-5f)
        assertEquals(Math.sin(0.3 * Math.PI / 2).toFloat(), r, 1e-5f)
        assertEquals(-0.45f, NexusSons.barPan(0), 1e-6f)
        assertEquals(0.45f, NexusSons.barPan(3), 1e-6f)
    }
}
