package com.armsx2.ui.settingshub

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.i18n.I18n
import com.armsx2.navigation.SettingsCategory
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.armsx2.ui.nexus.ajBackground
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the Configurações on the JVM, the size of the approved editor's phone (443 dp wide), so the pull request can show
 * the app beside the editor (.github/workflows/android-unit-tests.yml, owner 20/12, fourth stage). It checks nothing by
 * itself: the pictures are the result, in build/outputs/ajustes/.
 *
 * lista: the Ajustes list (443 × 892, the editor's height above its navigation bar, under its 34 px status bar).
 * graficos: the Gráficos page for every game. jogo: the same page for one game (Bully, as in the editor).
 * (The in-game menu went back to its layout from before PR #144, owner 20/12: InGameMenuClassicTest draws it.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class SettingsEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    private val bully = GameInfo(Uri.parse("content://nexus2.test/bully.iso"), "Bully", "SLUS-21269", extension = "ISO")

    @After fun reset() {
        MainActivityRuntime.currentGame.value = null
        InGameOverlay.fpsAtOpen.floatValue = 0f
    }

    private fun setup(): Application {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        return app
    }

    @Test
    fun lista() {
        setup()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Column(Modifier.size(443.dp, 892.dp).ajBackground()) {
                    Spacer(Modifier.height(34.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) { SettingsHomeContent(profile = "Equilibrado") }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/ajustes/lista.png")
    }

    private fun page(game: GameInfo?, out: String, h: Int = 892, grupo: SettingsGroup = SettingsGroup.Graphics, cat: SettingsCategory = SettingsCategory.Graphics) {
        setup()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Column(Modifier.size(443.dp, h.dp).ajBackground()) {
                    Spacer(Modifier.height(34.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        SettingsScreen(cat, game, onBack = {}, group = if (game == null) grupo.name else null)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage(out)
    }

    @Test fun graficos() = page(null, "build/outputs/ajustes/graficos.png")

    @Test fun jogo() = page(bully, "build/outputs/ajustes/jogo.png")

    /** Whole pages, top to bottom, in the night blue of 22/12. */
    @Config(qualifiers = "w443dp-h1900dp-port-xhdpi")
    @Test fun graficosInteira() {
        // As on the owner's phone: OpenGL and 3x, both marked as changed.
        setup()
        val g = com.armsx2.config.ConfigStore.loadGlobal()
        com.armsx2.config.ConfigStore.saveGlobal(g.copy(output = g.output.copy(renderer = "opengl", upscaleFloat = 3f)))
        page(null, "build/outputs/ajustes/alto_graficos.png", 1900)
    }

    @Config(qualifiers = "w443dp-h1500dp-port-xhdpi")
    @Test fun controlesInteira() = page(null, "build/outputs/ajustes/alto_controles.png", 1500, SettingsGroup.Controls, SettingsCategory.Controls)

    @Config(qualifiers = "w443dp-h1500dp-port-xhdpi")
    @Test fun audioInteira() = page(null, "build/outputs/ajustes/alto_audio.png", 1500, SettingsGroup.Audio, SettingsCategory.Audio)

    @Test fun perfil() {
        setup()
        compose.mainClock.autoAdvance = false
        compose.setContent { com.armsx2.ui.theme.Armsx2Theme { Box(Modifier.size(443.dp, 892.dp)) { ProfileScreen(onBack = {}) } } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/ajustes/alto_perfil.png")
    }
}
