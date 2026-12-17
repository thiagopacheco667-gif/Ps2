package com.armsx2.ui.home

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Valid entries into the Home (owner, 15/12): the brand light plays once per entry, never on re-renders, tab
 * changes, taps or clock updates. An entry is: the app coming to the foreground (first open included) and the
 * player leaving a game back to the menu, and coming back to Início from another screen (owner, 17/12). [count] goes up once per entry; [played] is the last entry the light
 * has played for, so a recreated Home does not replay it.
 */
object HomeEntry {
    val count = mutableIntStateOf(0)
    var played = 0

    private var watching = false

    /** From the activity's onStart. */
    fun onForeground() {
        count.intValue++
        if (watching) return
        watching = true
        // Leaving a game: the game was on screen and now the menu is.
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            var wasInGame = false
            snapshotFlow {
                val s = com.armsx2.runtime.MainActivityRuntime.eState.value
                (s == com.armsx2.EmuState.RUNNING || s == com.armsx2.EmuState.PAUSED) && !com.armsx2.ui.WindowImpl.showLibrary.value
            }.distinctUntilChanged().collect { inGame ->
                if (wasInGame && !inGame) count.intValue++
                wasInGame = inGame
            }
        }
        // Coming into Início from another screen (owner, 17/12, hl: "toda vez que entra no Início").
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            var wasHome = com.armsx2.navigation.UiNavigator.route.value == com.armsx2.navigation.AppRoute.Home
            snapshotFlow { com.armsx2.navigation.UiNavigator.route.value == com.armsx2.navigation.AppRoute.Home }
                .distinctUntilChanged().collect { home ->
                    if (home && !wasHome) count.intValue++
                    wasHome = home
                }
        }
    }
}
