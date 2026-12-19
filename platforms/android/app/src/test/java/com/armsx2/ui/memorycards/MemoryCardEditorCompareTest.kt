package com.armsx2.ui.memorycards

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
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the Memory Card screen on the JVM, the size of the approved editor's phone (443 × 986 dp with its 32 dp status
 * bar), so the pull request can show the app beside the editor (.github/workflows/android-unit-tests.yml, owner 19/12,
 * third stage). It checks nothing by itself: the pictures are the result, in build/outputs/memcard/.
 *
 * telaAberta: the screen at rest with the editor's own data (memory card 1 in slot 1, slot 2 empty, its twelve saves,
 * 6,5 MB free of 7,9 MB, the last save Bully today at 08:40). Nothing is fetched, so the covers show their empty look,
 * like the editor's copy here without the art.
 *
 * giroNoAr: the Início with the screen opening over it from MC1, photographed while the card flies (the editor's
 * times: 150, 300, 450, 600 ms...) and once settled.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w443dp-h986dp-port-xxhdpi", application = Application::class)
class MemoryCardEditorCompareTest {
    @get:Rule val compose = createComposeRule()

    @After fun reset() { McOverlay.request.value = null; McOverlay.homeOut.intValue = 0; McOverlay.testStatusTop = null }

    private fun setup(): Application {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("pt-BR"))
        val app = ApplicationProvider.getApplicationContext<Application>()
        MainActivityRuntime.prefs = app.getSharedPreferences("ARMSX2", 0)
        runCatching { I18n.setLanguage(app, "pt-BR") }
        return app
    }

    /** A time in December 2026 (or another [month]); day 0 is today, as the editor's "Hoje 08:40". */
    private fun at(day: Int, h: Int, m: Int, month: Int = java.util.Calendar.DECEMBER): Long = java.util.Calendar.getInstance().apply {
        if (day > 0) set(2026, month, day)
        set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m); set(java.util.Calendar.SECOND, 0)
    }.timeInMillis

    @Test
    fun telaAberta() {
        val app = setup()
        // The editor's saves (giro9 SAV), newest first; "Hoje 08:40" is today.
        val sav = listOf(
            Triple("Bully", at(0, 8, 40), 164L), Triple("Yakuza", at(17, 22, 40), 412L), Triple("Kuon", at(16, 23, 5), 96L),
            Triple("Shadow of the Colossus", at(15, 21, 18), 58L), Triple("Need for Speed: Underground 2", at(14, 19, 47), 1126L),
            Triple("FIFA Street 2", at(13, 20, 2), 204L), Triple("Metal Slug Anthology", at(11, 18, 30), 40L),
            Triple("Guilty Gear XX Accent Core Plus", at(10, 22, 51), 32L), Triple("Tony Hawk's Downhill Jam", at(8, 17, 12), 120L),
            Triple("Bully (2)", at(5, 21, 40), 164L), Triple("Yakuza (2)", at(2, 23, 10), 412L), Triple("FIFA Street 2 (2)", at(28, 19, 20, java.util.Calendar.NOVEMBER), 204L),
        )
        val saves = sav.mapIndexed { i, (t, w, kb) -> CardSave("SAVE$i", t, "TEST-%04d".format(i), w, kb * 1024L, SaveStatus.OK) }
        val library = sav.mapIndexed { i, (t, _, _) -> "TEST-%04d".format(i) to GameInfo(Uri.parse("content://nexus2.test/mc$i.iso"), t, null) }.toMap()
        val file = java.io.File(app.filesDir, "Mcd001.ps2").apply { writeBytes(ByteArray(16)) }
        val card = MemoryCardItem(file, slot1 = true, slot2 = false, size = file.length())
        val space = com.armsx2.memcard.Ps2MemoryCard.Space((6.5 * 1048576).toLong(), (7.9 * 1048576).toLong())
        val motion = McMotion(reduced = false).also { it.openStill(0, listOf(true, false)) }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Box(Modifier.size(443.dp, 986.dp)) {
                    McScreenContent(motion, listOf(card, null), listOf(McCardData(saves, space), null), library, 0,
                        onBack = {}, onMenu = {}, onOpenSave = { _, _ -> }, onPickCard = {}, statusTop = 32.dp)
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("build/outputs/memcard/app.png")
    }

    @Test
    fun giroNoAr() {
        val app = setup()
        val names = listOf("Bully", "Need for Speed: Most Wanted", "Kuon", "God of War", "Shadow of the Colossus", "Okami")
        val games = names.mapIndexed { i, t -> GameInfo(Uri.parse("content://nexus2.test/game$i.iso"), t, null) }
        val vm = com.armsx2.ui.home.HomeViewModel(app)
        McOverlay.testStatusTop = 32f
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.armsx2.ui.theme.Armsx2Theme {
                Box(Modifier.size(443.dp, 986.dp)) {
                    // The Início as in HomeEditorCompareTest, and the screen's layer over it, as AppNavigation mounts it.
                    Column(Modifier.size(443.dp, 986.dp).background(androidx.compose.ui.graphics.Color(0xFF050B1C))) {
                        Spacer(Modifier.height(32.dp))
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            com.armsx2.ui.home.DesignText {
                                com.armsx2.ui.home.NexusHome(vm, shown = games, recents = listOf(games[0]), initialized = true, forceEn = false,
                                    firstFocus = remember { FocusRequester() })
                            }
                        }
                        Spacer(Modifier.height(108.dp))
                    }
                    MemoryCardOverlayHost()
                }
            }
        }
        compose.mainClock.advanceTimeBy(6_000)
        // MC1 tapped (memory card 1 in slot 1, slot 2 empty, as in the editor).
        compose.runOnUiThread { McOverlay.open(1, listOf(true, false)) }
        // A few frames for the layer to place itself and start the flight.
        compose.mainClock.advanceTimeBy(48)
        var t = 0L
        for (ms in listOf(0L, 150L, 300L, 450L, 600L, 700L, 900L, 1600L)) {
            compose.mainClock.advanceTimeBy(ms - t); t = ms
            compose.onRoot().captureRoboImage("build/outputs/memcard/voo_%04d.png".format(ms))
        }
    }
}
