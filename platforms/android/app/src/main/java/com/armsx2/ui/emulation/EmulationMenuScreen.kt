package com.armsx2.ui.emulation

import com.armsx2.ui.settings.shownLabel
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import com.armsx2.ui.nexus.ajSwitchSemantics
import com.armsx2.ui.nexus.ajRowLine
import com.armsx2.ui.nexus.ajBleed
import com.armsx2.ui.nexus.withGameAccent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.InGameOverlay
import com.armsx2.ui.achievements.AchievementItem
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.settings.controllerFocusable
import com.armsx2.ui.settings.overrideMarker
import com.armsx2.ui.touch.TouchControls
import com.armsx2.ui.theme.Danger
import com.armsx2.ui.common.StatusChip
import com.armsx2.ui.theme.Success
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.animateColorAsState

/** The Friends panel's nav layer: only its controls answer the pad while it is open. */
private const val FRIENDS_NAV_LAYER = "menu.friends"

@Composable
fun EmulationMenuScreen(viewModel: EmulationMenuViewModel = viewModel()) {
    val state = viewModel.state.value
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var dismissing by remember { mutableStateOf(false) }
    var friendsOpen by remember { mutableStateOf(false) }
    // A friend waiting to be let in is answered in the hosting panel, which sits with Friends: the
    // menu opens there, whether it was opened for the question or was already open.
    val hostStatus by com.armsx2.remoteplay.RemotePlayHost.status
    val asking = hostStatus is com.armsx2.remoteplay.RemotePlayHost.Status.Asking
    LaunchedEffect(asking) { if (asking) friendsOpen = true }
    val closeMenu: () -> Unit = remember(viewModel, scope) {
        {
            if (!dismissing) {
                dismissing = true
                shown = false
                // ★ Dispatchers.Main, NOT the composition's own dispatcher. rememberCoroutineScope
                // inherits the composition context, which on Android is AndroidUiDispatcher — it
                // dispatches continuations on CHOREOGRAPHER FRAME CALLBACKS. We have just set
                // shown = false, so once the exit animation settles Compose has nothing left to
                // invalidate, no frame is scheduled, and the continuation after this delay is
                // never dispatched: the VM is simply never told to resume. The game sits paused
                // with the OSD reading "FPS: N/A" until something incidentally causes a frame —
                // which is exactly why tapping the on-screen controls "speeds up" the recovery
                // (touch input schedules a frame) and why waiting also eventually works.
                // Dispatchers.Main is a plain main-looper Handler dispatcher with no frame
                // dependency, so the resume fires on time whether or not anything is drawing.
                scope.launch(Dispatchers.Main) {
                    delay(220)
                    viewModel.dismissHandler = null
                    viewModel.resumeImmediately()
                }
            }
        }
    }

    DisposableEffect(Unit) { onDispose { InGameOverlay.menuBackdrop.value = null } }
    DisposableEffect(viewModel, closeMenu) {
        viewModel.dismissHandler = closeMenu
        EmulationMenuInputController.bind(viewModel)
        onDispose {
            viewModel.dismissHandler = null
            EmulationMenuInputController.unbind(viewModel)
        }
    }
    LaunchedEffect(Unit) { shown = true }

    // Hand pad input to the Friends panel while it is open, and give it back on close.
    //
    // The nav registry is shared between the menu and the panel, so ownership has to be explicit:
    // the selection is cleared on both edges, because a selection left pointing at a control on
    // the other side of the transition highlights something the user cannot see.
    // The panel claims its own nav layer while open: the menu stays composed behind it, and without
    // a layer a move could pick one of the menu's controls. Closing hands the selection back to
    // the menu control that opened it.
    DisposableEffect(friendsOpen) {
        if (!friendsOpen) return@DisposableEffect onDispose {}
        EmulationMenuInputController.overlayDismiss = { friendsOpen = false }
        com.armsx2.ui.settings.SettingsControllerNav.pushLayer(FRIENDS_NAV_LAYER)
        onDispose {
            EmulationMenuInputController.overlayDismiss = null
            com.armsx2.ui.settings.SettingsControllerNav.popLayer(FRIENDS_NAV_LAYER)
        }
    }
    // Highlight the panel's first control once it has actually composed. Selecting in the same
    // frame the panel opens would find an empty registry — controllerFocusable only registers
    // items that exist, and the panel's do not until AnimatedVisibility has run.
    LaunchedEffect(friendsOpen) {
        if (friendsOpen) {
            delay(260)
            if (friendsOpen) com.armsx2.ui.settings.SettingsControllerNav.selectFirstInLayer()
        }
    }
    // Back closes the friends overlay first when it is up. Without this, opening Friends and
    // pressing Back would dismiss the entire pause menu and resume the game, which is not what
    // anyone means by "go back" from a panel sitting on top of another panel.
    // Swap disc: the library panel, with its own nav layer like Friends.
    val discsOpen by SwapDiscPanel.open
    DisposableEffect(Unit) { onDispose { SwapDiscPanel.open.value = false } }
    DisposableEffect(discsOpen) {
        if (!discsOpen) return@DisposableEffect onDispose {}
        EmulationMenuInputController.overlayDismiss = { SwapDiscPanel.open.value = false }
        com.armsx2.ui.settings.SettingsControllerNav.pushLayer(SwapDiscPanel.LAYER)
        onDispose {
            EmulationMenuInputController.overlayDismiss = null
            com.armsx2.ui.settings.SettingsControllerNav.popLayer(SwapDiscPanel.LAYER)
        }
    }
    LaunchedEffect(discsOpen) {
        if (discsOpen) {
            delay(260)
            if (SwapDiscPanel.open.value) com.armsx2.ui.settings.SettingsControllerNav.selectFirstInLayer()
        }
    }
    BackHandler(onBack = {
        when {
            MenuConfirm.ask.value != null -> MenuConfirm.ask.value = null
            discsOpen -> SwapDiscPanel.open.value = false
            friendsOpen -> friendsOpen = false
            else -> closeMenu()
        }
    })

    state.pendingHardcore?.let { enabling ->
        androidx.compose.runtime.DisposableEffect(Unit) {
            com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.POPUP_OPEN)
            onDispose { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.POPUP_CLOSE) }
        }
        // Was an AlertDialog, which is its own focused Android window and so consumed the pad
        // before the Activity dispatcher that owns every D-pad route in this app could see it.
        // The prompt sat on top of the pause menu, which IS pad-navigable, so it read as the
        // controller having gone dead the moment the confirmation appeared.
        com.armsx2.ui.common.ConfirmOverlay(
            title = str(if (enabling) "ra.hardcore.enable.title" else "ra.hardcore.disable.title"),
            message = str(if (enabling) "ra.hardcore.enable.body" else "ra.hardcore.disable.body"),
            confirmLabel = str(if (enabling) "ra.hardcore.enable.confirm" else "ra.hardcore.disable.confirm"),
            idPrefix = "hardcore",
            onConfirm = viewModel::confirmToggleHardcore,
            onDismiss = viewModel::cancelToggleHardcore,
        )
    }

    // Nexus2 (owner 19/12, in-game item 1): Reiniciar and Fechar ask first, Cancelar already chosen, like the
    // close shortcut. The game's name says which game.
    MenuConfirm.ask.value?.let { ask ->
        val title = MainActivityRuntime.currentGame.value?.title ?: "PlayStation 2"
        val closing = ask == MenuConfirm.CLOSE
        com.armsx2.ui.common.ConfirmOverlay(
            title = str(if (closing) "nexus.ingame.confirmClose.title" else "nexus.ingame.confirmRestart.title").replace("{game}", title),
            message = str(if (closing) "nexus.ingame.confirmClose.body" else "nexus.ingame.confirmRestart.body"),
            confirmLabel = str(if (closing) "nexus.ingame.closeGame" else "memcard.restart"),
            destructive = true,
            idPrefix = "menu-$ask",
            onConfirm = {
                MenuConfirm.ask.value = null
                if (closing) MainActivityRuntime.closeGame() else MainActivityRuntime.restart()
            },
            onDismiss = { MenuConfirm.ask.value = null },
        )
    }

    NexusMenuTheme {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 700.dp
        // The one place the layout is chosen is the one place that tells the pad which way it
        // runs — compact puts the tabs in a Row above the content, wide puts them in a rail to
        // its right, and the D-pad axis follows from here rather than from a constant that can
        // fall out of step with the UI (which is exactly what it had done).
        androidx.compose.runtime.SideEffect {
            EmulationMenuInputController.tabsHorizontal.value = compact
            // Wide layout: the category column is on the LEFT of the content now.
            EmulationMenuInputController.railLeft.value = !compact
        }
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(190, easing = EaseOut)),
            exit = fadeOut(tween(190, easing = EaseIn)),
        ) {
            // Nexus2 frosted glass: the game's own picture (copied as the menu opened; the game is
            // paused, so it is what the screen shows), blurred, behind everything. Without a copy
            // (old Android, no surface) the plain dimming stays.
            val backdrop = InGameOverlay.menuBackdrop.value
            Box(Modifier.fillMaxSize().clickable(onClick = closeMenu)) {
                if (backdrop != null) {
                    val img = androidx.compose.runtime.remember(backdrop) { backdrop.asImageBitmap() }
                    androidx.compose.foundation.Image(
                        img, null,
                        Modifier.fillMaxSize().blur(26.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                    Box(Modifier.fillMaxSize().background(Color(0xFF050B1C).copy(alpha = 0.38f)))
                } else {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)))
                }
            }
        }
        // Right edge by default, left when the user asks for it. Everything that encodes
        // "which side" moves together — dock alignment, slide direction, which corners are
        // rounded, and which edge gets the inset — because a half-mirrored sheet reads as a
        // rendering bug: rounded on the wrong side, or sliding out of the edge it is glued to.
        val menuLeft by com.armsx2.ui.QuickMenuSide.left
        val slideFrom: (Int) -> Int = if (menuLeft) { w -> -w } else { w -> w }
        AnimatedVisibility(
            visible = shown,
            enter = slideInHorizontally(tween(320, easing = EaseOut), slideFrom),
            exit = slideOutHorizontally(tween(220, easing = EaseIn), slideFrom),
            modifier = Modifier.align(if (menuLeft) Alignment.CenterStart else Alignment.CenterEnd),
        ) {
            if (compact) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.96f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
                    shape = if (menuLeft) RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
                        else RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                    color = Nx.Glass, // frosted glass: night blue over the blurred game
                    border = BorderStroke(1.dp, Color(0x298CC0FF)),
                    // Set explicitly: with a translucent colour Surface cannot work out the text
                    // colour, and untinted text (action titles) came out black.
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 22.dp,
                ) {
                    MenuPage(
                        state = state,
                        viewModel = viewModel,
                        compact = true,
                        modifier = Modifier.fillMaxSize(),
                        onOpenFriends = { friendsOpen = true },
                        onResume = closeMenu,
                    )
                }
            } else Unit
        }
        if (!compact) {
            // Redesign: one centred frosted-glass panel over the blurred game — the categories in a
            // column on the left (game identity on top, the categories in capsules), the settings on
            // the right. Opens with a short fade and a slight scale-up.
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(220, easing = EaseOut)) + androidx.compose.animation.scaleIn(tween(260, easing = EaseOut), initialScale = 0.96f),
                exit = fadeOut(tween(170, easing = EaseIn)) + androidx.compose.animation.scaleOut(tween(170, easing = EaseIn), targetScale = 0.97f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                val panelShape = RoundedCornerShape(28.dp)
                Surface(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                        .fillMaxWidth(0.94f)
                        .widthIn(max = 1180.dp)
                        .fillMaxHeight(0.94f),
                    shape = panelShape,
                    color = Nx.Glass,
                    border = BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.04f)))),
                    contentColor = Nx.Text,
                    shadowElevation = 22.dp,
                ) {
                    Row(Modifier.fillMaxSize().padding(10.dp)) {
                        val colShape = RoundedCornerShape(22.dp)
                        Column(
                            Modifier.width(226.dp).fillMaxHeight().clip(colShape)
                                .background(Brush.verticalGradient(listOf(Nx.GlassHi, Color(0xFF0E1C3A).copy(alpha = 0.35f))))
                                .border(1.dp, Nx.Edge, colShape),
                        ) {
                            MenuIdentity(compact = false, hardcore = state.hardcore)
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                MenuRail(state.tab, viewModel::selectTab)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        MenuPage(
                            state = state,
                            viewModel = viewModel,
                            compact = false,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onOpenFriends = { friendsOpen = true },
                            onResume = closeMenu,
                        )
                    }
                }
            }
        }

        // Friends, as its own panel over the menu.
        //
        // Composed here rather than as an AlertDialog on purpose: a Dialog gets its own focused
        // window, and a focused window swallows gamepad keys before our input plumbing ever sees
        // them — the pause menu would stop responding to the pad the moment this opened.
        AnimatedVisibility(
            visible = friendsOpen,
            enter = fadeIn(tween(160, easing = EaseOut)),
            exit = fadeOut(tween(140, easing = EaseIn)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { friendsOpen = false },
            )
        }
        AnimatedVisibility(
            visible = friendsOpen,
            enter = fadeIn(tween(190, easing = EaseOut)),
            exit = fadeOut(tween(150, easing = EaseIn)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(if (compact) 0.94f else 0.6f)
                    .widthIn(max = 620.dp)
                    .fillMaxHeight(0.9f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.armsx2.ui.settings.LocalNavLayer provides FRIENDS_NAV_LAYER,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                str("friends.title"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            // Between the title and Close: whose Discord this is.
                            if (com.armsx2.DiscordPresence.available()) {
                                com.armsx2.ui.friends.SelfChip(
                                    Modifier.weight(1f).padding(horizontal = 12.dp),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            TextButton(
                                onClick = { friendsOpen = false },
                                modifier = Modifier.controllerFocusable(
                                    "menu.friends.close",
                                    onConfirm = { friendsOpen = false },
                                ),
                            ) { Text(str("action.close")) }
                        }
                        // Hosting sits with Friends: there is no room for another tab in this menu.
                        com.armsx2.remoteplay.RemotePlayHostPanel(
                            Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        )
                        if (com.armsx2.DiscordPresence.available()) {
                            com.armsx2.ui.friends.FriendsPanel(Modifier.padding(horizontal = 12.dp))
                        }
                    }
                }
            }
        }

        // Swap disc: the library over the menu (same pattern as Friends: drawn here, not a Dialog,
        // so the pad keeps working).
        AnimatedVisibility(
            visible = discsOpen,
            enter = fadeIn(tween(160, easing = EaseOut)),
            exit = fadeOut(tween(140, easing = EaseIn)),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { SwapDiscPanel.open.value = false })
        }
        AnimatedVisibility(
            visible = discsOpen,
            enter = fadeIn(tween(200, easing = EaseOut)) + androidx.compose.animation.scaleIn(tween(220, easing = EaseOut), initialScale = 0.97f),
            exit = fadeOut(tween(150, easing = EaseIn)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 1180.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0A1530).copy(alpha = 0.94f),
                border = BorderStroke(1.dp, Nx.Edge),
                contentColor = Nx.Text,
                shadowElevation = 24.dp,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.armsx2.ui.settings.LocalNavLayer provides SwapDiscPanel.LAYER,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                NxLabel(str("action.swapDisc"))
                                Text(str("nexus.discs.hint"), fontSize = 12.sp, color = Nx.Text2, modifier = Modifier.padding(start = 4.dp))
                            }
                            TextButton(
                                onClick = { SwapDiscPanel.open.value = false },
                                modifier = Modifier.controllerFocusable("discs.close", onConfirm = { SwapDiscPanel.open.value = false }),
                            ) { Text(str("action.close")) }
                        }
                        SwapDiscList(onClose = { SwapDiscPanel.open.value = false }, onResumeMenu = closeMenu)
                    }
                }
            }
        }
    }
    }
}

@Composable
internal fun MenuPage(
    state: EmulationMenuUiState,
    viewModel: EmulationMenuViewModel,
    compact: Boolean,
    modifier: Modifier,
    onOpenFriends: () -> Unit,
    onResume: () -> Unit,
) {
    val tabScrollStates = remember {
        EmulationMenuTab.entries.associateWith {
            ScrollState(initial = InGameOverlay.menuTabScroll[it.name] ?: 0)
        }
    }
    // Remember each tab's scroll offset when the menu closes so reopening a tab (especially
    // the long Fixes list) returns to where you were instead of snapping back to the top.
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            tabScrollStates.forEach { (tab, ss) -> InGameOverlay.menuTabScroll[tab.name] = ss.value }
        }
    }
    val scrollState = tabScrollStates.getValue(state.tab)
    // Provide the pane's scroll state to the settings widgets so the Fixes pane's
    // right-stick free-scroll (settingsScrollState / ControllerAutoScroll) drives the
    // pane the user is actually looking at. Per-control bring-into-view handles the
    // primary "keep selection on screen" via the nearest scrollable ancestor already.
    androidx.compose.runtime.CompositionLocalProvider(
        com.armsx2.ui.settings.LocalSettingsScrollState provides scrollState,
    ) {
        Column(
            modifier
                .verticalScroll(scrollState)
                .padding(bottom = 18.dp),
        ) {
            MenuHeader(compact, state.hardcore, state.richPresence, state.gameCRC, onOpenFriends, onResume, viewModel, state.saveSlot)
            if (compact) {
                // The editor's "Ajustes deste jogo" label over the tabs.
                Text(str("nexus.ingame.settingsForGame"), Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    fontSize = 13.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Muted)
                CompactMenuTabs(state.tab, viewModel::selectTab)
            }
            // Switching category: the new page rises in and fades up (a short, cheap layer animation;
            // only the shown pane is composed, so the pad's registry never sees two pages at once).
            val enter = remember(state.tab) { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(state.tab) { enter.animateTo(1f, tween(240, easing = EaseOut)) }
            Column(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 12.dp)
                    .graphicsLayer {
                        alpha = 0.25f + 0.75f * enter.value
                        translationY = (1f - enter.value) * 14.dp.toPx()
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.tab) {
                    EmulationMenuTab.Graphics -> GraphicsPane(state, viewModel)
                    // The full Fixes settings tab, live-applying via InGameOverlay's
                    // shared Settings state (same as the rest of the overlay); its
                    // controls are SettingsControllerNav items, so the pause menu's
                    // content-pane nav drives them for free.
                    EmulationMenuTab.Fixes -> {
                        CompatibilitySection(state, viewModel)
                        MenuGroup(str("tab.recompiler")) { RecompilerSection(state, viewModel) }
                        MenuGroup(str("nexus.ingame.advancedFixes")) {
                            com.armsx2.ui.settings.FixesTab(InGameOverlay.settingsState, inGame = true)
                        }
                    }
                    EmulationMenuTab.Performance -> PerformancePane(state, viewModel)
                    EmulationMenuTab.Controls -> {
                        ControlsPane(state, viewModel)
                        InGameUiSection(state, viewModel)
                    }
                    EmulationMenuTab.Options -> OptionsPane(state, viewModel)
                    EmulationMenuTab.Achievements -> AchievementsPane(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun CompactMenuTabs(selected: EmulationMenuTab, onSelect: (EmulationMenuTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EmulationMenuTab.entries.forEach { tab ->
            MenuTab(tab, tab == selected, onSelect)
        }
    }
}

@Composable
private fun MenuRail(
    selected: EmulationMenuTab,
    onSelect: (EmulationMenuTab) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        NxLabel(str("nexus.ingame.settingsTitle"), Modifier.padding(start = 8.dp, bottom = 4.dp, top = 2.dp))
        EmulationMenuTab.entries.forEach { tab ->
            MenuRailTab(tab, tab == selected, onSelect)
        }
    }
}

@Composable
private fun MenuRailTab(tab: EmulationMenuTab, active: Boolean, onSelect: (EmulationMenuTab) -> Unit) {
    val bring = remember { BringIntoViewRequester() }
    val label = str(tab.titleKey)
    LaunchedEffect(active) { if (active) runCatching { bring.bringIntoView() } }
    // Redesign: icon + name on one line; the selected category sits in a soft blue capsule (the
    // reference's pill), which fades in rather than snapping.
    val shape = RoundedCornerShape(50)
    val fill by animateColorAsState(if (active) Nx.Capsule else Color.Transparent, tween(200), label = "rail-fill")
    val edge by animateColorAsState(if (active) Nx.CapsuleEdge else Color.Transparent, tween(200), label = "rail-edge")
    val ink by animateColorAsState(if (active) Nx.Text else Nx.Text2, tween(200), label = "rail-ink")
    Row(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bring)
            .semantics { contentDescription = label }
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .clickable { onSelect(tab) }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(tabIcon(tab)),
            contentDescription = null,
            tint = if (active) Nx.Blue else Nx.Text2,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuTab(tab: EmulationMenuTab, active: Boolean, onSelect: (EmulationMenuTab) -> Unit) {
    // Keep the active tab scrolled into view so controller nav reaches tabs that fall off
    // the strip on short screens. Resolves against the nearest scrollable ancestor.
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) runCatching { bring.bringIntoView() } }
    // The editor's tabs (`.iD-tab`): 44 px pills; the chosen one light glass with a blue edge (owner 19/12, item 4).
    val shape = RoundedCornerShape(50)
    val fill by animateColorAsState(if (active) com.armsx2.ui.nexus.Aj.SegOn else Color.Transparent, tween(200), label = "tab-fill")
    val edge by animateColorAsState(if (active) Color(0x6B8CC0FF) else Color.Transparent, tween(200), label = "tab-edge")
    Row(
        Modifier
            .bringIntoViewRequester(bring)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .semantics { role = androidx.compose.ui.semantics.Role.Tab; selected = active }
            .clickable { onSelect(tab) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(tabIcon(tab)),
            contentDescription = null,
            tint = if (active) com.armsx2.ui.nexus.Aj.Blue else com.armsx2.ui.nexus.Aj.Muted,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = str(tab.titleKey),
            color = if (active) com.armsx2.ui.nexus.Aj.Text else com.armsx2.ui.nexus.Aj.Muted,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

// Rail tab icons. No monochrome Unicode exists for gamepad/wrench/trophy/display, so those
// use color emoji (Android's own emoji font draws them); Session keeps its clean text
// glyph. Performance uses the high-voltage emoji so it reads as a yellow lightning bolt.
// Options carries the settings gear; the full-settings shortcut below the rail divider uses
// a distinct "open" glyph so there aren't two gears.
/** Nexus2: one stroke icon per tab (the emoji glyphs differed by device font). */
private fun tabIcon(tab: EmulationMenuTab): Int = when (tab) {
    EmulationMenuTab.Graphics -> com.armsx2.R.drawable.ic_aj_gfx
    EmulationMenuTab.Fixes -> com.armsx2.R.drawable.ic_aj_wrench
    EmulationMenuTab.Performance -> com.armsx2.R.drawable.ic_aj_perf
    EmulationMenuTab.Controls -> com.armsx2.R.drawable.ic_aj_pad
    EmulationMenuTab.Options -> com.armsx2.R.drawable.ic_aj_gear
    EmulationMenuTab.Achievements -> com.armsx2.R.drawable.ic_aj_trophy
}

@Suppress("unused")
private fun tabGlyph(tab: EmulationMenuTab): String = when (tab) {
    EmulationMenuTab.Graphics -> "🖥️"
    EmulationMenuTab.Fixes -> "🔧"
    EmulationMenuTab.Performance -> "⚡"
    EmulationMenuTab.Controls -> "🎮"
    EmulationMenuTab.Options -> "⚙"
    EmulationMenuTab.Achievements -> "🏆"
}

/**
 * Who is playing (the editor's `.iD-top`): the cover with its PS2 disc sliding out from behind it, the title, the genre in
 * the game's colour (the only place the menu wears it) and whose settings run. The disc spins as the menu opens and, after
 * three seconds, slows to a stop: the system has paused. Visual only.
 */
@Composable
private fun MenuIdentity(compact: Boolean, hardcore: Boolean, trailing: @Composable () -> Unit = {}) {
    val game = MainActivityRuntime.currentGame.value
    val custom = remember(game?.settingsKey, InGameOverlay.settingsState.value) {
        game?.settingsKey?.let { com.armsx2.config.ConfigStore.loadOverrides(it)?.length() ?: 0 }?.let { it > 0 } == true
    }
    val coverW = 50.dp
    val coverH = 70.dp
    val disc = coverH - 4.dp
    val angle = com.armsx2.ui.nexus.rememberSpinDownAngle(game?.serial ?: game?.title)
    val genreColor = com.armsx2.ui.nexus.rememberGameAccent(game) ?: com.armsx2.ui.nexus.Aj.Blue
    Row(
        Modifier.fillMaxWidth().padding(start = if (compact) 0.dp else 14.dp, end = if (compact) 0.dp else 10.dp, top = if (compact) 0.dp else 14.dp, bottom = if (compact) 0.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (game != null) {
            // The cover a little in front of the disc, which shows most of its face (about 70%).
            Box(Modifier.width(coverW + disc * 0.70f).height(coverH)) {
                com.armsx2.ui.nexus.NexusDisc(
                    game, disc, angle,
                    Modifier.align(Alignment.CenterEnd),
                )
                GameCoverArt(
                    game,
                    Modifier.align(Alignment.CenterStart).width(coverW).height(coverH)
                        .shadow(10.dp, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp)),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                game?.title ?: "PlayStation 2",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = com.armsx2.ui.nexus.Aj.Text,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The genre whose colour this is (only when the index knows it).
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val genre = remember(game?.serial) { com.armsx2.ui.nexus.GameGenre.of(ctx, game?.serial) }
                if (genre != null) com.armsx2.ui.nexus.AjChip(str(genre.labelKey), genreColor)
                Text(
                    str(if (custom) "nexus.ingame.profileCustom" else "nexus.ingame.profileGlobal"),
                    fontSize = 12.sp, color = com.armsx2.ui.nexus.Aj.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (hardcore) HardcoreBadge()
            }
            if (compact) NexusStatusLine(Modifier.padding(top = 6.dp))
        }
        trailing()
    }
}

/** Friends (and remote play hosting), a 48 px button (`.iD-fr`). */
@Composable
private fun FriendsButton(onOpenFriends: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val label = str("friends.title")
    Box(
        Modifier.size(48.dp)
            .controllerFocusable("menu.friends", shape, onConfirm = onOpenFriends)
            .clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color(0x2E8CC0FF), shape)
            .semantics { contentDescription = label }
            .clickable(onClick = onOpenFriends),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_friends),
            contentDescription = null, tint = com.armsx2.ui.nexus.Aj.Soft, modifier = Modifier.size(20.dp),
        )
        com.armsx2.ui.friends.FriendsCountBadge(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp))
    }
}

/**
 * The top of the menu, as the approved editor draws it (owner 19/12, in-game items 1 to 4): Continuar large and first;
 * Salvar and Carregar estado right under it, with the quick slot's date; fast-forward, swap disc and restart as named
 * icons in one grid; Fechar jogo on its own line in red. Restart and close ask first ([MenuConfirm]).
 */
@Composable
private fun MenuHeader(
    compact: Boolean,
    hardcore: Boolean,
    richPresence: String,
    gameCRC: String,
    onOpenFriends: () -> Unit,
    onResume: () -> Unit,
    viewModel: EmulationMenuViewModel,
    saveSlot: Int = 0,
) {
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp)) {
        // Compact: the game's identity heads the sheet. Wide: it heads the category column instead.
        if (compact) {
            MenuIdentity(compact = true, hardcore = hardcore) {
                Spacer(Modifier.width(10.dp))
                FriendsButton(onOpenFriends)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexusStatusLine(Modifier.weight(1f))
                FriendsButton(onOpenFriends)
            }
        }
        val resumeShape = RoundedCornerShape(16.dp)
        Row(
            Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 54.dp)
                .controllerFocusable("menu.resume", resumeShape, onConfirm = onResume)
                .clip(resumeShape).background(com.armsx2.ui.nexus.Aj.Blue)
                .clickable(onClick = onResume),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_play),
                contentDescription = null,
                tint = com.armsx2.ui.nexus.Aj.Ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(str("action.resume"), color = com.armsx2.ui.nexus.Aj.Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1)
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Save / Load open the slot picker (thumbnails, autosave and its switches), as before.
            HeaderButton(str("nexus.ingame.saveState"), com.armsx2.R.drawable.ic_aj_save, "menu.state.save", Modifier.weight(1f)) {
                com.armsx2.ui.WindowImpl.openInGameScreen(com.armsx2.ui.InGameScreen.SaveState)
            }
            HeaderButton(str("nexus.ingame.loadState"), com.armsx2.R.drawable.ic_aj_load, "menu.state.load", Modifier.weight(1f)) {
                com.armsx2.ui.WindowImpl.openInGameScreen(com.armsx2.ui.InGameScreen.LoadState)
            }
        }
        val stamps = rememberSlotStamps(saveSlot)
        Text(
            slotLine(saveSlot, stamps[saveSlot]),
            Modifier.fillMaxWidth().padding(top = 6.dp),
            fontSize = 12.sp, color = com.armsx2.ui.nexus.Aj.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        QuickActions(viewModel)
        val closeShape = RoundedCornerShape(14.dp)
        val askClose = { MenuConfirm.ask.value = MenuConfirm.CLOSE }
        Row(
            Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp)
                .controllerFocusable("menu.close", closeShape, onConfirm = askClose)
                .clip(closeShape).border(1.dp, com.armsx2.ui.nexus.Aj.Danger.copy(alpha = 0.5f), closeShape)
                .clickable(onClick = askClose),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_power),
                contentDescription = null,
                tint = com.armsx2.ui.nexus.Aj.DangerText,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(str("nexus.ingame.closeGame"), color = com.armsx2.ui.nexus.Aj.DangerText, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        }
    }
}

/** A 48 px button of the header (`.iD-b`): blue icon and 15 px text on light glass. */
@Composable
private fun HeaderButton(title: String, icon: Int, id: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.heightIn(min = 48.dp)
            .controllerFocusable(id, shape, onConfirm = onClick)
            .clip(shape).background(Color(0x612E4070)).border(1.dp, Color(0x298CC0FF), shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(icon), null, tint = com.armsx2.ui.nexus.Aj.Blue, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Text, maxLines = 1)
    }
}

/** When each save-state slot was last written, read once per open (and when the slot changes). The running VM knows the
 *  exact path of each slot (getGamePathSlot), which is authoritative where a filename match is a guess. */
@Composable
private fun rememberSlotStamps(saveSlot: Int): Map<Int, Long> {
    val stamps by androidx.compose.runtime.produceState(initialValue = emptyMap<Int, Long>(), saveSlot) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                (0..9).mapNotNull { slot ->
                    val path = kr.co.iefriends.pcsx2.NativeApp.getGamePathSlot(slot)
                    if (path.isNullOrBlank()) return@mapNotNull null
                    val f = java.io.File(path)
                    if (f.isFile && f.lastModified() > 0L) slot to f.lastModified() else null
                }.toMap()
            }.getOrDefault(emptyMap())
        }
    }
    return stamps
}

/** "Slot 1 · salvo hoje às 23:10", or "Slot 1 · vazio". */
@Composable
private fun slotLine(slot: Int, stamp: Long?): String {
    val n = (slot + 1).toString()
    if (stamp == null) return str("nexus.ingame.slotEmpty").replace("{n}", n)
    val today = android.text.format.DateUtils.isToday(stamp)
    val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(stamp))
    val whenText = if (today) str("nexus.ingame.todayAt").replace("{time}", time)
        else java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(stamp))
    return str("nexus.ingame.slotSaved").replace("{n}", n).replace("{when}", whenText)
}

/** Restart and close ask before they act (owner 19/12, in-game item 1). */
internal object MenuConfirm {
    const val CLOSE = "close"
    const val RESTART = "restart"
    val ask = mutableStateOf<String?>(null)
}

@Composable
private fun HeaderChip(text: String, highlight: Boolean) {
    com.armsx2.ui.nexus.AjChip(text, if (highlight) com.armsx2.ui.nexus.Aj.Blue else null)
}

/**
 * Nexus2: what the old "Geral" tab held (fast-forward, swap disc, restart, and the arcade buttons when an arcade game
 * runs), as the editor's grid of named icons (`.iD-qa`: three per line, 62 px). Same calls; restart asks first.
 */
@Composable
private fun QuickActions(viewModel: EmulationMenuViewModel) {
    val ff = MainActivityRuntime.fastForwardToggleActive
    val actions = listOf(
        MenuAction(str("action.fastForward"), "", "⏩", if (ff) Success else null) {
            MainActivityRuntime.instance?.toggleFastForward(); viewModel.resume()
        },
        // Nexus2: the library in a panel, not the system file picker (which stays one tap away in it).
        MenuAction(str("action.swapDisc"), "", "⏏", null) { SwapDiscPanel.open.value = true },
        MenuAction(str("memcard.restart"), "", "↻", null) { MenuConfirm.ask.value = MenuConfirm.RESTART },
    ) + arcadeActions(viewModel)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(3).forEachIndexed { row, items ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { col, item ->
                    val index = row * 3 + col
                    val id = "pause.action.$index"
                    val on = item.accent != null
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.weight(1f).heightIn(min = 62.dp)
                            .controllerFocusable(id, shape, onConfirm = item.action)
                            .clip(shape)
                            .background(if (on) com.armsx2.ui.nexus.Aj.SegOn else Color.White.copy(alpha = 0.04f))
                            .border(1.dp, if (on) Color(0x738CC0FF) else com.armsx2.ui.nexus.Aj.Line, shape)
                            .semantics { if (on) stateDescription = "on" }
                            .clickable(onClick = item.action)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ActionGlyph(item.glyph, com.armsx2.ui.nexus.Aj.Blue, 20.dp)
                        Spacer(Modifier.height(5.dp))
                        Text(item.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Soft, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - items.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One icon family for the actions: the app's stroke icons where one fits, the glyph otherwise. */
@Composable
private fun ActionGlyph(glyph: String, tint: Color, size: androidx.compose.ui.unit.Dp = 15.dp) {
    val icon = when (glyph) {
        "⏩" -> com.armsx2.R.drawable.ic_aj_ff
        "↻" -> com.armsx2.R.drawable.ic_aj_refresh
        "⏏" -> com.armsx2.R.drawable.ic_aj_disc
        "▤" -> com.armsx2.R.drawable.ic_aj_card
        "✦" -> com.armsx2.R.drawable.ic_aj_patch
        "⚙" -> com.armsx2.R.drawable.ic_aj_gear
        "⚑" -> com.armsx2.R.drawable.ic_aj_bug
        "⧉" -> com.armsx2.R.drawable.ic_aj_gfx
        "♪" -> com.armsx2.R.drawable.ic_aj_audio
        "↥" -> com.armsx2.R.drawable.ic_aj_save
        "↧" -> com.armsx2.R.drawable.ic_aj_load
        else -> null
    }
    if (icon != null) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
    } else {
        Text(glyph, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Nexus2: the top of Desempenho — what the game is doing right now, in three numbers. All read
 * when the menu opens; nothing refreshes while it stays open.
 */
@Composable
private fun PerformanceOverview(settings: com.armsx2.config.Settings) {
    val colors = MaterialTheme.colorScheme
    val fps = InGameOverlay.fpsAtOpen.floatValue
    val na = str("nexus.ingame.notAvailable")
    val items = listOf(
        str("nexus.ingame.ov.fps") to (if (fps > 0.5f) "${fps.roundToInt()}" else na),
        str("nexus.ingame.ov.speed") to (if (settings.frameLimit.frameLimitEnable) "${settings.frameLimit.nominalSpeedPercent}%" else str("setup.toggle.off")),
        str("nexus.ingame.ov.res") to (com.armsx2.ui.settings.UPSCALE_OPTIONS.firstOrNull { it.value == settings.output.upscaleFloat }?.shownLabel()
            ?: "${(settings.output.upscaleFloat * 100f).roundToInt()}%"),
    )
    // The editor's tiles (`.iD-tile`): the value large and light, its name under it in plain case.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, value) ->
            val tile = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).clip(tile)
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, com.armsx2.ui.nexus.Aj.Line, tile)
                    .padding(12.dp),
            ) {
                Text(value, fontSize = 22.sp, fontWeight = FontWeight.Light, color = com.armsx2.ui.nexus.Aj.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
                Text(label, fontSize = 12.sp, color = com.armsx2.ui.nexus.Aj.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/**
 * Nexus2: a group of settings that opens and closes — the technical ones live in these so the
 * page shows the common choices first. Same rows inside, same calls; only the wrapper is new.
 */
@Composable
private fun MenuGroup(title: String, initiallyExpanded: Boolean = false, content: @Composable () -> Unit) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val toggle = {
        expanded = !expanded
        com.armsx2.MenuSfx.play(if (expanded) com.armsx2.MenuSfx.Event.TOGGLE_ON else com.armsx2.MenuSfx.Event.TOGGLE_OFF)
    }
    // The editor's closed group (`.iD-card` with a row that opens it): the rows open inside the same card.
    val shape = RoundedCornerShape(18.dp)
    val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 90f else 0f, tween(200), label = "group-chevron")
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).border(1.dp, com.armsx2.ui.nexus.Aj.Line, shape),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .controllerFocusable("group.$title", shape, onConfirm = toggle)
                .clickable(onClick = toggle)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Text, modifier = Modifier.weight(1f))
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_chev),
                contentDescription = null,
                tint = com.armsx2.ui.nexus.Aj.Muted,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandVertically(tween(220, easing = EaseOut)) + fadeIn(tween(200)),
            exit = androidx.compose.animation.shrinkVertically(tween(180, easing = EaseIn)) + fadeOut(tween(140)),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(com.armsx2.ui.nexus.LocalAjInCard provides true) {
                Column(Modifier.fillMaxWidth()) { content() }
            }
        }
    }
}

/** Nexus2: pause-button and quick-menu placement (was in Geral; it is a controls matter). */
@Composable
private fun InGameUiSection(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = state.settings
    // On-screen display — a single universal on/off (old-UI style); the per-stat
    // toggles live in All Settings. Plus a frame-limit switch so fast-forward is one
    // tap away.
    SectionCard(str("tab.overlay")) {
        // #357: the pause button replaced the settings cog, so it's front-and-centre here. This is
        // "tap to reveal", NOT show/hide: on = the glyph stays hidden until you tap its top-right
        // corner, which surfaces it. Either way that corner always opens this menu, so unlike the
        // old on/off toggle there's no setting here that can lock you out of it.
        MenuSwitchRow(str("pad.pauseTapToReveal.label"), TouchControls.pauseTapToReveal.value) {
            TouchControls.setPauseTapToReveal(it)
        }
        Spacer(Modifier.height(6.dp))
        // OSD mode selector — one control (Full / Minimal / Custom / Off) in place of the old
        // master + simple toggles, cycled here and by the "Cycle Perf Stats (OSD)" hotkey. Custom
        // = the detailed per-stat selection from All Settings > On-Screen.
        val osdModes = com.armsx2.ui.InGameOverlay.OsdMode.entries
        val osdModeIndex = osdModes.indexOf(com.armsx2.ui.InGameOverlay.osdMode.value).coerceAtLeast(0)
        MenuCycleRow(
            title = str("overlay.master.label"),
            valueLabel = com.armsx2.ui.InGameOverlay.osdModeLabel(osdModes[osdModeIndex]),
        ) { step ->
            val size = osdModes.size
            val next = ((osdModeIndex + step) % size + size) % size
            com.armsx2.ui.InGameOverlay.setOsdMode(osdModes[next])
        }
        Spacer(Modifier.height(6.dp))
        // The second-screen panel, one tap away. Docked to a monitor over USB-C it goes to the
        // monitor, and turning it off meant unplugging or digging into App settings (SoraNo).
        MenuSwitchRow(str("secondScreen.label"), com.armsx2.SecondScreen.enabled.value) { on ->
            com.armsx2.SecondScreen.set(context.applicationContext, on)
        }
        MenuSwitchRow(str("perf.frameLimit.label"), state.settings.frameLimit.frameLimitEnable, field = "frameLimitEnable") { value ->
            viewModel.updateSettings { it.copy(frameLimit = it.frameLimit.copy(frameLimitEnable = value)) }
        }
        Spacer(Modifier.height(6.dp))
        // Fast-forward SPEED — how fast the FF hotkey/button runs: 2..10x, or Unlimited (the
        // default, uncapped) at the top. Global pref; re-applied live if FF is currently engaged.
        var ffSpeed by remember { mutableStateOf(MainActivityRuntime.fastForwardSpeed()) }
        val ffUnlimitedLabel = str("common.unlimited") // hoisted: str() is @Composable, can't run in the formatter lambda
        com.armsx2.ui.settings.IntSliderRow(
            label = str("perf.ffSpeed.label"),
            value = ffSpeed,
            min = 2,
            max = MainActivityRuntime.FF_SPEED_UNLIMITED,
            valueFormatter = { if (it >= MainActivityRuntime.FF_SPEED_UNLIMITED) ffUnlimitedLabel else "${it}×" },
            onChange = { v ->
                ffSpeed = v
                MainActivityRuntime.setFastForwardSpeed(v)
                if (MainActivityRuntime.fastForwardToggleActive)
                    runCatching { kr.co.iefriends.pcsx2.NativeApp.speedhackLimitermode(MainActivityRuntime.ffLimiterMode()) }
            },
        )
        Spacer(Modifier.height(6.dp))
        // OSD colour, cycled in place. Shares the palette with the All Settings picker rather
        // than carrying its own copy. Safe to add here: this card's rows are plain switches with
        // their own callbacks, and every control on this pane — grid rows included — now
        // registers its own id with the nav registry, so inserting a row cannot shift what any
        // other row does.
        val osdColorIndex = com.armsx2.ui.settings.OSD_COLORS
            .indexOf(state.settings.osd.osdColor).coerceAtLeast(0)
        MenuCycleRow(
            title = str("overlay.osdColor.label"),
            valueLabel = str(com.armsx2.ui.settings.OSD_COLOR_LABEL_KEYS[osdColorIndex]),
            field = "osdColor",
        ) { step ->
            val size = com.armsx2.ui.settings.OSD_COLORS.size
            val next = ((osdColorIndex + step) % size + size) % size
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdColor = com.armsx2.ui.settings.OSD_COLORS[next])) }
        }
        // Where the stats block sits, cycled in place. In the quick menu and not only in All
        // Settings because the moment you want to move the OSD is the moment it is covering
        // something you are trying to read — which is mid-game, not in a settings screen.
        val osdPosIndex = com.armsx2.ui.settings.OSD_POSITIONS
            .indexOf(state.settings.osd.osdPosition).coerceAtLeast(0)
        MenuCycleRow(
            title = str("overlay.osdPosition.label"),
            valueLabel = str(com.armsx2.ui.settings.OSD_POSITION_LABEL_KEYS[osdPosIndex]),
            field = "osdPosition",
        ) { step ->
            val size = com.armsx2.ui.settings.OSD_POSITIONS.size
            val next = ((osdPosIndex + step) % size + size) % size
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdPosition = com.armsx2.ui.settings.OSD_POSITIONS[next])) }
        }
        // Which edge this very panel docks to. Cycling it while the panel is open moves the
        // panel under your thumb, which is the only way to judge the choice.
        val menuSide by com.armsx2.ui.QuickMenuSide.left
        MenuCycleRow(
            title = str("overlay.quickMenuSide.label"),
            valueLabel = str(if (menuSide) "overlay.quickMenuSide.left" else "overlay.quickMenuSide.right"),
        ) { _ -> com.armsx2.ui.QuickMenuSide.set(!menuSide) }
    }
}

/** Nexus2: save / load state slots (was in Geral; lives in Sistema now). */
@Composable
private fun SaveStateSection(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = state.settings
    SectionCard(str("nexus.ingame.quickSlot")) {
        // When each slot was last written. Ten chips numbered 1..10 say nothing about which
        // hold anything or how old they are, so picking a slot to overwrite after a long
        // session was guesswork -- the Save Manager has had the dates all along, but the quick
        // picker is where the choice actually gets made. Read off disk once per menu open;
        // the read is blocking, hence produceState rather than a composition-time call.
        // ★ getGamePathSlot, NOT SaveCatalog.
        //
        // SaveCatalog exists for the LIBRARY, where nothing is booted and the only way to
        // find states is to match `<serial> (CRC).NN.p2s` on disk. In here a VM is running, so
        // the native side already knows the exact path for each slot — and it is authoritative
        // where the filename match is a guess that silently returns nothing when the serial is
        // absent or formatted differently, which is what made this show "Empty" for every slot.
        val slotStamps = rememberSlotStamps(state.saveSlot)
        Spacer(Modifier.height(10.dp))
        Text(
            "${str("memcard.slot1").substringBefore(' ')} ${state.saveSlot + 1}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            slotStamps[state.saveSlot]?.let {
                java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(it))
            } ?: str("savestate.slot.empty"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .bleedHorizontal(14.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(10) { slot ->
                OptionChip(
                    // A dot marks a slot that holds something, so the row shows what is used
                    // without having to select each one to find out.
                    label = if (slotStamps.containsKey(slot)) "${slot + 1} •" else "${slot + 1}",
                    selected = slot == state.saveSlot,
                    controllerId = "pause.saveslot.$slot",
                    onClick = { viewModel.setSaveSlot(slot) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Nexus2: compatibility fixes, at the top of Emulação (the rest of the fixes are collapsed). */
@Composable
private fun CompatibilitySection(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val settings = state.settings
    SectionCard(str("nexus.ingame.compat")) {
    MenuSwitchRow(str("perf.fix.gamedbFixes"), settings.emuCore.enableGameFixes, field = "enableGameFixes") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = it)) }
    }
    MenuSwitchRow(str("perf.fix.skipMpeg"), settings.emuCore.gamefixSkipMpeg, field = "gamefixSkipMpeg") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixSkipMpeg = it)) }
    }
    MenuSwitchRow(str("perf.fix.fmvSoftware"), settings.emuCore.gamefixSoftwareRendererFmv, field = "gamefixSoftwareRendererFmv") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixSoftwareRendererFmv = it)) }
    }
    MenuSwitchRow(str("perf.fix.eeTiming"), settings.emuCore.gamefixEETiming, field = "gamefixEETiming") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixEETiming = it)) }
    }
    MenuSwitchRow(str("perf.fix.instantDma"), settings.emuCore.gamefixInstantDma, field = "gamefixInstantDma") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixInstantDma = it)) }
    }
    MenuSwitchRow(str("perf.fix.blitFps"), settings.emuCore.gamefixBlitInternalFps, field = "gamefixBlitInternalFps") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixBlitInternalFps = it)) }
    }
    MenuSwitchRow(str("perf.fix.vuAddSub"), settings.emuCore.gamefixVuAddSub, field = "gamefixVuAddSub") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixVuAddSub = it)) }
    }
    MenuSwitchRow(str("perf.fix.vuSync"), settings.emuCore.gamefixVuSync, field = "gamefixVuSync") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableGameFixes = true, gamefixVuSync = it)) }
    }    }
}

/** Nexus2: serial / CRC / format, GS dump and problem report. */
@Composable
private fun NexusGameInfoSection(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val game = MainActivityRuntime.currentGame.value
    SectionCard(str("nexus.ingame.gameInfo")) {
        // Same fallback the header used: an ISO boot can report CRC 0, so identify the image.
        val crcResolved by androidx.compose.runtime.produceState(state.gameCRC, state.gameCRC, game?.uri) {
            value = state.gameCRC.ifBlank { game?.uri?.let { com.armsx2.DiscIdentity.resolve(it, game.serial) }.orEmpty() }
        }
        val crc = crcResolved.ifBlank { "—" }
        listOf(
            str("nexus.ingame.serial") to (game?.serial?.takeIf { it.isNotBlank() } ?: "—"),
            "CRC" to crc,
            str("nexus.game.format") to (game?.extension?.ifBlank { null } ?: "—"),
        ).forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun GraphicsPane(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val settings = state.settings
    HorizontalOptions(
        title = str("tab.renderer"),
        options = listOf(
            "auto" to str("backend.renderer.auto"),
            "vulkan" to "Vulkan",
            "opengl" to "OpenGL",
            "software" to str("backend.renderer.software"),
        ),
        selected = settings.output.renderer,
        onSelect = viewModel::setRenderer,
        field = "renderer",
        restart = true,
    )
    // GPU driver manager (download/import/select) — Vulkan only — plus Apply &
    // Restart, since renderer + driver changes only take effect on renderer init.
    // For OpenGL the "custom driver" is ANGLE (GLES-on-Vulkan), same picker shape.
    if (settings.output.renderer == "vulkan") {
        com.armsx2.ui.common.DriverManagerSection()
    } else if (settings.output.renderer == "opengl") {
        com.armsx2.ui.common.AngleDriverSection(settings.display.useAngleOpenGL) { on ->
            viewModel.updateSettings { it.copy(display = it.display.copy(useAngleOpenGL = on)) }
        }
    }
    // GS Multi-threading (GV7 front/back split). Restart-required like the renderer /
    // driver above, so it lives in the same group — hit Apply & Restart below to apply.
    // Off (0) = single-threaded; on (any other value, written as 1) = GS rendering on a
    // second thread.
    MenuSwitchRow(
        str("renderer.gsBackThread.label"),
        settings.display.gsBackThreadMode != 0,
        description = str("renderer.gsBackThread.description"),
        field = "gsBackThreadMode",
        restart = true,
    ) { on ->
        viewModel.updateSettings { it.copy(display = it.display.copy(gsBackThreadMode = if (on) 1 else 0)) }
    }
    // Coalesce Render Passes is deliberately NOT here. It only helps Dirge of Cerberus, and the
    // game database already turns it on for Dirge, so it lives in All Settings > Renderer >
    // advanced and nowhere a player tuning performance would reach for it.
    CompactAction(str("backend.applyRestart"), "↻", Modifier.fillMaxWidth(), MainActivityRuntime::restart)
    HorizontalOptions(
        title = str("renderer.upscale.label"),
        // Share the full settings-tab list so the sub-native 0.25/0.5/0.75/Native
        // options aren't dropped in the in-game quick menu.
        options = com.armsx2.ui.settings.UPSCALE_OPTIONS.map { it.value to it.shownLabel() },
        selected = settings.output.upscaleFloat,
        onSelect = viewModel::setUpscale,
        field = "upscaleFloat",
    )
    // Custom internal resolution, same control as the settings tab — the quick menu only offered
    // the preset steps, so a value between them (or set per-game) could be neither seen nor
    // changed from in-game. Percentage of native: 107% is roughly true 480p height.
    com.armsx2.ui.settings.IntSliderRow(
        label = str("renderer.upscale.customScale"),
        value = (settings.output.upscaleFloat * 100f).roundToInt().coerceIn(25, 800),
        min = 25,
        max = 800,
        description = str("renderer.upscale.customScale.description"),
        valueFormatter = { "$it%" },
        onReset = { viewModel.setUpscale(1.0f) },
        onChange = { pct -> viewModel.setUpscale(pct / 100f) },
        field = "upscaleFloat",
    )
    // Texture Upscaling, under the resolution it is paired with: RAISR's 4x only pays off at a high
    // one, and finding that out means switching both while the game runs. Same choices and values as
    // the Renderer tab's row (the core's GSTextureUpscaleMode: 0 Off, 1 2x, 2 4x). Hardware renderers
    // only, so the software one does not offer it.
    if (settings.output.renderer != "software") {
        HorizontalOptions(
            title = str("renderer.textureUpscale.label"),
            options = listOf(
                0 to str("common.off"),
                1 to str("renderer.textureUpscale.raisr2x"),
                2 to str("renderer.textureUpscale.raisr4x"),
            ),
            selected = settings.graphics.textureUpscale.coerceIn(0, 2),
            onSelect = { v -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(textureUpscale = v)) } },
            field = "textureUpscale",
        )
    }
    // FSR sits with the resolution controls rather than the effects, because that is what it
    // is: the two rows above choose how big the frame is RENDERED, and this chooses how it
    // gets to the screen. In full settings it lives under Display Effects next to CAS, which
    // is the wrong shelf for finding it while you are looking at the framerate.
    // "auto" is the DEFAULT and resolves to Vulkan on Android, so gating on the literal string
    // "vulkan" hid this row from almost everyone — which is exactly what happened. Only OpenGL
    // and software genuinely cannot run it.
    if (settings.output.renderer != "opengl" && settings.output.renderer != "software") {
        // A picker, matching the Renderer tab. This was a switch while FSR1 was the only
        // upscaler; with SGSR beside it there are three mutually exclusive choices, and this
        // screen is the SECOND place that has to learn about a new one -- the settings tab has
        // its own copy of the same control, and updating only that one leaves the in-game menu
        // silently unable to reach the new option.
        val sgsrOn = settings.graphics.upscaler == com.armsx2.config.Settings.UPSCALER_SGSR ||
            settings.graphics.upscaler == com.armsx2.config.Settings.UPSCALER_SGSR_EDGE
        val fsr1On = settings.graphics.upscaler == com.armsx2.config.Settings.UPSCALER_FSR1 || sgsrOn
        HorizontalOptions(
            title = str("renderer.upscaler.label"),
            options = listOf(
                com.armsx2.config.Settings.UPSCALER_OFF to str("common.off"),
                com.armsx2.config.Settings.UPSCALER_FSR1 to "FSR 1",
                com.armsx2.config.Settings.UPSCALER_SGSR to "SGSR",
                com.armsx2.config.Settings.UPSCALER_SGSR_EDGE to "SGSR Edge",
            ),
            selected = if (fsr1On) settings.graphics.upscaler else com.armsx2.config.Settings.UPSCALER_OFF,
            onSelect = { v -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(upscaler = v)) } },
            field = "upscaler",
        )
        if (fsr1On) {
            // Separate settings, separate ranges — see the note in RendererTab.
            if (sgsrOn) {
                com.armsx2.ui.settings.IntSliderRow(
                    label = str("renderer.sgsr.sharpness.label"),
                    value = settings.graphics.sgsrSharpness.coerceIn(0, 200),
                    min = 0,
                    max = 200,
                    valueFormatter = { "$it%" },
                    onChange = { pct -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(sgsrSharpness = pct)) } },
                    field = "sgsrSharpness",
                )
            } else {
                com.armsx2.ui.settings.IntSliderRow(
                    label = str("renderer.fsr1.sharpness.label"),
                    value = settings.graphics.fsrSharpness.coerceIn(0, 100),
                    min = 0,
                    max = 100,
                    valueFormatter = { "$it%" },
                    onChange = { pct -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(fsrSharpness = pct)) } },
                    field = "fsrSharpness",
                )
            }
        }
    }
    // Texture packs, straight after the resolution they are usually paired with. They used to be
    // split between the bottom of this page (the switches) and the Options page (the manager),
    // which for one of the most-used features on the device was two places too deep.
    HorizontalOptions(
        title = str("renderer.displayMode.label"),
        options = listOf(
            0 to str("setup.aspect.stretch"),
            1 to str("setup.aspect.auto"),
            2 to "4:3",
            3 to "16:9",
            4 to "10:7",
            5 to "21:9",
            6 to "20:9",
            7 to "19.5:9",
            8 to "Custom",
        ),
        selected = settings.output.aspectRatio,
        onSelect = viewModel::setAspectRatio,
        field = "aspectRatio",
    )
    HorizontalOptions(
        title = str("renderer.displayFilter.label"),
        options = listOf("Nearest", "Smooth", "Sharp").mapIndexed { index, label -> index to label },
        selected = settings.graphics.displayBilinear,
        onSelect = { value -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(displayBilinear = value)) } },
        field = "displayBilinear",
    )
    MenuGroup(str("nexus.ingame.gfxTextures")) {
    CompactAction(str("renderer.section.texturePacks"), "▣", Modifier.fillMaxWidth(), viewModel::openTextures)
    MenuSwitchRow(str("renderer.loadTexturePacks.label"), settings.graphics.loadTextureReplacements, field = "loadTextureReplacements") {
        viewModel.updateSettings { current -> current.copy(graphics = current.graphics.copy(loadTextureReplacements = it)) }
    }
    MenuSwitchRow(str("renderer.asyncTextureLoading.label"), settings.graphics.loadTextureReplacementsAsync, field = "loadTextureReplacementsAsync") {
        viewModel.updateSettings { current -> current.copy(graphics = current.graphics.copy(loadTextureReplacementsAsync = it)) }
    }
    MenuSwitchRow(str("renderer.precacheTexturePacks.label"), settings.graphics.precacheTextureReplacements, field = "precacheTextureReplacements") {
        viewModel.updateSettings { current -> current.copy(graphics = current.graphics.copy(precacheTextureReplacements = it)) }
    }
    }
    MenuGroup(str("nexus.ingame.gfxScreen")) {
    // Screen orientation from in-game: whether a game plays better in portrait or landscape is
    // found out by trying it, and that meant leaving for All Settings each time. Same values as
    // the Renderer tab's row, and applied straight away the same way.
    HorizontalOptions(
        title = str("renderer.orientation.label"),
        options = listOf(
            0 to str("renderer.orientation.device"),
            1 to str("renderer.orientation.landscape"),
            2 to str("renderer.orientation.portrait"),
            3 to str("renderer.orientation.autoRotate"),
        ),
        selected = settings.output.orientation.coerceIn(0, 3),
        onSelect = { value ->
            viewModel.updateSettings { it.copy(output = it.output.copy(orientation = value)) }
            MainActivityRuntime.instance?.applyEmulationOrientation()
        },
        field = "orientation",
    )
    // Overlay artwork, switchable from in-game — trying bezels means seeing them ON the game, and
    // having to leave for All Settings each time made that unusable. Import still lives in the
    // settings tab (it opens a file picker); this is the picker for what is already imported.
    run {
        val overlayCtx = androidx.compose.ui.platform.LocalContext.current
        val entries = remember { com.armsx2.OverlayRepo.list(overlayCtx) }
        // Shown even with nothing imported. Hiding it when the list was empty is why this looked
        // absent from the in-game menu entirely — with no overlays there was no row to find, and
        // no hint that the feature existed or where to add one.
        HorizontalOptions(
            title = str("renderer.overlayArt.label"),
            options = listOf("" to str("renderer.overlayArt.none")) +
                entries.map { it.imagePath to it.name },
            selected = com.armsx2.OverlayRepo.activePath.value,
            onSelect = { com.armsx2.OverlayRepo.setActive(it) },
        )
        if (entries.isEmpty()) {
            Text(
                str("renderer.overlayArt.emptyHint"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
    HorizontalOptions(
        title = str("renderer.deinterlacing.label"),
        options = listOf("Auto", "Off", "Weave TFF", "Weave BFF", "Bob TFF", "Bob BFF", "Blend TFF", "Blend BFF", "Adapt TFF", "Adapt BFF")
            .mapIndexed { index, label -> index to label },
        selected = settings.output.deinterlaceMode,
        onSelect = { value -> viewModel.updateSettings { it.copy(output = it.output.copy(deinterlaceMode = value)) } },
        field = "deinterlaceMode",
    )
    HorizontalOptions(
        title = str("renderer.tvShader.label"),
        options = listOf("Off", "Scanline", "Diagonal", "Tri", "Wave", "Lottes", "4xRGSS", "NxAGSS")
            .mapIndexed { index, label -> index to label },
        selected = settings.graphics.tvShader,
        onSelect = { value -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(tvShader = value)) } },
        field = "tvShader",
    )
    HorizontalOptions(
        title = str("fixes.dithering.label"),
        options = listOf(str("fixes.opt.off"), str("fixes.opt.scaled"), str("fixes.opt.unscaled"), str("fixes.opt.force32"))
            .mapIndexed { index, label -> index to label },
        selected = settings.hwFixes.dithering,
        onSelect = { value -> viewModel.updateSettings { it.copy(hwFixes = it.hwFixes.copy(dithering = value)) } },
        field = "dithering",
    )
    }
    MenuGroup(str("nexus.ingame.videoAdvanced")) {
    HorizontalOptions(
        title = str("renderer.blendingAccuracy.label"),
        options = listOf("Minimum", "Basic", "Medium", "High", str("fixes.opt.full"), str("fixes.opt.max")).mapIndexed { index, label -> index to label },
        selected = settings.graphics.accurateBlendingUnit,
        onSelect = viewModel::setBlending,
        field = "accurateBlendingUnit",
    )
    HorizontalOptions(
        title = str("renderer.textureFiltering.label"),
        options = listOf("Nearest", str("fixes.opt.forced"), "PS2", str("fixes.opt.sprite")).mapIndexed { index, label -> index to label },
        selected = settings.graphics.textureFiltering,
        onSelect = viewModel::setTextureFiltering,
        field = "textureFiltering",
    )
    HorizontalOptions(
        title = str("renderer.texturePreloading.label"),
        options = listOf(str("fixes.opt.off"), "Partial", str("fixes.opt.full")).mapIndexed { index, label -> index to label },
        selected = settings.graphics.texturePreloading,
        onSelect = viewModel::setTexturePreloading,
        field = "texturePreloading",
    )
    HorizontalOptions(
        title = str("renderer.hardwareDownloadMode.label"),
        // Index == GSHardwareDownloadMode, so the order is load-bearing. "Async" is 5 and must stay
        // last; it is experimental (non-blocking readback) and is not the default.
        options = listOf("Accurate", "Force Full", "No Readbacks", "Unsync", "Disabled", "Async")
            .mapIndexed { index, label -> index to label },
        selected = settings.graphics.hardwareDownloadMode,
        onSelect = viewModel::setHardwareDownloadMode,
        field = "hardwareDownloadMode",
    )
    MenuSwitchRow(str("renderer.hwMipmapping.label"), settings.graphics.hwMipmap, field = "hwMipmap") {
        viewModel.updateSettings { current -> current.copy(graphics = current.graphics.copy(hwMipmap = it)) }
    }
    MenuSwitchRow(str("fixes.integerScaling.label"), settings.hwFixes.integerScaling, field = "integerScaling") {
        viewModel.updateSettings { current -> current.copy(hwFixes = current.hwFixes.copy(integerScaling = it)) }
    }
    MenuSwitchRow("VSync", settings.display.vsyncEnable, field = "vsyncEnable") {
        viewModel.updateSettings { current -> current.copy(display = current.display.copy(vsyncEnable = it)) }
    }
    MenuSwitchRow(str("renderer.shadeboost.label"), settings.graphics.shadeBoost, field = "shadeBoost") {
        viewModel.updateSettings { current -> current.copy(graphics = current.graphics.copy(shadeBoost = it)) }
    }
    MenuSwitchRow(str("fixes.antiBlur.label"), settings.display.antiBlur, field = "antiBlur") {
        viewModel.updateSettings { current -> current.copy(display = current.display.copy(antiBlur = it)) }
    }
    MenuSwitchRow(str("fixes.screenOffsets.label"), settings.display.screenOffsets, field = "screenOffsets") {
        viewModel.updateSettings { current -> current.copy(display = current.display.copy(screenOffsets = it)) }
    }
    MenuSwitchRow(str("fixes.showOverscan.label"), settings.display.showOverscan, field = "showOverscan") {
        viewModel.updateSettings { current -> current.copy(display = current.display.copy(showOverscan = it)) }
    }
    MenuSwitchRow(str("fixes.syncToHostRefresh.label"), settings.display.syncToHostRefresh, field = "syncToHostRefresh") {
        viewModel.updateSettings { current -> current.copy(display = current.display.copy(syncToHostRefresh = it)) }
    }
    // Side-by-side VR, here as well as in Settings so it can be set up against the game itself.
    MenuSwitchRow(str("renderer.vr.label"), settings.output.vrSideBySide, field = "vrSideBySide") {
        viewModel.updateSettings { current -> current.copy(output = current.output.copy(vrSideBySide = it)) }
    }
    if (settings.output.vrSideBySide) {
        com.armsx2.ui.settings.IntSliderRow(
            label = str("renderer.vr.size"),
            value = settings.output.vrSize,
            min = 30,
            max = 100,
            valueFormatter = { "${it}%" },
            field = "vrSize",
        ) { v -> viewModel.updateSettings { current -> current.copy(output = current.output.copy(vrSize = v)) } }
        com.armsx2.ui.settings.IntSliderRow(
            label = str("renderer.vr.distance"),
            value = settings.output.vrDistance,
            min = -100,
            max = 100,
            field = "vrDistance",
        ) { v -> viewModel.updateSettings { current -> current.copy(output = current.output.copy(vrDistance = v)) } }
        com.armsx2.ui.settings.IntSliderRow(
            label = str("renderer.vr.height"),
            value = settings.output.vrHeight,
            min = -100,
            max = 100,
            field = "vrHeight",
        ) { v -> viewModel.updateSettings { current -> current.copy(output = current.output.copy(vrHeight = v)) } }
    }
    }
    MenuGroup(str("nexus.ingame.gfxShaders")) {
    // RetroArch shaders, end-to-end in-game: toggle → pick a preset → download more.
    // Same composables the Settings renderer tab renders (single definition in ui/common);
    // only the save lambda differs. updateSettings routes through InGameOverlay.saveSettings,
    // which persists via ConfigStore.save(scope, serial) — honouring the overlay's
    // Global/Game scope — and live-applies with Settings.applyTo(). Identical to how every
    // other row in this pane (shadeboost, tvShader, dithering…) saves; both GS keys ride
    // writeGsToNative(), and the device rebuilds the chain on the next frame, so a preset
    // change is live with no restart.
    com.armsx2.ui.common.ShaderChainSection(
        enabled = settings.graphics.shaderChainEnabled,
        preset = settings.graphics.shaderChainPreset,
        params = settings.graphics.shaderChainParams,
        onEnabledChange = { on -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(shaderChainEnabled = on)) } },
        onPresetChange = { path -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(shaderChainPreset = path)) } },
        onParamsChange = { next -> viewModel.updateSettings { it.copy(graphics = it.graphics.copy(shaderChainParams = next)) } },
    )
    com.armsx2.ui.common.ShaderManagerSection()
    }
}

@Composable
private fun PerformancePane(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val settings = state.settings
    PerformanceOverview(settings)
    // The editor's "Velocidade" card: the automatic tuning and the speed limit together.
    SectionCard(str("nexus.ingame.speed")) {
        MenuSwitchRow(str("perf.autoTune.label"), settings.emuCore.autoTune, description = str("perf.autoTune.description"), field = "autoTune") {
            viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(autoTune = it)) }
        }
        MenuSwitchRow(
            str("perf.speedLimit.label"),
            settings.frameLimit.frameLimitEnable,
            description = if (settings.frameLimit.frameLimitEnable) "${settings.frameLimit.nominalSpeedPercent}%" else str("setup.toggle.off"),
            field = "nominalSpeedPercent",
        ) { enabled ->
            viewModel.updateSettings { it.copy(frameLimit = it.frameLimit.copy(frameLimitEnable = enabled)) }
        }
        HorizontalOptionRow(
            options = listOf(50, 75, 90, 100, 110, 125, 150, 200).map { it to "$it%" },
            selected = settings.frameLimit.nominalSpeedPercent,
            keyPrefix = str("perf.speedLimit.label"),
            onSelect = viewModel::setSpeed,
        )
    }
    // Internal resolution lives only in Graphics (presets + fine slider together); it used to be
    // repeated here under another name and read as two different settings.
    SectionCard(str("nexus.ingame.perfInfo")) {
        MenuSwitchRow(str("overlay.toggle.fps"), settings.osd.osdShowFps, field = "osdShowFps") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowFps = value)) }
        }
        MenuSwitchRow(str("overlay.toggle.emulationSpeed"), settings.osd.osdShowSpeed, field = "osdShowSpeed") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowSpeed = value)) }
        }
        MenuSwitchRow(str("overlay.toggle.cpuUsage"), settings.osd.osdShowCpu, field = "osdShowCpu") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowCpu = value)) }
        }
        MenuSwitchRow(str("overlay.toggle.gpuUsage"), settings.osd.osdShowGpu, field = "osdShowGpu") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowGpu = value)) }
        }
        MenuSwitchRow(str("overlay.toggle.internalResolution"), settings.osd.osdShowResolution, field = "osdShowResolution") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowResolution = value)) }
        }
        MenuSwitchRow(str("overlay.toggle.onScreenNotifications"), settings.osd.osdShowMessages, field = "osdShowMessages") { value ->
            viewModel.updateSettings { it.copy(osd = it.osd.copy(osdShowMessages = value)) }
        }
    }
    MenuGroup(str("nexus.ingame.perfAdvanced")) {
    HorizontalOptions(
        title = str("perf.displayFpsCap.label"),
        options = listOf(0, 20, 30, 45, 60, 90, 120).map {
            it to if (it == 0) str("setup.toggle.off") else "$it FPS"
        },
        selected = settings.frameLimit.fpsLimit,
        onSelect = viewModel::setFpsLimit,
        field = "fpsLimit",
    )
    HorizontalOptions(
        title = str("perf.frameSkip.label"),
        options = (0..5).map { it to if (it == 0) str("setup.toggle.off") else "$it" },
        selected = settings.frameLimit.frameSkip,
        onSelect = viewModel::setFrameSkip,
        field = "frameSkip",
    )
    FramerateSlider(
        title = str("perf.ntscFramerate.label"),
        value = settings.output.framerateNtsc,
        onValue = { value -> viewModel.updateSettings { it.copy(output = it.output.copy(framerateNtsc = value)) } },
        field = "framerateNtsc",
    )
    FramerateSlider(
        title = str("perf.palFramerate.label"),
        value = settings.output.frameratePal,
        onValue = { value -> viewModel.updateSettings { it.copy(output = it.output.copy(frameratePal = value)) } },
        field = "frameratePal",
    )
    HorizontalOptions(
        title = str("perf.eeCycleRate.label"),
        options = (-3..3).map { it to if (it > 0) "+$it" else "$it" },
        selected = settings.cpu.eeCycleRate,
        onSelect = viewModel::setEeCycleRate,
        field = "eeCycleRate",
    )
    HorizontalOptions(
        title = str("perf.eeCycleSkip.label"),
        options = (0..3).map { it to "$it" },
        selected = settings.cpu.eeCycleSkip,
        onSelect = viewModel::setEeCycleSkip,
        field = "eeCycleSkip",
    )
    HorizontalOptions(
        title = str("perf.eeFpuClamping.label"),
        options = listOf(str("perf.clamp.none"), str("perf.clamp.normal"), str("perf.clamp.extra"), str("perf.clamp.full"), str("perf.clamp.exact"))
            .mapIndexed { index, label -> index to label },
        selected = settings.cpu.eeClampMode,
        onSelect = { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(eeClampMode = value)) } },
        field = "eeClampMode",
    )
    HorizontalOptions(
        title = str("perf.vuClamping.label"),
        options = listOf(str("perf.clamp.none"), str("perf.clamp.normal"), str("perf.clamp.extra"), str("perf.clamp.extraSign"), str("perf.clamp.exact"))
            .mapIndexed { index, label -> index to label },
        selected = settings.cpu.vuClampMode,
        onSelect = { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(vuClampMode = value)) } },
        field = "vuClampMode",
    )
    HorizontalOptions(
        title = str("perf.vu1Clamping.label"),
        options = listOf(str("perf.clamp.followVu0"), str("perf.clamp.none"), str("perf.clamp.normal"), str("perf.clamp.extra"), str("perf.clamp.extraSign"), str("perf.clamp.exact"))
            .mapIndexed { index, label -> index - 1 to label },
        selected = settings.cpu.vu1ClampMode,
        onSelect = { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(vu1ClampMode = value)) } },
        field = "vu1ClampMode",
    )
    HorizontalOptions(
        title = str("perf.eeFpuRoundMode.label"),
        options = listOf(str("perf.round.nearest"), str("perf.round.negative"), str("perf.round.positive"), str("perf.round.chop"))
            .mapIndexed { index, label -> index to label },
        selected = settings.emuCore.eeFpuRoundMode,
        onSelect = { value -> viewModel.updateSettings { it.copy(emuCore = it.emuCore.copy(eeFpuRoundMode = value)) } },
        field = "eeFpuRoundMode",
    )
    MenuSwitchRow(str("perf.hack.mtvu"), settings.cpu.mtvu, field = "mtvu") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(mtvu = it)) }
    }
    MenuSwitchRow(str("perf.hack.iopThread"), settings.cpu.iopThread, field = "iopThread") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(iopThread = it)) }
    }
    MenuSwitchRow(str("perf.hack.vuAot"), settings.cpu.vuAot, description = str("perf.hack.vuAot.desc"), field = "vuAot") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(vuAot = it)) }
    }
    MenuSwitchRow(str("perf.hack.instantVu1"), settings.cpu.vu1Instant, field = "vu1Instant") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(vu1Instant = it)) }
    }
    MenuSwitchRow(str("perf.hack.fastCdvd"), settings.cpu.fastCDVD, field = "fastCDVD") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(fastCDVD = it)) }
    }
    MenuSwitchRow(str("perf.hack.skipDupeFrames"), settings.emuCore.skipDuplicateFrames, field = "skipDuplicateFrames") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(skipDuplicateFrames = it)) }
    }
    MenuSwitchRow(str("perf.hack.vuFlagHack"), settings.cpu.vuFlagHack, field = "vuFlagHack") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(vuFlagHack = it)) }
    }
    MenuSwitchRow(str("perf.hack.intcStat"), settings.cpu.intcStat, field = "intcStat") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(intcStat = it)) }
    }
    MenuSwitchRow(str("perf.hack.waitLoop"), settings.cpu.waitLoop, field = "waitLoop") {
        viewModel.updateSettings { current -> current.copy(cpu = current.cpu.copy(waitLoop = it)) }
    }
    // Frame generation, in its own card: it changes what is PRESENTED rather than what is
    // emulated, so it does not belong among the speedhacks above. Github flavour only — the
    // card is a no-op stub in the Play build, which contains no frame generation at all.
    com.armsx2.ui.common.LsfgEmulationCard(
        enabled = settings.graphics.lsfgEnabled,
        multiplier = settings.graphics.lsfgMultiplier,
        dllPath = settings.graphics.lsfgDllPath,
        performance = settings.graphics.lsfgPerformance,
        fp16 = settings.graphics.lsfgFp16,
        flowScale = settings.graphics.lsfgFlowScale,
        targetRate = settings.graphics.lsfgTargetRate,
    ) { on, mult, dll, perf, flow, target, half ->
        viewModel.updateSettings {
            it.copy(
                graphics = it.graphics.copy(
                    lsfgEnabled = on,
                    lsfgMultiplier = mult,
                    lsfgDllPath = dll,
                    lsfgPerformance = perf,
                    lsfgFp16 = half,
                    lsfgFlowScale = flow,
                    lsfgTargetRate = target,
                ),
            )
        }
    }
    }
}

@Composable
private fun RecompilerSection(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val settings = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        MenuSwitchRow("EE (R5900)", settings.cpu.recEE, field = "recEE") { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(recEE = value)) } }
        MenuSwitchRow("IOP (R3000)", settings.cpu.recIOP, field = "recIOP") { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(recIOP = value)) } }
        MenuSwitchRow("VU0", settings.cpu.recVU0, field = "recVU0") { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(recVU0 = value)) } }
        MenuSwitchRow("VU1", settings.cpu.recVU1, field = "recVU1") { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(recVU1 = value)) } }
        MenuSwitchRow("Fastmem", settings.cpu.enableFastmem, field = "enableFastmem") { value -> viewModel.updateSettings { it.copy(cpu = it.cpu.copy(enableFastmem = value)) } }
    }
}

@Composable
private fun ControlsPane(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    // The persisted on-screen controls setting itself, the same value All Settings > Controls
    // edits, with a button for every choice. This row used to flip a temporary flag that the next
    // screen touch undid, and after that to step through the choices one tap at a time.
    val visibilityMode = TouchControls.visibilityMode.intValue
    val gamepadAttached = TouchControls.gamepadConnected.value
    SectionCard(str("pad.onScreenControls.label")) {
        HorizontalOptionRow(
            options = listOf(
                TouchControls.VISIBILITY_AUTO to str("backend.renderer.auto"),
                TouchControls.VISIBILITY_ALWAYS to str("pad.onScreenControls.always"),
                TouchControls.VISIBILITY_OFF to str("setup.toggle.off"),
                TouchControls.CHOICE_AUTO_HIDE to str("pad.onScreenControls.autoHide"),
            ),
            selected = TouchControls.visibilityChoice(),
            keyPrefix = "onscreen",
            onSelect = TouchControls::chooseVisibility,
        )
        // Auto and Auto-hide change by themselves, so say what they are doing right now.
        // Off a handheld, Auto goes by the last button press, which no line here can state.
        val status = when {
            visibilityMode == TouchControls.VISIBILITY_AUTO && !TouchControls.autoFollowsGamepad -> null
            visibilityMode == TouchControls.VISIBILITY_AUTO && gamepadAttached ->
                str("pad.onScreenControls.nowHidden")
            visibilityMode == TouchControls.VISIBILITY_AUTO -> str("pad.onScreenControls.nowShown")
            visibilityMode in 1..10 -> str("pad.onScreenControls.hidesAfter").format(visibilityMode)
            else -> null
        }
        if (status != null) {
            Spacer(Modifier.height(6.dp))
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    MenuSwitchRow(
        title = str("pad.rumble.label"),
        checked = state.rumbleEnabled,
        onCheckedChange = viewModel::setRumble,
    )
    // Vibration Strength — the same global 0-200% haptic multiplier as All Settings ›
    // Controls, reachable here in-game. Local state drives the live update since it's a
    // plain pref (not part of EmulationMenuUiState).
    var haptic by remember { mutableStateOf(com.armsx2.input.ControllerMappings.hapticIntensity()) }
    com.armsx2.ui.settings.IntSliderRow(
        label = str("pad.hapticStrength.label"),
        value = haptic,
        min = 0,
        max = 200,
        description = str("pad.hapticStrength.description"),
        valueFormatter = { if (it == 0) "Off" else "${it}%" },
        onChange = { haptic = it; com.armsx2.input.ControllerMappings.setHapticIntensity(it) },
    )
    MenuSwitchRow(str("pad.multitap.label"), state.multitapEnabled, onCheckedChange = viewModel::setMultitap)
    MenuSwitchRow(str("network.emulateUsbKeyboard"), state.settings.system.usbKeyboard, field = "usbKeyboard") {
        viewModel.updateSettings { current -> current.copy(system = current.system.copy(usbKeyboard = it)) }
    }

    // Gesture control, in-game. Worth having here rather than only in All Settings: the swipe
    // distance and the Tap/Hold choice are things you only discover the right value for while
    // actually playing, and walking out to the settings tree to nudge them loses the moment.
    // Local state, like the haptic slider above — these are plain prefs, not part of the ui state.
    var gestureOn by remember { mutableStateOf(TouchControls.gestureEnabled.value) }
    MenuSwitchRow(str("pad.gesture.enable.label"), gestureOn) {
        gestureOn = it
        TouchControls.setGestureEnabled(it)
    }
    if (gestureOn) {
        var swipeSens by remember { mutableStateOf((TouchControls.gestureSwipeSensitivity.floatValue * 100f).toInt()) }
        com.armsx2.ui.settings.IntSliderRow(
            label = str("pad.gesture.sensitivity.label"),
            value = swipeSens,
            min = 5,
            max = 60,
            description = str("pad.gesture.sensitivity.description"),
            valueFormatter = { "${it}%" },
            onChange = { swipeSens = it; TouchControls.setGestureSensitivity(it / 100f) },
        )
        var holdMode by remember { mutableStateOf(TouchControls.gestureDoubleTapHold.value) }
        HorizontalOptions(
            title = str("pad.gesture.doubleTapMode.label"),
            options = listOf(
                0 to str("pad.gesture.doubleTapMode.tap"),
                1 to str("pad.gesture.doubleTapMode.hold"),
            ),
            selected = if (holdMode) 1 else 0,
            onSelect = { holdMode = it == 1; TouchControls.setGestureDoubleTapHold(holdMode) },
        )
        // The four swipe/double-tap ASSIGNMENTS stay in All Settings — six button pickers would
        // swamp this pane, and you set them once rather than mid-session.
    }
    CompactAction(str("pad.controllerMapping"), "⌁", Modifier.fillMaxWidth(), viewModel::openControlsManager)
    CompactAction(str("pad.editTouchLayout"), "✥", Modifier.fillMaxWidth(), viewModel::editTouchControls)
    Spacer(Modifier.height(6.dp))
    // Sits with the touch layout because it's the same job: what the on-screen pad LOOKS
    // like, right after where it's laid out. Full-screen like Controller mapping.
    CompactAction(str("tab.skins"), "◈", Modifier.fillMaxWidth(), viewModel::openSkins)
    Spacer(Modifier.height(6.dp))
    // Hotkeys, under Skins: All Settings' Hotkeys page, opened straight over the game.
    CompactAction(str("tab.hotkeys"), "⌘", Modifier.fillMaxWidth(), viewModel::openHotkeys)
    // Analog sticks in-game: swap/invert per stick, deadzone and feel. Requested because some
    // games ship no invert option of their own, so changing it meant leaving the game for All
    // Settings mid-session (Sizor). Global scope, matching the rumble/multitap toggles above.
    run {
        val stickPlayer = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val stickRefresh = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        com.armsx2.ui.settings.AnalogSticksSection(stickPlayer, stickRefresh)
    }
    // Motion / gyroscope controls in-game (mode, sensitivity, smoothing, invert). Global scope
    // to match the rumble/multitap toggles above; the per-game scope lives in All Settings › Controls.
    com.armsx2.ui.settings.GyroSection()
    // Macros — edit each M1-M4 button set here in-game too (physical-trigger binding stays
    // in All Settings › Controls, which hosts the key-capture listener).
    com.armsx2.ui.settings.MacrosSection()
    com.armsx2.arcade.Arcade.sessionGameId.value?.let { com.armsx2.ui.settings.ArcadeControlsSection(it, pickGame = false) }
}

@Composable
private fun OptionsPane(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    val settings = state.settings
    val context = androidx.compose.ui.platform.LocalContext.current
    val gsDumpQueued = str("gsdump.quick.queued")
    // Nexus2: Sistema e ferramentas, in three separate parts — what this game is (information),
    // what you can do (tools), and the switches (parameters). Same rows and calls as before.
    NexusGameInfoSection(state, viewModel)
    SectionCard(str("nexus.ingame.sysTools")) {
        // The editor's Ferramentas: one value row each, the GS dump folded into the problem report's row text.
        CompactAction(str("memcard.title"), "▤", Modifier.fillMaxWidth(), viewModel::openMemcard)
        CompactAction(str("patches.dialog.patchesAndCheats"), "✦", Modifier.fillMaxWidth(), viewModel::openPatches)
        CompactAction(str("renderer.gsDump.label"), "⧉", Modifier.fillMaxWidth()) {
            com.armsx2.ui.bugreport.askGsDumpChoice {
                runCatching { kr.co.iefriends.pcsx2.NativeApp.captureGsDump(1) }
                android.widget.Toast.makeText(context, gsDumpQueued, android.widget.Toast.LENGTH_LONG).show()
                com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.NOTIFY)
                viewModel.resume()
            }
        }
        CompactAction(str("bugreport.menu.title"), "⚑", Modifier.fillMaxWidth()) {
            com.armsx2.ui.bugreport.BugReportFlow.openInGame(context)
        }
        CompactAction(str("action.allSettings"), "⚙", Modifier.fillMaxWidth(), viewModel::openFullSettings)
    }
    SaveStateSection(state, viewModel)
    NexusPauseMusicSection()
    SectionCard(str("nexus.ingame.sysParams")) {
    MenuSwitchRow(str("perf.fix.skipBios"), settings.emuCore.enableFastBoot, field = "enableFastBoot") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableFastBoot = it)) }
    }
    // Volume and Mute: the same two settings as All Settings › Audio. Both apply instantly
    // (applyTo's direct setters).
    com.armsx2.ui.settings.IntSliderRow(
        label = str("audio.volume.label"),
        value = settings.audio.audioVolume.coerceIn(0, 150),
        min = 0,
        max = 150,
        valueFormatter = { "$it%" },
        field = "audioVolume",
        onChange = viewModel::setVolume,
    )
    MenuSwitchRow(str("audio.mute.label"), settings.audio.audioMuted, field = "audioMuted") {
        viewModel.updateSettings { current -> current.copy(audio = current.audio.copy(audioMuted = it)) }
    }
    MenuSwitchRow(str("patches.enablePatches.label"), settings.emuCore.enablePatches, field = "enablePatches") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enablePatches = it)) }
    }
    MenuSwitchRow(
        if (state.hardcore) str("patches.cheats.labelHardcore") else str("patches.cheats.label"),
        settings.emuCore.enableCheats && !state.hardcore,
        enabled = !state.hardcore,
        field = "enableCheats",
    ) {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableCheats = it)) }
    }
    MenuSwitchRow(str("patches.widescreen.label"), settings.emuCore.enableWideScreenPatches, field = "enableWideScreenPatches") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableWideScreenPatches = it)) }
    }
    MenuSwitchRow(str("patches.noInterlacing.label"), settings.emuCore.enableNoInterlacingPatches, field = "enableNoInterlacingPatches") {
        viewModel.updateSettings { current -> current.copy(emuCore = current.emuCore.copy(enableNoInterlacingPatches = it)) }
    }
    }
}

@Composable
private fun AchievementsPane(state: EmulationMenuUiState, viewModel: EmulationMenuViewModel) {
    // RetroAchievements on or off, saved in the menu's scope: for this game when one is running,
    // which is the point -- it can be off globally and on for the games you want it in. The core
    // starts or stops it live (Achievements::UpdateSettings), no restart.
    MenuSwitchRow(
        str(if (com.armsx2.ui.InGameOverlay.settingsScope.value == com.armsx2.config.SettingsScope.Game)
            "ra.enable.thisGame" else "ra.enable.label"),
        state.settings.emuCore.achievements.enabled,
        field = "achievementsEnabled",
    ) { on -> viewModel.updateSettings { it.copy(emuCore = it.emuCore.copy(achievements = it.emuCore.achievements.copy(enabled = on))) } }
    Spacer(Modifier.height(4.dp))
    // Gateway to the full RetroAchievements screen (unlock list + presentation options).
    CompactAction(str("ra.viewAchievements"), "★", Modifier.fillMaxWidth(), viewModel::openAchievements)
    Spacer(Modifier.height(4.dp))
    SectionCard("RetroAchievements") {
        // Signed-in account: avatar + name + both point totals (hardcore / softcore).
        if (state.raUserName.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.raAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        state.raAvatarUrl,
                        state.raUserName,
                        Modifier.size(46.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        state.raUserName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${state.raScore} HC",
                            style = MaterialTheme.typography.bodySmall,
                            color = com.armsx2.ui.theme.Danger,
                        )
                        Text(
                            "  ·  ${state.raSoftcoreScore} SC",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Text(
            state.achievementSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        MenuSwitchRow(
            str(if (state.hardcore) "ra.mode.hardcore" else "ra.mode.casual"),
            state.hardcore,
            onCheckedChange = { viewModel.requestToggleHardcore() },
        )
    }
    // Inline unlock list, right below the hardcore toggle — no need to open the full
    // screen (it's still available via the button above).
    state.achievements.forEach { item -> InGameAchievementRow(item) }
}

@Composable
private fun InGameAchievementRow(item: AchievementItem) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = if (item.unlocked) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(
            1.dp,
            if (item.unlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
        ),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.iconUrl.isNotBlank()) {
                AsyncImage(
                    item.iconUrl,
                    item.title,
                    Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) { Text(if (item.unlocked) "★" else "☆") }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.progress.isNotBlank()) {
                    Text(item.progress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(8.dp))
            // Flag missables in-game — the actionable warning while you're actually playing.
            // Progression/Win badges are left to the full achievements screen to avoid clutter here.
            if (item.type == 1) {
                StatusChip(str("ra.typeChip.missable"), Color(0xFFF5A623))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                "${item.points}",
                style = MaterialTheme.typography.labelMedium,
                color = if (item.unlocked) Success else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun HardcoreBadge() {
    // Firebrick red to match the old UI's hardcore pill (theme Danger reads pink here).
    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFB22222)) {
        Text(
            "HC",
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * The arcade cabinet's own buttons, while an arcade game runs: coins, Service and the Test switch.
 * Each goes back to the game, which only sees a press it is running for.
 */
@Composable
private fun arcadeActions(viewModel: EmulationMenuViewModel): List<MenuAction> {
    if (com.armsx2.arcade.Arcade.sessionMode.intValue < 0) return emptyList()
    return listOf(
        MenuAction(str("arcade.coin.p1"), str("arcade.coin.p1.detail"), "¢", null) {
            com.armsx2.arcade.Arcade.insertCoin(0)
            viewModel.resume()
        },
        MenuAction(str("arcade.coin.p2"), str("arcade.coin.p2.detail"), "¢", null) {
            com.armsx2.arcade.Arcade.insertCoin(1)
            viewModel.resume()
        },
        MenuAction(str("arcade.service"), str("arcade.service.detail"), "✚", null) {
            viewModel.resume()
            com.armsx2.arcade.Arcade.pressService()
        },
        MenuAction(str("arcade.test"), str("arcade.test.detail"), "⚙", null) {
            com.armsx2.arcade.Arcade.toggleTest()
            viewModel.resume()
        },
    )
}

private data class MenuAction(
    val title: String,
    val detail: String,
    val glyph: String,
    val accent: Color?,
    val action: () -> Unit,
)

@Composable
internal fun SectionCard(title: String, field: String? = null, restart: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    // Nexus2 (the approved editor, 20/12): a label over a card (`.iD-lab` + `.iD-card`). Rows span the card and draw a
    // hairline between them; anything else in it keeps 14 dp from the edges.
    val tint = com.armsx2.ui.settings.rowTint(field, fillAlpha = 0.42f, outlineAlpha = 0.34f)
    if (com.armsx2.ui.nexus.LocalAjInCard.current) {
        // Already inside a card (a closed group): the title over the content, between hairlines, no second card.
        Column(Modifier.fillMaxWidth().ajRowLine(14.dp, 14.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
            Text(title, Modifier.overrideMarker(tint, 16.sp).padding(bottom = 8.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = com.armsx2.ui.nexus.Aj.Muted)
            androidx.compose.runtime.CompositionLocalProvider(com.armsx2.ui.nexus.LocalAjCardInset provides 14.dp) { content() }
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.overrideMarker(tint, 16.sp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = com.armsx2.ui.nexus.Aj.Muted,
            )
            if (restart) {
                Spacer(Modifier.width(6.dp))
                RestartBadge()
            }
        }
        val shape = RoundedCornerShape(18.dp)
        androidx.compose.runtime.CompositionLocalProvider(
            com.armsx2.ui.nexus.LocalAjInCard provides true,
            com.armsx2.ui.nexus.LocalAjCardInset provides 14.dp,
        ) {
            Column(
                Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).border(1.dp, com.armsx2.ui.nexus.Aj.Line, shape)
                    .layout { m, c ->
                        // The first row's hairline sits under the card's own edge.
                        val line = 1.dp.roundToPx()
                        val p = m.measure(c)
                        layout(p.width, (p.height - line).coerceAtLeast(0)) { p.place(0, -line) }
                    }
                    .padding(horizontal = 14.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun <T> HorizontalOptions(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    field: String? = null,
    restart: Boolean = false,
) {
    SectionCard(title, field, restart) {
        HorizontalOptionRow(options, selected, keyPrefix = title, onSelect = onSelect)
    }
}

// Free-choice framerate slider (20–120 Hz) instead of a couple of fixed chips.
// The default (59.94 / 50) is kept exactly, and the 60/50 stops snap back to
// those exact PS2 rates (canonicalFramerate) so the true default is always
// recoverable; every other stop is whole Hz for easy targets (72/90/120).
@Composable
private fun FramerateSlider(title: String, value: Float, onValue: (Float) -> Unit, field: String? = null) {
    SectionCard(title, field) {
        Column(
            Modifier.fillMaxWidth().controllerFocusable(
                "pause.framerate.$title",
                onLeft = { onValue(canonicalFramerate((Math.round(value) - 1).coerceAtLeast(20))) },
                onRight = { onValue(canonicalFramerate((Math.round(value) + 1).coerceAtMost(120))) },
            ),
        ) {
            val label = if (value % 1f == 0f) "${value.toInt()} Hz" else "%.2f Hz".format(value)
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Slider(
                value = value.coerceIn(20f, 120f),
                onValueChange = { onValue(canonicalFramerate(Math.round(it))) },
                valueRange = 20f..120f,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Nx.Blue,
                    activeTrackColor = Nx.Blue,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
            )
        }
    }
}

// The PS2's true NTSC/PAL rates are 59.94/50.00 Hz; the integer slider stops at
// 60/50 map back to those exact defaults so the canonical rate stays recoverable
// (dragging otherwise snaps to whole Hz and loses 59.94 forever).
private fun canonicalFramerate(hz: Int): Float = when (hz) {
    60 -> 59.94f
    50 -> 50.00f
    else -> hz.toFloat()
}

@Composable
private fun <T> HorizontalOptionRow(
    options: List<Pair<T, String>>,
    selected: T,
    keyPrefix: String,
    onSelect: (T) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .bleedHorizontal(14.dp)
            .horizontalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (value, label) ->
            OptionChip(label, selected == value, controllerId = "pause.$keyPrefix.$label") { onSelect(value) }
        }
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, controllerId: String? = null, onClick: () -> Unit) {
    // The editor's inner choices: 40 px, radius 12; the chosen one light glass with a blue edge.
    val shape = RoundedCornerShape(12.dp)
    val fill by animateColorAsState(if (selected) com.armsx2.ui.nexus.Aj.SegOn else Color(0x522E4070), tween(180), label = "chip-fill")
    val edge by animateColorAsState(if (selected) com.armsx2.ui.nexus.Aj.SegOnEdge else Color.Transparent, tween(180), label = "chip-edge")
    Box(
        Modifier.heightIn(min = 40.dp)
            .controllerFocusable(controllerId, shape, onConfirm = onClick)
            .clip(shape).background(fill).border(1.dp, edge, shape)
            .semantics { this.selected = selected }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) com.armsx2.ui.nexus.Aj.Text else com.armsx2.ui.nexus.Aj.Soft,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 2,
        )
    }
}

@Composable
private fun MenuSwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    description: String? = null,
    field: String? = null,
    restart: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tint = com.armsx2.ui.settings.rowTint(field, fillAlpha = if (enabled) 0.42f else 0.24f, outlineAlpha = 0.34f)
    val marked = tint.mark != com.armsx2.ui.settings.OverrideMark.None
    val flip = { if (enabled) onCheckedChange(!checked) }
    // The editor's row (`.iD-row`): 56 px at least, the title 15 px, up to two lines of description, its switch.
    Row(
        Modifier
            .fillMaxWidth()
            .then(menuRowBase(marked, tint.container))
            .controllerFocusable("pause.switch.$title", RoundedCornerShape(14.dp), onConfirm = flip)
            .ajSwitchSemantics(title, checked, str("nexus.a11y.on"), str("nexus.a11y.off"))
            .clickable(enabled = enabled, onClick = flip)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    modifier = Modifier.weight(1f, fill = false).overrideMarker(tint, 19.sp),
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) com.armsx2.ui.nexus.Aj.Text else com.armsx2.ui.nexus.Aj.Muted,
                    maxLines = 2,
                )
                if (restart) {
                    Spacer(Modifier.width(8.dp))
                    RestartBadge()
                }
            }
            if (description != null) {
                Text(
                    description,
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = com.armsx2.ui.nexus.Aj.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        com.armsx2.ui.nexus.AjSwitch(checked, if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.5f })
    }
}

/** What a menu row shares: it reaches the card's edges, draws its hairline, and the tint of a value this game changes. */
@Composable
private fun menuRowBase(marked: Boolean, fill: Color): Modifier =
    Modifier.ajBleed()
        .then(if (com.armsx2.ui.nexus.LocalAjInCard.current) Modifier.ajRowLine(14.dp, 14.dp) else Modifier)
        .then(if (marked) Modifier.background(fill) else Modifier)

/** Label + current value, cycled in place: tap/confirm and Right advance, Left steps back.
 *  The compact menu has no picker of its own and a segmented control doesn't fit its width,
 *  so multi-option settings cycle rather than expand. Drawn as the editor's value row (`.iD-row` with a chevron). */
@Composable
private fun MenuCycleRow(
    title: String,
    valueLabel: String,
    field: String? = null,
    onStep: (Int) -> Unit,
) {
    val tint = com.armsx2.ui.settings.rowTint(field, fillAlpha = 0.42f, outlineAlpha = 0.34f)
    val marked = tint.mark != com.armsx2.ui.settings.OverrideMark.None
    Row(
        Modifier
            .fillMaxWidth()
            .then(menuRowBase(marked, tint.container))
            .controllerFocusable(
                "pause.cycle.$title",
                RoundedCornerShape(14.dp),
                onConfirm = { onStep(1) },
                onLeft = { onStep(-1) },
                onRight = { onStep(1) },
            )
            .clickable { onStep(1) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).overrideMarker(tint, 19.sp),
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = com.armsx2.ui.nexus.Aj.Text,
            maxLines = 2,
        )
        Spacer(Modifier.width(10.dp))
        Text(valueLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Soft, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_chev),
            contentDescription = null, tint = com.armsx2.ui.nexus.Aj.Muted, modifier = Modifier.size(16.dp),
        )
    }
}

/** Nexus2: marks a setting that only takes effect after the game restarts. */
@Composable
private fun RestartBadge() {
    Text(
        str("nexus.ingame.restartBadge"),
        modifier = Modifier.clip(RoundedCornerShape(6.dp))
            .background(com.armsx2.ui.nexus.NexusColors.Warn.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        color = com.armsx2.ui.nexus.NexusColors.Warn,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
private fun CompactAction(title: String, glyph: String, modifier: Modifier, onClick: () -> Unit) {
    // A value row with a chevron (the editor's Ferramentas: Memory cards, Patches e cheats…).
    Row(
        modifier
            .then(menuRowBase(false, Color.Transparent))
            .controllerFocusable("pause.compact.$title", RoundedCornerShape(14.dp), onConfirm = onClick)
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActionGlyph(glyph, com.armsx2.ui.nexus.Aj.Blue, 18.dp)
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Text, maxLines = 2, modifier = Modifier.weight(1f))
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_aj_chev),
            contentDescription = null, tint = com.armsx2.ui.nexus.Aj.Muted, modifier = Modifier.size(16.dp),
        )
    }
}

private fun Modifier.bleedHorizontal(edge: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val edgePx = edge.roundToPx()
    val expandedMin = (constraints.minWidth + edgePx * 2).coerceAtMost(constraints.maxWidth + edgePx * 2)
    val expandedMax = constraints.maxWidth + edgePx * 2
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = expandedMin,
            maxWidth = expandedMax,
        ),
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.placeRelative(-edgePx, 0)
    }
}

/** Nexus2: this game's own pause-menu track (the general one stays in App settings). */
@Composable
private fun NexusPauseMusicSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.armsx2.PauseMusic.refreshGame() }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.name ?: "Track"
            com.armsx2.PauseMusic.setGameTrack(context, uri, name)
        }
    }
    val own = com.armsx2.PauseMusic.gameTrackName.value
    SectionCard(str("nexus.ingame.pauseMusic")) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (own != null) str("nexus.ingame.pauseMusic.own").format(own) else str("nexus.ingame.pauseMusic.none"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactAction(str("nexus.ingame.pauseMusic.choose"), "♪", Modifier.weight(1f)) {
                    picker.launch(arrayOf("audio/*"))
                }
                if (own != null) {
                    CompactAction(str("nexus.ingame.pauseMusic.remove"), "✕", Modifier.weight(1f)) {
                        com.armsx2.PauseMusic.clearGameTrack(context)
                    }
                }
            }
        }
    }
}

/** The in-game menu's colours and type (also used by the editor × app test). */
@Composable
internal fun NexusMenuTheme(content: @Composable () -> Unit) {
    // Nexus2 (the approved editor's in-game menu, owner 19/12, item 6): buttons, switches and focus in the interface
    // blue #8CC0FF; the game's genre colour only on its own chip (in action games the whole menu was red and the red of
    // Fechar disappeared in it).
    val accent = com.armsx2.ui.nexus.Aj.Blue
    androidx.compose.runtime.SideEffect { Nx.accent.value = accent }
    val baseScheme = MaterialTheme.colorScheme
    val menuScheme = androidx.compose.runtime.remember(baseScheme, accent) { baseScheme.nexusInGame(accent) }
    // Nexus2 (item 10): the menu reads in the editor's interface face, IBM Plex Sans Condensed.
    val baseType = MaterialTheme.typography
    val menuType = androidx.compose.runtime.remember(baseType) {
        val face = com.armsx2.ui.theme.NexusPlexCondensed
        baseType.copy(
            displayLarge = baseType.displayLarge.copy(fontFamily = face),
            displayMedium = baseType.displayMedium.copy(fontFamily = face),
            displaySmall = baseType.displaySmall.copy(fontFamily = face),
            headlineLarge = baseType.headlineLarge.copy(fontFamily = face),
            headlineMedium = baseType.headlineMedium.copy(fontFamily = face),
            headlineSmall = baseType.headlineSmall.copy(fontFamily = face),
            titleLarge = baseType.titleLarge.copy(fontFamily = face),
            titleMedium = baseType.titleMedium.copy(fontFamily = face),
            titleSmall = baseType.titleSmall.copy(fontFamily = face),
            bodyLarge = baseType.bodyLarge.copy(fontFamily = face),
            bodyMedium = baseType.bodyMedium.copy(fontFamily = face),
            bodySmall = baseType.bodySmall.copy(fontFamily = face),
            labelLarge = baseType.labelLarge.copy(fontFamily = face),
            labelMedium = baseType.labelMedium.copy(fontFamily = face),
            labelSmall = baseType.labelSmall.copy(fontFamily = face),
        )
    }
    MaterialTheme(colorScheme = menuScheme, typography = menuType) { com.armsx2.ui.nexus.AjText(content) }
}
