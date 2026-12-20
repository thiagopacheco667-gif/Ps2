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
    fun theApprovedFourteenAndNotTheFourTurnedDown() {
        val approved = listOf("nav_01", "troca_bib", "troca_inicio", "capas", "botao_down", "botao_up", "tampa_abre", "tampa_vai", "trava",
            "mc_sai", "mc_entra", "estojo", "anos", "ordem", "aviso", "salvar", "carregar", "captura", "chave_on", "chave_off", "nao")
        for (n in approved) assertTrue(n, MenuSfx.vidroRes.containsKey(n))
        // Jogo escolhido (foco), CD girando, Entrar no jogo and Menu dentro do jogo were turned down.
        for (n in listOf("foco", "cd", "entrar", "menu")) assertTrue(n, !MenuSfx.vidroRes.containsKey(n))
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
