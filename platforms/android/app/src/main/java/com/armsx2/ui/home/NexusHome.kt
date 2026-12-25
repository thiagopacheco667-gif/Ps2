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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.armsx2.ui.nexus.cena.CenaArte
import com.armsx2.ui.nexus.cena.caso
import com.armsx2.ui.nexus.cena.chaoCasos

// "PS2 clássico" (approved preview): night blue, blue glass, white type, nearly square corners.
private val Violet = Color(0xFFC8DCFF)
private val Blue = Color(0xFF8CC0FF)
private val Navy = Color(0xFF02060F)
private val PanelFill = Color(0xFF4A5E8E).copy(alpha = 0.22f)
private val PanelEdge = Color(0xFF8CC0FF).copy(alpha = 0.30f)
private val GlassFill = Color(0xFF8CC0FF).copy(alpha = 0.20f)
private val GlassEdge = Color(0xFFC8DCFF).copy(alpha = 0.70f)
private val LabelBlue = Color(0xFF8CC0FF)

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
    // Carousel: the recently played first (most recent first), then the rest of the library. The covers themselves are
    // only the played ones (owner, 25/12); the whole list still feeds "Ver todos" (its shelf and count).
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

    // One interface face on the Home, IBM Plex Sans Condensed (owner, 19/12, item 2 of the design improvements).
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)) {
    val reducedMotion = rememberReducedMotion()
    BoxWithConstraints(Modifier.fillMaxSize().background(Navy)) {
        androidx.compose.animation.Crossfade(backdrop, animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(450), label = "backdrop") { g ->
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
                        if (carousel.isNotEmpty()) CoverCarousel(carousel, forceEn, height = maxHeight, showTitle = true, played = recents) { centred = it; centreKnown = true }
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
                            val stageH = minOf(room, itemW * STAGE_PER_W)
                            // Covers closer to "Pronto para jogar?" (owner, 17/12, item 1): the row goes 40 up, as long as it
                            // keeps clear of the brand above (the editor's floor at 196).
                            val lift = minOf(40.dp * k, (maxHeight - (floor - e * 20f) - stageH).coerceAtLeast(0.dp))
                            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = floor - e * 20f).offset(y = -lift).entrance(2, Enter.Zoom)) {
                                // A clear gap between the covers (owner, 13/12): the side cases stand apart from the centre one.
                                CoverCarousel(carousel, forceEn, height = stageH, showTitle = false, played = recents, maxItemW = itemW, near = 0.42f, step = 0.16f) {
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
                    // Same place as the Library panel (owner, 17/12, pj1): 110 dp from the bottom.
                    Spacer(Modifier.height(14.dp * k))
                }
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
                    Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF0A1430), modifier = Modifier.size(18.dp * t))
                    Spacer(Modifier.width(8.dp))
                    Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = (18 * t).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0A1430), maxLines = 1, softWrap = false)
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
                        0.20f to Color(0xFF50FFB4).copy(alpha = 0.26f), 0.24f to Color(0xFF3C8CFF).copy(alpha = 0.30f),
                        0.30f to Color.Transparent, 0.58f to Color.Transparent,
                        0.62f to Color(0xFFFF50A0).copy(alpha = 0.24f), 0.66f to Color(0xFFFFE65A).copy(alpha = 0.24f),
                        0.70f to Color(0xFF50FFB4).copy(alpha = 0.20f), 0.74f to Color(0xFF3C8CFF).copy(alpha = 0.24f),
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
            Text("PlayStation 2", fontSize = (14.3f * k).sp, color = Color(0xFF8A9BBD), maxLines = 1, softWrap = false)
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
            Text("$pct%", fontSize = (14.3f * k).sp, color = Color(0xFF8A9BBD), maxLines = 1, softWrap = false)
            Text("$c °C", fontSize = (14.3f * k).sp, color = Color(0xFF8A9BBD), maxLines = 1, softWrap = false)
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
            Text("$pct%  ·  $c °C", fontSize = (14.3f * k).sp, color = Color(0xFF8A9BBD), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** How each part of the Home arrives when it opens: the header drops in, the continue panel slides
 *  from the left, the covers grow into place, the disc and clock rise from below — one after the
 *  other. Only alpha/translation/scale on the layer (no relayout), once per opening, under a second. */
private enum class Enter { Down, Left, Zoom, Up }

/** True when the Home was opened from the Library: the shorter entrance of the approved screen change
 *  (17/12, item 3). Steps start 40 ms apart from 0 (not 60 + 120 ms each), 380 ms (440 ms for the covers). */
internal val LocalHomeQuickEntrance = androidx.compose.runtime.compositionLocalOf { false }

@Composable
private fun Modifier.entrance(step: Int, style: Enter): Modifier {
    val a = remember { androidx.compose.animation.core.Animatable(0f) }
    // Reduced animations on the phone (owner, 19/12, item 8): everything is in place at once.
    val reduced = rememberReducedMotion()
    val quick = LocalHomeQuickEntrance.current
    LaunchedEffect(Unit) {
        if (reduced) { a.snapTo(1f); return@LaunchedEffect }
        com.armsx2.ui.nexus.NexusBoot.awaitHome()
        kotlinx.coroutines.delay(if (quick) step * 40L else 60L + step * 120L)
        val ms = if (quick) (if (style == Enter.Zoom) 440 else 380) else (if (style == Enter.Zoom) 620 else 520)
        a.animateTo(1f, tween(ms, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    // While alpha is below 1 Android draws the layer offscreen and cuts it at its bounds; the covers reach above
    // theirs, so their top was missing until the fade ended (owner, 21/12). The layer gets room on every side and
    // the content keeps its size and place.
    return this.layerBleed(EntranceBleed).graphicsLayer {
        val v = a.value
        val r = 1f - v
        alpha = v
        when (style) {
            Enter.Down -> translationY = -r * 28.dp.toPx()
            Enter.Left -> translationX = -r * 70.dp.toPx()
            Enter.Zoom -> { val k = 0.82f + 0.18f * v; scaleX = k; scaleY = k }
            Enter.Up -> translationY = r * 56.dp.toPx()
        }
    }.padding(EntranceBleed)
}

private val EntranceBleed = 40.dp

/** Measures what follows [bleed] larger on every side and reports the original size: with a matching padding
 *  inside, the layers in between grow without moving anything. */
private fun Modifier.layerBleed(bleed: androidx.compose.ui.unit.Dp) = this.layout { measurable, c ->
    val b = bleed.roundToPx()
    val p = measurable.measure(androidx.compose.ui.unit.Constraints(
        minWidth = if (c.minWidth > 0) c.minWidth + 2 * b else 0,
        maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * b else c.maxWidth,
        minHeight = if (c.minHeight > 0) c.minHeight + 2 * b else 0,
        maxHeight = if (c.hasBoundedHeight) c.maxHeight + 2 * b else c.maxHeight,
    ))
    layout((p.width - 2 * b).coerceAtLeast(0), (p.height - 2 * b).coerceAtLeast(0)) { p.place(-b, -b) }
}

/** The game page's look: a night-blue gradient, and the last game's cover enlarged and blurred at
 *  the top, fading into it. Static. */
@Composable
private fun HomeBackdrop(last: GameInfo?, modifier: Modifier) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF121E3E), Color(0xFF050B1C), Color(0xFF02060F))))) {
        if (last != null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.55f)) {
                GameCoverArt(last, Modifier.fillMaxSize().blur(24.dp).graphicsLayer { alpha = 0.55f })
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x66050B1C), Color(0xD9050B1C), Color(0xFF050B1C))),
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
                withStyle(SpanStyle(color = Color(0xFFEAF2FF))) { append("NEXUS") }
                withStyle(SpanStyle(color = Color(0xFF8CC0FF), fontWeight = FontWeight.Medium)) { append("2") }
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 6.sp,
            fontFamily = com.armsx2.ui.theme.NexusSaira,
            // Portrait Home (owner, editor v46): the brand lives in the hero under the header, so it is hidden here.
            modifier = Modifier.weight(1f).bootNameTarget().graphicsLayer { alpha = if (minimal) 0f else 1f },
            maxLines = 1,
        )
        Row(
            if (minimal) Modifier else Modifier.clip(RoundedCornerShape(50)).background(PanelFill)
                .border(1.dp, PanelEdge, RoundedCornerShape(50))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The Library's graphite search key (owner, 17/12, co5), 44 dp.
            if (minimal) RoundGraphiteKey(44.dp, str("nexus.home.search"), {
                UiNavigator.selectTab(MainTab.Library)
                LibraryKeyboard.open(viewModel.state.value.query, viewModel::setQuery, placeholder)
            }, touch = 48.dp) {
                Icon(painterResource(R.drawable.ic_nx_search), contentDescription = null, tint = GraphiteInk, modifier = Modifier.size(19.dp))
            } else HeaderIcon(R.drawable.ic_nx_search, str("nexus.home.search")) {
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
        Icon(painterResource(icon), contentDescription = label, tint = Color(0xFFEAF2FF), modifier = Modifier.size(19.dp))
    }
}

/** True inside the landscape (console) layout. */
private val LocalWideHome = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The continue-playing area: no frame, just a soft glow of blue that fades out downwards. */
private fun Modifier.softPanel() = this.clip(RoundedCornerShape(18.dp)).background(
    Brush.verticalGradient(listOf(Color(0xFF3C6EC8).copy(alpha = 0.20f), Color(0xFF4A5E8E).copy(alpha = 0.06f), Color.Transparent)),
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
                        Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF0A1430), modifier = Modifier.size(15.dp * u))
                        Spacer(Modifier.width(8.dp))
                        Text(str(if (running) "nexus.home.backToGame" else "nexus.home.continueShort"), fontSize = (14 * u).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0A1430), maxLines = 1, softWrap = false)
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
                        .background(Brush.verticalGradient(listOf(Color(0xFF3C8CFF).copy(alpha = 0.55f), Color(0xFF4A5E8E).copy(alpha = 0.40f))))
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
        Icon(painterResource(icon), null, tint = Color(0xFF8A9BBD), modifier = Modifier.size(if (oneLine) 12.dp else 14.dp))
        Spacer(Modifier.width(if (oneLine) 6.dp else 8.dp))
        Text(
            text, fontSize = if (oneLine) 12.sp else 13.sp, lineHeight = 16.sp, color = Color(0xFFC8DCFF),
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
            modifier = focus.padFocusRing(bshape).clip(bshape).background(Brush.verticalGradient(listOf(Color(0xFF3C8CFF).copy(alpha = 0.55f), Color(0xFF4A5E8E).copy(alpha = 0.40f))))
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
private fun CoverCarousel(all: List<GameInfo>, forceEn: Boolean, height: androidx.compose.ui.unit.Dp, showTitle: Boolean, titleLines: Int = 1, maxItemW: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Infinity, near: Float = 0.33f, step: Float = 0.1485f, played: List<GameInfo> = emptyList(), onCentre: (GameInfo?) -> Unit = {}) {
    // Owner's design (11/12): the covers come from behind, in depth, like a corridor — the front one
    // big, the next ones smaller, darker and further up behind it. Five games at most; the last card
    // is "Ver todos", which opens the library where every game is.
    // Before anything was played, the library.
    val games = remember(all, played) { played.ifEmpty { all }.take(HOME_CAROUSEL_LIMIT) }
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
    val scope = rememberCoroutineScope()
    val pos = remember(games) { androidx.compose.animation.core.Animatable(startAt.toFloat()) }
    // A ring (owner's request, 11/12): the covers loop, so there are covers on the left from the
    // start and the line never ends — "Ver todos" sits between the last game and the first.
    // Ends at "Ver todos", the last cover (owner's request, 11/12): no loop.
    val centre by remember(count, pos) { derivedStateOf { Math.floorMod(pos.value.roundToInt(), count) } }
    // Where slot [i] is from the front, the short way round the ring (in -count/2 .. count/2).
    fun ringOffset(i: Int, at: Float): Float {
        var k = (i - at) % count
        if (k >= count / 2f) k -= count
        if (k < -count / 2f) k += count
        return k
    }
    var lastCentre by remember { mutableStateOf(-1) }
    LaunchedEffect(centre, games) {
        // Capas passando (approved 18/12): the editor's speed is covers per frame at 60 Hz.
        if (lastCentre >= 0 && centre != lastCentre) com.armsx2.NexusSons.capas(pos.velocity / 60f)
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
    // The cases' pictures, the front one first: the official front, then the spine as it comes. A game with no cover yet
    // shows a plain case with its name.
    val ctx = LocalContext.current
    val versao = com.armsx2.CustomCovers.version.value
    val artes = remember(games, versao) {
        androidx.compose.runtime.mutableStateMapOf<String, com.armsx2.ui.nexus.cena.ArteCaso>().also { m -> for (g in games) CenaArte.casoPronto(g)?.let { m[g.uri.toString()] = it } }
    }
    LaunchedEffect(games, versao) {
        for (g in order.filterNotNull().sortedBy { kotlin.math.abs(ringOffset(order.indexOf(it), pos.value)) }) launch {
            val id = g.uri.toString()
            val espera = launch { kotlinx.coroutines.delay(500); if (artes[id] == null) artes[id] = CenaArte.casoVazio(ctx, g) }
            val frente = CenaArte.frente(ctx, g); espera.cancel()
            artes[id] = com.armsx2.ui.nexus.cena.ArteCaso(frente, artes[id]?.lombada)
            artes[id] = com.armsx2.ui.nexus.cena.ArteCaso(frente, CenaArte.lombada(ctx, g))
        }
    }
    val verTodos = str("nexus.home.seeAll"); val conta = str("nexus.home.library.count").replace("{n}", all.size.toString()).uppercase()
    val todos by androidx.compose.runtime.produceState<com.armsx2.ui.nexus.cena.ArteCaso?>(null, all, versao, verTodos, conta) { value = CenaArte.casoTodos(ctx, all, verTodos, conta) }
    // The clock of the floating and of the light over the front case; still with the phone's reduced animations.
    val still = rememberReducedMotion()
    val relogio = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(still) { if (!still) { var ini = -1L; while (true) androidx.compose.runtime.withFrameNanos { n -> if (ini < 0L) ini = n; relogio.floatValue = (n - ini) / 1e6f } } }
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
        // The carousel sits 20 px (editor) higher, closer to the phrase, as in the editor (design review, 16/12).
        Column(Modifier.offset(y = (-20).dp * u)) {
            Box(
                // Not clipped: the reflection fades out on its own (a clip cut it in a hard line, owner 12/12).
                Modifier.fillMaxWidth().height(stageH)
                    .pointerInput(count, pos) {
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
                // The whole row is one drawing (owner, editor 22/12, "Mais profundo": real cases with the official front and
                // spine, floating over a lit floor); the boxes over it only answer to the finger and to the pad.
                val f = with(dens) { itemW.toPx() } / com.armsx2.ui.nexus.cena.CASO_W
                fun alem(k: Float): Float { val at = pos.value + k; return maxOf(at - maxRight, -maxLeft - at, 0f).coerceAtMost(1f) }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val ms = relogio.floatValue
                    drawIntoCanvas { cv ->
                        val p = com.armsx2.ui.nexus.cena.Pena(cv.nativeCanvas, null)
                        p.save {
                            p.c.translate(size.width / 2f, topOffPx + coverHPx); p.c.scale(f, f)
                            p.chaoCasos(widthPx / f)
                            for (slot in (0 until count).sortedByDescending { kotlin.math.abs(ringOffset(it, pos.value)) }) {
                                val k = ringOffset(slot, pos.value); val arte = (order[slot]?.let { artes[it.uri.toString()] } ?: if (order[slot] == null) todos else null) ?: continue
                                p.caso(arte, k, alem(k), ms, brilha = order[slot] != null && !still)
                            }
                        }
                    }
                }
                val shape = RoundedCornerShape(e * 3f)
                for (i in 0 until count) {
                    val k = ringOffset(i, pos.value); val ak = kotlin.math.abs(k)
                    if (ak > 1.6f) continue
                    val nome = order[i]?.displayTitle(forceEn) ?: str("nexus.home.seeAll")
                    Box(
                        Modifier.zIndex(100f - ak * 20f).align(Alignment.TopCenter).offset(y = topOff).width(itemW).height(coverH)
                            .graphicsLayer {
                                val l = com.armsx2.ui.nexus.cena.lugarCaso(k, 0f, relogio.floatValue)
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                                translationX = l.x * f; translationY = -l.sobe * f; scaleX = l.esc; scaleY = l.esc
                                rotationZ = l.inclina
                            }
                            .semantics { contentDescription = nome }
                            .padFocusRing(shape).clip(shape)
                            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {
                                if (i != centre) goTo(i)
                                else if (order[i] == null) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.selectTab(com.armsx2.navigation.MainTab.Library) }
                                else { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); UiNavigator.openFrom(AppRoute.GameDetail(order[i]!!)) }
                            },
                    )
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
            ) { Icon(painterResource(icon), null, tint = Color(0xFFC8DCFF), modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.height(6.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEAF2FF), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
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
            Icon(painterResource(icon), null, tint = Color(0xFFC8DCFF), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEAF2FF), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            Text("PlayStation 2", fontSize = (11 * u).sp, color = Color(0xFF8A9BBD), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp))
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
            Text("$pct%  ·  $c °C", fontSize = (11 * u).sp, color = Color(0xFF8A9BBD), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
