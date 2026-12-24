package com.armsx2.ui.home

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.armsx2.GameInfo
import com.armsx2.HiddenGames
import com.armsx2.i18n.I18n
import com.armsx2.runtime.MainActivityRuntime
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A game taken out of the library comes back (owner, 23/12): the key at the library's end, the page, one game and then
 * all of them. Pictures in build/outputs/ajustes/removidos_*.png, which the pull request's job already prints.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class RemovedGamesTest {
    @get:Rule val compose = createComposeRule()

    private fun prepare() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        compose.mainClock.autoAdvance = false
    }

    private fun game(t: String, s: String) = GameInfo(Uri.parse("content://nexus2.test/$s.iso"), t, s)
    private val games = listOf(
        game("Need for Speed Underground 2", "SLUS-21065"), game("Bully", "SLUS-21269"),
        game("Shadow of the Colossus", "SCUS-97472"), game("Kuon", "SLUS-21007"),
    )

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/ajustes/removidos_$name.png")

    /** With the clock held, a state written by a tap reaches the screen only once it is announced: without this the
     *  picture was one step behind (the game was back, its row still there). */
    private fun settle() {
        compose.runOnIdle { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        compose.mainClock.advanceTimeBy(500)
    }

    @Test
    fun removedGamesComeBack() {
        prepare()
        games.drop(1).forEach { HiddenGames.setHidden(it, true) }
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                RemovedGamesContent(games.filter(HiddenGames::isHidden), onRestore = { l -> l.forEach { HiddenGames.setHidden(it, false) } }, onBack = {})
            }
        }
        compose.mainClock.advanceTimeBy(800)
        shot("lista")
        compose.onAllNodesWithText("Devolver").onFirst().performClick()
        settle()
        assertEquals(listOf("Shadow of the Colossus", "Kuon"), games.filter(HiddenGames::isHidden).map { it.title })
        compose.onNodeWithText("Bully").assertDoesNotExist()
        shot("um_devolvido")
        compose.onNodeWithText("Devolver todos").performClick()
        settle()
        shot("vazio")
        assertEquals(0, games.count(HiddenGames::isHidden))
        compose.onNodeWithText("Nenhum jogo removido").assertIsDisplayed()
    }

    @Test
    fun theLibraryEndsWithTheWayBack() {
        prepare()
        val opened = mutableStateOf(0)
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Box(Modifier.size(443.dp, 986.dp).background(Color(0xFF050B1C))) {
                    YearGridLibrary(games, 0, listOf(2004, 2005, 2006), false, null, games.size, emptyMap(), HomeSort.Title,
                        {}, {}, {}, {}, {}, {}, {}, removedCount = 2, onRemoved = { opened.value++ })
                }
            }
        }
        compose.mainClock.advanceTimeBy(800)
        shot("biblioteca")
        compose.onNodeWithText("Jogos removidos · 2").performClick()
        compose.mainClock.advanceTimeBy(200)
        assertEquals(1, opened.value)
    }
}
