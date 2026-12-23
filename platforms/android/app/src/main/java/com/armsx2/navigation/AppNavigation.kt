package com.armsx2.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.armsx2.ui.arcade.ArcadeScreen
import com.armsx2.ui.bios.BiosManagerScreen
import com.armsx2.ui.controls.ControllerManagerScreen
import com.armsx2.ui.about.AboutScreen
import com.armsx2.ui.friends.FriendsScreen
import com.armsx2.ui.news.NewsScreen
import com.armsx2.ui.home.HomeScreen
import com.armsx2.ui.memorycards.MemoryCardScreen
import com.armsx2.ui.language.LanguageScreen
import com.armsx2.ui.nexus.cena.Mergulho
import com.armsx2.ui.nexus.cena.mergulhoTela
import com.armsx2.ui.patches.PatchManagerScreen
import com.armsx2.ui.saves.SaveManagerScreen
import com.armsx2.ui.textures.TextureManagerScreen
import com.armsx2.ui.settingshub.SettingsScreen

/** Início <-> Biblioteca (approved 17/12, item 3): the new screen fades in over the old one, which stays
 *  under it at full opacity until the 220 ms are over (its "fade" holds 1 and only drops on the last
 *  millisecond, when the new screen already covers it); drawn on top so the old one never covers it.
 *  With the phone's reduced animations, both switch at once. */
private fun homeLibraryTransform(reduced: Boolean): ContentTransform = if (reduced) {
    ContentTransform(EnterTransition.None, ExitTransition.None, targetContentZIndex = 1f, sizeTransform = SizeTransform(clip = false))
} else {
    ContentTransform(
        targetContentEnter = fadeIn(tween(durationMillis = 220, easing = EaseOut)) +
            scaleIn(initialScale = 0.96f, animationSpec = tween(durationMillis = 220, easing = EaseOut)),
        initialContentExit = fadeOut(keyframes { durationMillis = 220; 1f at 219 }),
        targetContentZIndex = 1f,
        sizeTransform = SizeTransform(clip = false),
    )
}

@Composable
fun AppNavigation() {
    val route = UiNavigator.route.value
    // Where the current screen was opened from, so the Home knows it came from the Library.
    val routePair = remember { arrayOfNulls<AppRoute>(2).also { it[1] = route } }
    if (routePair[1] != route) { routePair[0] = routePair[1]; routePair[1] = route }
    val cameFrom = routePair[0]
    // Reduced animations on the phone (owner, 19/12, item 8): the screen change is instant.
    val reducedMotion = com.armsx2.ui.home.rememberReducedMotion()
    val drawerOpen = UiNavigator.drawerOpen.value

    BackHandler(enabled = true) { UiNavigator.back() }

    // Nexus2: bottom bar (portrait) / side rail (landscape) on the four top-level sections only.
    // The bar is layered over the content rather than placed beside it, so the AnimatedContent
    // below keeps its place in the tree (and its screens their state) when the bar comes and goes.
    val tab = route.mainTab()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    var railWidth by remember { mutableStateOf(0.dp) }
    // Nexus2: the bottom bar in landscape too (the console layout); the side rail is no longer used.
    val contentModifier = when {
        tab == null -> Modifier
        else -> Modifier
            .consumeWindowInsets(WindowInsets.navigationBars)
            .padding(bottom = barHeight)
    }

    // Entering a game from the Início grows the whole screen around the disc (owner, 22/12).
    Box(Modifier.fillMaxSize().mergulhoTela().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.fillMaxSize().then(contentModifier).background(MaterialTheme.colorScheme.background),
            transitionSpec = {
                // Início <-> Biblioteca without going dark (approved 17/12, item 3): the old screen stays
                // underneath, fully visible, while the new one appears over it in 220 ms (same fade and
                // 0.96 scale as before, no 70 ms wait). Before, the old one vanished (or faded in 110 ms)
                // and the new one came in over the empty background.
                val homeLibrary = (initialState is AppRoute.Home && targetState is AppRoute.Library) ||
                    (initialState is AppRoute.Library && targetState is AppRoute.Home)
                val enter = fadeIn(
                    animationSpec = tween(
                        durationMillis = 260,
                        delayMillis = 70,
                        easing = EaseOut,
                    ),
                ) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(
                        durationMillis = 260,
                        delayMillis = 70,
                        easing = EaseOut,
                    ),
                )
                val isReturning = targetState is AppRoute.Home ||
                    ((initialState is AppRoute.Language || initialState is AppRoute.About) &&
                        targetState is AppRoute.Settings)
                val exit = if (isReturning) {
                    fadeOut(
                        animationSpec = tween(
                            durationMillis = 110,
                            easing = EaseIn,
                        ),
                    ) + scaleOut(
                        targetScale = 1.0f,
                        animationSpec = tween(
                            durationMillis = 110,
                            easing = EaseIn,
                        ),
                    )
                } else {
                    ExitTransition.None
                }
                if (homeLibrary) homeLibraryTransform(reducedMotion)
                else (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            label = "app-route",
        ) { destination ->
            when (destination) {
                AppRoute.Home -> {
                    // Coming back from the Library, the Home's parts arrive faster (approved 17/12, item 3).
                    val quick = remember { cameFrom is AppRoute.Library }
                    CompositionLocalProvider(com.armsx2.ui.home.LocalHomeQuickEntrance provides quick) {
                        com.armsx2.ui.home.HomeDashboard()
                    }
                }
                AppRoute.Library -> HomeScreen(
                    onOpenMenu = { UiNavigator.drawerOpen.value = true },
                    onOpenGameSettings = { UiNavigator.navigate(AppRoute.Settings(game = it)) },
                )
                AppRoute.Tools -> com.armsx2.ui.tools.ToolsScreen(onBack = UiNavigator::up)
                AppRoute.Saves -> com.armsx2.ui.saves.SavesScreen()
                AppRoute.SettingsHome -> com.armsx2.ui.settingshub.SettingsHomeScreen()
                AppRoute.Profile -> com.armsx2.ui.settingshub.ProfileScreen(onBack = UiNavigator::up)
                is AppRoute.GameDetail -> com.armsx2.ui.game.GameDetailScreen(destination.game, onBack = UiNavigator::up)
                AppRoute.Diagnostics -> com.armsx2.ui.tools.DiagnosticsScreen(onBack = UiNavigator::up)
                AppRoute.NexusPerformance -> com.armsx2.ui.perf.NexusPerformanceScreen(onBack = UiNavigator::up)
                is AppRoute.Settings -> SettingsScreen(
                    initialCategory = destination.category,
                    game = destination.game,
                    group = destination.group,
                    onBack = UiNavigator::up,
                    onOpenAbout = { UiNavigator.openFrom(AppRoute.About) },
                )
                is AppRoute.BiosManager -> BiosManagerScreen(
                    onBack = if (destination.returnToArcade) ({ UiNavigator.navigate(AppRoute.Arcade) }) else UiNavigator::up,
                    game = destination.game,
                )
                is AppRoute.MemoryCardManager ->
                    MemoryCardScreen(onBack = UiNavigator::up, game = destination.game)
                is AppRoute.SaveManager ->
                    SaveManagerScreen(onBack = UiNavigator::up, focusSerial = destination.focusSerial)
                AppRoute.ControllerManager -> ControllerManagerScreen(onBack = UiNavigator::up)
                AppRoute.PatchManager -> PatchManagerScreen(onBack = UiNavigator::up)
                AppRoute.TextureManager -> TextureManagerScreen(onBack = UiNavigator::up)
                AppRoute.Arcade -> ArcadeScreen(onBack = UiNavigator::up)
                AppRoute.Achievements -> com.armsx2.ui.achievements.ConquistasScreen()
                AppRoute.AchievementsOptions -> com.armsx2.ui.achievements.AchievementsOptionsScreen(onBack = UiNavigator::up)
                AppRoute.RemovedGames -> com.armsx2.ui.home.RemovedGamesScreen(onBack = UiNavigator::up)
                AppRoute.Language -> LanguageScreen(onBack = UiNavigator::up)
                // Back goes to the library, like every other drawer destination (Memory Cards,
                // Controls, Patches...). It used to return to the Settings tab, which was already
                // odd and became simply wrong once About moved out of the settings tab strip and
                // into the drawer — you were sent to a screen you had not come from.
                AppRoute.News -> NewsScreen(onBack = UiNavigator::home)
                AppRoute.Friends -> FriendsScreen(onBack = UiNavigator::home)
                AppRoute.RemotePlay -> com.armsx2.remoteplay.RemotePlayScreen(onBack = UiNavigator::home)
                AppRoute.About -> AboutScreen(onBack = UiNavigator::up)
                AppRoute.Licenses -> com.armsx2.ui.about.LicensesCreditsScreen(onBack = UiNavigator::up)
                AppRoute.Stats -> com.armsx2.ui.home.StatsScreen(onBack = UiNavigator::up)
            }
        }

        if (tab != null) {
            MainBottomBar(
                current = tab,
                compact = landscape,
                modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = Mergulho.barra() }.onSizeChanged {
                    barHeight = with(density) { it.height.toDp() }
                },
            )
        }

        // The Memory Card screen opened from MC1/MC2 of the Início: over the Home and the bar, so the card can fly
        // from the Home slot into it (owner, 18/12 and 19/12, third stage).
        com.armsx2.ui.memorycards.MemoryCardOverlayHost()

        NavigationDrawer(
            visible = drawerOpen,
            selected = route,
            onDismiss = { UiNavigator.drawerOpen.value = false },
            onNavigate = UiNavigator::navigate,
        )
    }
}
