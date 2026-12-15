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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.clipToBounds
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

/** Portrait Home sizes follow the screen's width like the approved editor (drawn at 390 dp wide):
 *  1 = the editor's size. Landscape keeps 1. */
private val LocalHomeU = androidx.compose.runtime.compositionLocalOf { 1f }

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
    var centreKnown by remember { mutableStateOf(false) }
    // The backdrop follows the inserted game once the shelf has settled (not while it turns).
    val inserted = if (centreKnown) centred else last
    var backdrop by remember { mutableStateOf(last) }
    LaunchedEffect(inserted?.uri, last?.uri) { kotlinx.coroutines.delay(450); backdrop = inserted ?: last }
    // Opening right after the boot logo: the header is where the logo lands, so it stays put.
    val flyIn = remember { com.armsx2.ui.nexus.NexusBoot.active.value }

    BoxWithConstraints(Modifier.fillMaxSize().background(Navy)) {
        androidx.compose.animation.Crossfade(backdrop, animationSpec = androidx.compose.animation.core.tween(450), label = "backdrop") { g ->
            HomeBackdrop(g, Modifier.fillMaxSize())
        }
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
                        if (carousel.isNotEmpty()) CoverCarousel(carousel, forceEn, height = maxHeight, showTitle = true) { centred = it; centreKnown = true }
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalWideHome provides true) {
                    if (initialized) Box(Modifier.entrance(3, Enter.Up)) { HomeBottomCards(centred ?: last, wide = true) }
                }
            }
            return@BoxWithConstraints
        }
        // Portrait: "Estante + Console" (owner's approval in editor XyVsJeS9Q2GgoRSsQJvzpV, 13/12). Under the
        // header: the shelf plaque, the lamp lighting the centre case, the shelf (centre case 192 dp on the
        // 443 dp editor phone, its reflection on the glass floor), and the console front. The case in the
        // middle of the shelf is the inserted game: the backdrop, the disc, the name and the button follow it.
        Column(
            Modifier.fillMaxSize().widthIn(max = 900.dp).align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Box(if (flyIn) Modifier else Modifier.entrance(0, Enter.Down)) { HomeHeader(viewModel, minimal = true) }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val k = minOf(maxWidth / 443.dp, maxHeight / 802.dp).coerceIn(0.7f, 1.6f)
                Column(Modifier.fillMaxSize()) {
                    // The brand climbs into the header row (only the search is there now) and fills the old plaque's room.
                    Box(Modifier.fillMaxWidth().height(110.dp * k), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.offset(y = (-14).dp * k).wrapContentHeight(Alignment.Top, unbounded = true).entrance(1, Enter.Down)) { BrandHero(k) }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val itemW = 192.dp * k
                        val e = itemW / 132f
                        val floor = 58.dp * k                       // room under the centre case for its reflection
                        if (carousel.isNotEmpty()) {
                            val room = (maxHeight - floor + e * 20f - 16.dp * k).coerceAtLeast(120.dp)
                            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = floor - e * 20f).entrance(2, Enter.Zoom)) {
                                // A clear gap between the covers (owner, 13/12): the side cases stand apart from the centre one.
                                CoverCarousel(carousel, forceEn, height = minOf(room, itemW * STAGE_PER_W), showTitle = false, maxItemW = itemW, near = 0.42f, step = 0.16f) {
                                    centred = it; centreKnown = true
                                }
                            }
                        }
                    }
                    if (initialized) Box(Modifier.entrance(3, Enter.Up)) {
                        val inserted = if (centreKnown) centred else last
                        if (carousel.isEmpty()) EmptyPanel(libraryEmpty = shown.isEmpty(), Modifier.focusRequester(firstFocus))
                        else ConsoleSlab(
                            inserted, isLast = inserted != null && inserted.uri == last?.uri, forceEn = forceEn, k = k,
                            focus = Modifier.focusRequester(firstFocus), onPlay = { viewModel.launch(it) }, library = carousel,
                        )
                    }
                    Spacer(Modifier.height(26.dp * k))
                }
            }
        }
    }
}

/** Portrait CONTINUE PLAYING (layout editor): the cover 147 × 210 at the left, the text centred beside it —
 *  label, name, a date · time line in link blue with "›" (opens the history; 48 dp to tap), the light
 *  "Continuar" pill and ⓘ with a visible edge. Same actions as before. */
@Composable
private fun ContinueHero(game: GameInfo, forceEn: Boolean, k: Float, focus: Modifier, onPlay: () -> Unit) {
    PlayTime.revision.value
    val lastSession = PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial))
    val played = PlayTime.formatPlayed(PlayTime.playedSeconds(game.serial))
    val running = MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    val t = 1.04f * k
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp * k), verticalAlignment = Alignment.CenterVertically) {
        com.armsx2.ui.nexus.NexusCoverCard(game, Modifier.width(147.dp * k).aspectRatio(0.7f), radius = 6.dp, elevation = 14.dp)
        Spacer(Modifier.width(16.dp * k))
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.continue").uppercase(), fontSize = (13 * t).sp, fontWeight = FontWeight.Medium, letterSpacing = (3 * t).sp, color = LabelBlue, maxLines = 1, softWrap = false)
            Spacer(Modifier.height(4.dp * t))
            Text(game.displayTitle(forceEn), fontSize = (31 * t).sp, lineHeight = (36 * t).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFEAF2FF), maxLines = 2, overflow = TextOverflow.Ellipsis)
            // The date · time-played line left the Home (owner, 12/12); the history stays in Conquistas/Stats.
            Spacer(Modifier.height(14.dp * t))
            if (running) {
                Spacer(Modifier.height(4.dp))
                com.armsx2.ui.nexus.NexusChip(str("nexus.home.running"))
            }
            Spacer(Modifier.height(10.dp * t))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val bshape = RoundedCornerShape(50)
                Row(
                    focus.height(52.dp * t).padFocusRing(bshape).clip(bshape)
                        .background(Color(0xFFEAF2FF))
                        .clickable {
                            com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                            if (running) com.armsx2.ui.WindowImpl.showLibrary.value = false else onPlay()
                        }
                        .padding(horizontal = 24.dp * t),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF071330), modifier = Modifier.size(18.dp * t))
                    Spacer(Modifier.width(8.dp))
                    Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = (18 * t).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF071330), maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.width(10.dp * t))
                Box(
                    Modifier.size(52.dp * t).padFocusRing(CircleShape).clip(CircleShape).border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.55f), CircleShape)
                        .clickable { UiNavigator.openFrom(AppRoute.GameDetail(game)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_nx_info), str("nexus.home.details"), tint = Color(0xFFA9BBDA), modifier = Modifier.size(22.dp * t))
                }
            }
        }
    }
}

/** Portrait disc + clock strip (layout editor): disc 78 at the left with "DISCO PRONTO" (grey: not tappable),
 *  the game and "PlayStation 2"; a 73-tall divider; the thin clock, date and battery · temperature with their
 *  right edge on the 20 dp margin. Decorative only. */
@Composable
private fun StatusStrip(game: GameInfo, k: Float) {
    // The disc turns one lap in 9 s; while a game runs it brakes to a stop (owner's choice "desacelera e para
    // ao abrir um jogo") and spins back up on return. Angle and speed are read in the draw phase only.
    val spin = remember { FloatArray(2).also { it[1] = 40f } } // angle, speed (°/s)
    val angleState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) androidx.compose.runtime.withFrameMillis { t ->
            val dt = if (last == 0L) 0f else ((t - last) / 1000f).coerceAtMost(0.05f)
            last = t
            val target = if (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING) 0f else 40f
            spin[1] = if (target < spin[1]) maxOf(target, spin[1] - 45f * dt) else minOf(target, spin[1] + 30f * dt)
            spin[0] = (spin[0] + spin[1] * dt) % 360f
            angleState.floatValue = spin[0]
        }
    }
    val disc = 78.dp * k
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp * k), verticalAlignment = Alignment.CenterVertically) {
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
        ) {
            com.armsx2.ui.nexus.NexusDisc(game, disc, { angleState.floatValue })
            // A CD's rainbow (owner's choice "brilho de arco-íris"): fixed light — it stays still while the disc turns.
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                val r = size.minDimension / 2f
                val inner = r * 0.36f
                drawCircle(
                    Brush.sweepGradient(
                        0f to Color.Transparent, 0.08f to Color.Transparent,
                        0.12f to Color(0xFFFF50A0).copy(alpha = 0.30f), 0.16f to Color(0xFFFFE65A).copy(alpha = 0.30f),
                        0.20f to Color(0xFF50FFB4).copy(alpha = 0.26f), 0.24f to Color(0xFF50A0FF).copy(alpha = 0.30f),
                        0.30f to Color.Transparent, 0.58f to Color.Transparent,
                        0.62f to Color(0xFFFF50A0).copy(alpha = 0.24f), 0.66f to Color(0xFFFFE65A).copy(alpha = 0.24f),
                        0.70f to Color(0xFF50FFB4).copy(alpha = 0.20f), 0.74f to Color(0xFF50A0FF).copy(alpha = 0.24f),
                        0.80f to Color.Transparent, 1f to Color.Transparent,
                        center = center,
                    ),
                    radius = (r * 0.98f + inner) / 2f, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.98f - inner),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Screen,
                )
            }
        }
        Spacer(Modifier.width(14.dp * k))
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.disc.ready").uppercase(), fontSize = (11 * k).sp, letterSpacing = (1.3 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFFA9BBDA), maxLines = 1, softWrap = false)
            Text(game.displayTitle(com.armsx2.EnglishTitles.enabled.value), fontSize = (17 * k).sp, lineHeight = (21 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            Text("PlayStation 2", fontSize = (14.3f * k).sp, color = Color(0xFF7686A6), maxLines = 1, softWrap = false)
        }
        Box(Modifier.padding(horizontal = 14.dp * k).width(1.dp).height(64.dp * k).background(Color(0xFF8CC0FF).copy(alpha = 0.16f)))
        // The authored dial (clock editor JphUEhiigajRJ2K59AeJXx), battery · temperature beside it.
        BatteryBlock(k)
        Spacer(Modifier.width(10.dp * k))
        com.armsx2.ui.nexus.NexusDial(112.dp * k)
    }
}

@Composable
private fun BatteryBlock(k: Float) {
    val context = LocalContext.current
    var battery by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            battery = runCatching {
                val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                val level = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                val temp = i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
                if (level < 0 || scale <= 0 || temp == Int.MIN_VALUE) null else (level * 100 / scale) to (temp / 10)
            }.getOrNull()
            kotlinx.coroutines.delay(60_000L)
        }
    }
    Column(horizontalAlignment = Alignment.End) {
        battery?.let { (pct, c) ->
            Text("$pct%", fontSize = (14.3f * k).sp, color = Color(0xFF7686A6), maxLines = 1, softWrap = false)
            Text("$c °C", fontSize = (14.3f * k).sp, color = Color(0xFF7686A6), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ClockBlock(k: Float) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableStateOf<Pair<Int, Int>?>(null) }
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
            kotlinx.coroutines.delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val time = remember(now) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now)) }
    val date = remember(now) { java.text.SimpleDateFormat("EEE · dd MMM", java.util.Locale.getDefault()).format(java.util.Date(now)).uppercase().replace(".", "") }
    Column {
        Text(time, fontSize = (44 * k).sp, lineHeight = (46 * k).sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (1 * k).sp, color = Color(0xFFEAF2FF), maxLines = 1, softWrap = false)
        Text(date, fontSize = (11.7f * k).sp, letterSpacing = (2.3f * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFFA9BBDA), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 5.dp * k))
        battery?.let { (pct, c) ->
            Text("$pct%  ·  $c °C", fontSize = (14.3f * k).sp, color = Color(0xFF7686A6), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp))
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
private fun HomeHeader(viewModel: HomeViewModel, compact: Boolean = false, minimal: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val placeholder = str("nexus.home.search")
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = if (compact) 4.dp else 10.dp, bottom = if (compact) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.armsx2.ui.nexus.BootTargetsLifecycle()
        // The same 3D N the boot clip shows (it flies here at launch), on a black tile.
        Box(
            Modifier.size(if (compact) 32.dp else 38.dp).bootLogoTarget().graphicsLayer { alpha = if (minimal) 0f else 1f }.clip(RoundedCornerShape(10.dp)).background(Color.Black)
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
            // Portrait Home (owner, editor v46): the brand lives in the hero under the header, so it is hidden here.
            modifier = Modifier.weight(1f).bootNameTarget().graphicsLayer { alpha = if (minimal) 0f else 1f },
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
            // Portrait "Estante + Console": only search here — the trophy repeated the Conquistas tab and the
            // controllers screen stays in Ferramentas and the side menu.
            if (!minimal) {
                HeaderIcon(R.drawable.ic_nx_pad, str("nexus.home.h.controls")) { UiNavigator.openFrom(AppRoute.ControllerManager) }
                HeaderIcon(R.drawable.ic_trophy, str("nexus.home.h.achievements")) { UiNavigator.selectTab(MainTab.Achievements) }
            }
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
        // Outline only (designers' revision): a thin blue ring, no fill, like the other round buttons.
        Modifier.size(38.dp).padFocusRing(shape).clip(shape).border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.22f), shape)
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
    // 2nd round (owner's choice, editor 5ZhNKg97GGc8mYZED7pNsz): no box. The cover, whole and with an object's
    // shadow, at the left; at the right a small label, the name, one line of date · time, and a light
    // "Continuar" pill the size of its text with ⓘ beside it. A fine line of light separates the collection.
    val u = LocalHomeU.current
    Column(Modifier.fillMaxWidth().padding(start = 18.dp * u, end = 18.dp * u, top = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            // The cover with its object shadow and, as in the editor's 1st-round proposal, a short reflection
            // under it (34 tall, 22 %, fading) drawn outside the row so it takes no space.
            Box(Modifier.width(96.dp * u).aspectRatio(0.7f)) {
                Box(
                    Modifier.align(Alignment.BottomCenter).offset(y = (3 + 34).dp * u).fillMaxWidth().height(34.dp * u)
                        .clip(RoundedCornerShape(6.dp))
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen; alpha = 0.22f }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.verticalGradient(0f to Color.Black, 0.7f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                        },
                ) {
                    Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(96.dp * u / 0.7f)
                        .graphicsLayer { scaleY = -1f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f) }) {
                        GameCoverArt(game, Modifier.fillMaxSize(), whole = true)
                    }
                }
                com.armsx2.ui.nexus.NexusCoverCard(game, Modifier.fillMaxSize(), radius = 6.dp, elevation = 14.dp)
            }
            Spacer(Modifier.width(16.dp * u))
            Column(Modifier.weight(1f)) {
                Text(str("nexus.home.continue").uppercase(), fontSize = (10 * u).sp, fontWeight = FontWeight.Medium, letterSpacing = (2.4 * u).sp, color = LabelBlue, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    game.displayTitle(forceEn), fontSize = (24 * u).sp, lineHeight = (28 * u).sp, fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    lastSession.takeIf { it.isNotEmpty() },
                    played.takeIf { it.isNotEmpty() }?.let { str("nexus.home.timeInGame").replace("{time}", it) },
                ).joinToString("\n")
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    // Tapping the line opens the play history, as the time did.
                    Text(meta, fontSize = (12 * u).sp, lineHeight = (16 * u).sp, color = Color(0xFFA9BBDA), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { UiNavigator.openFrom(AppRoute.Stats) })
                }
                if (running) {
                    Spacer(Modifier.height(6.dp))
                    com.armsx2.ui.nexus.NexusChip(str("nexus.home.running"))
                }
                Spacer(Modifier.height(12.dp * u))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val bshape = RoundedCornerShape(50)
                    Row(
                        focus.height(40.dp * u).padFocusRing(bshape).clip(bshape)
                            .background(Color(0xFFEAF2FF))
                            .clickable {
                                com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                                if (running) com.armsx2.ui.WindowImpl.showLibrary.value = false else onPlay()
                            }
                            .padding(horizontal = 20.dp * u),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF071330), modifier = Modifier.size(15.dp * u))
                        Spacer(Modifier.width(8.dp))
                        Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = (14 * u).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF071330), maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(40.dp * u).padFocusRing(CircleShape).clip(CircleShape).border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.22f), CircleShape)
                            .clickable { UiNavigator.openFrom(AppRoute.GameDetail(game)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_nx_info), str("nexus.home.details"), tint = Color(0xFFA9BBDA), modifier = Modifier.size(18.dp * u))
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp * u))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF8CC0FF).copy(alpha = 0.28f), Color.Transparent))))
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
private fun CoverCarousel(all: List<GameInfo>, forceEn: Boolean, height: androidx.compose.ui.unit.Dp, showTitle: Boolean, titleLines: Int = 1, maxItemW: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Infinity, near: Float = 0.33f, step: Float = 0.1485f, onCentre: (GameInfo?) -> Unit = {}) {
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
    // The editor's settle (vel += 0.03·gap; vel ×= 0.82 per frame): a soft spring with a small sway.
    val settle = androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 170f) // "Deslize firme" (owner, editor AWCzifXR8owtcCJpJYUiwV): stops exactly, no sway
    val goTo: (Int) -> Unit = { i ->
        // The nearest turn that shows slot i and stays between the two stops.
        val t = listOf(i, i - count, i + count).filter { it in -maxLeft..maxRight }.minByOrNull { kotlin.math.abs(it - pos.value) } ?: 0
        scope.launch { pos.animateTo(t.toFloat(), settle) }
    }
    val tracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    // Owner's choice (editor 5ZhNKg97GGc8mYZED7pNsz, "Proposta 1ª rodada", perspectiva suave), drawn with the
    // editor's own numbers, measured in the editor's units (its phone is 390 wide; e = width / 390):
    // stage 250 tall with the covers 132 wide at 18 from its top; each side cover moved 0.33 W (then 0.1485 W
    // more per step), lowered 14, pushed back 60 (perspective 900), scaled 1 − 0.3k (then −0.08 per step),
    // turned 26°, darkened 0.42k; a reflection under each (46 % tall, 18 %, cut by the stage) and a soft
    // contact shadow; a faint glow of floor. The name and "PlayStation 2 · year" under the row.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val u = LocalHomeU.current
        val titleH = if (!showTitle) 0.dp else if (titleLines > 1) 54.dp * u else 38.dp * u
        val stageMax = height - titleH
        // Tight stage (owner, 12/12: too much space above and below the row): 8 above the cover, the
        // cover, and 34 of reflection under it — STAGE_PER_W of the cover's width in all.
        val itemW = minOf(stageMax / STAGE_PER_W, maxWidth * 0.5f, maxItemW)
        val e = itemW / 132f            // one editor px
        val stageH = itemW * STAGE_PER_W
        val coverH = itemW / 0.7f
        val topOff = e * 8f
        val reflH = coverH * 0.34f
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val widthPx = with(dens) { maxWidth.toPx() }
        val ePx = with(dens) { e.toPx() }
        val stageHPx = with(dens) { stageH.toPx() }
        val coverHPx = with(dens) { coverH.toPx() }
        val topOffPx = with(dens) { topOff.toPx() }
        Column {
            Box(
                // Not clipped: the reflection fades out on its own (a clip cut it in a hard line, owner 12/12).
                Modifier.fillMaxWidth().height(stageH)
                    // "Chão de vidro" (owner's choice): a soft blue glow on the floor from the covers' base.
                    .drawBehind {
                        val cy = topOffPx + coverHPx
                        val rx = size.width * 1.2f * 0.55f
                        val ry = 60f * ePx
                        withTransform({ scale(1f, ry / rx, pivot = Offset(size.width / 2f, cy)) }) {
                            drawCircle(
                                Brush.radialGradient(
                                    0f to Color(0xFF7FB3FF).copy(alpha = 0.13f), 0.7f to Color.Transparent,
                                    center = Offset(size.width / 2f, cy), radius = rx,
                                ),
                                radius = rx, center = Offset(size.width / 2f, cy),
                            )
                        }
                    }
                    .pointerInput(count) {
                        detectHorizontalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                val v = -tracker.calculateVelocity().x / (widthPx * 0.45f)
                                val target = (pos.value + v * 0.12f).roundToInt().coerceIn(-maxLeft, maxRight).toFloat()
                                scope.launch { pos.animateTo(target, settle) }
                            },
                            onDragCancel = { scope.launch { pos.animateTo(pos.value.roundToInt().coerceIn(-maxLeft, maxRight).toFloat(), settle) } },
                        ) { change, dx ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch { pos.snapTo((pos.value - dx / (widthPx * 0.45f)).coerceIn(-maxLeft - 0.35f, maxRight + 0.35f)) }
                        }
                    },
            ) {
                val shape = RoundedCornerShape(e * 6f)
                for (slot in 0 until count) {
                    val i = slot
                    val k = ringOffset(slot, pos.value)
                    if (k < -3.2f || k > 3.2f) continue
                    val isAll = order[i] == null
                    val ak = kotlin.math.abs(k)
                    val sgn = kotlin.math.sign(k)
                    // Past "Ver todos" (owner's choice, editor AWCzifXR8owtcCJpJYUiwV): the covers beyond the stop
                    // blur and darken with how far past it they sit — out of reach, not selectable.
                    val at = pos.value + k
                    val beyond = maxOf(at - maxRight, -maxLeft - at, 0f).coerceAtMost(1f)
                    val dim = (ak * 0.42f + 0.45f * beyond).coerceIn(0f, 0.85f)
                    Box(
                        Modifier.zIndex(100f - ak * 20f).align(Alignment.TopCenter).offset(y = topOff)
                            .width(itemW).height(coverH + e * 4f + reflH)
                            .graphicsLayer {
                                // CSS: translate3d(tx, 14·min(k,1), −60k) rotateY(−26°·k) scale(s), seen through
                                // perspective 900 from the stage's centre: z shrinks and pulls toward the centre.
                                val f = 900f / (900f + 60f * ak)
                                val tx = sgn * (minOf(ak, 1f) * widthPx * near + maxOf(0f, ak - 1f) * widthPx * step)
                                val ty = minOf(ak, 1f) * 14f * ePx
                                val cy = topOffPx + coverHPx / 2f
                                val pcy = stageHPx / 2f
                                translationX = tx * f
                                translationY = pcy + (cy + ty - pcy) * f - cy
                                val sc = (if (ak < 1f) 1f - 0.3f * ak else 0.7f - 0.08f * (ak - 1f)) * f
                                scaleX = sc; scaleY = sc
                                rotationY = -sgn * minOf(ak, 1f) * 26f
                                cameraDistance = 12.5f * ePx
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, (coverHPx / 2f) / size.height)
                                // Covers two places away fade out: their slivers sat in Android's back-gesture edge.
                                alpha = (if (ak > 1.5f) (2f - ak) * 2f else 1f).coerceIn(0f, 1f)
                            },
                    ) {
                        // Contact shadow (owner, 13/12: the old oval didn't read as a shadow): a soft dark band hugging the
                        // case's base, a little wider than the case, densest at its foot — a box resting on glass.
                        Box(
                            Modifier.align(Alignment.TopCenter).offset(y = coverH - e * 12f).fillMaxWidth().height(e * 22f)
                                .graphicsLayer { scaleX = 1.06f }
                                .drawBehind {
                                    withTransform({ scale(1f, size.height / size.width, pivot = center) }) {
                                        drawCircle(Brush.radialGradient(
                                            0f to Color.Black.copy(alpha = 0.65f), 0.55f to Color.Black.copy(alpha = 0.25f), 1f to Color.Transparent,
                                            center = center, radius = size.width / 2f,
                                        ), radius = size.width / 2f, center = center)
                                    }
                                },
                        )
                        if (beyond < 0.5f) // "Chão de vidro" reflection: 2 under the cover, 34 % of its height, 13 %, squashed to 85 %
                        // and fading to nothing by 85 % of its height — no hard edge anywhere.
                        Box(
                            Modifier.align(Alignment.TopCenter).offset(y = coverH + e * 2f).fillMaxWidth().height(reflH)
                                .clip(shape)
                                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen; alpha = 0.20f }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(Brush.verticalGradient(0f to Color.Black, 0.30f to Color.Black.copy(alpha = 0.55f), 0.62f to Color.Black.copy(alpha = 0.18f), 0.92f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                                },
                        ) {
                            // The face mirrored at its base and squashed to 85 %: its bottom edge meets the floor.
                            Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(coverH)
                                .graphicsLayer { scaleY = -0.85f; translationY = coverHPx * 0.85f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) }) {
                                CarouselFace(order[i], all, e, glint = i == centre)
                            }
                        }
                        Box(
                            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(coverH)
                                .padFocusRing(shape)
                                .clip(shape)
                                // No hairline on the blurred "beyond Ver todos" cases: it stayed sharp and read as a light line.
                                .then(if (beyond > 0.01f) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = 0.06f), shape))
                                .clickable {
                                    if (i != centre) goTo(i)
                                    else if (isAll) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.selectTab(com.armsx2.navigation.MainTab.Library) }
                                    else { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.openFrom(AppRoute.GameDetail(order[i]!!)) }
                                },
                        ) {
                            // Unbounded: the blur fades into nothing at the edges (the default clamps the cover's last row of pixels
                            // and smears it into a thin light line at the bottom).
                            Box(Modifier.fillMaxSize().then(if (beyond > 0.01f) Modifier.blur(4.dp * beyond, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier)) { CarouselFace(order[i], all, e, glint = i == centre) }
                            if (dim > 0.01f) Box(Modifier.fillMaxSize().background(Color(0xFF050B1C).copy(alpha = dim)))
                        }
                    }
                }
            }
            if (showTitle) Column(
                Modifier.fillMaxWidth().height(titleH).padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The name, and "PlayStation 2 · year" (year from the offline index; left out when unknown).
                val g = order.getOrNull(centre)
                Text(
                    g?.displayTitle(forceEn) ?: str("nexus.home.seeAll"),
                    fontSize = (15 * u).sp, lineHeight = (18 * u).sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF),
                    maxLines = titleLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                val ctx = LocalContext.current
                val year = remember(g?.serial) { g?.serial?.let { runCatching { com.armsx2.ui.nexus.GameGenre.yearOf(ctx, it) }.getOrNull() } }
                Text(
                    if (g == null) str("nexus.home.library.count").replace("{n}", all.size.toString())
                    else listOfNotNull("PlayStation 2", year?.toString()).joinToString(" · "),
                    fontSize = (12.3f * u).sp, color = Color(0xFFA9BBDA), maxLines = 1,
                )
            }
        }
    }
}

/** A carousel face: the game's whole cover, or "Ver todos" as the editor drew it — a 3×3 grid of the
 *  library's covers with "Ver todos" and the real count over a dark fade at the bottom. */
@Composable
private fun CarouselFace(game: GameInfo?, all: List<GameInfo>, e: androidx.compose.ui.unit.Dp, glint: Boolean = false) {
    if (game != null) {
        // The case sits inside a thin clear glass (owner, editor v73): a ~4 dp rim, nearly colourless so the background
        // shows through, lit unevenly like real glass (brighter at the top-left), a fine outer edge, a small specular
        // spot at the corner, and now and then a faint glint running across the rim — one of three movements per game,
        // each on its own rhythm, so they never flash together. The floor reflection draws this same face, so the
        // glass and its glint are mirrored too.
        val pattern = ((game.uri.hashCode() % 3) + 3) % 3
        val period = intArrayOf(6400, 8100, 7200)[pattern]
        val offset = floatArrayOf(0.05f, 0.27f, 0.57f)[pattern]
        val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "glass")
        val clock = tr.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(period, easing = androidx.compose.animation.core.LinearEasing)), label = "glint")
        val ring = 3.dp // thinner (owner, editor v74)
        Box(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val px = 1.dp.toPx(); val rw = ring.toPx(); val cr = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                val w = size.width; val h = size.height
                val inset = rw / 2f
                // The glass rim, lit unevenly.
                // More real (owner, editor v74): bright at the top as if lit from above, almost invisible on the sides,
                // a little light again at the bottom.
                drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.12f to Color(0xFFE1EEFF).copy(alpha = 0.05f), 0.45f to Color(0xFFC8DEFF).copy(alpha = 0.02f),
                        0.85f to Color(0xFFB4CDFA).copy(alpha = 0.025f), 1f to Color(0xFFD2E4FF).copy(alpha = 0.08f)),
                    topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(w - rw, h - rw), cornerRadius = cr, style = androidx.compose.ui.graphics.drawscope.Stroke(rw))
                // Fine outer edge.
                drawRoundRect(Color.White.copy(alpha = 0.07f), topLeft = Offset(px / 2f, px / 2f), size = androidx.compose.ui.geometry.Size(w - px, h - px), cornerRadius = cr, style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                // Specular spot at the top-left corner.
                drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.25f), Color.Transparent), center = Offset(rw * 1.6f, rw * 1.2f), radius = rw * 2.6f),
                    topLeft = Offset(-rw, -rw * 0.6f), size = androidx.compose.ui.geometry.Size(rw * 5.2f, rw * 3.6f))
                // The glint: active for ~28 % of the cycle, then still.
                val v = (clock.value + offset) % 1f
                if (glint && v in 0.6f..0.9f) { // only the case in front glints
                    val p = ((v - 0.6f) / 0.3f).let { if (it < 0.5f) 2f * it * it else 1f - (-2f * it + 2f).let { q -> q * q } / 2f }
                    val band = w * 0.12f
                    val (c, dir) = when (pattern) {
                        0 -> Offset(w * (1.3f - 1.6f * p), h * 0.5f) to Offset(0.906f, 0.423f)
                        1 -> Offset(w * (-0.3f + 1.6f * p), h * 0.5f) to Offset(0.423f, -0.906f)
                        else -> Offset(w * 0.5f, h * (1.25f - 1.5f * p)) to Offset(0f, 1f)
                    }
                    val a = floatArrayOf(0.28f, 0.24f, 0.22f)[pattern]
                    drawRoundRect(Brush.linearGradient(0f to Color.Transparent, 0.5f to Color.White.copy(alpha = a), 1f to Color.Transparent,
                            start = Offset(c.x - dir.x * band, c.y - dir.y * band), end = Offset(c.x + dir.x * band, c.y + dir.y * band)),
                        topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(w - rw, h - rw), cornerRadius = cr, style = androidx.compose.ui.graphics.drawscope.Stroke(rw))
                }
            }.padding(ring),
        ) {
        // A PS2 case (owner, editor v66): satin black plastic round the art — a little thicker on the right, like the
        // original box — and a clear sleeve on top: a soft top sheen, a wide diagonal band and a thin one, edges that
        // catch the light, a hint of shade at the bottom. Drawn once; the art stays untouched.
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color(0xFF0B0C0F)) // rounded like the glass: no corners poking out
                .drawWithContent {
                        drawContent()
                    // Satin plastic rim (as in the editor): a light edge all round, brighter on top, a darker bottom lip,
                    // and the box's thickness showing as a grey band on the right and bottom.
                    val px = 1.dp.toPx()
                    drawRect(Color(0xFF15161A), topLeft = Offset(size.width - 2.5f * px, 0f), size = androidx.compose.ui.geometry.Size(2.5f * px, size.height))
                    drawRect(Color(0xFF15161A), topLeft = Offset(0f, size.height - 2f * px), size = androidx.compose.ui.geometry.Size(size.width, 2f * px))
                    drawRect(Color.White.copy(alpha = 0.10f), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                    drawRect(Color.White.copy(alpha = 0.22f), size = androidx.compose.ui.geometry.Size(size.width, px))
                    drawRect(Color.Black.copy(alpha = 0.6f), topLeft = Offset(0f, size.height - px), size = androidx.compose.ui.geometry.Size(size.width, px))
                    // The dark seam where the glass touches the case.
                    drawRoundRect(Color.Black.copy(alpha = 0.55f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                }
                .padding(start = e * 2.75f, top = e * 2.75f, end = e * 5.5f, bottom = e * 3.44f),
        ) {
            // The flat front scan, filling the case edge to edge (covers analysis 15/12: the 3D-case art and "Fit"
            // left bars and a blurry, shrunken picture). A custom cover first; the usual art if the scan fails.
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val flat = remember(game.uri, com.armsx2.CustomCovers.version.value) {
                runCatching { com.armsx2.CustomCovers.fileFor(ctx, game) }.getOrNull() ?: game.flatCoverUrl
            }
            var flatFailed by remember(flat) { mutableStateOf(flat == null) }
            if (flatFailed) GameCoverArt(game, Modifier.fillMaxSize(), whole = true)
            else coil.compose.AsyncImage(model = flat, contentDescription = game.title, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                onError = { flatFailed = true }, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().drawBehind {
                val w = size.width; val h = size.height
                // Lighter sheen (≤ 5 %): the plastic shows without washing the art out.
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.08f), 0.06f to Color.White.copy(alpha = 0.03f), 0.14f to Color.Transparent))
                drawRect(Brush.linearGradient(0.22f to Color.Transparent, 0.30f to Color.White.copy(alpha = 0.03f), 0.36f to Color.White.copy(alpha = 0.05f), 0.44f to Color.White.copy(alpha = 0.02f), 0.52f to Color.Transparent,
                    start = Offset(0f, 0f), end = Offset(w, h * 0.55f)))
                drawRect(Brush.linearGradient(0.60f to Color.Transparent, 0.64f to Color.White.copy(alpha = 0.035f), 0.68f to Color.Transparent, start = Offset(0f, 0f), end = Offset(w, h * 0.55f)))
                drawRect(Brush.verticalGradient(0.82f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f)))
                drawRect(Color.White.copy(alpha = 0.07f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                // Clear-plastic edges catch the light on both sides (wider on the right, like the box's edge).
                drawRect(Brush.horizontalGradient(listOf(Color(0xFFDCEBFF).copy(alpha = 0.08f), Color.Transparent), startX = 0f, endX = 4.dp.toPx()), size = androidx.compose.ui.geometry.Size(4.dp.toPx(), h))
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFDCEBFF).copy(alpha = 0.08f)), startX = w - 5.dp.toPx(), endX = w), topLeft = Offset(w - 5.dp.toPx(), 0f), size = androidx.compose.ui.geometry.Size(5.dp.toPx(), h))
            })
        }
        }
        return
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0A1430))) {
        val nine = if (all.isEmpty()) emptyList() else List(9) { all[it % all.size] }
        Column(Modifier.fillMaxSize().padding(e * 6f), verticalArrangement = Arrangement.spacedBy(e * 3f)) {
            for (r in 0..2) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(e * 3f)) {
                for (c in 0..2) {
                    val g = nine.getOrNull(r * 3 + c)
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(e * 2f)).background(Color(0xFF1B2A4A))) {
                        if (g != null) GameCoverArt(g, Modifier.fillMaxSize(), whole = false)
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color(0xFF050B1C).copy(alpha = 0.95f)))
                .padding(start = e * 10f, end = e * 10f, top = e * 22f, bottom = e * 10f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val fs = with(androidx.compose.ui.platform.LocalDensity.current) { (e * 14f).toSp() }
            val fs2 = with(androidx.compose.ui.platform.LocalDensity.current) { (e * 10f).toSp() }
            Text(str("nexus.home.seeAll"), fontSize = fs, fontWeight = FontWeight.SemiBold, color = Color(0xFFEAF2FF), maxLines = 1)
            Text(str("nexus.home.library.count").replace("{n}", all.size.toString()).uppercase(), fontSize = fs2, letterSpacing = fs2 * 0.06f,
                color = Color(0xFFA9BBDA), maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

/** The carousel stage's height per cover width: 8 + cover (1/0.7) + 34 of reflection, in editor units of 132. */
private const val STAGE_PER_W = (8f + 20f) / 132f + 1f / 0.7f

/** How many games the Home's carousel shows before "Ver todos" (owner's choice, 11/12). */
private const val HOME_CAROUSEL_LIMIT = 6 // owner, editor v66: six games before "Ver todos"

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
    val u = LocalHomeU.current
    // Portrait as the editor drew it: two equal halves under a fine top line, a 56-tall divider, the clock
    // left-aligned 16 after it.
    Column(Modifier.fillMaxWidth().padding(start = 18.dp * u, end = 18.dp * u, top = 10.dp * u, bottom = 14.dp * u)) {
        if (!wide) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF8CC0FF).copy(alpha = 0.12f)))
        Row(
            Modifier.fillMaxWidth().padding(vertical = if (wide) 0.dp else 14.dp * u)
                .then(if (wide) Modifier.height(72.dp) else Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min).heightIn(min = 62.dp * u)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (last != null) {
                DiscCard(last, wide, Modifier.weight(1.2f).fillMaxHeight().padding(start = 4.dp * u))
                Box(
                    Modifier.width(1.dp).height(56.dp * u)
                        .background(Color(0xFF8CC0FF).copy(alpha = 0.16f))
                )
            }
            ClockCard(wide, Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp * u))
        }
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
    val u = LocalHomeU.current
    val disc = if (wide) 52.dp else 58.dp * minOf(u, 1.25f)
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
        Spacer(Modifier.width(12.dp * u))
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.disc.ready").uppercase(), fontSize = (9 * u).sp, letterSpacing = (1.2 * u).sp, fontWeight = FontWeight.Medium, color = Blue, maxLines = 1, softWrap = false)
            Spacer(Modifier.height(2.dp))
            Text(game.displayTitle(com.armsx2.EnglishTitles.enabled.value), fontSize = (13 * u).sp, lineHeight = (16 * u).sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("PlayStation 2", fontSize = (11 * u).sp, color = Color(0xFF7686A6), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Big thin clock and date, the phone's battery and temperature, and whether it is a good time to play. */
@Composable
private fun ClockCard(wide: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val u = LocalHomeU.current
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
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(time, fontSize = if (wide) 28.sp else (34 * u).sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (0.7 * u).sp, lineHeight = (34 * u).sp, color = Color(0xFFEAF2FF), maxLines = 1)
        Text(date, fontSize = (9 * u).sp, letterSpacing = (1.8 * u).sp, fontWeight = FontWeight.Medium, color = Blue, maxLines = 1, modifier = Modifier.padding(top = 4.dp * u))
        battery?.let { (pct, c) ->
            Text("$pct%  ·  $c °C", fontSize = (11 * u).sp, color = Color(0xFF7686A6), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
