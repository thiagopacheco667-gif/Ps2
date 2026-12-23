package com.armsx2.ui.achievements

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.armsx2.GameInfo
import com.armsx2.NexusSons
import com.armsx2.PlayTime
import com.armsx2.RaSets
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.MainTab
import com.armsx2.navigation.Miniatura
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.home.ConsoleSlab
import com.armsx2.ui.home.DesignText
import com.armsx2.ui.home.GraphiteInk
import com.armsx2.ui.home.HomeViewModel
import com.armsx2.ui.home.LibraryCover
import com.armsx2.ui.home.ProgressLights
import com.armsx2.ui.home.RoundGraphiteKey
import com.armsx2.ui.home.SlabFace
import com.armsx2.ui.home.homeFocusRing
import com.armsx2.ui.home.rememberReducedMotion
import com.armsx2.ui.theme.NexusPlexCondensed
import com.armsx2.ui.theme.NexusSaira
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * Nexus2 "Conquistas", the "Painel" model (owner, 23/12, editor "três modelos de Conquistas"): the Início's console stays
 * where it is on the Início and shows how far the chosen game is; above it, the games with achievements. The console's key
 * opens that game's achievements, and in there it plays. The account and its options moved to Ajustes
 * ([AchievementsOptionsScreen]), one key away.
 */

private val Ink = Color(0xFFEAF2FF)
private val Blue = Color(0xFF8CC0FF)
private val Grey = Color(0xFFA9BBDA)
private val Dim = Color(0xFF8A9BBD)
private val Hair = Color(0xFF8CC0FF).copy(alpha = 0.10f)

/** One game of the list, with its last known progress. */
internal class ConquistaJogo(val game: GameInfo, val progress: PlayTime.Progress) {
    val fraction: Float get() = progress.softcore.toFloat() / progress.total
    val complete: Boolean get() = progress.softcore >= progress.total
}

/** What the screen shows; [set] is the chosen game's list: null = still reading or never stored ([setRead]). */
internal class ConquistasUi(
    val signedIn: Boolean, val points: Long, val games: List<ConquistaJogo>, val library: List<GameInfo>, val forceEn: Boolean,
)

@Composable
fun ConquistasScreen(viewModel: AchievementsViewModel = viewModel(), home: HomeViewModel = viewModel()) {
    val state = viewModel.state.value
    LaunchedEffect(Unit) { while (true) { viewModel.refresh(); delay(3000) } }
    val directories = MainActivityRuntime.romsDirs.value
    val nativeReady = MainActivityRuntime.nativeReady.value
    LaunchedEffect(directories, nativeReady) { home.load(directories, nativeReady) }
    val library = home.state.value.allGames.filter { !com.armsx2.HiddenGames.isHidden(it) && com.armsx2.ArcadeOnly.shows(it) }
    val revision = PlayTime.revision.value
    val games = remember(library, revision) {
        library.filter { !PlayTime.achievementsUnsupported(it.serial) }
            .mapNotNull { g -> PlayTime.achievements(g.serial)?.let { ConquistaJogo(g, it) } }
            .distinctBy { it.game.serial }
            .sortedByDescending { PlayTime.lastPlayedMillis(it.game.serial) }
    }
    // Hardcore points when there are any, otherwise the softcore ones; -1 = never read, then only the count shows.
    val points = if (state.score > 0) state.score else state.softcoreScore
    DesignText {
        ConquistasContent(
            ConquistasUi(state.loggedIn, points, games, library, com.armsx2.EnglishTitles.enabled.value),
            loadSet = { serial -> withContext(Dispatchers.IO) { RaSets.load(serial) } }, revision = revision,
            onPlay = home::launch,
            onOptions = { UiNavigator.openFrom(AppRoute.AchievementsOptions) },
            onLibrary = { UiNavigator.selectTab(MainTab.Library) },
        )
    }
}

@Composable
internal fun ConquistasContent(
    ui: ConquistasUi, loadSet: suspend (String?) -> List<AchievementItem>?, revision: Any?,
    onPlay: (GameInfo) -> Unit, onOptions: () -> Unit, onLibrary: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var inside by rememberSaveable { mutableStateOf(false) }
    var earned by rememberSaveable { mutableIntStateOf(0) }
    val usable = ui.signedIn && ui.games.isNotEmpty()
    val sel = if (usable) ui.games.firstOrNull { it.game.serial == chosen } ?: ui.games.first() else null
    val open = inside && sel != null
    // The chosen game's list, read ahead so it is there when the key is pressed.
    val set by produceState<Pair<String?, List<AchievementItem>?>?>(null, sel?.game?.serial, revision) {
        val s = sel?.game?.serial
        value = s to loadSet(s)
    }
    val reduced = rememberReducedMotion()
    val listState = rememberLazyListState()
    val firstFocus = rememberInitialFocusRequester(usable)
    val leave = { inside = false }
    DisposableEffect(open) {
        val back = { NexusSons.anos(); leave(); true }
        if (open) UiNavigator.innerBack = back
        onDispose { if (UiNavigator.innerBack === back) UiNavigator.innerBack = null }
    }

    val face = when {
        !ui.signedIn -> SlabFace(str("nexus.ach.out.label"), str("nexus.ach.out.visor"), key = str("nexus.ach.out.key"), onKey = onOptions)
        sel == null -> SlabFace(str("nexus.ach.title"), str("nexus.ach.empty.visor"), key = str("nexus.ach.empty.key"), onKey = onLibrary)
        else -> SlabFace(
            sel.game.displayTitle(ui.forceEn),
            if (sel.complete) str("nexus.ach.complete").uppercase()
            else str("nexus.ach.nOf").replace("{n}", sel.progress.softcore.toString()).replace("{total}", sel.progress.total.toString()).uppercase(),
            progress = sel.fraction,
            key = if (open) null else str("nexus.ach.see"),
            onKey = if (open) null else ({ earned = if (sel.complete) 1 else 0; inside = true }),
        )
    }

    @Composable
    fun Top(modifier: Modifier) = Crossfade(open, modifier, animationSpec = if (reduced) snap() else tween(220), label = "conquistas-nivel") { isOpen ->
        Column(Modifier.fillMaxSize()) {
            if (isOpen && sel != null) {
                GameHeader(sel, ui.forceEn, onBack = { NexusSons.anos(); leave() })
                GameSet(sel, set?.takeIf { it.first == sel.game.serial }, earned, { earned = it }, Modifier.weight(1f))
            } else {
                Sign(ui, onOptions)
                when {
                    !ui.signedIn -> Empty(str("nexus.ach.out.title"), str("nexus.ach.out.body"), Modifier.weight(1f))
                    ui.games.isEmpty() -> Empty(str("nexus.ach.empty.title"), str("nexus.ach.noProgress"), Modifier.weight(1f))
                    else -> LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().fadedEnds(listState.canScrollBackward, listState.canScrollForward), state = listState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    ) {
                        itemsIndexed(ui.games, key = { _, g -> g.game.uri.toString() }) { i, g ->
                            val on = g === sel
                            GameRow(g, ui.forceEn, on, first = i == 0, last = i == ui.games.lastIndex, line = !on && ui.games.getOrNull(i + 1) !== sel) {
                                if (on) { earned = if (g.complete) 1 else 0; inside = true } else chosen = g.game.serial
                                NexusSons.estojo()
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Console(k: Float) = ConsoleSlab(
        sel?.game, isLast = false, forceEn = ui.forceEn, k = k, focus = Modifier.focusRequester(firstFocus), onPlay = onPlay, library = ui.library, face = face,
    )

    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = NexusPlexCondensed, color = Ink)) {
        BoxWithConstraints(Modifier.fillMaxSize().nightBackground()) {
            val top = maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), WindowInsets.displayCutout.asPaddingValues().calculateTopPadding())
            val width = maxWidth
            val room = maxHeight - top
            if (maxWidth > maxHeight && maxWidth >= 600.dp) {
                // On its side: the same two pieces beside each other, the console as tall as it is on the Início.
                Row(Modifier.fillMaxSize().padding(top = top), verticalAlignment = Alignment.CenterVertically) {
                    Top(Modifier.weight(1f).fillMaxHeight())
                    val half = width * 0.48f
                    Box(Modifier.width(half)) { Console(minOf(half / 443.dp, room / 264.dp).coerceIn(0.7f, 1.6f)) }
                }
            } else {
                Column(Modifier.fillMaxSize().widthIn(max = 900.dp).align(Alignment.TopCenter).padding(top = top)) {
                    // The Início's own scale and bottom margin, so the console does not move between the two tabs.
                    val k = minOf(width / 443.dp, (room - 56.dp) / 802.dp).coerceIn(0.7f, 1.6f)
                    Top(Modifier.weight(1f).fillMaxWidth())
                    Console(k)
                    Spacer(Modifier.height(14.dp * k))
                }
            }
        }
    }
}

private fun Modifier.nightBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(0f to Color(0xFF0A1430), 0.35f to Color(0xFF070D20), 0.7f to Color(0xFF040918), 1f to Color(0xFF01030A)))
    drawRect(Brush.radialGradient(listOf(Color(0xFF3C6EC8).copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width / 2f, -40.dp.toPx()), radius = 330.dp.toPx()))
}

/** The list dissolves at the ends that still have more. */
private fun Modifier.fadedEnds(up: Boolean, down: Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val h = size.height.coerceAtLeast(1f)
        val a = if (up) (22.dp.toPx() / h).coerceAtMost(0.4f) else 0f
        val b = if (down) (30.dp.toPx() / h).coerceAtMost(0.4f) else 0f
        if (up) drawRect(Brush.verticalGradient(0f to Color.Transparent, a to Color.Black, 1f to Color.Black), blendMode = BlendMode.DstIn)
        if (down) drawRect(Brush.verticalGradient(0f to Color.Black, 1f - b to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

/** The sign, as BIBLIOTECA: the bar's trophy, the word in Saira, the account's sum under it, the options key. */
@Composable
private fun Sign(ui: ConquistasUi, onOptions: () -> Unit) {
    val fit = (LocalConfiguration.current.screenWidthDp / 443f).coerceIn(0.72f, 1f)
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 6.dp, bottom = 8.dp).heightIn(min = 57.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Miniatura(2, false, Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    str("nexus.ach.title").uppercase(), fontSize = (24 * fit).sp, lineHeight = (28 * fit).sp, letterSpacing = (24 * 0.2f * fit).sp,
                    fontWeight = FontWeight.ExtraLight, maxLines = 1, softWrap = false,
                    style = LocalTextStyle.current.merge(TextStyle(fontFamily = NexusSaira, brush = Brush.verticalGradient(listOf(Ink, Blue)))),
                )
            }
            if (ui.signedIn && ui.games.isNotEmpty()) Text(
                str(if (ui.points > 0) "nexus.ach.summaryPoints" else "nexus.ach.summary")
                    .replace("{n}", ui.games.sumOf { it.progress.softcore }.toString()).replace("{total}", ui.games.sumOf { it.progress.total }.toString())
                    .replace("{p}", java.text.NumberFormat.getIntegerInstance().format(ui.points)),
                fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = Blue, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 32.dp),
            )
        }
        RoundGraphiteKey(40.dp, str("nexus.ach.options.title"), onOptions, Modifier.homeFocusRing(24.dp), sound = NexusSons::anos) {
            Canvas(Modifier.size(17.dp)) {
                val u = size.width / 17f
                for ((i, x) in listOf(11.5f, 5.5f, 9.5f).withIndex()) {
                    val y = (3.5f + i * 5f) * u
                    drawLine(GraphiteInk, Offset(1.5f * u, y), Offset(15.5f * u, y), 1.7f * u, StrokeCap.Round)
                    drawCircle(Color(0xFF1C274A), 2.4f * u, Offset(x * u, y)); drawCircle(GraphiteInk, 2.4f * u, Offset(x * u, y), style = Stroke(1.6f * u))
                }
            }
        }
    }
}

@Composable
private fun GameHeader(g: ConquistaJogo, forceEn: Boolean, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 6.dp, bottom = 8.dp).heightIn(min = 57.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundGraphiteKey(40.dp, str("nexus.ach.back"), onBack, Modifier.homeFocusRing(24.dp), sound = {}) {
            Canvas(Modifier.size(17.dp)) {
                val u = size.width / 17f
                drawLine(GraphiteInk, Offset(10.8f * u, 3f * u), Offset(5.6f * u, 8.5f * u), 1.9f * u, StrokeCap.Round)
                drawLine(GraphiteInk, Offset(5.6f * u, 8.5f * u), Offset(10.8f * u, 14f * u), 1.9f * u, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(g.game.displayTitle(forceEn), fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(count(g, "nexus.ach.summary"), fontSize = 14.sp, lineHeight = 18.sp, color = Grey, maxLines = 1)
        }
    }
}

@Composable
private fun count(g: ConquistaJogo, key: String): String =
    if (g.complete) str("nexus.ach.complete")
    else str(key).replace("{n}", g.progress.softcore.toString()).replace("{total}", g.progress.total.toString())

/** One group card made of rows: the first and the last carry its rounded ends, so a long list still scrolls lazily. */
private fun Modifier.groupRow(first: Boolean, last: Boolean): Modifier {
    val r = 16.dp
    val shape = RoundedCornerShape(topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp, bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp)
    return this.clip(shape).background(Color(0xFF0C1632)).drawWithContent {
        drawContent()
        // The edge as one outline around the whole card: the row draws only its own part of it.
        val w = 1.dp.toPx(); val rr = r.toPx(); val over = rr * 2f
        drawRoundRect(
            Blue.copy(alpha = 0.16f), Offset(w / 2f, if (first) w / 2f else -over), Size(size.width - w, size.height - w + (if (first) 0f else over) + (if (last) 0f else over)),
            CornerRadius(rr), style = Stroke(w),
        )
    }
}

@Composable
private fun GameRow(g: ConquistaJogo, forceEn: Boolean, on: Boolean, first: Boolean, last: Boolean, line: Boolean, onClick: () -> Unit) {
    val lit = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().groupRow(first, last)
            .drawBehind { if (line && !last) drawRect(Hair, Offset(72.dp.toPx(), size.height - 1.dp.toPx()), Size(size.width - 88.dp.toPx(), 1.dp.toPx())) }
            .padding(horizontal = 4.dp, vertical = 3.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().homeFocusRing(12.dp).clip(lit)
                .then(if (on) Modifier.background(Blue.copy(alpha = 0.10f)).border(1.3.dp, Blue.copy(alpha = 0.55f), lit) else Modifier)
                .semantics { selected = on }
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 72.dp).padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibraryCover(g.game, Modifier.width(42.dp).height(59.dp).clip(RoundedCornerShape(3.dp)))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.game.displayTitle(forceEn), Modifier.weight(1f), fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (g.progress.softcore == 0) str("nexus.ach.none") else count(g, "nexus.ach.nOf"),
                        fontSize = 14.sp, lineHeight = 18.sp, color = if (g.complete) Blue else Grey, maxLines = 1,
                    )
                }
                ProgressLights(g.fraction, Modifier.padding(start = 2.dp, end = 2.dp, top = 11.dp, bottom = 3.dp).fillMaxWidth().height(5.dp))
            }
        }
    }
}

/** One game's achievements: what is missing first, what was earned one key away. */
@Composable
private fun GameSet(g: ConquistaJogo, read: Pair<String?, List<AchievementItem>?>?, side: Int, onSide: (Int) -> Unit, modifier: Modifier) {
    val items = read?.second
    if (read == null) { Box(modifier); return }
    if (items == null) { Empty(str("nexus.ach.noList.title"), str("nexus.ach.noList.body"), modifier); return }
    val missing = remember(items) { items.filter { !it.won } }
    val won = remember(items) { items.filter { it.won } }
    val shown = if (side == 1) won else missing
    Column(modifier) {
        Row(Modifier.padding(start = 16.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, label) in listOf(str("nexus.ach.missing").replace("{n}", missing.size.toString()), str("nexus.ach.won").replace("{n}", won.size.toString())).withIndex()) {
                val on = side == i
                SideKey(label, on) { onSide(i) }
            }
        }
        if (shown.isEmpty()) Empty(
            str(if (side == 1) "nexus.ach.none" else "nexus.ach.all.title"), str(if (side == 1) "nexus.ach.zero.body" else "nexus.ach.all.body"), Modifier.weight(1f),
        ) else {
            val list = rememberLazyListState()
            LaunchedEffect(side, g.game.serial) { list.scrollToItem(0) }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().fadedEnds(list.canScrollBackward, list.canScrollForward), state = list,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                itemsIndexed(shown, key = { _, a -> a.id }) { i, a -> SetRow(a, i == 0, i == shown.lastIndex) }
            }
        }
    }
}

private val AchievementItem.won: Boolean get() = if (unlockedMask >= 0) unlockedMask != 0 else unlocked
private val AchievementItem.hardcoreWon: Boolean get() = unlockedMask > 0 && (unlockedMask and 2) != 0

/** A filter key with its light underneath, as the Library's rail. */
@Composable
private fun SideKey(label: String, on: Boolean, onClick: () -> Unit) {
    val measured = androidx.compose.ui.text.rememberTextMeasurer().measure(label, LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1).size.width
    val w: Dp = with(androidx.compose.ui.platform.LocalDensity.current) { measured.toDp() } + 30.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundGraphiteKey(34.dp, label, onClick, Modifier.homeFocusRing(20.dp).semantics { selected = on }, width = w, ringAlpha = 0.14f, selected = on, sound = NexusSons::anos) {
            Text(label, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) Ink else Grey, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.size(10.dp)) {
            if (on) drawCircle(Brush.radialGradient(listOf(Blue.copy(alpha = 0.7f), Color.Transparent), radius = size.width / 2f), size.width / 2f)
            drawCircle(if (on) Blue else Blue.copy(alpha = 0.16f), 2.dp.toPx())
        }
    }
}

@Composable
private fun SetRow(a: AchievementItem, first: Boolean, last: Boolean) {
    Row(
        Modifier.fillMaxWidth().groupRow(first, last)
            .drawBehind { if (!last) drawRect(Hair, Offset(74.dp.toPx(), size.height - 1.dp.toPx()), Size(size.width - 90.dp.toPx(), 1.dp.toPx())) }
            .heightIn(min = 73.dp).padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Medal(a, 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.title, Modifier.weight(1f), fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, color = if (a.won) Ink else Color(0xFFC8DCFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (a.points == 1) str("nexus.ach.pointOne") else str("nexus.ach.pointMany").replace("{n}", a.points.toString()),
                    fontSize = 13.sp, lineHeight = 17.sp, color = if (a.won) Blue else Dim, maxLines = 1,
                )
            }
            Text(a.description, fontSize = 14.sp, lineHeight = 18.sp, color = Grey, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // What the old screen's chips said: a game's own counter, the kind of achievement, how it was earned.
            val notes = listOfNotNull(
                a.progress.takeIf { it.isNotBlank() && !a.won },
                when (a.type) { 1 -> str("ra.typeChip.missable"); 2 -> str("ra.typeChip.progression"); 3 -> str("ra.typeChip.win"); else -> null },
                if (a.hardcoreWon) str("nexus.ach.hardcore") else null,
            )
            if (notes.isNotEmpty()) Text(notes.joinToString(" · "), fontSize = 13.sp, lineHeight = 17.sp, color = Blue, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The achievement's own picture set in the panel: a dark recess, a white edge when it was earned in hardcore. */
@Composable
private fun Medal(a: AchievementItem, size: Dp) {
    val r = size * 0.17f
    Box(
        Modifier.size(size).drawBehind {
            val g = 2.5.dp.toPx(); val c = CornerRadius(r.toPx() + g)
            val o = Offset(-g, -g); val s = Size(this.size.width + 2 * g, this.size.height + 2 * g)
            drawRoundRect(Color(0xFF050A16), o, s, c)
            drawRoundRect(if (a.hardcoreWon) Ink else if (a.won) Blue.copy(alpha = 0.6f) else Color(0xFFAAC8FF).copy(alpha = 0.13f), o, s, c, style = Stroke(if (a.hardcoreWon) 1.6.dp.toPx() else 1.dp.toPx()))
        }.clip(RoundedCornerShape(r)).background(Brush.verticalGradient(listOf(Color(0xFF1A2543), Color(0xFF0A1226)))),
        contentAlignment = Alignment.Center,
    ) {
        // Under the picture, so there is still a trophy with no connection.
        Miniatura(2, false, Modifier.size(size * 0.5f).graphicsLayer { alpha = if (a.won) 1f else 0.35f })
        if (a.iconUrl.isNotBlank()) AsyncImage(a.iconUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun Empty(title: String, body: String, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Miniatura(2, false, Modifier.size(56.dp))
        Text(title, Modifier.padding(top = 14.dp), fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(body, Modifier.padding(top = 4.dp).widthIn(max = 320.dp), fontSize = 15.sp, lineHeight = 21.sp, color = Grey, textAlign = TextAlign.Center)
    }
}
