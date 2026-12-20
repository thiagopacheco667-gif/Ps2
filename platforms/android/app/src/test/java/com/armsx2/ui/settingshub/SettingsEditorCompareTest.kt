package com.armsx2.ui.settingshub

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.i18n.I18n
import com.armsx2.navigation.SettingsCategory
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.armsx2.ui.nexus.Aj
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
 * menu: the in-game menu over a paused Bully, the sheet as a phone in portrait shows it (443 × 986).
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
                Column(Modifier.size(443.dp, 892.dp).background(Aj.Background)) {
                    Spacer(Modifier.height(34.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) { SettingsHomeContent(profile = "Equilibrado") }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("build/outputs/ajustes/lista.png")
    }

    private fun page(game: GameInfo?, out: String) {
        setup()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Column(Modifier.size(443.dp, 892.dp).background(Aj.Background)) {
                    Spacer(Modifier.height(34.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        SettingsScreen(SettingsCategory.Graphics, game, onBack = {}, group = if (game == null) SettingsGroup.Graphics.name else null)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage(out)
    }

    @Test fun graficos() = page(null, "build/outputs/ajustes/graficos.png")

    @Test fun jogo() = page(bully, "build/outputs/ajustes/jogo.png")

    @Test
    fun menu() {
        val app = setup()
        MainActivityRuntime.currentGame.value = bully
        InGameOverlay.fpsAtOpen.floatValue = 58f
        val vm = com.armsx2.ui.emulation.EmulationMenuViewModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                // The paused game, dimmed (the editor's copy has no game picture either), and the sheet at 96 % width.
                Box(Modifier.size(443.dp, 986.dp).background(Color(0xFF0B1630))) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF050B1C).copy(alpha = 0.38f)))
                    Surface(
                        Modifier.fillMaxHeight().fillMaxWidth(0.96f).align(Alignment.CenterEnd),
                        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                        color = Color(0xFF0A1530).copy(alpha = 0.74f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x298CC0FF)),
                        contentColor = Aj.Text,
                    ) {
                        com.armsx2.ui.emulation.NexusMenuTheme {
                            com.armsx2.ui.emulation.MenuPage(
                                state = vm.state.value,
                                viewModel = vm,
                                compact = true,
                                modifier = Modifier.fillMaxSize(),
                                onOpenFriends = {},
                                onResume = {},
                            )
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage("build/outputs/ajustes/menu.png")
    }
}
