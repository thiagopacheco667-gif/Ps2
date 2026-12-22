package com.armsx2.ui.settingshub

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.armsx2.ui.nexus.withGameAccent
import com.armsx2.ui.nexus.ajBackground
import com.armsx2.ui.nexus.ajNight
import com.armsx2.ui.nexus.ajType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.navigation.SettingsCategory
import com.armsx2.ui.common.ArmsBackdrop
import com.armsx2.ui.common.RoundAction
import com.armsx2.ui.settings.controllerFocusable
import com.armsx2.ui.settings.AppTab
import com.armsx2.ui.settings.AudioTab
import com.armsx2.ui.settings.FixesTab
import com.armsx2.ui.settings.HotkeysTab
import com.armsx2.ui.settings.NetworkTab
import com.armsx2.ui.settings.OverlayTab
import com.armsx2.ui.settings.PadTab
import com.armsx2.ui.settings.PerformanceTab
import com.armsx2.ui.settings.RendererTab
import com.armsx2.ui.settings.SkinsTab
import com.armsx2.ui.settings.LocalSettingsScrollState
import com.armsx2.ui.settings.LocalSettingsSearchOpenSections

private data class SettingsSection(val category: SettingsCategory, val titleKey: String, val glyph: String)
private data class PendingSettingsJump(val category: SettingsCategory, val label: String, val sections: List<String>)

/**
 * Lets L1/R1 flick between settings tabs, the way the old Refresh UI did.
 *
 * The callback is registered by [SettingsScreen] while it is composed and cleared on dispose,
 * so in-game shoulder presses still reach the pad untouched. It lives here rather than in
 * Compose focus handling because a shoulder button never reaches a Composable — the overlay
 * nav in MainActivityRuntime.dispatchKeyEvent consumes gamepad keys first, which is the same
 * reason hotkey and pad-bind capture are handled there.
 */
object SettingsCategoryNav {
    /** -1 = previous tab, +1 = next. Null whenever the settings screen isn't showing. */
    @Volatile
    var cycle: ((Int) -> Unit)? = null
}

/** Retains the settings page's scroll offset across close/reopen. The selected category is
 *  remembered by SettingsViewModel (#729), so restoring this one offset returns you to where you were (esp.
 *  useful in long lists like Fixes) instead of snapping to the top every time. */
private object SettingsScrollMemory {
    var lastOffset = 0
}

@Composable
fun SettingsScreen(
    initialCategory: SettingsCategory,
    game: GameInfo?,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit = {},
    /** Nexus2: name of the [SettingsGroup] page this screen shows; null = every group (the
     *  in-game and legacy entries). */
    group: String? = null,
    viewModel: SettingsViewModel = viewModel(),
) {
    // Nexus2: a game's own settings take that game's colour (from its cover), like its in-game
    // menu. Global settings keep the app's palette.
    val accent = com.armsx2.ui.nexus.rememberGameAccent(game)
    val base = MaterialTheme.colorScheme
    val scheme = androidx.compose.runtime.remember(base, accent) {
        // Nexus2 (owner 22/12): the settings are always the night blue of the in-game menu, whatever the phone's light or dark
        // mode; a game's page adds its colour, which only its tab and genre chip wear.
        base.ajNight().withGameAccent(accent)
    }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography.ajType()) {
        SettingsScreenBody(initialCategory, game, onBack, onOpenAbout, group, viewModel)
    }
}

@Composable
private fun SettingsScreenBody(
    initialCategory: SettingsCategory,
    game: GameInfo?,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    group: String?,
    viewModel: SettingsViewModel,
) {
    val onlyGroup = group?.let { g -> SettingsGroup.entries.firstOrNull { it.name == g } }
    // Effective settings scope. Starts on the scope we were opened for (per-game when a game was
    // passed, else global). A running game — even when opened from the global entry — becomes the
    // per-game target so the top toggle can switch between Global and that game. Switching just
    // re-load()s the ViewModel, which re-hydrates settingsState/scope/serial together (no bleed).
    val scopeContext = game ?: com.armsx2.runtime.MainActivityRuntime.currentGame.value
    var scopeGame by remember(game?.uri) { mutableStateOf(game) }
    var showReset by remember { mutableStateOf(false) }
    var showResetGame by remember { mutableStateOf(false) }
    // Settings-search "jump to control": holds the resolved label of the target row while the
    // freshly-switched tab composes + lays out, then selects it (highlight + scroll into view).
    var pendingJump by remember { mutableStateOf<PendingSettingsJump?>(null) }
    // Nexus2: Simple (one-tap profiles) or Advanced (every tab). Kept across visits.
    var simpleMode by remember { mutableStateOf(false) }
    val setSimple: (Boolean) -> Unit = { v -> simpleMode = v; NexusSettingsMode.setSimple(v) }
    val openSearch = {
        SettingsSearch.open { category, label, sections ->
            // A search result is a row on an Advanced tab.
            setSimple(false)
            viewModel.selectCategory(category)
            pendingJump = PendingSettingsJump(category, label, sections)
        }
    }
    // Nexus2: the Ajustes page's search button opens this screen and asks for the search.
    LaunchedEffect(Unit) {
        if (SettingsSearchLauncher.pending) {
            SettingsSearchLauncher.pending = false
            openSearch()
        }
    }
    val screenScroll = rememberScrollState(initial = SettingsScrollMemory.lastOffset)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { SettingsScrollMemory.lastOffset = screenScroll.value }
    }
    LaunchedEffect(initialCategory, game?.uri) { viewModel.load(initialCategory, game) }
    // When the controller focus returns to the category-chip row (the top-most
    // navigable element), snap the whole page back to the top so the title bar +
    // chips are fully visible — per-row bringIntoView otherwise leaves the header
    // scrolled off after diving deep into a tab and coming back up.
    // ★ Skip the FIRST run. A LaunchedEffect also fires on initial composition, and on open the
    // selected item IS the chip row (index 0) — so this snapped straight back to the top and threw
    // away the offset SettingsScrollMemory had just restored. That is the reported "menu reopens at
    // the topmost setting instead of where you left it" (confirmed by bmdhacks). Only an actual
    // selection CHANGE, once the screen is up, should pull the header back into view.
    val chipSnapArmed = remember { mutableStateOf(false) }
    LaunchedEffect(com.armsx2.ui.settings.SettingsControllerNav.selectedIndex.intValue) {
        if (!chipSnapArmed.value) {
            chipSnapArmed.value = true
            return@LaunchedEffect
        }
        if (com.armsx2.ui.settings.SettingsControllerNav.currentSelectedId()?.startsWith("settings.chip.") == true) {
            screenScroll.animateScrollTo(0)
        }
    }
    val ui = viewModel.uiState.value
    val contentReady = ui.game?.uri?.toString() == scopeGame?.uri?.toString()
    val displayedCategory = if (scopeGame != null && ui.category == SettingsCategory.General) {
        SettingsCategory.Performance
    } else {
        ui.category
    }
    // Wait for the destination tab, not merely for a row with the same label in the old tab.
    // The jump's section chain (LocalSettingsSearchOpenSections, below) opens the sections that
    // wrap the target; once the row composes and registers, its own bringIntoView places the
    // selected control on-screen.
    LaunchedEffect(pendingJump, displayedCategory, contentReady) {
        val jump = pendingJump ?: return@LaunchedEffect
        if (!contentReady || displayedCategory != jump.category) return@LaunchedEffect
        var tries = 0
        while (tries < 40 && !com.armsx2.ui.settings.SettingsControllerNav.selectByLabel(jump.label)) {
            kotlinx.coroutines.delay(25)
            tries++
        }
        pendingJump = null
    }

    // L1/R1 tab cycling — registered only while this screen is composed. The visible-tab
    // filter has to match SettingsCategoryBar's, or the shoulders would land on a tab the
    // chip row doesn't show. About is always skipped: it navigates to another screen, which
    // is not what flicking a shoulder button should do.
    val gameSpecific = scopeGame != null
    DisposableEffect(displayedCategory, gameSpecific, simpleMode) {
        SettingsCategoryNav.cycle = if (simpleMode) null else ({ direction ->
            val tabs = settingsSections().map { it.category }.filterNot {
                it == SettingsCategory.About ||
                    (gameSpecific && it == SettingsCategory.General) ||
                    (!gameSpecific && it == SettingsCategory.Info)
            }.filter { c ->
                (onlyGroup == null || c in onlyGroup.categories) &&
                    (!gameSpecific || groupOf(c)?.perGame == true)
            }
            val current = tabs.indexOf(displayedCategory)
            if (current >= 0 && tabs.isNotEmpty()) {
                viewModel.selectCategory(tabs[(current + direction + tabs.size) % tabs.size])
            }
        })
        onDispose { SettingsCategoryNav.cycle = null }
    }

    // Nexus2 (the approved editor's Configurações, owner 19/12; app 20/12): the night background, a bar with drawn
    // 48 dp buttons, the game's card, segmented tabs and the rows in glass cards — no repeated title.
    val pageTitle = onlyGroup?.let { str(it.titleKey) }
        ?: groupOf(displayedCategory)?.let { str(it.titleKey) }
        ?: str("action.settings")
    val gameTitle = scopeGame?.displayTitle(com.armsx2.EnglishTitles.enabled.value)
    ArmsBackdrop(backgroundLayer = { Box(Modifier.fillMaxSize().ajBackground()) }) {
        CompositionLocalProvider(LocalSettingsScrollState provides screenScroll) {
          com.armsx2.ui.nexus.AjText {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(screenScroll)
                    .padding(bottom = 24.dp),
            ) {
                SettingsTopBar(
                    title = pageTitle,
                    subtitle = if (gameTitle == null) str("nexus.settings.forAllGames") else str("nexus.settings.onlyFor").replace("{game}", gameTitle),
                    onBack = onBack,
                    onSearch = openSearch,
                    // Only offer Reset where there is something to reset. Controls owns no Settings fields (its state
                    // lives in ControllerMappings) but is resettable via resetAllControls. Hotkeys/Skins have none.
                    onReset = if (categoryHasResettableSettings(displayedCategory) || displayedCategory == SettingsCategory.Controls) {
                        { showReset = true }
                    } else null,
                )
                if (scopeContext != null && game == null) {
                    // Opened from the global entry while a game runs: switch between every game and that one. Re-load()s
                    // the ViewModel for the chosen scope, which re-hydrates settingsState/scope/serial together.
                    com.armsx2.ui.nexus.AjSegmented(
                        options = listOf(str("nexus.settings.scopeAll"), str("nexus.settings.scopeThis")),
                        selected = if (scopeGame == null) 0 else 1,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        inner = true,
                        focusId = { i -> Modifier.controllerFocusable("settings.scope.$i", RoundedCornerShape(24.dp), onConfirm = {
                            val next = if (i == 0) null else scopeContext
                            if ((next == null) != (scopeGame == null)) { scopeGame = next; viewModel.load(ui.category, next) }
                        }) },
                        onSelect = { idx ->
                            val next = if (idx == 0) null else scopeContext
                            if ((next == null) != (scopeGame == null)) {
                                scopeGame = next
                                viewModel.load(ui.category, next)
                            }
                        },
                    )
                }
                if (contentReady && scopeGame != null) {
                    NexusGameSettingsHeader(
                        game = scopeGame!!,
                        settings = viewModel.settings.value,
                        onResetAll = { showResetGame = true },
                    )
                }
                if (contentReady) {
                    SettingsCategoryBar(
                        selected = displayedCategory,
                        gameSpecific = scopeGame != null,
                        onlyGroup = onlyGroup,
                        onSelect = { category ->
                            if (category == SettingsCategory.About) onOpenAbout() else viewModel.selectCategory(category)
                        },
                    )
                    // Sistema e arquivos and Desempenho also reach the screens that are not settings pages.
                    GroupLinks(onlyGroup)
                    // Nexus2: in a game's scope, rows this game overrides get "↺ Global".
                    val overriddenFields = remember(viewModel.settings.value, scopeGame) { viewModel.overriddenFields() }
                    CompositionLocalProvider(
                        com.armsx2.ui.settings.LocalGameOverrideScope provides scopeGame?.let {
                            com.armsx2.ui.settings.GameOverrideScope(overriddenFields) { f -> viewModel.revertFieldToGlobal(f) }
                        },
                        LocalSettingsSearchOpenSections provides (
                            pendingJump?.takeIf { it.category == displayedCategory }?.sections?.toSet()
                                ?: emptySet()
                        ),
                    ) {
                        SettingsPanel(displayedCategory, viewModel, scopeGame != null, Modifier.fillMaxWidth())
                    }
                }
            }
          }
        }
        // Jump-to-top for long pages — a game's giant cheat list especially. Floats over the
        // content once you're well down the page and taps smooth-scroll home. Touch affordance;
        // controller users already get the chip-row snap-to-top + D-pad scrolling.
        SettingsScrollTopButton(screenScroll)
        // Controller-native search overlay (own keyboard + result nav); inside ArmsBackdrop's
        // BoxScope so its keyboard can dock to the bottom edge over everything.
        SettingsSearchOverlay(this, scopeGame != null)
    }

    if (showResetGame) {
        com.armsx2.ui.common.ConfirmOverlay(
            title = str("nexus.gameSettings.resetAll"),
            message = str("nexus.gameSettings.resetAll.desc"),
            confirmLabel = str("action.reset"),
            destructive = true,
            idPrefix = "settings-reset-game",
            onConfirm = {
                viewModel.resetWholeGame()
                showResetGame = false
            },
            onDismiss = { showResetGame = false },
        )
    }
    if (showReset) {
        // ConfirmOverlay, not AlertDialog: a Compose dialog is its own window and swallows
        // controller keys, so the old prompt could only be answered by touch.
        com.armsx2.ui.common.ConfirmOverlay(
            title = str("action.reset"),
            // Name the TAB being reset. The old dialog said only "Global"/"Game", so users
            // reasonably assumed Reset applied to the page they were on — and it didn't.
            message = categoryTitle(displayedCategory) + " · " +
                (if (scopeGame == null) str("scope.global") else str("scope.game")),
            confirmLabel = str("action.reset"),
            destructive = true,
            idPrefix = "settings-reset",
            onConfirm = {
                if (displayedCategory == SettingsCategory.Controls) {
                    // Controls lives in ControllerMappings, outside the Settings object, so it
                    // resets through its own path. Per-game scope drops that game's overrides.
                    com.armsx2.input.ControllerMappings.resetAllControls(scopeGame?.settingsKey)
                } else {
                    viewModel.resetCurrentScope(displayedCategory)
                }
                showReset = false
            },
            onDismiss = { showReset = false },
        )
    }
}

/** Floating "back to top" affordance for long settings pages — a game's giant cheat list is the
 *  worst case. Reads the scroll position through a derivedStateOf so only THIS button recomposes
 *  as you scroll (never the already-heavy page below it), and only appears once you're a good way
 *  down. Touch-only by design: controller users reach the top via the chip-row snap + D-pad. */
@Composable
private fun BoxScope.SettingsScrollTopButton(scroll: ScrollState) {
    val scope = rememberCoroutineScope()
    // ~1.5 screenfuls down before it shows, so short pages never get a floating button.
    val show by remember { derivedStateOf { scroll.value > 1500 } }
    if (show) {
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 22.dp)) {
            RoundAction(
                glyph = "↑",
                description = str("action.scrollTop"),
                onClick = { scope.launch { scroll.animateScrollTo(0) } },
                buttonSize = 52.dp,
            )
        }
    }
}

/** The bar of a settings page (`.dS-bar`): back, the section's name over who it is for, search and reset, all 48 dp. */
@Composable
private fun SettingsTopBar(title: String, subtitle: String, onBack: () -> Unit, onSearch: () -> Unit, onReset: (() -> Unit)?) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Registered in the settings nav so a controller reaches the bar (up from the tabs, then left/right).
        Box(Modifier.controllerFocusable("settings.action.back", shape, onConfirm = onBack)) {
            com.armsx2.ui.nexus.AjIconButton(com.armsx2.R.drawable.ic_aj_back, str("action.back"), onClick = onBack)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium, color = com.armsx2.ui.nexus.Aj.Text,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, color = com.armsx2.ui.nexus.Aj.Muted, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Box(Modifier.controllerFocusable("settings.action.search", shape, onConfirm = onSearch)) {
            com.armsx2.ui.nexus.AjIconButton(com.armsx2.R.drawable.ic_aj_search, str("action.search"), onClick = onSearch)
        }
        if (onReset != null) {
            Box(Modifier.controllerFocusable("settings.action.reset", shape, onConfirm = onReset)) {
                com.armsx2.ui.nexus.AjIconButton(com.armsx2.R.drawable.ic_aj_reset, str("nexus.settings.resetDefaults"), onClick = onReset)
            }
        }
    }
}

/** Rows to the screens a group gathers that are not settings pages (live diagnostics, the device test, files). */
@Composable
private fun GroupLinks(group: SettingsGroup?) {
    val links = when (group) {
        SettingsGroup.Diagnostics -> listOf(
            Triple(str("nexus.settings.link.live"), com.armsx2.R.drawable.ic_aj_pulse, com.armsx2.navigation.AppRoute.Diagnostics),
            Triple(str("nexus.settings.link.bench"), com.armsx2.R.drawable.ic_aj_rocket, com.armsx2.navigation.AppRoute.NexusPerformance),
        )
        SettingsGroup.System -> listOf(
            Triple(str("nexus.settings.link.files"), com.armsx2.R.drawable.ic_aj_sys, com.armsx2.navigation.AppRoute.Tools),
        )
        else -> return
    }
    Spacer(Modifier.height(14.dp))
    com.armsx2.ui.nexus.AjCard(Modifier.padding(horizontal = 12.dp)) {
        links.forEach { (label, icon, route) ->
            com.armsx2.ui.nexus.AjRow(
                label, Modifier.controllerFocusable("settings.link.$label", RoundedCornerShape(14.dp), onConfirm = {
                    com.armsx2.navigation.UiNavigator.openFrom(route)
                }),
                icon = icon, chevron = true, minHeight = 56.dp,
                onClick = { com.armsx2.navigation.UiNavigator.openFrom(route) },
            )
        }
    }
}

@Composable
private fun SettingsPanel(
    category: SettingsCategory,
    viewModel: SettingsViewModel,
    gameScope: Boolean,
    modifier: Modifier,
) {
    Column(modifier.padding(horizontal = 12.dp)) {
        // Only a game's own page marks rows (changed here / set by the game database), so only there the legend.
        if (gameScope && categoryHasResettableSettings(category)) {
            Spacer(Modifier.height(12.dp))
            com.armsx2.ui.settings.OverrideLegend(inset = 10.dp)
        }
        // The pages that are one plain list of rows sit in a glass card like the others; their folding sections open in it.
        val lista = category in setOf(SettingsCategory.Audio, SettingsCategory.Network, SettingsCategory.OnScreen, SettingsCategory.Performance, SettingsCategory.Hotkeys)
        if (lista || category == SettingsCategory.Controls) Spacer(Modifier.height(if (lista) 14.dp else 8.dp))
        if (lista) com.armsx2.ui.nexus.AjCard {
            CompositionLocalProvider(com.armsx2.ui.settings.LocalAjMoreGroup provides true) { CategoryContent(category, viewModel) }
        } else Box(Modifier.fillMaxWidth()) {
            CategoryContent(category, viewModel)
        }
    }
}

@Composable
private fun SettingsCategoryBar(
    selected: SettingsCategory,
    gameSpecific: Boolean,
    onlyGroup: SettingsGroup? = null,
    onSelect: (SettingsCategory) -> Unit,
) {
    // Every tab is composed (a segmented bar, not a lazy list): controllerFocusable registers each part through a
    // SideEffect that only runs for composed children.
    val sections = settingsSections().filterNot {
        // General is redundant per-game (redirects to Performance); Info only makes
        // sense for a specific game, so hide it in the global settings.
        (gameSpecific && it.category == SettingsCategory.General) ||
            (!gameSpecific && it.category == SettingsCategory.Info) ||
            (gameSpecific && it.category == SettingsCategory.About) ||
            // Nexus2: a game's page has Graphics, Emulation, Audio and Controls only; a group
            // page only its own tabs.
            (gameSpecific && groupOf(it.category)?.perGame != true) ||
            (onlyGroup != null && it.category !in onlyGroup.categories)
    }
    val visible = sections.map { it.category }.toSet()
    val groups = SettingsGroup.entries.filter { g -> g.categories.any { it in visible } }
    val selectedGroup = groupOf(selected)
    if (onlyGroup == null && groups.size > 1) {
        // The game's page: its sections, the chosen one in the game's colour with dark text (6:1 or more on every
        // genre, owner 19/12 item 2 of Ajustes).
        val accent = MaterialTheme.colorScheme.primary
        com.armsx2.ui.nexus.AjSegmented(
            options = groups.map { str(it.titleKey) },
            selected = groups.indexOf(selectedGroup).coerceAtLeast(0),
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp),
            accent = accent,
            focusId = { i ->
                val g = groups[i]
                Modifier.controllerFocusable("settings.chip.group.${g.name}", RoundedCornerShape(24.dp), onConfirm = {
                    if (g != selectedGroup) onSelect(g.categories.first { it in visible })
                })
            },
            onSelect = { i -> onSelect(groups[i].categories.first { it in visible }) },
        )
    }
    val subSections = sections.filter { selectedGroup != null && it.category in selectedGroup.categories }
    if (subSections.size > 1) {
        com.armsx2.ui.nexus.AjSegmented(
            options = subSections.map { str(it.titleKey) },
            selected = subSections.indexOfFirst { it.category == selected }.coerceAtLeast(0),
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp),
            icons = subSections.map { tabIcon(it.category) },
            focusId = { i ->
                Modifier.controllerFocusable("settings.chip.${subSections[i].category.name}", RoundedCornerShape(24.dp), onConfirm = {
                    onSelect(subSections[i].category)
                })
            },
            onSelect = { i -> onSelect(subSections[i].category) },
        )
    }
}

/** The editor's drawn icon for each tab. */
private fun tabIcon(category: SettingsCategory): Int = when (category) {
    SettingsCategory.Graphics -> com.armsx2.R.drawable.ic_aj_gfx
    SettingsCategory.Patches -> com.armsx2.R.drawable.ic_aj_patch
    SettingsCategory.Performance -> com.armsx2.R.drawable.ic_aj_perf
    SettingsCategory.Advanced -> com.armsx2.R.drawable.ic_aj_wrench
    SettingsCategory.Audio -> com.armsx2.R.drawable.ic_aj_audio
    SettingsCategory.Controls -> com.armsx2.R.drawable.ic_aj_pad
    SettingsCategory.Hotkeys -> com.armsx2.R.drawable.ic_aj_ff
    SettingsCategory.Skins -> com.armsx2.R.drawable.ic_aj_snap
    SettingsCategory.General -> com.armsx2.R.drawable.ic_aj_gear
    SettingsCategory.Info -> com.armsx2.R.drawable.ic_aj_about
    SettingsCategory.Network -> com.armsx2.R.drawable.ic_aj_friends
    SettingsCategory.OnScreen -> com.armsx2.R.drawable.ic_aj_perf
    SettingsCategory.About -> com.armsx2.R.drawable.ic_aj_about
}

/** Nexus2: the seven sections of Settings. Each holds one or more of the existing tabs, which keep
 *  every option they had; the order here is also the L1/R1 order. */
internal enum class SettingsGroup(
    val titleKey: String,
    val glyph: String,
    val categories: List<SettingsCategory>,
    /** Offered in a game's own settings page. */
    val perGame: Boolean,
) {
    Graphics("nexus.settings.group.graphics", "◫", listOf(SettingsCategory.Graphics, SettingsCategory.Patches), true),
    Emulation("nexus.settings.group.emulation", "↯", listOf(SettingsCategory.Performance, SettingsCategory.Advanced), true),
    Audio("nexus.settings.group.audio", "♫", listOf(SettingsCategory.Audio), true),
    Controls("nexus.settings.group.controls", "⌁", listOf(SettingsCategory.Controls, SettingsCategory.Hotkeys, SettingsCategory.Skins), true),
    System("nexus.settings.group.system", "ⓘ", listOf(SettingsCategory.General, SettingsCategory.Info, SettingsCategory.Network), false),
    Diagnostics("nexus.settings.group.diagnostics", "⊕", listOf(SettingsCategory.OnScreen), false),
}

private val SectionByCategory = mapOf(
    SettingsCategory.General to SettingsSection(SettingsCategory.General, "tab.app", "⌂"),
    SettingsCategory.Info to SettingsSection(SettingsCategory.Info, "tab.info", "ⓘ"),
    SettingsCategory.Performance to SettingsSection(SettingsCategory.Performance, "tab.performance", "↯"),
    SettingsCategory.Graphics to SettingsSection(SettingsCategory.Graphics, "tab.renderer", "◫"),
    SettingsCategory.Audio to SettingsSection(SettingsCategory.Audio, "tab.audio", "♫"),
    SettingsCategory.Controls to SettingsSection(SettingsCategory.Controls, "tab.controls", "⌁"),
    SettingsCategory.Hotkeys to SettingsSection(SettingsCategory.Hotkeys, "tab.hotkeys", "⌘"),
    SettingsCategory.Skins to SettingsSection(SettingsCategory.Skins, "tab.skins", "◈"),
    SettingsCategory.Network to SettingsSection(SettingsCategory.Network, "tab.network", "◎"),
    SettingsCategory.OnScreen to SettingsSection(SettingsCategory.OnScreen, "tab.overlay", "⊕"),
    SettingsCategory.Advanced to SettingsSection(SettingsCategory.Advanced, "tab.fixes", "⌘"),
    SettingsCategory.Patches to SettingsSection(SettingsCategory.Patches, "tab.patches", "✦"),
)

private fun settingsSections() = SettingsGroup.entries.flatMap { g -> g.categories.mapNotNull { SectionByCategory[it] } }

internal fun groupOf(category: SettingsCategory): SettingsGroup? =
    SettingsGroup.entries.firstOrNull { category in it.categories }

/** Nexus2: whether Settings opens in Simple mode (profiles only). */
internal object NexusSettingsMode {
    private const val KEY = "nexus.settings.simple"
    fun isSimple(): Boolean = runCatching { com.armsx2.runtime.MainActivityRuntime.prefs.getBoolean(KEY, true) }.getOrDefault(true)
    fun setSimple(v: Boolean) {
        runCatching { com.armsx2.runtime.MainActivityRuntime.prefs.edit().putBoolean(KEY, v).apply() }
    }
}

@Composable
private fun CategoryContent(category: SettingsCategory, viewModel: SettingsViewModel) {
    when (category) {
        SettingsCategory.General -> AppTab()
        SettingsCategory.Info -> com.armsx2.ui.settings.InfoTab(viewModel.uiState.value.game)
        SettingsCategory.Performance -> PerformanceTab(viewModel.settings)
        SettingsCategory.Graphics -> RendererTab(viewModel.settings)
        SettingsCategory.Audio -> AudioTab(viewModel.settings)
        SettingsCategory.Controls -> PadTab(viewModel.settings)
        SettingsCategory.Hotkeys -> HotkeysTab(viewModel.settings)
        SettingsCategory.Network -> NetworkTab(viewModel.settings)
        SettingsCategory.OnScreen -> OverlayTab(viewModel.settings)
        SettingsCategory.Skins -> SkinsTab(viewModel.settings)
        SettingsCategory.Advanced -> FixesTab(viewModel.settings)
        SettingsCategory.Patches -> com.armsx2.ui.patches.PatchesSettingsTab(viewModel.uiState.value.game)
        SettingsCategory.About -> Unit
    }
}

@Composable
internal fun categoryTitle(category: SettingsCategory): String = when (category) {
    SettingsCategory.General -> str("tab.app")
    SettingsCategory.Info -> str("tab.info")
    SettingsCategory.Performance -> str("tab.performance")
    SettingsCategory.Graphics -> str("tab.renderer")
    SettingsCategory.Audio -> str("tab.audio")
    SettingsCategory.Controls -> str("tab.controls")
    SettingsCategory.Hotkeys -> str("tab.hotkeys")
    SettingsCategory.Network -> str("tab.network")
    SettingsCategory.OnScreen -> str("tab.overlay")
    SettingsCategory.Skins -> str("tab.skins")
    SettingsCategory.Advanced -> str("tab.fixes")
    SettingsCategory.Patches -> str("patches.dialog.patchesAndCheats")
    SettingsCategory.About -> str("about.title")
}


/**
 * Nexus2: the card of a game's own settings (the editor's `.dS-game`): cover, name, its genre in the game's colour, region
 * and the profile its values match; what a game page does, and the button back to every game's settings.
 */
@Composable
private fun NexusGameSettingsHeader(game: com.armsx2.GameInfo, settings: com.armsx2.config.Settings, onResetAll: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val genre = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.of(ctx, game.serial) }
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).clip(shape)
            .background(com.armsx2.ui.nexus.Aj.CardFill).border(1.dp, com.armsx2.ui.nexus.Aj.CardBorder, shape).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.armsx2.ui.common.GameCoverArt(
                game,
                Modifier.size(width = 56.dp, height = 80.dp).shadow(14.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    game.displayTitle(com.armsx2.EnglishTitles.enabled.value),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = com.armsx2.ui.nexus.Aj.Text,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (genre != null) com.armsx2.ui.nexus.AjChip(str(genre.labelKey), accent)
                    game.region?.let { com.armsx2.ui.nexus.AjChip(it) }
                    com.armsx2.ui.nexus.AjChip(str(com.armsx2.ui.settings.currentProfileKey(settings)))
                }
            }
        }
        Text(
            str("nexus.gameSettings.inherit"), Modifier.padding(top = 10.dp),
            fontSize = 13.sp, lineHeight = 18.sp, color = com.armsx2.ui.nexus.Aj.Muted, maxLines = 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        com.armsx2.ui.nexus.AjOutlineButton(
            str("nexus.gameSettings.resetAll"),
            Modifier.padding(top = 12.dp).controllerFocusable("settings.game.resetAll", RoundedCornerShape(14.dp), onConfirm = onResetAll),
            onClick = onResetAll,
        )
    }
}
