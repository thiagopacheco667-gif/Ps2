package com.armsx2.ui.emulation

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.i18n.I18n
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the in-game menu on the JVM as the owner's phone shows it in landscape (904 × 407 dp at 3×, the Poco X7 Pro's
 * 2712 × 1220), over a paused Bully, so the pull request can show the menu back in its layout from before PR #144
 * (owner 20/12). It checks nothing by itself: the pictures are the result, in build/outputs/menu-jogo/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w904dp-h407dp-land-xxhdpi", application = Application::class)
class InGameMenuClassicTest {
    @get:Rule val compose = createComposeRule()

    private val bully = GameInfo(Uri.parse("content://nexus2.test/bully.iso"), "Bully", "SLUS-21269", extension = "ISO")

    @After fun reset() {
        MainActivityRuntime.currentGame.value = null
        InGameOverlay.fpsAtOpen.floatValue = 0f
    }

    private fun shot(tab: EmulationMenuTab, out: String) {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        MainActivityRuntime.currentGame.value = bully
        InGameOverlay.fpsAtOpen.floatValue = 52f
        val vm = EmulationMenuViewModel(app)
        runCatching { vm.load(tab) }
        runCatching { vm.selectTab(tab) }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Box(Modifier.size(904.dp, 407.dp).background(Color(0xFF0B1630))) {
                    EmulationMenuScreen(vm)
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage(out)
    }

    @Test fun desempenho() = shot(EmulationMenuTab.Performance, "build/outputs/menu-jogo/desempenho.png")

    @Test fun graficos() = shot(EmulationMenuTab.Graphics, "build/outputs/menu-jogo/graficos.png")
}
