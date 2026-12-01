package com.armsx2.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.armsx2.ui.achievements.AchievementsScreen
import com.armsx2.ui.arcade.ArcadeScreen
import com.armsx2.ui.bios.BiosManagerScreen
import com.armsx2.ui.controls.ControllerManagerScreen
import com.armsx2.ui.about.AboutScreen
import com.armsx2.ui.friends.FriendsScreen
import com.armsx2.ui.news.NewsScreen
import com.armsx2.ui.home.HomeScreen
import com.armsx2.ui.memorycards.MemoryCardScreen
import com.armsx2.ui.language.LanguageScreen
import com.armsx2.ui.patches.PatchManagerScreen
import com.armsx2.ui.saves.SaveManagerScreen
import com.armsx2.ui.textures.TextureManagerScreen
import com.armsx2.ui.settingshub.SettingsScreen

@Composable
fun AppNavigation() {
    val route = UiNavigator.route.value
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
    val contentModifier = when {
        tab == null -> Modifier
        landscape -> Modifier
            .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
            .padding(start = railWidth)
        else -> Modifier
            .consumeWindowInsets(WindowInsets.navigationBars)
            .padding(bottom = barHeight)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.fillMaxSize().then(contentModifier).background(MaterialTheme.colorScheme.background),
            transitionSpec = {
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
                (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            label = "app-route",
        ) { destination ->
            when (destination) {
                AppRoute.Home -> com.armsx2.ui.home.HomeDashboard()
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
                AppRoute.Achievements -> AchievementsScreen(onBack = UiNavigator::up)
                AppRoute.Language -> LanguageScreen(
                    onBack = { UiNavigator.navigate(AppRoute.Settings(SettingsCategory.General)) },
                )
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
            if (landscape) {
                MainSideRail(
                    current = tab,
                    modifier = Modifier.align(Alignment.CenterStart).onSizeChanged {
                        railWidth = with(density) { it.width.toDp() }
                    },
                )
            } else {
                MainBottomBar(
                    current = tab,
                    modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged {
                        barHeight = with(density) { it.height.toDp() }
                    },
                )
            }
        }

        NavigationDrawer(
            visible = drawerOpen,
            selected = route,
            onDismiss = { UiNavigator.drawerOpen.value = false },
            onNavigate = UiNavigator::navigate,
        )
    }
}
