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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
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
 * Draws the portrait Home (Início) on the JVM, the size of the approved editor's phone (443 × 986 dp), so the pull
 * request can show the app and the editor side by side (.github/workflows/android-unit-tests.yml, owner's request 19/12).
 * It checks nothing by itself: the picture is the result, saved to build/outputs/inicio/app.png. The games have no
 * serial, so no cover or disc is fetched and the cases show their empty look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class HomeEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun inicioPortrait() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        val names = listOf("Bully", "Need for Speed: Most Wanted", "Kuon", "God of War", "Shadow of the Colossus", "Okami")
        // No serials: nothing is fetched, so every case and the disc show their empty look, like the editor's copy here.
        val games = names.mapIndexed { i, t -> GameInfo(Uri.parse("content://nexus2.test/game$i.iso"), t, null) }
        val vm = HomeViewModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                // The editor's phone: a 32 dp status bar on top, the bottom bar below (the app keeps its height free under
                // the Home, so the panel ends 122 dp above the bottom as in the editor).
                Column(Modifier.size(443.dp, 986.dp).background(androidx.compose.ui.graphics.Color(0xFF050B1C))) {
                    Spacer(Modifier.height(32.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        DesignText { NexusHome(vm, shown = games, recents = listOf(games[0]), initialized = true, forceEn = false, firstFocus = remember { FocusRequester() }) }
                    }
                    Spacer(Modifier.height(108.dp))
                }
            }
        }
        // The entrance, the light over NEXUS2 and the lid's spring are over after a few seconds.
        compose.mainClock.advanceTimeBy(6_000)
        compose.onRoot().captureRoboImage("build/outputs/inicio/app.png")
    }
}
