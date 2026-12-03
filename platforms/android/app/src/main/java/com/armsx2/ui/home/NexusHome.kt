package com.armsx2.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.armsx2.ui.nexus.bootLogoTarget
import com.armsx2.ui.nexus.bootNameTarget
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.MainTab
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.common.padFocusRing
import com.armsx2.ui.nexus.NexusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

// "PS2 clássico" (approved preview): night blue, blue glass, white type, nearly square corners.
private val Violet = Color(0xFFB4D2FF)
private val Blue = Color(0xFF8CC0FF)
private val Navy = Color(0xFF02060F)
private val PanelFill = Color(0xFF285096).copy(alpha = 0.22f)
private val PanelEdge = Color(0xFF96C3FF).copy(alpha = 0.30f)
private val GlassFill = Color(0xFF78AAFF).copy(alpha = 0.20f)
private val GlassEdge = Color(0xFFB4D2FF).copy(alpha = 0.70f)
private val LabelBlue = Color(0xFF8FB6F0)

/**
 * Nexus2 Home, console style: compact header, the "Continue playing" panel, a carousel of the
 * library's covers with the centred one raised, four quick panels and the bar below. Every figure
 * is real (library, PlayTime, the memory card folder, RetroAchievements session, BIOS/core checks).
 * Nothing animates on its own: the background is drawn once, motion only follows the player.
 */
@Composable
internal fun NexusHome(
    viewModel: HomeViewModel,
    shown: List<GameInfo>,
    recents: List<GameInfo>,
    initialized: Boolean,
    forceEn: Boolean,
    firstFocus: FocusRequester,
) {
    val last = recents.firstOrNull()
    // Carousel: the recently played first (most recent first), then the rest of the library.
    val carousel = remember(shown, recents) {
        (recents + shown.sortedBy { it.sortKey(forceEn) }).distinctBy { it.uri.toString() }.take(30)
    }
    // The game in the middle of the cover row: the disc below shows it.
    var centred by remember { mutableStateOf<GameInfo?>(null) }
    // Opening right after the boot logo: the header is where the logo lands, so it stays put.
    val flyIn = remember { com.armsx2.ui.nexus.NexusBoot.active.value }

    BoxWithConstraints(Modifier.fillMaxSize().background(Navy)) {
        HomeBackdrop(last, Modifier.fillMaxSize())
        // Landscape (the app's default): the reference layout — continue panel left, covers right,
        // the four panels in one row. Sizes come from the height actually available, so it fits a
        // phone on its side without scrolling.
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            // The middle row takes exactly what the header and the panels leave (weight), and the
            // carousel sizes its covers from that measured height: nothing is cut on a short screen.
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                Box(if (flyIn) Modifier else Modifier.entrance(0, Enter.Down)) { HomeHeader(viewModel, compact = true) }
                Row(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(0.42f).fillMaxHeight().entrance(1, Enter.Left)) {
                        if (last != null) {
                            WideContinuePanel(last, forceEn, Modifier.focusRequester(firstFocus)) { viewModel.launch(last) }
                        } else if (initialized) {
                            EmptyPanel(libraryEmpty = shown.isEmpty(), Modifier.focusRequester(firstFocus), wide = true)
                        }
                    }
                    BoxWithConstraints(Modifier.weight(0.58f).fillMaxHeight().entrance(2, Enter.Zoom), contentAlignment = Alignment.Center) {
                        if (carousel.isNotEmpty()) CoverCarousel(carousel, forceEn, height = maxHeight, showTitle = true) { centred = it }
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalWideHome provides true) {
                    if (initialized) Box(Modifier.entrance(3, Enter.Up)) { HomeBottomCards(centred ?: last, wide = true) }
                }
            }
            return@BoxWithConstraints
        }
        // Portrait: the whole height is used. Header and the continue panel take what they need, the
        // carousel takes everything left between them and the four panels (weight), measured.
        Column(
            Modifier.fillMaxSize().widthIn(max = 900.dp).align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Box(if (flyIn) Modifier else Modifier.entrance(0, Enter.Down)) { HomeHeader(viewModel) }
            Box(Modifier.entrance(1, Enter.Left)) {
                if (last != null) {
                    ContinuePanel(last, forceEn, Modifier.focusRequester(firstFocus)) { viewModel.launch(last) }
                } else if (initialized) {
                    EmptyPanel(libraryEmpty = shown.isEmpty(), Modifier.focusRequester(firstFocus))
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp).entrance(2, Enter.Zoom), contentAlignment = Alignment.Center) {
                // Below ~160 dp a cover row stops reading as one; the panels keep the space then.
                if (carousel.isNotEmpty() && maxHeight >= 160.dp) {
                    CoverCarousel(carousel, forceEn, height = maxHeight.coerceAtMost(460.dp), showTitle = true, titleLines = 2) { centred = it }
                }
            }
            if (initialized) Box(Modifier.entrance(3, Enter.Up)) { HomeBottomCards(centred ?: last, wide = false) }
        }
    }
}

/** How each part of the Home arrives when it opens: the header drops in, the continue panel slides
 *  from the left, the covers grow into place, the disc and clock rise from below — one after the
 *  other. Only alpha/translation/scale on the layer (no relayout), once per opening, under a second. */
private enum class Enter { Down, Left, Zoom, Up }

@Composable
private fun Modifier.entrance(step: Int, style: Enter): Modifier {
    val a = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        com.armsx2.ui.nexus.NexusBoot.awaitHome()
        kotlinx.coroutines.delay(60L + step * 120L)
        a.animateTo(1f, tween(if (style == Enter.Zoom) 620 else 520, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        val v = a.value
        val r = 1f - v
        alpha = v
        when (style) {
            Enter.Down -> translationY = -r * 28.dp.toPx()
            Enter.Left -> translationX = -r * 70.dp.toPx()
            Enter.Zoom -> { val k = 0.82f + 0.18f * v; scaleX = k; scaleY = k }
            Enter.Up -> translationY = r * 56.dp.toPx()
        }
    }
}

/** The game page's look: a night-blue gradient, and the last game's cover enlarged and blurred at
 *  the top, fading into it. Static. */
@Composable
private fun HomeBackdrop(last: GameInfo?, modifier: Modifier) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF0A1F47), Color(0xFF050E24), Color(0xFF02060F))))) {
        if (last != null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.55f)) {
                GameCoverArt(last, Modifier.fillMaxSize().blur(24.dp).graphicsLayer { alpha = 0.55f })
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x66050E24), Color(0xD9050E24), Color(0xFF050E24))),
                    ),
                )
            }
        }
    }
}

/** Logo + NEXUS2 on the left; search, controllers, achievements, clock and battery on the right. */
@Composable
private fun HomeHeader(viewModel: HomeViewModel, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val placeholder = str("nexus.home.search")
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = if (compact) 4.dp else 10.dp, bottom = if (compact) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.armsx2.ui.nexus.BootTargetsLifecycle()
        // The same 3D N the boot clip shows (it flies here at launch), on a black tile.
        Box(
            Modifier.size(if (compact) 32.dp else 38.dp).bootLogoTarget().clip(RoundedCornerShape(10.dp)).background(Color.Black)
                .padding(com.armsx2.ui.nexus.BootLogoPad),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.boot3d_n_land), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFE8ECF7))) { append("NEXUS") }
                withStyle(SpanStyle(color = Color(0xFF7FB3FF), fontWeight = FontWeight.Medium)) { append("2") }
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 6.sp,
            modifier = Modifier.weight(1f).bootNameTarget(),
            maxLines = 1,
        )
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(PanelFill)
                .border(1.dp, PanelEdge, RoundedCornerShape(50))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderIcon(R.drawable.ic_nx_search, str("nexus.home.search")) {
                UiNavigator.selectTab(MainTab.Library)
                LibraryKeyboard.open(viewModel.state.value.query, viewModel::setQuery, placeholder)
            }
            HeaderIcon(R.drawable.ic_nx_pad, str("nexus.home.h.controls")) { UiNavigator.openFrom(AppRoute.ControllerManager) }
            HeaderIcon(R.drawable.ic_trophy, str("nexus.home.h.achievements")) { UiNavigator.selectTab(MainTab.Achievements) }
            if (compact) {
                Spacer(Modifier.width(4.dp))
                com.armsx2.ui.common.LibraryStatusCluster(compact = true)
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun HeaderIcon(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.size(38.dp).padFocusRing(shape).clip(shape)
            .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = Color(0xFFDDE3F5), modifier = Modifier.size(19.dp))
    }
}

/** True inside the landscape (console) layout. */
private val LocalWideHome = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The continue-playing area: no frame, just a soft glow of blue that fades out downwards. */
private fun Modifier.softPanel() = this.clip(RoundedCornerShape(18.dp)).background(
    Brush.verticalGradient(listOf(Color(0xFF3C6EC8).copy(alpha = 0.20f), Color(0xFF285096).copy(alpha = 0.06f), Color.Transparent)),
)

/** Glass panel: dark, moderately transparent, thin edge. */
private fun Modifier.panel(shape: RoundedCornerShape = RoundedCornerShape(6.dp)) =
    this.clip(shape).background(PanelFill).border(1.dp, PanelEdge, shape)

/** CONTINUE PLAYING: the last game really played, its last session, its own time, two actions. */
@Composable
private fun ContinuePanel(game: GameInfo, forceEn: Boolean, focus: Modifier, onPlay: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    PlayTime.revision.value
    val lastSession = PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial))
    val played = PlayTime.formatPlayed(PlayTime.playedSeconds(game.serial))
    val running = MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).softPanel().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_nx_play), null, tint = Blue, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(8.dp))
            Text(str("nexus.home.continue").uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, color = LabelBlue)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            val shape = RoundedCornerShape(12.dp)
            GameCoverArt(game, Modifier.width(128.dp).aspectRatio(0.7f), whole = true)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    game.displayTitle(forceEn), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
                    color = colors.onBackground, maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                if (lastSession.isNotEmpty()) InfoLine(R.drawable.ic_nx_refresh, str("nexus.home.lastSession").replace("{date}", lastSession))
                if (played.isNotEmpty()) {
                    // Tapping the time opens the play history.
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { UiNavigator.openFrom(AppRoute.Stats) }) {
                        InfoLine(R.drawable.ic_nx_gauge, str("nexus.home.timeInGame").replace("{time}", played))
                    }
                }
                if (running) {
                    Spacer(Modifier.height(6.dp))
                    com.armsx2.ui.nexus.NexusChip(str("nexus.home.running"))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bshape = RoundedCornerShape(16.dp)
            Row(
                focus.weight(1f).height(48.dp).padFocusRing(bshape).clip(bshape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF4F86E0).copy(alpha = 0.55f), Color(0xFF2F5CB0).copy(alpha = 0.40f))))
                    .clickable {
                        com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                        if (running) com.armsx2.ui.WindowImpl.showLibrary.value = false else onPlay()
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            val ishape = RoundedCornerShape(16.dp)
            Box(
                Modifier.size(48.dp).padFocusRing(ishape).clip(ishape).background(Color(0xFF3C6EC8).copy(alpha = 0.18f))
                    .clickable { UiNavigator.openFrom(AppRoute.GameDetail(game)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_nx_info), str("nexus.home.details"), tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Landscape CONTINUE PLAYING: the cover the panel's full height, details and the two actions beside it. */
@Composable
private fun WideContinuePanel(game: GameInfo, forceEn: Boolean, focus: Modifier, onPlay: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    PlayTime.revision.value
    val lastSession = PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial))
    val played = PlayTime.formatPlayed(PlayTime.playedSeconds(game.serial))
    val running = MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    Row(Modifier.fillMaxSize().softPanel().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(10.dp)
        GameCoverArt(game, Modifier.fillMaxHeight().aspectRatio(0.7f), whole = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_nx_play), null, tint = Blue, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(str("nexus.home.continue").uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, color = LabelBlue, maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                Text(game.displayTitle(forceEn), fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                if (lastSession.isNotEmpty()) InfoLine(R.drawable.ic_nx_refresh, lastSession, oneLine = true)
                if (played.isNotEmpty()) {
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable { UiNavigator.openFrom(AppRoute.Stats) }) {
                        InfoLine(R.drawable.ic_nx_gauge, str("nexus.home.timeInGame").replace("{time}", played), oneLine = true)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val bshape = RoundedCornerShape(16.dp)
                Row(
                    focus.weight(1f).height(38.dp).padFocusRing(bshape).clip(bshape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF4F86E0).copy(alpha = 0.55f), Color(0xFF2F5CB0).copy(alpha = 0.40f))))
                        .clickable {
                            com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                            if (running) com.armsx2.ui.WindowImpl.showLibrary.value = false else onPlay()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                }
                Spacer(Modifier.width(6.dp))
                val ishape = RoundedCornerShape(16.dp)
                Box(
                    Modifier.size(38.dp).padFocusRing(ishape).clip(ishape).background(Color(0xFF3C6EC8).copy(alpha = 0.18f))
                        .clickable { UiNavigator.openFrom(AppRoute.GameDetail(game)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_nx_info), str("nexus.home.details"), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun InfoLine(@DrawableRes icon: Int, text: String, oneLine: Boolean = false) {
    Row(Modifier.padding(vertical = if (oneLine) 1.dp else 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = Color(0xFF9AA6C8), modifier = Modifier.size(if (oneLine) 12.dp else 14.dp))
        Spacer(Modifier.width(if (oneLine) 6.dp else 8.dp))
        Text(
            text, fontSize = if (oneLine) 12.sp else 13.sp, lineHeight = 16.sp, color = Color(0xFFC9D1E8),
            maxLines = if (oneLine) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** No game played yet: a calm panel that leads to the library. */
@Composable
private fun EmptyPanel(libraryEmpty: Boolean, focus: Modifier, wide: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Column(
        (if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp))
            .panel().padding(if (wide) 14.dp else 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(R.drawable.nexus_logo), null, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
        Spacer(Modifier.height(12.dp))
        Text(str(if (libraryEmpty) "nexus.home.empty.title" else "nexus.home.noHistory.title"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(str(if (libraryEmpty) "nexus.home.empty.body" else "nexus.home.noHistory.body"), fontSize = 13.sp, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        val bshape = RoundedCornerShape(16.dp)
        Text(
            str(if (libraryEmpty) "nexus.home.addGames" else "nexus.home.openLibrary"),
            modifier = focus.padFocusRing(bshape).clip(bshape).background(Brush.verticalGradient(listOf(Color(0xFF4F86E0).copy(alpha = 0.55f), Color(0xFF2F5CB0).copy(alpha = 0.40f))))
                .clickable { UiNavigator.selectTab(MainTab.Library) }.padding(horizontal = 28.dp, vertical = 12.dp),
            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White,
        )
    }
}

/**
 * The covers row: snaps to a cover, the one nearest the centre is raised and lit. Tapping the
 * centred cover opens the game; tapping another brings it to the centre. Covers load on demand
 * through the app's image cache.
 */
@Composable
private fun CoverCarousel(games: List<GameInfo>, forceEn: Boolean, height: androidx.compose.ui.unit.Dp, showTitle: Boolean, titleLines: Int = 1, onCentre: (GameInfo?) -> Unit = {}) {
    // Covers start at the left margin; the selected one is the cover at that start.
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val fling = rememberSnapFlingBehavior(state, androidx.compose.foundation.gestures.snapping.SnapPosition.Start)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val titleH = if (!showTitle) 0.dp else if (titleLines > 1) 44.dp else 30.dp
        val rowH = height - titleH - 4.dp
        // Small enough that the neighbours show whole (three covers across an upright phone).
        val itemW = (rowH * 0.72f).coerceAtMost(maxWidth / 2.7f)
        val startPad = 14.dp
        // Room after the last cover so it too can reach the start.
        val endPad = (maxWidth - itemW - startPad).coerceAtLeast(0.dp)
        // Index of the cover nearest the centre, from the layout the row already computed.
        val centre by remember {
            derivedStateOf {
                val info = state.layoutInfo
                // Offsets count from the start of the content (after the start padding).
                info.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index ?: 0
            }
        }
        // A soft tick each time a new cover settles in the centre while swiping (not on first show).
        var lastCentre by remember { mutableStateOf(-1) }
        LaunchedEffect(centre) {
            if (lastCentre >= 0 && centre != lastCentre) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.NAV)
            lastCentre = centre
            onCentre(games.getOrNull(centre))
        }
        Column {
            LazyRow(
                state = state,
                flingBehavior = fling,
                contentPadding = PaddingValues(start = startPad, end = endPad),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(rowH),
            ) {
                itemsIndexed(games, key = { _, g -> g.uri.toString() }) { index, game ->
                    val selected = index == centre
                    val scale by animateFloatAsState(if (selected) 1f else 0.86f, tween(220), label = "cover-scale")
                    val glow by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "cover-glow")
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        Modifier.width(itemW).aspectRatio(0.7f)
                            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = 0.55f + 0.45f * (0.3f + 0.7f * glow) }
                            .padFocusRing(shape)
                            .clip(shape)
                            .clickable {
                                if (selected) {
                                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                                    UiNavigator.openFrom(AppRoute.GameDetail(game))
                                } else {
                                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.NAV)
                                    scope.launch { state.animateScrollToItem(index) }
                                }
                            },
                    ) {
                        // The selected cover: a soft blue light behind it, not a frame around it.
                        Box(
                            Modifier.fillMaxSize().graphicsLayer { alpha = glow }
                                .background(Brush.radialGradient(listOf(Blue.copy(alpha = 0.45f), Color.Transparent))),
                        )
                        GameCoverArt(game, Modifier.fillMaxSize(), whole = true)
                    }
                }
            }
            // The centred cover's title.
            if (showTitle) Text(
                games.getOrNull(centre)?.displayTitle(forceEn).orEmpty(),
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFDDE3F5),
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth().height(titleH - 2.dp).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            )
        }
    }
}

/** Four quick panels: collection, memory cards, achievements, system — each a real figure. */
@Composable
private fun QuickPanels(shown: List<GameInfo>, oneRow: Boolean) {
    val context = LocalContext.current
    PlayTime.revision.value
    com.armsx2.RaSession.revision.intValue
    // Memory cards in the app's cards folder (files and folder cards), read off the main thread.
    val cards by produceState<Int?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                com.armsx2.MemoryCardBackup.cardsDir(context).listFiles()?.count { f ->
                    (f.isFile && f.name.endsWith(".ps2", ignoreCase = true)) || f.isDirectory
                } ?: 0
            }.getOrNull()
        }
    }
    // Unlocks recorded while games ran (RetroAchievements' own figures), summed over the library.
    val unlocked = remember(shown, PlayTime.revision.value) {
        shown.mapNotNull { g -> g.serial?.uppercase() }.distinct().mapNotNull { PlayTime.achievements(it) }
    }
    val raUser by produceState<String?>(null, com.armsx2.RaSession.revision.intValue) {
        value = withContext(Dispatchers.IO) { com.armsx2.RaSession.user() }
    }
    val biosOk = MainActivityRuntime.bios.value?.let { File(it).isFile } == true
    val core = MainActivityRuntime.nativeReady.value
    val sysText = when {
        !biosOk -> str("nexus.home.bios.missing")
        !core -> str("nexus.home.core.starting")
        shown.isEmpty() -> str("nexus.home.q.noGames")
        else -> str("nexus.home.sys.ready")
    }
    val na = str("nexus.ingame.notAvailable")
    val panels: List<@Composable (Modifier) -> Unit> = listOf(
        { m -> QuickPanel(R.drawable.ic_nx_card, str("nexus.home.q.cards"),
            cards?.let { str(if (it == 1) "nexus.home.q.card1" else "nexus.home.q.cardsN").replace("{n}", it.toString()) } ?: na,
            null, m) { UiNavigator.openFrom(AppRoute.MemoryCardManager()) } },
        { m -> QuickPanel(R.drawable.ic_trophy, str("nexus.home.q.achievements"),
            when {
                raUser == null -> str("nexus.home.q.raOff")
                unlocked.isEmpty() -> str("nexus.home.q.raNone")
                else -> str("nexus.home.q.raN").replace("{n}", unlocked.sumOf { it.softcore }.toString())
            },
            null, m) { UiNavigator.selectTab(MainTab.Achievements) } },
        { m -> QuickPanel(R.drawable.ic_nx_settings, str("nexus.home.system"), sysText,
            null, m) { UiNavigator.selectTab(MainTab.Settings) } },
    )
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = if (oneRow) 4.dp else 6.dp, bottom = if (oneRow) 8.dp else 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(if (oneRow) 10.dp else 8.dp)) {
            panels.forEach { it(Modifier.weight(1f).height(if (oneRow) 56.dp else 104.dp)) }
        }
    }
}

@Composable
private fun QuickPanel(@DrawableRes icon: Int, title: String, value: String, dot: Color?, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    if (!LocalWideHome.current) {
        Column(
            modifier.padFocusRing(shape).softPanel()
                .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SUBMENU); onClick() }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF6E9CE6).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), null, tint = Color(0xFFB9C8FF), modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.height(6.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF4F5FA), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) {
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(dot))
                    Spacer(Modifier.width(4.dp))
                }
                Text(value, fontSize = 11.sp, color = Color(0xFFAEB7D3), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    Row(
        modifier.padFocusRing(shape).softPanel()
            .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SUBMENU); onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF6E9CE6).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), null, tint = Color(0xFFB9C8FF), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF4F5FA), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) {
                    Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(dot))
                    Spacer(Modifier.width(5.dp))
                }
                Text(value, fontSize = 12.sp, color = Color(0xFFAEB7D3), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Nexus2 (approved preview "Rodapé A"): the bottom of Home — the last game's disc, turning slowly,
 * and a PS2-style clock with the phone's battery and temperature. They replace the three shortcuts,
 * which repeated the bar. Both animate/refresh only while Home is on screen.
 */
@Composable
private fun HomeBottomCards(last: GameInfo?, wide: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)
            .height(if (wide) 78.dp else 138.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (last != null) DiscCard(last, wide, Modifier.weight(1f).fillMaxHeight())
        ClockCard(wide, Modifier.weight(1f).fillMaxHeight())
    }
}

/** The last game's cover cut into a disc, spinning slowly; a tap starts the game. */
@Composable
private fun DiscCard(game: GameInfo, wide: Boolean, modifier: Modifier) {
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "disc")
    val angle by spin.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "disc-angle",
    )
    val shape = RoundedCornerShape(18.dp)
    val disc = if (wide) 56.dp else 78.dp
    @Composable
    fun Disc() = Box(Modifier.size(disc), contentAlignment = Alignment.Center) {
        // A perfect circle: the clip stays still and the art turns inside it, enlarged so the box
        // art's spine and transparent edges fall outside the disc (they read as flat sides).
        val ctx = LocalContext.current
        val discUrl = remember(game.serial) { com.armsx2.DiscArt.urlFor(ctx, game.serial) }
        // The official disc scan when the set has this game (it has its own hub and PlayStation 2
        // print, so nothing is drawn over it); otherwise the box art made into a disc, as before.
        var official by remember(discUrl) { mutableStateOf(false) }
        Box(
            Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFF1A2236)),
        ) {
            if (!official) {
                GameCoverArt(
                    game,
                    Modifier.fillMaxSize().graphicsLayer { rotationZ = angle; scaleX = 1.45f; scaleY = 1.45f },
                )
            }
            if (discUrl != null) {
                coil.compose.AsyncImage(
                    model = discUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    onSuccess = { official = true },
                    modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle },
                )
            }
        }
        if (official) {
            // Only a soft light and a thin rim: the scan is the real disc.
            Box(
                Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), start = Offset.Zero, end = Offset(disc.value * 2f, disc.value * 2f))),
            )
            return@Box
        }
        // Light across the disc, then the hub.
        Box(
            Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape)
                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), start = Offset.Zero, end = Offset(disc.value * 2f, disc.value * 2f))),
        )
        // A real CD's centre: clear plastic hub (light, see-through), a thin dark stacking ring
        // at its edge, and a small hole (1/8 of the disc, as on a 120 mm disc) showing the panel.
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val c = center
            val d = size.minDimension
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFF2F5F9), Color(0xFFE1E6EE), Color(0xFFCCD3DE)), // solid white plastic: the art does not show through
                    center = c, radius = d * 0.19f,
                ),
                radius = d * 0.19f, center = c,
            )
            drawCircle(Color(0xFF1B2433).copy(alpha = 0.85f), radius = d * 0.19f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(d * 0.018f))
            drawCircle(Color.White, radius = d * 0.115f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(d * 0.016f))
            drawCircle(Color.White.copy(alpha = 0.22f), radius = d / 2f - d * 0.006f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(d * 0.012f))
            drawCircle(Color(0xFF0A1430), radius = d * 0.0625f, center = c)
            drawCircle(Color(0xFF8C97A8).copy(alpha = 0.7f), radius = d * 0.0625f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(d * 0.008f))
        }
    }
    val label = @Composable {
        Text(str("nexus.home.disc.ready").uppercase(), fontSize = 10.sp, letterSpacing = 3.sp, color = LabelBlue, maxLines = 1)
        Text(game.displayTitle(com.armsx2.EnglishTitles.enabled.value), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (wide) TextAlign.Start else TextAlign.Center)
    }
    if (wide) {
        Row(
            modifier.softPanel().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Disc()
            Spacer(Modifier.width(12.dp))
            Column { label() }
        }
    } else {
        Column(
            modifier.softPanel().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Disc()
            Spacer(Modifier.height(10.dp))
            label()
        }
    }
}

/** Big thin clock and date, the phone's battery and temperature, and whether it is a good time to play. */
@Composable
private fun ClockCard(wide: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableStateOf<Pair<Int, Int>?>(null) } // percent, °C
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            battery = runCatching {
                val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                val level = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                val temp = i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
                if (level < 0 || scale <= 0 || temp == Int.MIN_VALUE) null else (level * 100 / scale) to (temp / 10)
            }.getOrNull()
            // Wake at the next minute, not every second.
            kotlinx.coroutines.delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val time = remember(now) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now)) }
    val date = remember(now) { java.text.SimpleDateFormat("EEE · dd MMM", java.util.Locale.getDefault()).format(java.util.Date(now)).uppercase().replace(".", "") }
    Column(
        modifier.softPanel().padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(time, fontSize = if (wide) 28.sp else 40.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = 2.sp, color = Color(0xFFEAF2FF), maxLines = 1)
        Text(date, fontSize = 10.sp, letterSpacing = 3.sp, color = Color(0xFFA9BEDF), maxLines = 1)
        if (!wide) Spacer(Modifier.height(8.dp))
        battery?.let { (pct, c) ->
            Text("$pct%  ·  $c °C", fontSize = 12.sp, color = Color(0xFFCFE0FF), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
