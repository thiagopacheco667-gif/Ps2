package com.armsx2.ui.home

import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.graphics.drawscope.rotate

import androidx.compose.foundation.gestures.detectHorizontalDragGestures

import androidx.compose.ui.input.pointer.pointerInput

import kotlin.math.roundToInt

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
import androidx.compose.ui.draw.drawBehind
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
            com.armsx2.ui.nexus.NexusCoverCard(game, Modifier.width(96.dp).aspectRatio(0.7f), radius = 14.dp, elevation = 18.dp)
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
        com.armsx2.ui.nexus.NexusCoverCard(game, Modifier.fillMaxHeight().aspectRatio(0.7f), radius = 12.dp, elevation = 14.dp)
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
private fun CoverCarousel(all: List<GameInfo>, forceEn: Boolean, height: androidx.compose.ui.unit.Dp, showTitle: Boolean, titleLines: Int = 1, onCentre: (GameInfo?) -> Unit = {}) {
    // Owner's design (11/12): the covers come from behind, in depth, like a corridor — the front one
    // big, the next ones smaller, darker and further up behind it. Five games at most; the last card
    // is "Ver todos", which opens the library where every game is.
    val games = remember(all) { all.take(HOME_CAROUSEL_LIMIT) }
    // A circle that stops (owner's request, 12/12): the games and a single "Ver todos" sit round one
    // ring; the last game played starts in front, two more to its right, the rest to its left, and
    // "Ver todos" at the back. Turning either way stops when "Ver todos" comes to the front.
    val order: List<GameInfo?> = remember(games) {
        games.take(1) + games.drop(1).take(2) + listOf<GameInfo?>(null) + games.drop(3).reversed()
    }
    val count = order.size
    val startAt = 0
    // How far it may turn: right until "Ver todos" (index maxRight), left until it again (-maxLeft).
    val maxRight = order.indexOf(null)
    val maxLeft = if (count <= 1) 0 else count - maxRight
    // A few more covers behind "Ver todos", blurred and dark so they read as "more games", not which.
    val extras = remember(all) { all.drop(HOME_CAROUSEL_LIMIT).take(3) }
    val scope = rememberCoroutineScope()
    val pos = remember(games) { androidx.compose.animation.core.Animatable(startAt.toFloat()) }
    // A ring (owner's request, 11/12): the covers loop, so there are covers on the left from the
    // start and the line never ends — "Ver todos" sits between the last game and the first.
    // Ends at "Ver todos", the last cover (owner's request, 11/12): no loop.
    val centre by remember(count) { derivedStateOf { Math.floorMod(pos.value.roundToInt(), count) } }
    // Where slot [i] is from the front, the short way round the ring (in -count/2 .. count/2).
    fun ringOffset(i: Int, at: Float): Float {
        var k = (i - at) % count
        if (k >= count / 2f) k -= count
        if (k < -count / 2f) k += count
        return k
    }
    var lastCentre by remember { mutableStateOf(-1) }
    LaunchedEffect(centre) {
        if (lastCentre >= 0 && centre != lastCentre) com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.CAROUSEL)
        lastCentre = centre
        onCentre(order.getOrNull(centre))
    }
    // Settling is a soft spring carrying the finger's speed, so a swipe glides round the orbit and
    // eases into place (owner: "uma transição mais suave").
    val settle = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.92f, stiffness = 90f)
    val goTo: (Int) -> Unit = { i ->
        // The nearest turn that shows slot i and stays between the two stops.
        val t = listOf(i, i - count, i + count).filter { it in -maxLeft..maxRight }.minByOrNull { kotlin.math.abs(it - pos.value) } ?: 0
        scope.launch { pos.animateTo(t.toFloat(), settle) }
    }
    val tracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val titleH = if (!showTitle) 0.dp else if (titleLines > 1) 44.dp else 30.dp
        val rowH = height - titleH - 4.dp
        val itemW = (rowH * 0.66f).coerceAtMost(maxWidth * 0.55f)
        val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.toPx() }
        Column {
            Box(
                Modifier.fillMaxWidth().height(rowH)
                    .pointerInput(count) {
                        detectHorizontalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                val v = -tracker.calculateVelocity().x / (widthPx * 0.45f)
                                val target = (pos.value + v * 0.18f).roundToInt().coerceIn(-maxLeft, maxRight).toFloat()
                                scope.launch { pos.animateTo(target, settle, initialVelocity = v) }
                            },
                            onDragCancel = { scope.launch { pos.animateTo(pos.value.roundToInt().coerceIn(-maxLeft, maxRight).toFloat(), settle) } },
                        ) { change, dx ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch { pos.snapTo((pos.value - dx / (widthPx * 0.45f)).coerceIn(-maxLeft - 0.35f, maxRight + 0.35f)) }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // Orbital 2D (owner's spec, 11/12): every cover rides an imaginary ellipse round the
                // centre — flat and front-on always (no 3D tilt), only moved, scaled, faded and, far
                // away, softly blurred. Previous covers sit to the left, next ones to the right; the
                // front one is the largest. The extra covers past "Ver todos" ride the same ellipse,
                // blurred so they read as "more games", not which.
                // Blurred covers round the real ones: two on the left from the start (so the orbit is
                // never empty there) and three after "Ver todos" — the rest of the library, unreadable.
                for (slot in 0 until count) {
                    val i = slot
                    val k = ringOffset(slot, pos.value)
                    if (k < -3.2f || k > 3.2f) continue
                    // Covers past "Ver todos" (round the back of the circle, beyond where it stops): a light,
                    // natural blur and a touch darker (owner, 12/12), pushed a little further out.
                    val at = pos.value + k
                    val beyond = (maxOf(at - maxRight, -maxLeft - at, 0f)).coerceAtMost(1f)
                    val shape = RoundedCornerShape(14.dp)
                    val isAll = order[i] == null
                    val isExtra = false
                    val theta = k * 0.62f
                    val front = (kotlin.math.cos(theta) + 1f) / 2f
                    val far = kotlin.math.abs(k)
                    // The front cover "floats" (owner's choice in the editor, 12/12): it rises a little, casts
                    // a large soft shadow all round and gets a light rim, so the covers behind read as clearly
                    // behind — its edge is a step in depth, not a line across the next cover.
                    val lift = ((1f - far * 2f).coerceIn(0f, 1f)).let { it * it * (3f - 2f * it) }
                    if (lift > 0.01f) {
                        Box(
                            Modifier.zIndex(front * 10f - 0.05f).size(itemW + 64.dp, itemW / 0.7f + 64.dp)
                                .graphicsLayer {
                                    translationX = kotlin.math.sin(theta) * widthPx * 0.40f
                                    translationY = (1f - kotlin.math.cos(theta)) * (itemW / 0.7f).toPx() * 0.10f + (14f - 10f) * lift * density
                                    val sc = 0.52f + 0.48f * front * front
                                    scaleX = sc; scaleY = sc
                                }
                                .drawBehind {
                                    // A soft shadow made of stacked rounded rects (no blur needed, any Android).
                                    val steps = 12
                                    for (n in 0 until steps) {
                                        val inset = (32.dp.toPx() * n) / steps
                                        drawRoundRect(Color.Black.copy(alpha = 0.075f * lift),
                                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx() + 32.dp.toPx() - inset))
                                    }
                                },
                        )
                    }
                    Box(
                        Modifier.zIndex(front * 10f).width(itemW).aspectRatio(0.7f)
                            .graphicsLayer {
                                // Past "Ver todos" a little further out to the side (owner, 12/12): they peek in less.
                                translationX = kotlin.math.sin(theta) * widthPx * 0.40f + beyond * widthPx * 0.16f * kotlin.math.sign(k)
                                // The front cover a little above the side ones (owner, 12/12): the sides sit lower.
                                translationY = (1f - kotlin.math.cos(theta)) * size.height * 0.10f - 10.dp.toPx() * lift
                                val sc = 0.52f + 0.48f * front * front
                                scaleX = sc; scaleY = sc
                                alpha = (if (far > 2.2f) (3.2f - far) else 1f).coerceIn(0f, 1f) * (if (isExtra) 0.8f else 1f)
                                shadowElevation = (14f + 18f * lift) * density * front
                                this.shape = shape
                                clip = true
                            }

                            // Where covers overlap, the one behind fades out towards the centre instead of
                            // showing a hard edge (owner: "mais degradê").
                            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                // No hard seam (design review, 12/12): (1) the front-most cover is never faded,
                                // so the one behind can't show through it as a ghost; the fade only grows on a
                                // cover as it goes behind its neighbour (|k| 0.45 -> 0.85). (2) Where it fades, its
                                // edge starts fully clear and eases in over a third of its width (smoothstep),
                                // instead of a straight band that left a visible line.
                                val ak = kotlin.math.abs(k)
                                val amt = ((ak - 0.45f) / 0.4f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                                if (amt > 0.01f) {
                                    val ss = { t: Float -> t * t * (3f - 2f * t) }
                                    val stops = listOf(0f, 0.08f, 0.16f, 0.24f, 0.33f)
                                    val a = { t: Float -> Color.Black.copy(alpha = 1f - amt * (1f - ss(t / 0.33f))) }
                                    val brush = if (k > 0) Brush.horizontalGradient(*stops.map { it to a(it) }.toTypedArray(), 1f to Color.Black)
                                        else Brush.horizontalGradient(0f to Color.Black, *stops.reversed().map { (1f - it) to a(it) }.toTypedArray())
                                    drawRect(brush, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                                }
                                // A light rim and a thin top highlight on the floating front cover.
                                if (lift > 0.01f) {
                                    drawRoundRect(Color(0xFFAAD2FF).copy(alpha = 0.45f * lift), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                                    drawLine(Color.White.copy(alpha = 0.25f * lift), androidx.compose.ui.geometry.Offset(14.dp.toPx(), 1.dp.toPx()),
                                        androidx.compose.ui.geometry.Offset(size.width - 14.dp.toPx(), 1.dp.toPx()), 1.dp.toPx())
                                }
                            }
                            .padFocusRing(shape)
                            .clip(shape)
                            .clickable(enabled = !isExtra) {
                                if (i != centre) goTo(i)
                                else if (isAll) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.selectTab(com.armsx2.navigation.MainTab.Library) }
                                else { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.openFrom(AppRoute.GameDetail(order[i]!!)) }
                            },
                    ) {
                        if (isAll) {
                            // "Ver todos" (owner's choice in the editor, 12/12: fanned covers): its own solid
                            // night-blue face with a fine edge, a fan of four of the library's covers and the
                            // real count. No transparency, so the covers behind no longer show through.
                            Column(
                                Modifier.fillMaxSize()
                                    .background(Brush.linearGradient(listOf(Color(0xFF132A57), Color(0xFF0C1730), Color(0xFF081127)),
                                        start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset.Infinite))
                                    .border(1.dp, Blue.copy(alpha = 0.38f), shape),
                                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                BoxWithConstraints(Modifier.fillMaxWidth(0.66f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    val cw = maxWidth * 0.56f
                                    val fan = all.take(4)
                                    listOf(-16f, -6f, 4f, 14f).forEachIndexed { n, deg ->
                                        val g = fan.getOrNull(n)
                                        Box(
                                            Modifier.width(cw).aspectRatio(0.7f)
                                                .graphicsLayer {
                                                    rotationZ = deg
                                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1.2f)
                                                    shadowElevation = 6f * density
                                                    this.shape = RoundedCornerShape(5.dp)
                                                    clip = true
                                                }
                                                .background(listOf(Color(0xFF2B4E9A), Color(0xFF3D6FD1), Color(0xFF4566A8), Color(0xFF5C86D6))[n])
                                                .border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(5.dp)),
                                        ) {
                                            if (g != null) GameCoverArt(g, Modifier.fillMaxSize(), whole = true)
                                            else Box(Modifier.fillMaxWidth().fillMaxHeight(0.12f).background(Color(0xFF0B0B0D)))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(str("nexus.home.seeAll"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEAF2FF))
                                Text(str("nexus.home.library.count").replace("{n}", all.size.toString()), fontSize = 11.sp, color = Color(0xFFA9BBDA))
                            }
                        } else {
                            GameCoverArt(order[i]!!, if (beyond > 0.01f) Modifier.fillMaxSize().blur((3f * beyond).dp) else Modifier.fillMaxSize(), whole = true)
                        }
                        // The ones further round the orbit sink into the dark; those past "Ver todos" more.
                        val dim = ((1f - front) * 0.95f + 0.12f * beyond).coerceAtMost(0.88f)
                        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color(0xFF050B1C).copy(alpha = dim)))
                    }
                }
            }
            if (showTitle) Text(
                order.getOrNull(centre)?.displayTitle(forceEn) ?: str("nexus.home.seeAll"),
                fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFDDE3F5),
                maxLines = titleLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().height(titleH - 2.dp).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            )
        }
    }
}

/** How many games the Home's carousel shows before "Ver todos" (owner's choice, 11/12). */
private const val HOME_CAROUSEL_LIMIT = 5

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
    // 2nd round (editor 5ZhNKg97GGc8mYZED7pNsz): one strip without boxes — disc at the left, a thin
    // vertical divider, the clock at the right.
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 10.dp)
            .height(if (wide) 72.dp else 92.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (last != null) {
            DiscCard(last, wide, Modifier.weight(1.25f).fillMaxHeight())
            Box(
                Modifier.padding(horizontal = 12.dp).width(1.dp).fillMaxHeight(0.62f)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF8CC0FF).copy(alpha = 0.22f), Color.Transparent)))
            )
        }
        ClockCard(wide, Modifier.weight(1f).fillMaxHeight())
    }
}

/** The last game's cover cut into a disc, spinning slowly. Decorative only (owner's request): no tap. */
@Composable
private fun DiscCard(game: GameInfo, wide: Boolean, modifier: Modifier) {
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "disc")
    // Read in the draw phase only (NexusDisc's graphicsLayer): the spin never recomposes the strip.
    val angle = spin.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "disc-angle",
    )
    val disc = if (wide) 52.dp else 58.dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // Contact shadow: a soft oval under the disc, so it sits on the floor instead of floating.
        Box(
            Modifier.size(disc).drawBehind {
                val w = size.width * 0.86f
                val h = size.height * 0.16f
                drawOval(
                    Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), center = Offset(size.width / 2f, size.height + h * 0.1f), radius = w / 2f),
                    topLeft = Offset((size.width - w) / 2f, size.height - h * 0.4f),
                    size = androidx.compose.ui.geometry.Size(w, h),
                )
            },
        ) { com.armsx2.ui.nexus.NexusDisc(game, disc, { angle.value }) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.disc.ready").uppercase(), fontSize = 9.sp, letterSpacing = 2.6.sp, color = LabelBlue, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(game.displayTitle(com.armsx2.EnglishTitles.enabled.value), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("PlayStation 2", fontSize = 10.sp, letterSpacing = 0.6.sp, color = Color(0xFF8FA3C4), maxLines = 1)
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
        modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(time, fontSize = if (wide) 28.sp else 34.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = 1.5.sp, color = Color(0xFFEAF2FF), maxLines = 1)
        Text(date, fontSize = 9.sp, letterSpacing = 2.6.sp, color = Color(0xFFA9BEDF), maxLines = 1)
        battery?.let { (pct, c) ->
            Text("$pct%  ·  $c °C", fontSize = 11.sp, color = Color(0xFF8FA3C4), maxLines = 1, modifier = Modifier.padding(top = 3.dp))
        }
    }
}
