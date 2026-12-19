package com.armsx2.ui.home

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
import com.armsx2.runtime.MainActivityRuntime
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the portrait Library (Biblioteca) on the JVM, the size of the approved editor's phone (443 × 986 dp), so the
 * pull request can show the app and the editor side by side (.github/workflows/android-unit-tests.yml, owner's request
 * 19/12, second stage). It checks nothing by itself: the picture is the result, saved to build/outputs/biblioteca/app.png.
 *
 * The games are the editor's nine, with real serials, so the years and genres come from the app's own indexes exactly as
 * the editor shows them (2004, 2005, 2006; Guilty Gear has no year). Bully is chosen, the order is by name, "Todos".
 * Nothing is fetched here, so the cases and the disc show their empty look, like the editor's copy without the art.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class LibraryEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun bibliotecaPortrait() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        val sample = listOf(
            "Bully" to "SLUS-21269",
            "FIFA Street 2" to "SLES-53796",
            "Guilty Gear XX Accent Core Plus" to "SLES-55483",
            "Kuon" to "SLES-53411",
            "Metal Slug Anthology" to "SLUS-21550",
            "Need for Speed: Underground 2" to "SLUS-21065",
            "Shadow of the Colossus" to "SCUS-97472",
            "Tony Hawk's Downhill Jam" to "SLUS-21456",
            "Yakuza" to "SLUS-21348",
        )
        val games = sample.mapIndexed { i, (t, s) -> GameInfo(Uri.parse("content://nexus2.test/lib$i.iso"), t, s) }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                // The editor's phone: a 32 dp status bar on top; its panel ends 110 dp above the bottom (over the bar).
                Column(Modifier.size(443.dp, 986.dp).background(androidx.compose.ui.graphics.Color(0xFF050B1C))) {
                    Spacer(Modifier.height(32.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        LibraryToneBackground(games[0])
                        LibraryShowcase(
                            games = games, selectedIndex = 0, onSelect = {}, onOpen = {}, onPlay = {}, onDetails = {}, filters = {},
                            years = listOf(2004, 2005, 2006), hasNoYear = true, yearFilter = null, poolCount = games.size,
                            stopCounts = mapOf(2004 to 2, 2005 to 2, 2006 to 4), sort = HomeSort.Title,
                        )
                    }
                    Spacer(Modifier.height(100.dp))
                }
            }
        }
        // The same moment as the editor's picture: 7.7 s after the Library opens (the entrance light is over, the lid
        // has settled and the slow wave over BIBLIOTECA is between two passes).
        compose.mainClock.advanceTimeBy(7_700)
        compose.onRoot().captureRoboImage("build/outputs/biblioteca/app.png")
    }
}
