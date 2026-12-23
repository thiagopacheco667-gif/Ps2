package com.armsx2.ui.achievements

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.PlayTime
import com.armsx2.i18n.I18n
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Conquistas tab ("Painel", owner 23/12) on the editor's phone (443 × 986 dp): choosing a game, opening it with the
 * console's key, the two sides of its list, Back, and the state without an account. Its pictures go to
 * build/outputs/ajustes/conquistas_*.png, which the pull request's job already prints.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class ConquistasTest {
    @get:Rule val compose = createComposeRule()

    private var options = 0

    private fun show(signedIn: Boolean) {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        fun game(t: String, s: String, p: PlayTime.Progress) = ConquistaJogo(GameInfo(Uri.parse("content://nexus2.test/$s.iso"), t, s), p)
        val games = listOf(
            game("Need for Speed Underground 2", "SLUS-21065", PlayTime.Progress(21, 10, 24)),
            game("Bully", "SLUS-21269", PlayTime.Progress(2, 1, 4)),
            game("Shadow of the Colossus", "SCUS-97472", PlayTime.Progress(16, 16, 16)),
        )
        val set = List(4) { AchievementItem(it, "Conquista ${it + 1}", "Descrição ${it + 1}", 5, it < 2, if (it == 0) 3 else if (it == 1) 1 else 0, "", "") }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Column(Modifier.size(443.dp, 986.dp).background(Color(0xFF050B1C))) {
                    Spacer(Modifier.height(32.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ConquistasContent(
                            ConquistasUi(signedIn, 861, games, games.map { it.game }, false),
                            loadSet = { if (it == "SLUS-21269") set else null }, revision = 0, onPlay = {}, onOptions = { options++ }, onLibrary = {},
                        )
                    }
                    Spacer(Modifier.height(96.dp))
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
    }

    private fun tap(text: String) { compose.onNodeWithText(text).performClick(); compose.mainClock.advanceTimeBy(800) }
    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/ajustes/conquistas_$name.png")

    @Test
    fun aGameOpensAndBackReturns() {
        show(signedIn = true)
        tap("Bully")
        compose.onNodeWithText("2 DE 4").assertIsDisplayed()
        shot("jogos")
        tap("Ver conquistas")
        compose.onNodeWithText("Conquista 3").assertIsDisplayed()
        compose.onNodeWithText("Jogar").assertIsDisplayed()
        shot("faltam")
        tap("Ganhas 2")
        compose.onNodeWithText("Conquista 1").assertIsDisplayed()
        assertTrue("Back should return to the games first", compose.runOnUiThread { UiNavigator.innerBack!!.invoke() })
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Ver conquistas").assertIsDisplayed()
        assertNull(UiNavigator.innerBack)
    }

    @Test
    fun withoutAnAccountTheKeySignsIn() {
        show(signedIn = false)
        shot("sem_conta")
        tap("Entrar")
        assertEquals(1, options)
    }
}
