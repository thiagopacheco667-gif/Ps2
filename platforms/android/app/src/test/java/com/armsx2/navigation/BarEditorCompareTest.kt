package com.armsx2.navigation

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import com.armsx2.i18n.I18n
import com.armsx2.runtime.MainActivityRuntime
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the bar on the JVM at the moments the editor is photographed (.github/workflows/android-unit-tests.yml, owner
 * 20/12, fifth stage): at rest on the Início, then the bubble flying from the Início to Conquistas at 192, 368, 560 and
 * 672 ms of its 740 ms, and at rest on Conquistas. The bottom 120 dp of the editor's 443 dp phone. It checks nothing by
 * itself: the pictures are the result, in build/outputs/barra/ (BarFlightTest checks the numbers).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class BarEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun voo() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        val dur = BarFlight.durationMs(2).toFloat()
        val moments = listOf(0 to Triple(0, 0, 1f)) + listOf(192, 368, 560, 672).map { it to Triple(0, 2, it / dur) } + listOf(1000 to Triple(2, 2, 1f))
        var shown by androidx.compose.runtime.mutableStateOf(moments.first().second)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Box(Modifier.size(443.dp, 120.dp).background(Color(0xFF050B1C))) {
                    val f = shown
                    MainBottomBar(if (f.second == 2) MainTab.Achievements else MainTab.Home, Modifier.align(Alignment.BottomCenter), flightForTest = f)
                }
            }
        }
        for ((ms, f) in moments) {
            shown = f
            compose.mainClock.advanceTimeBy(100)
            compose.onRoot().captureRoboImage("build/outputs/barra/voo_%04d.png".format(ms))
        }
    }
}
